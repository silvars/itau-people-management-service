package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.employee.CreateEmployeeCommand;
import br.com.itau.people.application.employee.usecase.CreateEmployee;
import br.com.itau.people.application.shared.DomainEventPublisher;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Contexto separado de {@link EmployeeOutboxIT}: substitui o {@code DomainEventPublisher} real por
 * um que sempre falha, para provar o requisito central da fatia 4.4 — se a gravação da outbox
 * falhar, o agregado também sofre rollback (ADR-0006/ADR-0015). Contra PostgreSQL real
 * (Testcontainers): o rollback de verdade só acontece com uma transação de banco real, não com
 * fakes em memória (esses só provam a ausência de "try/catch" protetor, ver {@code
 * CreateEmployeeTest.aFailureWhilePublishingIsNotSwallowed}).
 */
@SpringBootTest
@Import(OutboxAtomicityFailureIT.FailingPublisherConfig.class)
class OutboxAtomicityFailureIT extends AbstractPostgresIT {

  @Autowired CreateEmployee createEmployee;
  @Autowired JdbcClient jdbc;

  private UUID departmentId;
  private UUID positionId;

  @BeforeEach
  void cleanAndPrepareReferences() {
    EmployeeFixtures.clean(jdbc);
    departmentId = EmployeeFixtures.department(jdbc, "RH Falha", "FAIL001");
    positionId = EmployeeFixtures.position(jdbc, "Analista Falha", "PLENO");
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
  }

  private long count(String table) {
    return jdbc.sql("select count(*) from " + table).query(Long.class).single();
  }

  @Test
  void aFailureWhileWritingTheOutboxRollsBackTheEmployeeToo() {
    assertThatThrownBy(() ->
            createEmployee.execute(
                new CreateEmployeeCommand(
                    "Ana Falha (sintético)", "ana.falha@example.test", departmentId, positionId)))
        .isInstanceOf(RuntimeException.class)
        .hasMessageContaining("outbox indisponível");

    assertThat(count("employees")).isZero();
    assertThat(count("outbox_events")).isZero();
  }

  @TestConfiguration
  static class FailingPublisherConfig {

    @Bean
    @Primary
    DomainEventPublisher failingDomainEventPublisher() {
      return event -> {
        throw new RuntimeException("outbox indisponível (simulado por este IT)");
      };
    }
  }
}
