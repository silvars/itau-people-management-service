package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.domain.employee.Email;
import br.com.itau.people.domain.employee.Employee;
import br.com.itau.people.domain.employee.EmployeeId;
import br.com.itau.people.domain.employee.EmployeeRepository;
import br.com.itau.people.domain.employee.PersonName;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * EXPERIMENTAL (fatia 4.3) — **escrito, NÃO executado nesta rodada** (nenhum Maven/Docker foi
 * rodado). Modelado sobre {@code TransactionBoundaryIT} (mesmo padrão de caso de uso de teste
 * injetado via {@code @TestConfiguration}), para responder a pergunta central do ADR-0006:
 * agregado e linha de outbox caem juntos no rollback?
 *
 * <p><b>Risco documentado, não confirmado:</b> este teste pressupõe que {@code
 * OutboxDomainEventPublisher} (sem {@code @Transactional} próprio) realmente participa da MESMA
 * transação do caso de uso só porque é chamado de dentro de {@code execute()}. Isso é o que a
 * ADR-0015 descreve (o advisor abre a transação em volta do método inteiro), mas **não foi
 * verificado em execução real** nesta baseline — é exatamente o tipo de hipótese que a tarefa
 * pediu para não virar fato sem rodar.
 */
@SpringBootTest
@Import(OutboxAtomicityExperimentIT.TestUseCase.class)
class OutboxAtomicityExperimentIT extends AbstractPostgresIT {

  @Autowired HireThenFail hireThenFail;
  @Autowired JdbcClient jdbc;

  private DepartmentId department;
  private PositionId position;

  @BeforeEach
  void cleanDatabase() {
    jdbc.sql("delete from outbox_events").update();
    jdbc.sql("delete from employees").update();
    jdbc.sql("delete from departments").update();
    jdbc.sql("delete from positions").update();
    UUID departmentId = UUID.randomUUID();
    UUID positionId = UUID.randomUUID();
    jdbc.sql(
            "insert into departments (id, name, name_key, cost_center_code, created_at) "
                + "values (:id, 'RH experimento', 'rh experimento', 'EXP001', current_timestamp)")
        .param("id", departmentId)
        .update();
    jdbc.sql(
            "insert into positions (id, title, title_key, level, created_at) "
                + "values (:id, 'Analista experimento', 'analista experimento', 'PLENO', current_timestamp)")
        .param("id", positionId)
        .update();
    department = new DepartmentId(departmentId);
    position = new PositionId(positionId);
  }

  @Test
  void aFailureAfterPublishingRollsBackBothTheEmployeeAndTheOutboxRow() {
    assertThatThrownBy(() -> hireThenFail.execute(department, position))
        .isInstanceOf(IllegalStateException.class);

    assertThat(count("employees")).isZero();
    assertThat(count("outbox_events")).isZero();
  }

  private long count(String table) {
    return jdbc.sql("select count(*) from " + table).query(Long.class).single();
  }

  /** Caso de uso de teste: admite, publica o evento e depois falha de propósito. */
  static class HireThenFail implements CommandUseCase {
    private final EmployeeRepository employees;
    private final DomainEventPublisher eventPublisher;

    HireThenFail(EmployeeRepository employees, DomainEventPublisher eventPublisher) {
      this.employees = employees;
      this.eventPublisher = eventPublisher;
    }

    void execute(DepartmentId departmentId, PositionId positionId) {
      Employee employee =
          Employee.hire(
              new EmployeeId(UUID.randomUUID()),
              new PersonName("Experimento Outbox"),
              new Email("experimento@example.test"),
              departmentId,
              positionId,
              UUID.randomUUID(),
              Instant.now().truncatedTo(ChronoUnit.MICROS));
      employees.save(employee);
      employee.pullDomainEvents().forEach(eventPublisher::publish);
      throw new IllegalStateException("falha de propósito, depois de gravar e publicar");
    }
  }

  @TestConfiguration
  static class TestUseCase {
    @Bean
    HireThenFail hireThenFail(EmployeeRepository employees, DomainEventPublisher eventPublisher) {
      return new HireThenFail(employees, eventPublisher);
    }
  }
}
