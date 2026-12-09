package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.organization.usecase.CreateDepartment;
import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.QueryUseCase;
import br.com.itau.people.domain.organization.CostCenterCode;
import br.com.itau.people.domain.organization.Department;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.DepartmentName;
import br.com.itau.people.domain.organization.DepartmentRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Evidência da ADR-0015 no projeto real (JPA + PostgreSQL): proxy, rollback, política de rollback e
 * transação somente leitura dos QueryUseCase. A atomicidade agregado + outbox é provada na Fase 4.
 */
@SpringBootTest
@Import(TransactionBoundaryIT.TestUseCases.class)
class TransactionBoundaryIT extends AbstractPostgresIT {

  static Department department(String code) {
    return Department.create(
        new DepartmentId(UUID.randomUUID()),
        new DepartmentName("Depto " + code),
        new CostCenterCode(code),
        Instant.now().truncatedTo(ChronoUnit.MICROS));
  }

  static class SaveThenFailCommand implements CommandUseCase {
    private final DepartmentRepository departments;

    SaveThenFailCommand(DepartmentRepository departments) {
      this.departments = departments;
    }

    public void execute() {
      departments.save(department("ROLL"));
      throw new IllegalStateException("falha depois de gravar");
    }
  }

  static class SaveThenFailChecked implements CommandUseCase {
    private final DepartmentRepository departments;

    SaveThenFailChecked(DepartmentRepository departments) {
      this.departments = departments;
    }

    public void execute() throws Exception {
      departments.save(department("CHKD"));
      throw new Exception("exceção verificada");
    }
  }

  static class SaveCommand implements CommandUseCase {
    private final DepartmentRepository departments;

    SaveCommand(DepartmentRepository departments) {
      this.departments = departments;
    }

    public void execute() {
      departments.save(department("COMM"));
    }
  }

  static class WritingQuery implements QueryUseCase {
    private final DepartmentRepository departments;

    WritingQuery(DepartmentRepository departments) {
      this.departments = departments;
    }

    public void execute() {
      departments.save(department("READ"));
    }
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class TestUseCases {
    @Bean
    SaveThenFailCommand saveThenFailCommand(DepartmentRepository r) {
      return new SaveThenFailCommand(r);
    }

    @Bean
    SaveThenFailChecked saveThenFailChecked(DepartmentRepository r) {
      return new SaveThenFailChecked(r);
    }

    @Bean
    SaveCommand saveCommand(DepartmentRepository r) {
      return new SaveCommand(r);
    }

    @Bean
    WritingQuery writingQuery(DepartmentRepository r) {
      return new WritingQuery(r);
    }
  }

  @Autowired CreateDepartment createDepartment;
  @Autowired SaveThenFailCommand saveThenFail;
  @Autowired SaveThenFailChecked saveThenFailChecked;
  @Autowired SaveCommand save;
  @Autowired WritingQuery writingQuery;
  @Autowired JdbcClient jdbc;

  @BeforeEach
  void cleanDatabase() {
    jdbc.sql("delete from departments").update();
  }

  private long count(String costCenter) {
    return jdbc.sql("select count(*) from departments where cost_center_code = :c")
        .param("c", costCenter)
        .query(Long.class)
        .single();
  }

  @Test
  void useCasesArePlainClassesWrappedByACglibProxy() {
    assertThat(AopUtils.isCglibProxy(createDepartment)).isTrue();
    assertThat(CreateDepartment.class.getAnnotations()).isEmpty();
  }

  @Test
  void runtimeExceptionAfterTheWriteRollsTheWriteBack() {
    assertThatThrownBy(saveThenFail::execute).hasMessage("falha depois de gravar");

    assertThat(count("ROLL")).isZero();
  }

  @Test
  void successfulCommandCommits() {
    save.execute();

    assertThat(count("COMM")).isEqualTo(1L);
  }

  @Test
  void checkedExceptionCommitsTheWrite_documentedLimitationL2() {
    assertThatThrownBy(saveThenFailChecked::execute).hasMessage("exceção verificada");

    assertThat(count("CHKD")).isEqualTo(1L);
  }

  @Test
  void queryUseCaseRunsInAReadOnlyTransactionThatRejectsWrites() {
    assertThatThrownBy(writingQuery::execute).hasStackTraceContaining("read-only transaction");

    assertThat(count("READ")).isZero();
  }
}
