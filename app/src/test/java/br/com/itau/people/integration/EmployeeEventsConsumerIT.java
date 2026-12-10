package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.com.itau.people.application.employee.EmployeeHistoryEntry;
import br.com.itau.people.application.employee.EmployeeHistoryRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.util.StringUtils;

/**
 * Consumo de eventos de colaborador contra PostgreSQL e Kafka <b>reais</b> (ADR-0007/0008): as
 * mensagens entram no tópico por um produtor de fora da aplicação (o relay está desligado aqui, o
 * fluxo completo está em {@link OutboxToKafkaFlowIT}). Cobre consumo, gravação em {@code
 * employee_events}, idempotência por reentrega, idempotência sob concorrência real (threads
 * simultâneas sobre o adaptador real, não só reentrega sequencial do Kafka), falha temporária
 * seguida de sucesso, falha definitiva com DLT, reprocessamento a partir do DLT e isolamento entre
 * mensagens. Falhas de banco são injetadas por um decorador do repositório do histórico (o resto é
 * real).
 */
@SpringBootTest(
    properties = {
      "people.messaging.kafka.topic=people.employee-events.v1.it-consumer",
      "people.messaging.kafka.consumer.group-id=it-consumer-group",
      "people.messaging.kafka.consumer.retry.max-retries=3",
      "people.messaging.kafka.consumer.retry.initial-interval=100ms",
      "people.messaging.kafka.consumer.retry.multiplier=2.0",
      "people.messaging.kafka.consumer.retry.max-interval=400ms",
      "spring.kafka.producer.properties.max.block.ms=3000",
      "spring.kafka.producer.properties.request.timeout.ms=3000",
      "spring.kafka.producer.properties.delivery.timeout.ms=6000"
    })
@Import(EmployeeEventsConsumerIT.FaultInjection.class)
@ExtendWith(OutputCaptureExtension.class)
class EmployeeEventsConsumerIT extends AbstractMessagingIT {

  private static final String TOPIC = "people.employee-events.v1.it-consumer";
  private static final String DLT = TOPIC + ".dlt";
  private static final String CONSUMER_LOGGER =
      "br.com.itau.people.infrastructure.messaging.EmployeeEventConsumer";
  private static final String RETRY_LOGGER =
      "br.com.itau.people.infrastructure.messaging.EmployeeEventsRetryLogger";

  @Autowired JdbcClient jdbc;
  @Autowired FaultyEmployeeHistoryRepository faulty;

  @Autowired
  @Qualifier("jdbcEmployeeHistoryRepository")
  EmployeeHistoryRepository realHistory;

  @BeforeEach
  void reset() {
    jdbc.sql("delete from employee_events").update();
    faulty.reset();
  }

  private static void publish(UUID eventId, UUID employeeId, String envelope) {
    KafkaTestContainer.send(
        TOPIC,
        employeeId.toString(),
        envelope,
        Map.of("event-id", eventId.toString(), "event-type", "EmployeeCreatedEvent"));
  }

  private long rows(UUID eventId) {
    return jdbc.sql("select count(*) from employee_events where event_id = :id")
        .param("id", eventId)
        .query(Long.class)
        .single();
  }

  private void awaitRecorded(UUID eventId) {
    await().untilAsserted(() -> assertThat(rows(eventId)).isEqualTo(1L));
  }

  private static ConsumerRecord<String, String> awaitDeadLetter(UUID eventId) {
    return KafkaTestContainer.awaitRecords(
            DLT,
            record -> eventId.toString().equals(KafkaTestContainer.header(record, "event-id")),
            1,
            Duration.ofSeconds(45))
        .get(0);
  }

  /**
   * Exceção registrada nos headers do DLT (a classe lançada e a causa, o que o Spring publicar).
   */
  private static String exceptionInfo(ConsumerRecord<String, String> record) {
    return String.join(
        " | ",
        String.valueOf(KafkaTestContainer.header(record, KafkaHeaders.DLT_EXCEPTION_FQCN)),
        String.valueOf(KafkaTestContainer.header(record, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN)),
        String.valueOf(KafkaTestContainer.header(record, KafkaHeaders.DLT_EXCEPTION_MESSAGE)));
  }

  @Test
  void consumesAnEmployeeCreatedEventAndRecordsItInTheHistory(CapturedOutput output) {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();

    publish(eventId, employeeId, EmployeeEventEnvelopes.created(eventId, employeeId));

    awaitRecorded(eventId);
    var row =
        jdbc.sql(
                "select employee_id, event_type, schema_version, payload, occurred_at, recorded_at "
                    + "from employee_events where event_id = :id")
            .param("id", eventId)
            .query((rs, n) ->
                new Object[] {
                  rs.getObject("employee_id", UUID.class),
                  rs.getString("event_type"),
                  rs.getInt("schema_version"),
                  rs.getString("payload"),
                  rs.getTimestamp("occurred_at").toInstant(),
                  rs.getTimestamp("recorded_at").toInstant()
                })
            .single();
    assertThat(row[0]).isEqualTo(employeeId);
    assertThat(row[1]).isEqualTo("EmployeeCreatedEvent");
    assertThat(row[2]).isEqualTo(1);
    assertThat((String) row[3]).contains("\"status\":\"ACTIVE\"").contains(employeeId.toString());
    assertThat(row[4]).isEqualTo(EmployeeEventEnvelopes.OCCURRED_AT);
    assertThat((Instant) row[5]).isAfter(EmployeeEventEnvelopes.OCCURRED_AT);

    // RF-09 / MSG-04: log estruturado por evento consumido, só com identificadores (RN-11)
    await()
        .untilAsserted(() ->
            assertThat(output.getAll())
                .contains("event.recorded eventId=" + eventId)
                .contains("eventType=EmployeeCreatedEvent")
                .contains("employeeId=" + employeeId));
  }

  @Test
  void consumesAnEmployeeStatusChangedEventAndRecordsItInTheHistory() {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();

    publish(eventId, employeeId, EmployeeEventEnvelopes.statusChanged(eventId, employeeId));

    awaitRecorded(eventId);
    assertThat(
            jdbc.sql("select event_type from employee_events where event_id = :id")
                .param("id", eventId)
                .query(String.class)
                .single())
        .isEqualTo("EmployeeStatusChangedEvent");
    assertThat(
            jdbc.sql("select payload from employee_events where event_id = :id")
                .param("id", eventId)
                .query(String.class)
                .single())
        .contains("\"previousStatus\":\"ACTIVE\"")
        .contains("\"newStatus\":\"INACTIVE\"");
  }

  @Test
  void aRedeliveredMessageProducesASingleHistoryRow(CapturedOutput output) {
    UUID eventId = UUID.randomUUID();
    UUID sentinelId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();
    String envelope = EmployeeEventEnvelopes.created(eventId, employeeId);

    publish(eventId, employeeId, envelope);
    publish(eventId, employeeId, envelope);
    publish(eventId, employeeId, envelope);
    // Mesma chave = mesma partição = mesma ordem: quando a sentinela é gravada, as 3 já passaram.
    publish(sentinelId, employeeId, EmployeeEventEnvelopes.statusChanged(sentinelId, employeeId));
    awaitRecorded(sentinelId);

    assertThat(rows(eventId)).isEqualTo(1L);
    assertThat(
            StringUtils.countOccurrencesOf(
                output.getAll(), "event.duplicate_ignored eventId=" + eventId))
        .isEqualTo(2);
  }

  /**
   * Garantia de concorrência (correção pós-validação, H2 × PostgreSQL): chama o adaptador
   * <b>real</b> (não o decorador de falhas) diretamente, de {@code attempts} threads simultâneas,
   * todas gravando o <b>mesmo</b> {@code eventId}. Não é o fluxo de reentrega do Kafka (que já é
   * sequencial por partição, acima) — é a prova de que a constraint {@code UNIQUE} do PostgreSQL,
   * sob concorrência real de conexões, grava exatamente uma vez, sem exceção. O equivalente contra
   * H2 está em {@code JdbcEmployeeHistoryRepositoryH2Test} (módulo {@code infrastructure}, sem
   * Spring nem Docker).
   */
  @Test
  void concurrentAttemptsToRecordTheSameEventIdResultInExactlyOneRowInPostgres() throws Exception {
    int attempts = 20;
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();
    java.util.concurrent.ExecutorService pool =
        java.util.concurrent.Executors.newFixedThreadPool(attempts);
    java.util.concurrent.CountDownLatch allReady =
        new java.util.concurrent.CountDownLatch(attempts);
    java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
    try {
      java.util.List<java.util.concurrent.Future<Boolean>> futures =
          java.util.stream.IntStream.range(0, attempts)
              .mapToObj(i ->
                  pool.<Boolean>submit(() -> {
                    allReady.countDown();
                    release.await();
                    return realHistory.appendIfAbsent(
                        new EmployeeHistoryEntry(
                            UUID.randomUUID(),
                            eventId,
                            employeeId,
                            "EmployeeCreatedEvent",
                            1,
                            "{}",
                            Instant.now(),
                            Instant.now()));
                  }))
              .toList();
      assertThat(allReady.await(10, java.util.concurrent.TimeUnit.SECONDS))
          .as("todas as threads prontas")
          .isTrue();
      release.countDown();

      long recorded =
          futures.stream()
              .filter(f -> {
                try {
                  return f.get();
                } catch (Exception e) {
                  throw new AssertionError("tentativa concorrente lançou exceção", e);
                }
              })
              .count();

      assertThat(recorded).as("exatamente uma tentativa deve gravar").isEqualTo(1L);
      assertThat(rows(eventId)).isEqualTo(1L);
    } finally {
      pool.shutdown();
      assertThat(pool.awaitTermination(15, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
    }
  }

  @Test
  void aTemporaryFailureIsRetriedAndThenSucceedsWithoutDeadLettering(CapturedOutput output) {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();
    faulty.failuresRemaining.set(2);

    publish(eventId, employeeId, EmployeeEventEnvelopes.created(eventId, employeeId));

    awaitRecorded(eventId);
    assertThat(faulty.calls.get()).as("2 falhas + 1 sucesso").isEqualTo(3);
    assertThat(output.getAll()).contains("event.consume_failed eventId=" + eventId);
    assertThat(
            KafkaTestContainer.read(DLT, Duration.ofSeconds(3)).stream()
                .filter(r -> eventId.toString().equals(KafkaTestContainer.header(r, "event-id"))))
        .as("falha temporária não pode ir ao DLT")
        .isEmpty();
  }

  @Test
  void aMalformedMessageGoesStraightToTheDeadLetterTopicPreservingItsMetadata(
      CapturedOutput output) {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();
    String garbage = "isto não é um envelope";

    publish(eventId, employeeId, garbage);

    ConsumerRecord<String, String> dead = awaitDeadLetter(eventId);
    assertThat(dead.key()).isEqualTo(employeeId.toString());
    assertThat(dead.value()).isEqualTo(garbage);
    assertThat(KafkaTestContainer.header(dead, "event-type")).isEqualTo("EmployeeCreatedEvent");
    assertThat(KafkaTestContainer.header(dead, KafkaHeaders.DLT_ORIGINAL_TOPIC)).isEqualTo(TOPIC);
    assertThat(KafkaTestContainer.header(dead, KafkaHeaders.DLT_ORIGINAL_OFFSET)).isNotNull();
    assertThat(exceptionInfo(dead)).contains("MalformedEventException");
    assertThat(faulty.calls.get()).as("nunca chegou ao banco").isZero();
    await()
        .untilAsserted(
            () -> assertThat(output.getAll()).contains("event.dead_lettered eventId=" + eventId));
    assertThat(
            StringUtils.countOccurrencesOf(
                output.getAll(), "event.consume_failed eventId=" + eventId))
        .as("erro não recuperável não é repetido")
        .isLessThanOrEqualTo(1);
  }

  /**
   * Correlação no consumo (ADR-0019): o header {@code correlation-id} da mensagem vai ao MDC só
   * durante o processamento. Duas mensagens seguidas, a segunda sem header, processadas pela mesma
   * thread do contêiner: a segunda não pode herdar a correlação da primeira.
   */
  @Test
  void theCorrelationHeaderIsInTheConsumerLogsAndDoesNotLeakToTheNextMessage() {
    UUID employeeId = UUID.randomUUID();
    UUID withHeader = UUID.randomUUID();
    UUID withoutHeader = UUID.randomUUID();

    try (LogCapture logs = LogCapture.of(CONSUMER_LOGGER)) {
      KafkaTestContainer.send(
          TOPIC,
          employeeId.toString(),
          EmployeeEventEnvelopes.created(withHeader, employeeId),
          Map.of(
              "event-id", withHeader.toString(),
              "event-type", "EmployeeCreatedEvent",
              "correlation-id", "consumer-corr-A"));
      publish(
          withoutHeader,
          employeeId,
          EmployeeEventEnvelopes.statusChanged(withoutHeader, employeeId));

      awaitRecorded(withHeader);
      awaitRecorded(withoutHeader);
      await()
          .untilAsserted(() -> {
            assertThat(logs.withMessage("event.recorded eventId=" + withHeader)).hasSize(1);
            assertThat(logs.withMessage("event.recorded eventId=" + withoutHeader)).hasSize(1);
          });

      assertThat(
              logs.withMessage("event.recorded eventId=" + withHeader).get(0).getMDCPropertyMap())
          .containsEntry("correlationId", "consumer-corr-A");
      assertThat(
              logs.withMessage("event.recorded eventId=" + withoutHeader)
                  .get(0)
                  .getMDCPropertyMap())
          .doesNotContainKey("correlationId");
    }
  }

  @Test
  void aDeadLetteredMessageKeepsItsCorrelationHeaderAndItsFailureLogsCarryIt() {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();

    try (LogCapture logs = LogCapture.of(RETRY_LOGGER)) {
      KafkaTestContainer.send(
          TOPIC,
          employeeId.toString(),
          "isto não é um envelope",
          Map.of(
              "event-id", eventId.toString(),
              "event-type", "EmployeeCreatedEvent",
              "correlation-id", "dlt-corr-1"));

      ConsumerRecord<String, String> dead = awaitDeadLetter(eventId);
      assertThat(KafkaTestContainer.header(dead, "correlation-id")).isEqualTo("dlt-corr-1");
      await()
          .untilAsserted(() ->
              assertThat(logs.withMessage("event.dead_lettered eventId=" + eventId))
                  .hasSize(1)
                  .allSatisfy(event ->
                      assertThat(event.getMDCPropertyMap())
                          .containsEntry("correlationId", "dlt-corr-1")));
    }
  }

  @Test
  void anUnsupportedSchemaVersionGoesToTheDeadLetterTopic() {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();

    publish(eventId, employeeId, EmployeeEventEnvelopes.withSchemaVersion(eventId, employeeId, 9));

    ConsumerRecord<String, String> dead = awaitDeadLetter(eventId);
    assertThat(exceptionInfo(dead)).contains("UnsupportedEventException");
    assertThat(rows(eventId)).isZero();
  }

  @Test
  void exhaustedRetriesOfARecoverableFailureGoToTheDeadLetterTopic() {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();
    String envelope = EmployeeEventEnvelopes.created(eventId, employeeId);
    faulty.alwaysFail.set(true);

    publish(eventId, employeeId, envelope);

    ConsumerRecord<String, String> dead = awaitDeadLetter(eventId);
    assertThat(dead.value()).isEqualTo(envelope);
    assertThat(exceptionInfo(dead)).contains("TransientDataAccessResourceException");
    assertThat(faulty.calls.get()).as("1 entrega + 3 novas tentativas").isEqualTo(4);
    assertThat(rows(eventId)).isZero();
  }

  @Test
  void aDeadLetteredMessageCanBeReprocessedAfterTheCauseIsFixed() {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();
    faulty.alwaysFail.set(true);
    publish(eventId, employeeId, EmployeeEventEnvelopes.created(eventId, employeeId));
    ConsumerRecord<String, String> dead = awaitDeadLetter(eventId);
    faulty.alwaysFail.set(false);

    // Reprocessamento: republicar o registro do DLT no tópico original (mesma chave e corpo).
    publish(eventId, employeeId, dead.value());

    awaitRecorded(eventId);
  }

  @Test
  void aPoisonMessageDoesNotBlockOrLoseTheMessagesAroundIt() {
    UUID employeeId = UUID.randomUUID();
    UUID otherEmployeeId = UUID.randomUUID();
    UUID before = UUID.randomUUID();
    UUID poison = UUID.randomUUID();
    UUID after = UUID.randomUUID();
    UUID elsewhere = UUID.randomUUID();

    publish(before, employeeId, EmployeeEventEnvelopes.created(before, employeeId));
    publish(poison, employeeId, "{\"quebrado\":");
    publish(after, employeeId, EmployeeEventEnvelopes.statusChanged(after, employeeId));
    publish(elsewhere, otherEmployeeId, EmployeeEventEnvelopes.created(elsewhere, otherEmployeeId));

    awaitRecorded(before);
    awaitRecorded(after);
    awaitRecorded(elsewhere);
    assertThat(awaitDeadLetter(poison).value()).isEqualTo("{\"quebrado\":");
    assertThat(rows(poison)).isZero();
  }

  @Test
  void topicsAreDeclaredWithThePartitionsAndRetentionOfTheSpec() {
    assertThat(KafkaTestContainer.partitionCount(TOPIC)).isEqualTo(3);
    assertThat(KafkaTestContainer.partitionCount(DLT)).isEqualTo(3);
    assertThat(KafkaTestContainer.topicConfig(TOPIC, "retention.ms"))
        .isEqualTo(String.valueOf(Duration.ofDays(7).toMillis()));
    assertThat(KafkaTestContainer.topicConfig(DLT, "retention.ms"))
        .isEqualTo(String.valueOf(Duration.ofDays(30).toMillis()));
  }

  @TestConfiguration
  static class FaultInjection {

    @Bean
    @Primary
    FaultyEmployeeHistoryRepository faultyEmployeeHistoryRepository(
        @Qualifier("jdbcEmployeeHistoryRepository") EmployeeHistoryRepository real) {
      return new FaultyEmployeeHistoryRepository(real);
    }
  }

  /**
   * Decorador do repositório real: injeta falha transitória de banco; o resto é o adaptador real.
   */
  static class FaultyEmployeeHistoryRepository implements EmployeeHistoryRepository {

    private final EmployeeHistoryRepository real;
    final AtomicInteger failuresRemaining = new AtomicInteger();
    final AtomicBoolean alwaysFail = new AtomicBoolean();
    final AtomicInteger calls = new AtomicInteger();

    FaultyEmployeeHistoryRepository(EmployeeHistoryRepository real) {
      this.real = real;
    }

    void reset() {
      failuresRemaining.set(0);
      alwaysFail.set(false);
      calls.set(0);
    }

    @Override
    public boolean appendIfAbsent(EmployeeHistoryEntry entry) {
      calls.incrementAndGet();
      if (alwaysFail.get() || failuresRemaining.getAndUpdate(n -> n > 0 ? n - 1 : 0) > 0) {
        throw new TransientDataAccessResourceException("falha transitória do banco (teste)");
      }
      return real.appendIfAbsent(entry);
    }
  }
}
