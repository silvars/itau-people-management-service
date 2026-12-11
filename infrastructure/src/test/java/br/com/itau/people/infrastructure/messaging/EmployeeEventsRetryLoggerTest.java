package br.com.itau.people.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

/** Contrato dos logs {@code event.*} de retry e DLT: nível, campos, sem corpo e correlação. */
class EmployeeEventsRetryLoggerTest {

  private static final String DLT = "people.employee-events.v1.dlt";
  private static final String BODY = "{\"email\":\"ana.souza@example.test\"}";

  /** O MDC é lido na thread que registra: depois do escopo ele já foi restaurado. */
  private static final class MdcSnapshotAppender extends ListAppender<ILoggingEvent> {
    @Override
    protected void append(ILoggingEvent event) {
      event.getMDCPropertyMap();
      super.append(event);
    }
  }

  private final EmployeeEventsRetryLogger retryLogger = new EmployeeEventsRetryLogger(DLT);

  private Logger logger;
  private Level originalLevel;
  private ListAppender<ILoggingEvent> appender;

  @BeforeEach
  void captureLogs() {
    logger = (Logger) LoggerFactory.getLogger(EmployeeEventsRetryLogger.class);
    originalLevel = logger.getLevel();
    logger.setLevel(Level.INFO);
    appender = new MdcSnapshotAppender();
    appender.setContext(logger.getLoggerContext());
    appender.start();
    logger.addAppender(appender);
  }

  @AfterEach
  void restoreLogs() {
    logger.detachAppender(appender);
    logger.setLevel(originalLevel);
    MDC.clear();
  }

  private static ConsumerRecord<String, String> record(UUID eventId, String correlationId) {
    ConsumerRecord<String, String> record =
        new ConsumerRecord<>("people.employee-events.v1", 2, 41L, "employee-key", BODY);
    record.headers().add("event-id", utf8(eventId.toString()));
    record.headers().add("event-type", utf8("EmployeeCreatedEvent"));
    if (correlationId != null) {
      record.headers().add("correlation-id", utf8(correlationId));
    }
    return record;
  }

  private static byte[] utf8(String value) {
    return value.getBytes(StandardCharsets.UTF_8);
  }

  private static Exception wrapped() {
    return new RuntimeException(
        "wrapper com ana.souza@example.test",
        new IllegalStateException("causa com ana.souza@example.test"));
  }

  private ILoggingEvent onlyEvent() {
    assertThat(appender.list).hasSize(1);
    return appender.list.get(0);
  }

  private static void assertNoPersonalDataNorStack(ILoggingEvent event) {
    assertThat(event.getFormattedMessage()).doesNotContain("example.test");
    assertThat(event.getThrowableProxy()).as("só o nome da classe, sem pilha").isNull();
  }

  @Test
  void aFailedDeliveryIsAWarnWithTheMetadataTheAttemptAndOnlyTheRootCauseClass() {
    UUID eventId = UUID.randomUUID();

    retryLogger.failedDelivery(record(eventId, null), wrapped(), 3);

    ILoggingEvent event = onlyEvent();
    assertThat(event.getLevel()).isEqualTo(Level.WARN);
    assertThat(event.getFormattedMessage())
        .isEqualTo(
            "event.consume_failed eventId="
                + eventId
                + " eventType=EmployeeCreatedEvent topic=people.employee-events.v1 partition=2"
                + " offset=41 attempt=3 error=IllegalStateException");
    assertNoPersonalDataNorStack(event);
  }

  @Test
  void aDeadLetteredRecordIsAnErrorNamingTheDeadLetterTopicAndNeverTheBody() {
    UUID eventId = UUID.randomUUID();

    retryLogger.recovered(record(eventId, null), wrapped());

    ILoggingEvent event = onlyEvent();
    assertThat(event.getLevel()).isEqualTo(Level.ERROR);
    assertThat(event.getFormattedMessage())
        .isEqualTo(
            "event.dead_lettered eventId="
                + eventId
                + " eventType=EmployeeCreatedEvent topic=people.employee-events.v1 partition=2"
                + " offset=41 dlt="
                + DLT
                + " error=IllegalStateException");
    assertNoPersonalDataNorStack(event);
  }

  @Test
  void aFailureToWriteToTheDeadLetterTopicIsAnErrorWithBothRootCauseClassesAndNoBody() {
    UUID eventId = UUID.randomUUID();
    Exception original = wrapped();
    Exception recoveryFailure =
        new RuntimeException("falha com ana.souza@example.test", new IOException("rede"));

    retryLogger.recoveryFailed(record(eventId, null), original, recoveryFailure);

    ILoggingEvent event = onlyEvent();
    assertThat(event.getLevel()).isEqualTo(Level.ERROR);
    assertThat(event.getFormattedMessage())
        .isEqualTo(
            "event.dead_letter_failed eventId="
                + eventId
                + " topic=people.employee-events.v1 partition=2 offset=41"
                + " error=IllegalStateException recoveryError=IOException");
    assertNoPersonalDataNorStack(event);
  }

  @Test
  void theCorrelationOfTheRecordIsOnlyInTheMdcWhileTheFailureIsLogged() {
    MDC.put("correlationId", "previous-work");
    UUID eventId = UUID.randomUUID();

    retryLogger.recoveryFailed(record(eventId, "dlt-corr-1"), wrapped(), wrapped());
    retryLogger.recoveryFailed(record(eventId, null), wrapped(), wrapped());

    assertThat(appender.list).hasSize(2);
    assertThat(appender.list.get(0).getMDCPropertyMap())
        .containsEntry("correlationId", "dlt-corr-1");
    assertThat(appender.list.get(1).getMDCPropertyMap())
        .as("mensagem sem header não herda a correlação de outro trabalho")
        .doesNotContainKey("correlationId");
    assertThat(MDC.get("correlationId")).isEqualTo("previous-work");
  }
}
