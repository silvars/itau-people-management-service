package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.com.itau.people.application.employee.EmployeeHistoryEntry;
import br.com.itau.people.application.employee.EmployeeHistoryRepository;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * GT-2 / F56-03: comportamento <b>real</b> do {@code DefaultErrorHandler} quando a publicação no
 * DLT falha. Nada aqui chama {@code EmployeeEventsRetryLogger} à mão: o broker Kafka real é
 * congelado no instante em que o listener esgota as tentativas, de modo que é o {@code
 * DeadLetterPublishingRecoverer} do Spring que falha ao publicar e o próprio Spring que invoca
 * {@code recoveryFailed}.
 *
 * <p>Sincronização sem {@code sleep}: o repositório do histórico (sempre falha, transitório) prende
 * a <b>última</b> tentativa até o teste congelar o broker; o broker só é liberado depois de o log
 * {@code event.dead_letter_failed} ter sido observado. Comprova: (1) o callback é invocado pelo
 * Spring, (2) com o log esperado (nível, campos, só nomes de classe), (3) sem o corpo/PII da
 * mensagem em <b>nenhum</b> log, (4) a mensagem não é descartada nem confirmada (volta a ser
 * entregue, o repositório é chamado de novo) e (5) com o broker de volta, vai ao DLT e só então
 * {@code event.dead_lettered} é registrado.
 */
@SpringBootTest(
    properties = {
      "people.messaging.kafka.topic=people.employee-events.v1.it-dlt-failure",
      "people.messaging.kafka.consumer.group-id=it-dlt-failure-group",
      "people.messaging.kafka.consumer.retry.max-retries=2",
      "people.messaging.kafka.consumer.retry.initial-interval=100ms",
      "people.messaging.kafka.consumer.retry.multiplier=2.0",
      "people.messaging.kafka.consumer.retry.max-interval=400ms",
      "spring.kafka.producer.properties.max.block.ms=2000",
      "spring.kafka.producer.properties.request.timeout.ms=2000",
      "spring.kafka.producer.properties.delivery.timeout.ms=4000"
    })
@Import(EmployeeEventsDeadLetterFailureIT.GatedFailure.class)
class EmployeeEventsDeadLetterFailureIT extends AbstractMessagingIT {

  private static final String TOPIC = "people.employee-events.v1.it-dlt-failure";
  private static final String DLT = TOPIC + ".dlt";
  private static final String RETRY_LOGGER =
      "br.com.itau.people.infrastructure.messaging.EmployeeEventsRetryLogger";
  private static final String PII_MARKER = "pessoa.sintetica.dlt@example.test";
  private static final int FINAL_ATTEMPT = 3;

  @Autowired GatedFailingRepository repository;
  @Autowired JdbcClient jdbc;

  @Test
  void whenThePublicationToTheDltFailsSpringInvokesRecoveryFailedAndTheMessageIsNotLost()
      throws Exception {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();
    String body = envelopeWithPersonalData(eventId, employeeId);

    try (LogCapture all = LogCapture.all();
        LogCapture retryLogs = LogCapture.of(RETRY_LOGGER)) {
      boolean paused = false;
      try {
        KafkaTestContainer.send(
            TOPIC,
            employeeId.toString(),
            body,
            Map.of(
                "event-id", eventId.toString(),
                "event-type", "EmployeeCreatedEvent",
                "correlation-id", "dlt-failure-corr"));

        assertThat(repository.reachedFinalAttempt.await(60, TimeUnit.SECONDS))
            .as("o listener esgotou as tentativas (%d entregas)", FINAL_ATTEMPT)
            .isTrue();
        KafkaTestContainer.pause();
        paused = true;
        repository.resume.countDown();

        await()
            .atMost(Duration.ofSeconds(90))
            .untilAsserted(() ->
                assertThat(retryLogs.withMessage("event.dead_letter_failed eventId=" + eventId))
                    .as("callback recoveryFailed invocado pelo Spring")
                    .isNotEmpty());
        ILoggingEvent failure =
            retryLogs.withMessage("event.dead_letter_failed eventId=" + eventId).get(0);
        assertThat(failure.getLevel()).isEqualTo(Level.ERROR);
        assertThat(failure.getFormattedMessage())
            .contains("topic=" + TOPIC, "partition=", "offset=")
            .contains("error=TransientDataAccessResourceException")
            .contains("recoveryError=")
            .doesNotContain(PII_MARKER, "falha transitória do banco");
        assertThat(failure.getMDCPropertyMap()).containsEntry("correlationId", "dlt-failure-corr");
        assertThat(failure.getThrowableProxy())
            .as("o log do callback não carrega pilha nem mensagem de exceção")
            .isNull();
        assertThat(retryLogs.withMessage("event.dead_lettered eventId=" + eventId))
            .as("sem ter publicado no DLT, não pode registrar dead_lettered")
            .isEmpty();

        KafkaTestContainer.unpause();
        paused = false;

        await()
            .atMost(Duration.ofSeconds(90))
            .untilAsserted(() ->
                assertThat(retryLogs.withMessage("event.dead_lettered eventId=" + eventId))
                    .as("com o broker de volta, a mensagem é redelivered e vai ao DLT")
                    .isNotEmpty());
        ConsumerRecord<String, String> dead =
            KafkaTestContainer.awaitRecords(
                    DLT,
                    r -> eventId.toString().equals(KafkaTestContainer.header(r, "event-id")),
                    1,
                    Duration.ofSeconds(45))
                .get(0);
        assertThat(dead.value()).as("corpo preservado no DLT (não nos logs)").isEqualTo(body);
        assertThat(repository.calls.get())
            .as("a mensagem foi entregue de novo ao listener (offset não confirmado)")
            .isGreaterThan(FINAL_ATTEMPT);
        assertThat(
                jdbc.sql("select count(*) from employee_events where event_id = :id")
                    .param("id", eventId)
                    .query(Long.class)
                    .single())
            .as("nada foi gravado: o repositório sempre falhou")
            .isZero();

        List<String> leaked =
            all.events().stream()
                .filter(e -> mentionsMarker(e))
                .map(e -> e.getLoggerName() + ": " + e.getFormattedMessage())
                .toList();
        assertThat(leaked).as("nenhum log do processo contém o corpo/PII da mensagem").isEmpty();
      } finally {
        repository.resume.countDown();
        if (paused) {
          KafkaTestContainer.unpause();
        }
      }
    }
  }

  private static boolean mentionsMarker(ILoggingEvent event) {
    if (event.getFormattedMessage().contains(PII_MARKER)) {
      return true;
    }
    IThrowableProxy proxy = event.getThrowableProxy();
    while (proxy != null) {
      if (String.valueOf(proxy.getMessage()).contains(PII_MARKER)) {
        return true;
      }
      proxy = proxy.getCause();
    }
    return false;
  }

  private static String envelopeWithPersonalData(UUID eventId, UUID employeeId) {
    return ("{\"eventId\":\"%s\",\"eventType\":\"EmployeeCreatedEvent\",\"schemaVersion\":1,"
            + "\"occurredAt\":\"2026-01-15T12:00:00Z\",\"aggregateType\":\"Employee\","
            + "\"aggregateId\":\"%s\",\"payload\":{\"employeeId\":\"%s\",\"email\":\"%s\"}}")
        .formatted(eventId, employeeId, employeeId, PII_MARKER);
  }

  @TestConfiguration
  static class GatedFailure {

    @Bean
    @Primary
    GatedFailingRepository gatedFailingRepository() {
      return new GatedFailingRepository();
    }
  }

  /** Falha sempre (transitório) e prende a última tentativa até o teste congelar o broker. */
  static class GatedFailingRepository implements EmployeeHistoryRepository {

    final AtomicInteger calls = new AtomicInteger();
    final CountDownLatch reachedFinalAttempt = new CountDownLatch(1);
    final CountDownLatch resume = new CountDownLatch(1);

    @Override
    public boolean appendIfAbsent(EmployeeHistoryEntry entry) {
      if (calls.incrementAndGet() == FINAL_ATTEMPT) {
        reachedFinalAttempt.countDown();
        try {
          if (!resume.await(60, TimeUnit.SECONDS)) {
            throw new IllegalStateException("tentativa final não liberada a tempo");
          }
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
      }
      throw new TransientDataAccessResourceException("falha transitória do banco (teste)");
    }
  }
}
