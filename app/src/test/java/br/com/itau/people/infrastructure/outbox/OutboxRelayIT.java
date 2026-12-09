package br.com.itau.people.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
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
 * IT do relay (fatia 4.4, ADR-0006), contra PostgreSQL real (Testcontainers). Chama {@code
 * pollAndPublish()} diretamente (mesma package: tipo pacote-privado) em vez de esperar o
 * {@code @Scheduled}, para não depender de tempo. Relay desligado por padrão ({@code
 * people.outbox.relay.enabled=false} em `application.yml`); ligado aqui via propriedade de teste,
 * com {@code max-attempts} reduzido para não exigir muitas iterações.
 */
@SpringBootTest(
    properties = {"people.outbox.relay.enabled=true", "people.outbox.relay.max-attempts=2"})
@Import(OutboxRelayIT.TestMessagePublisherConfig.class)
class OutboxRelayIT extends br.com.itau.people.integration.AbstractPostgresIT {

  @Autowired OutboxRelay relay;
  @Autowired JdbcClient jdbc;
  @Autowired RecordingMessagePublisher publisher;

  @BeforeEach
  void clean() {
    jdbc.sql("delete from outbox_events").update();
    publisher.calls.clear();
    publisher.alwaysFail.set(false);
  }

  /**
   * {@code occurred_at} é {@code timestamp with time zone} (migration V4). O driver do PostgreSQL
   * (pgjdbc) não infere o tipo SQL para {@code java.time.Instant} via {@code setObject} — precisa
   * de um tipo JDBC explícito. {@link OffsetDateTime} em UTC é o equivalente direto de um
   * {@code Instant} para esse tipo de coluna, e o pgjdbc o reconhece nativamente.
   */
  private UUID insertPendingRow(String eventType, UUID aggregateId) {
    UUID id = UUID.randomUUID();
    OffsetDateTime occurredAt =
        Instant.now().truncatedTo(ChronoUnit.MICROS).atOffset(ZoneOffset.UTC);
    jdbc.sql(
            "insert into outbox_events (id, aggregate_type, aggregate_id, event_type, "
                + "schema_version, payload, occurred_at, status, attempts) values "
                + "(:id, 'Employee', :aggregateId, :eventType, 1, '{}', :occurredAt, 'PENDING', 0)")
        .param("id", id)
        .param("aggregateId", aggregateId)
        .param("eventType", eventType)
        .param("occurredAt", occurredAt)
        .update();
    return id;
  }

  private String status(UUID id) {
    return jdbc.sql("select status from outbox_events where id = :id")
        .param("id", id)
        .query(String.class)
        .single();
  }

  private int attempts(UUID id) {
    return jdbc.sql("select attempts from outbox_events where id = :id")
        .param("id", id)
        .query(Integer.class)
        .single();
  }

  @Test
  void publishesAPendingRowAndMarksItPublished() {
    UUID aggregateId = UUID.randomUUID();
    UUID id = insertPendingRow("EmployeeCreatedEvent", aggregateId);

    relay.pollAndPublish();

    assertThat(publisher.calls).hasSize(1);
    assertThat(publisher.calls.get(0)).isEqualTo(aggregateId.toString());
    assertThat(status(id)).isEqualTo("PUBLISHED");
    assertThat(
            jdbc.sql("select published_at from outbox_events where id = :id")
                .param("id", id)
                .query(java.sql.Timestamp.class)
                .single())
        .isNotNull();
  }

  @Test
  void aFailingPublishIncrementsAttemptsAndStaysPending() {
    publisher.alwaysFail.set(true);
    UUID id = insertPendingRow("EmployeeCreatedEvent", UUID.randomUUID());

    relay.pollAndPublish();

    assertThat(status(id)).isEqualTo("PENDING");
    assertThat(attempts(id)).isEqualTo(1);
    assertThat(
            jdbc.sql("select last_error from outbox_events where id = :id")
                .param("id", id)
                .query(String.class)
                .single())
        .isNotBlank();
  }

  @Test
  void exhaustingMaxAttemptsMarksRowFailed() {
    publisher.alwaysFail.set(true);
    UUID failing = insertPendingRow("EmployeeCreatedEvent", UUID.randomUUID());

    relay.pollAndPublish(); // tentativa 1/2: PENDING
    assertThat(status(failing)).isEqualTo("PENDING");
    relay.pollAndPublish(); // tentativa 2/2: esgota max-attempts=2 => FAILED

    assertThat(status(failing)).isEqualTo("FAILED");
    assertThat(attempts(failing)).isEqualTo(2);
  }

  @Test
  void oneFailingRowDoesNotBlockTheOthersInTheSameBatch() {
    UUID failingAggregate = UUID.randomUUID();
    UUID okAggregate = UUID.randomUUID();
    publisher.failForKey.set(failingAggregate.toString());
    UUID failing = insertPendingRow("EmployeeCreatedEvent", failingAggregate);
    UUID ok = insertPendingRow("EmployeeCreatedEvent", okAggregate);

    relay.pollAndPublish();

    assertThat(status(ok)).isEqualTo("PUBLISHED");
    assertThat(status(failing)).isEqualTo("PENDING");
    assertThat(attempts(failing)).isEqualTo(1);
  }

  @TestConfiguration
  static class TestMessagePublisherConfig {

    @Bean
    @Primary
    RecordingMessagePublisher recordingMessagePublisher() {
      return new RecordingMessagePublisher();
    }
  }

  /**
   * Fake de {@link MessagePublisher}: registra chamadas e pode simular falha, total ou por chave.
   */
  static class RecordingMessagePublisher implements MessagePublisher {

    final List<String> calls = new java.util.ArrayList<>();
    final AtomicBoolean alwaysFail = new AtomicBoolean(false);
    final java.util.concurrent.atomic.AtomicReference<String> failForKey =
        new java.util.concurrent.atomic.AtomicReference<>();

    @Override
    public void publish(String partitionKey, String envelopeJson) {
      calls.add(partitionKey);
      if (alwaysFail.get() || partitionKey.equals(failForKey.get())) {
        throw new RuntimeException("falha simulada de publicação (teste do relay)");
      }
    }
  }
}
