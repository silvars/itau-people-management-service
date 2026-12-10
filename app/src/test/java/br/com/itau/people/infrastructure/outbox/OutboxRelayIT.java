package br.com.itau.people.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.infrastructure.messaging.BrokerUnavailableException;
import br.com.itau.people.infrastructure.messaging.MessagePublisher;
import br.com.itau.people.infrastructure.messaging.OutboundMessage;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;

/**
 * IT do relay (fatia 4.4, ADR-0006), contra PostgreSQL real (Testcontainers). Chama {@code
 * pollAndPublish()} diretamente (mesma package: tipo pacote-privado) em vez de esperar o
 * {@code @Scheduled}, para não depender de tempo. Relay desligado por padrão ({@code
 * people.outbox.relay.enabled=false} em `application.yml`); ligado aqui via propriedade de teste,
 * com {@code max-attempts} reduzido para não exigir muitas iterações e com {@code initial-delay-ms}
 * e {@code fixed-delay-ms} em 1 h (nenhuma execução agendada acontece na vida desta classe, que
 * dura segundos), para o relay de fundo não competir — via {@code SELECT ... FOR UPDATE SKIP
 * LOCKED} — com as chamadas diretas dos testes (achado real: sem {@code initial-delay-ms}, a 1ª
 * execução agendada dispara no boot do contexto independente de {@code fixed-delay-ms} e pode cair
 * durante um destes testes). {@code DirtiesContext}: um contexto em cache manteria o relay agendado
 * vivo e ele continuaria a consumir linhas de outras classes (fatia 4.5).
 */
@SpringBootTest(
    properties = {
      "people.outbox.relay.enabled=true",
      "people.outbox.relay.max-attempts=2",
      "people.outbox.relay.initial-delay-ms=3600000",
      "people.outbox.relay.fixed-delay-ms=3600000"
    })
@Import(OutboxRelayIT.TestMessagePublisherConfig.class)
@DirtiesContext(classMode = ClassMode.AFTER_CLASS)
class OutboxRelayIT extends br.com.itau.people.integration.AbstractPostgresIT {

  @Autowired OutboxRelay relay;
  @Autowired JdbcClient jdbc;
  @Autowired RecordingMessagePublisher publisher;

  @BeforeEach
  void clean() {
    jdbc.sql("delete from outbox_events").update();
    publisher.calls.clear();
    publisher.mdcWhilePublishing.clear();
    publisher.messageCorrelations.clear();
    publisher.alwaysFail.set(false);
    publisher.brokerDown.set(false);
    publisher.publishedEventIds.clear();
    publisher.failOnceForEventId.set(null);
  }

  /**
   * {@code occurred_at} é {@code timestamp with time zone} (migration V4). O driver do PostgreSQL
   * (pgjdbc) não infere o tipo SQL para {@code java.time.Instant} via {@code setObject} — precisa
   * de um tipo JDBC explícito. {@link OffsetDateTime} em UTC é o equivalente direto de um {@code
   * Instant} para esse tipo de coluna, e o pgjdbc o reconhece nativamente.
   */
  private UUID insertPendingRow(String eventType, UUID aggregateId) {
    return insertPendingRow(eventType, aggregateId, null);
  }

  private UUID insertPendingRow(String eventType, UUID aggregateId, String correlationId) {
    UUID id = UUID.randomUUID();
    OffsetDateTime occurredAt =
        Instant.now().truncatedTo(ChronoUnit.MICROS).atOffset(ZoneOffset.UTC);
    jdbc.sql(
            "insert into outbox_events (id, aggregate_type, aggregate_id, event_type, "
                + "schema_version, payload, occurred_at, status, attempts, correlation_id) values "
                + "(:id, 'Employee', :aggregateId, :eventType, 1, '{}', :occurredAt, 'PENDING', 0, "
                + ":correlationId)")
        .param("id", id)
        .param("aggregateId", aggregateId)
        .param("eventType", eventType)
        .param("occurredAt", occurredAt)
        .param("correlationId", correlationId, java.sql.Types.VARCHAR)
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

  /**
   * Fase 5, etapa 5.1 (gap M1): a ADR-0006 afirma "ordem por agregado preservada". Se a 1ª linha de
   * um agregado falha por um motivo que não é a indisponibilidade do broker, a 2ª do mesmo agregado
   * <b>não pode ultrapassá-la</b>; só os outros agregados seguem. Hoje o relay continua o lote após
   * qualquer falha de mensagem, então a 2ª linha é publicada antes da 1ª: este teste fica vermelho
   * e é a evidência do gap (correção na etapa 5.2).
   */
  @Test
  void aFailedRowKeepsTheLaterEventsOfTheSameAggregateBehindItWhileOtherAggregatesProceed() {
    UUID aggregate = UUID.randomUUID();
    UUID created = insertPendingRow("EmployeeCreatedEvent", aggregate);
    UUID changed = insertPendingRow("EmployeeStatusChangedEvent", aggregate);
    UUID unrelated = insertPendingRow("EmployeeCreatedEvent", UUID.randomUUID());
    publisher.failOnceForEventId.set(created);

    relay.pollAndPublish();

    SoftAssertions afterFirstCycle = new SoftAssertions();
    afterFirstCycle.assertThat(status(created)).as("1ª linha (falhou)").isEqualTo("PENDING");
    afterFirstCycle
        .assertThat(status(changed))
        .as("2ª linha do mesmo agregado não pode ser publicada antes da 1ª")
        .isEqualTo("PENDING");
    afterFirstCycle
        .assertThat(status(unrelated))
        .as("outro agregado não é bloqueado")
        .isEqualTo("PUBLISHED");
    afterFirstCycle.assertAll();

    relay.pollAndPublish();

    SoftAssertions afterRetry = new SoftAssertions();
    afterRetry.assertThat(status(created)).isEqualTo("PUBLISHED");
    afterRetry.assertThat(status(changed)).isEqualTo("PUBLISHED");
    afterRetry
        .assertThat(
            publisher.publishedEventIds.stream().filter(id -> !id.equals(unrelated)).toList())
        .as("ordem real de publicação do agregado")
        .containsExactly(created, changed);
    afterRetry.assertAll();
  }

  @Test
  void brokerUnavailableKeepsTheRowPendingWithoutConsumingAttemptsAndStopsTheBatch() {
    publisher.brokerDown.set(true);
    UUID first = insertPendingRow("EmployeeCreatedEvent", UUID.randomUUID());
    UUID second = insertPendingRow("EmployeeCreatedEvent", UUID.randomUUID());

    // Mais ciclos do que max-attempts (2): se indisponibilidade consumisse tentativas, a linha
    // acabaria FAILED e nunca mais seria reenviada.
    relay.pollAndPublish();
    relay.pollAndPublish();
    relay.pollAndPublish();

    assertThat(status(first)).isEqualTo("PENDING");
    assertThat(attempts(first)).isZero();
    assertThat(status(second)).isEqualTo("PENDING");
    assertThat(attempts(second)).isZero();
    assertThat(publisher.calls).hasSize(3); // só a 1ª linha de cada ciclo: o lote é interrompido
    assertThat(
            jdbc.sql("select last_error from outbox_events where id = :id")
                .param("id", first)
                .query(String.class)
                .single())
        .isNotBlank();
  }

  @Test
  void afterTheBrokerRecoversPendingRowsArePublishedInOrder() {
    publisher.brokerDown.set(true);
    UUID firstAggregate = UUID.randomUUID();
    UUID secondAggregate = UUID.randomUUID();
    UUID first = insertPendingRow("EmployeeCreatedEvent", firstAggregate);
    UUID second = insertPendingRow("EmployeeCreatedEvent", secondAggregate);
    relay.pollAndPublish();
    publisher.calls.clear();

    publisher.brokerDown.set(false);
    relay.pollAndPublish();

    assertThat(status(first)).isEqualTo("PUBLISHED");
    assertThat(status(second)).isEqualTo("PUBLISHED");
    assertThat(publisher.calls)
        .containsExactly(firstAggregate.toString(), secondAggregate.toString());
  }

  /**
   * Correlação no relay (ADR-0019): a da linha vai ao MDC enquanto ela é publicada e à mensagem; a
   * linha seguinte, sem correlação, não herda a da anterior; e o MDC da thread fica limpo no fim.
   */
  @Test
  void eachRowsCorrelationIsInTheMdcWhilePublishingAndNeverLeaksToTheNextRow() {
    insertPendingRow("EmployeeCreatedEvent", UUID.randomUUID(), "relay-corr-1");
    insertPendingRow("EmployeeCreatedEvent", UUID.randomUUID(), null);
    insertPendingRow("EmployeeCreatedEvent", UUID.randomUUID(), "relay-corr-3");

    relay.pollAndPublish();

    assertThat(publisher.mdcWhilePublishing).containsExactly("relay-corr-1", null, "relay-corr-3");
    assertThat(publisher.messageCorrelations).containsExactly("relay-corr-1", null, "relay-corr-3");
    assertThat(org.slf4j.MDC.get("correlationId")).isNull();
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
    final List<String> mdcWhilePublishing = new java.util.ArrayList<>();
    final List<String> messageCorrelations = new java.util.ArrayList<>();
    final AtomicBoolean alwaysFail = new AtomicBoolean(false);
    final AtomicBoolean brokerDown = new AtomicBoolean(false);
    final java.util.concurrent.atomic.AtomicReference<String> failForKey =
        new java.util.concurrent.atomic.AtomicReference<>();
    final java.util.concurrent.atomic.AtomicReference<UUID> failOnceForEventId =
        new java.util.concurrent.atomic.AtomicReference<>();
    final List<UUID> publishedEventIds = new java.util.ArrayList<>();

    @Override
    public void publish(OutboundMessage message) {
      calls.add(message.partitionKey());
      mdcWhilePublishing.add(org.slf4j.MDC.get("correlationId"));
      messageCorrelations.add(message.correlationId());
      if (brokerDown.get()) {
        throw new BrokerUnavailableException("broker fora do ar (simulado)", null);
      }
      if (alwaysFail.get() || message.partitionKey().equals(failForKey.get())) {
        throw new RuntimeException("falha simulada de publicação (teste do relay)");
      }
      UUID failOnce = failOnceForEventId.get();
      if (message.eventId().equals(failOnce) && failOnceForEventId.compareAndSet(failOnce, null)) {
        throw new RuntimeException("falha única simulada de publicação (teste de ordem)");
      }
      publishedEventIds.add(message.eventId());
    }
  }
}
