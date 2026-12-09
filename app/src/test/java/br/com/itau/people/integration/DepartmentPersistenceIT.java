package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.organization.CostCenterAlreadyRegisteredException;
import br.com.itau.people.application.organization.DepartmentNameAlreadyRegisteredException;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** O contexto sobe com Flyway aplicado e ddl-auto=validate: o schema das migrations casa com as entidades. */
@SpringBootTest
class DepartmentPersistenceIT extends AbstractPostgresIT {

  @Autowired DepartmentRepository repository;
  @Autowired JdbcClient jdbc;

  @BeforeEach
  void cleanDatabase() {
    jdbc.sql("delete from departments").update();
  }

  private static Department department(String name, String code) {
    return Department.create(
        new DepartmentId(UUID.randomUUID()),
        new DepartmentName(name),
        new CostCenterCode(code),
        Instant.now().truncatedTo(ChronoUnit.MICROS));
  }

  @Test
  void flywayMigrationsWereAppliedOnAnEmptyDatabase() {
    assertThat(
            jdbc.sql("select count(*) from flyway_schema_history where success = true")
                .query(Long.class)
                .single())
        .isGreaterThanOrEqualTo(1L);
  }

  @Test
  void syntheticSeedIsNotLoadedOutsideLocalAndDockerProfiles() {
    assertThat(
            jdbc.sql("select count(*) from flyway_schema_history where description like 'seed%'")
                .query(Long.class)
                .single())
        .isZero();
  }

  @Test
  void savesAndFindsByNameAndCostCenter() {
    repository.save(department("Gestão de Pessoas", "GP001"));

    assertThat(repository.existsByName(new DepartmentName("GESTAO DE PESSOAS"))).isTrue();
    assertThat(repository.existsByCostCenterCode(new CostCenterCode("gp001"))).isTrue();
    assertThat(repository.existsByName(new DepartmentName("Outro"))).isFalse();
    assertThat(repository.existsByCostCenterCode(new CostCenterCode("ZZ999"))).isFalse();
  }

  @Test
  void storesTheCreationInstantWithoutLoss() {
    Department department = department("Auditoria", "AUD01");
    repository.save(department);

    Instant stored =
        jdbc.sql("select created_at from departments where id = :id")
            .param("id", department.id().value())
            .query(java.sql.Timestamp.class)
            .single()
            .toInstant();
    assertThat(stored).isEqualTo(department.createdAt());
  }

  @Test
  void translatesAUniqueNameViolationRaisedByTheDatabase() {
    repository.save(department("Operações", "OPE01"));

    assertThatThrownBy(() -> repository.save(department("OPERAÇÕES", "OPE02")))
        .isInstanceOf(DepartmentNameAlreadyRegisteredException.class);
  }

  @Test
  void translatesAUniqueCostCenterViolationRaisedByTheDatabase() {
    repository.save(department("Compliance", "COM01"));

    assertThatThrownBy(() -> repository.save(department("Controles Internos", "COM01")))
        .isInstanceOf(CostCenterAlreadyRegisteredException.class);
  }
}
