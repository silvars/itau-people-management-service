package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.employee.CreateEmployeeCommand;
import br.com.itau.people.application.employee.EmployeeView;
import br.com.itau.people.application.employee.usecase.CreateEmployee;
import br.com.itau.people.application.employee.usecase.DeactivateEmployee;
import br.com.itau.people.application.shared.ConflictException;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Implementação definitiva do Outbox (fatia 4.4, ADR-0006), contra PostgreSQL real
 * (Testcontainers), usando os casos de uso reais já integrados (não uma cópia experimental). Prova
 * atomicidade agregado+outbox no caminho feliz e quando a operação de domínio falha antes de
 * qualquer publicação. A falha **durante** a escrita do outbox (rollback do agregado) está em
 * {@link OutboxAtomicityFailureIT}, com um publicador substituído.
 */
@SpringBootTest
class EmployeeOutboxIT extends AbstractPostgresIT {

  @Autowired CreateEmployee createEmployee;
  @Autowired DeactivateEmployee deactivateEmployee;
  @Autowired JdbcClient jdbc;

  private UUID departmentId;
  private UUID positionId;

  @BeforeEach
  void cleanAndPrepareReferences() {
    EmployeeFixtures.clean(jdbc);
    departmentId = EmployeeFixtures.department(jdbc, "RH Outbox", "OUT001");
    positionId = EmployeeFixtures.position(jdbc, "Analista Outbox", "PLENO");
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
  }

  private long count(String table) {
    return jdbc.sql("select count(*) from " + table).query(Long.class).single();
  }

  @Test
  void flywayAppliedMigrationV4OnAnEmptyDatabase() {
    assertThat(
            jdbc.sql(
                    "select count(*) from flyway_schema_history "
                        + "where script like 'V4__%' and success = true")
                .query(Long.class)
                .single())
        .isEqualTo(1L);
  }

  @Test
  void creatingAnEmployeeWritesExactlyOnePendingOutboxRowInTheSameTransaction() {
    EmployeeView view =
        createEmployee.execute(
            new CreateEmployeeCommand(
                "Ana Outbox (sintético)", "ana.outbox@example.test", departmentId, positionId));

    assertThat(count("employees")).isEqualTo(1L);
    assertThat(count("outbox_events")).isEqualTo(1L);

    var row =
        jdbc.sql(
                "select event_type, aggregate_type, aggregate_id, status, schema_version, "
                    + "attempts, payload from outbox_events")
            .query((rs, rowNum) ->
                new Object[] {
                  rs.getString("event_type"),
                  rs.getString("aggregate_type"),
                  rs.getObject("aggregate_id", UUID.class),
                  rs.getString("status"),
                  rs.getInt("schema_version"),
                  rs.getInt("attempts"),
                  rs.getString("payload")
                })
            .single();

    assertThat(row[0]).isEqualTo("EmployeeCreatedEvent");
    assertThat(row[1]).isEqualTo("Employee");
    assertThat(row[2]).isEqualTo(view.id());
    assertThat(row[3]).isEqualTo("PENDING");
    assertThat(row[4]).isEqualTo(1);
    assertThat(row[5]).isEqualTo(0);
    assertThat((String) row[6])
        .contains("\"employeeId\":\"" + view.id() + "\"")
        .contains("\"departmentId\":\"" + departmentId + "\"")
        .contains("\"positionId\":\"" + positionId + "\"")
        .contains("\"status\":\"ACTIVE\"")
        .doesNotContainIgnoringCase("ana")
        .doesNotContainIgnoringCase("example.test");
  }

  @Test
  void deactivatingWritesAStatusChangedOutboxRowInAdditionToTheCreatedOne() {
    EmployeeView view =
        createEmployee.execute(
            new CreateEmployeeCommand(
                "Ana Outbox (sintético)", "ana2.outbox@example.test", departmentId, positionId));

    deactivateEmployee.execute(view.id());

    assertThat(count("outbox_events")).isEqualTo(2L);
    assertThat(
            jdbc.sql(
                    "select count(*) from outbox_events where event_type = "
                        + "'EmployeeStatusChangedEvent' and status = 'PENDING'")
                .query(Long.class)
                .single())
        .isEqualTo(1L);
  }

  @Test
  void deactivatingAnAlreadyInactiveEmployeeWritesNoNewOutboxRow() {
    EmployeeView view =
        createEmployee.execute(
            new CreateEmployeeCommand(
                "Ana Outbox (sintético)", "ana3.outbox@example.test", departmentId, positionId));
    deactivateEmployee.execute(view.id());
    long countAfterFirstDeactivation = count("outbox_events");

    deactivateEmployee.execute(view.id());

    assertThat(count("outbox_events")).isEqualTo(countAfterFirstDeactivation);
  }

  @Test
  void aFailureInTheDomainOperationLeavesNoOutboxRowForTheFailedAttempt() {
    createEmployee.execute(
        new CreateEmployeeCommand(
            "Ana Outbox (sintético)", "duplicada.outbox@example.test", departmentId, positionId));
    assertThat(count("outbox_events")).isEqualTo(1L);

    assertThatThrownBy(() ->
            createEmployee.execute(
                new CreateEmployeeCommand(
                    "Outra Pessoa", "DUPLICADA.outbox@example.test", departmentId, positionId)))
        .isInstanceOf(ConflictException.class);

    assertThat(count("employees")).isEqualTo(1L);
    assertThat(count("outbox_events")).isEqualTo(1L); // nada novo: hiring falhou antes do publish
  }
}
