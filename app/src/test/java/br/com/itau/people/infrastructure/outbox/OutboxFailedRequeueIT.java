package br.com.itau.people.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.infrastructure.messaging.MessagePublisher;
import br.com.itau.people.infrastructure.messaging.OutboundMessage;
import br.com.itau.people.integration.AbstractPostgresIT;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;

/**
 * Reprocessamento de {@code FAILED} (F56-14.C) contra PostgreSQL real. O SQL de reset <b>não é
 * copiado</b> para o teste: é extraído do runbook {@code
 * docs/runbooks/outbox-failed-reprocessing.md} (entre {@code REQUEUE-SQL-BEGIN/END}) e executado
 * como está, de modo que o procedimento documentado é exatamente o que foi provado. Cobre o ciclo
 * completo (esgotar tentativas → {@code FAILED} → reset → publicação) e as proteções contra
 * reprocessamento acidental.
 */
@SpringBootTest(
    properties = {
      "people.outbox.relay.enabled=true",
      "people.outbox.relay.max-attempts=2",
      "people.outbox.relay.initial-delay-ms=3600000",
      "people.outbox.relay.fixed-delay-ms=3600000"
    })
@Import(OutboxFailedRequeueIT.TogglePublisherConfig.class)
@DirtiesContext(classMode = ClassMode.AFTER_CLASS)
class OutboxFailedRequeueIT extends AbstractPostgresIT {

  private static final String RUNBOOK = "docs/runbooks/outbox-failed-reprocessing.md";

  @Autowired OutboxRelay relay;
  @Autowired JdbcClient jdbc;
  @Autowired TogglePublisher publisher;

  @BeforeEach
  void clean() {
    jdbc.sql("delete from outbox_events").update();
    publisher.reset();
  }

  @Test
  void aFailedEventIsRequeuedByTheRunbookStatementAndPublishedOnce() throws IOException {
    publisher.failing.set(true);
    UUID id = insert("PENDING");
    relay.pollAndPublish();
    relay.pollAndPublish();
    assertThat(status(id)).as("tentativas esgotadas").isEqualTo("FAILED");
    assertThat(attempts(id)).isEqualTo(2);
    String originalError = lastError(id);
    assertThat(originalError).isNotBlank();

    relay.pollAndPublish();
    assertThat(publisher.delivered).as("FAILED não é selecionado pelo relay").isEmpty();

    publisher.failing.set(false);
    assertThat(requeue(id)).as("UPDATE 1").isEqualTo(1);
    assertThat(status(id)).isEqualTo("PENDING");
    assertThat(attempts(id)).isZero();
    assertThat(lastError(id)).as("causa original preservada").isEqualTo(originalError);

    relay.pollAndPublish();

    assertThat(status(id)).isEqualTo("PUBLISHED");
    assertThat(publisher.delivered).containsExactly(id);
  }

  @Test
  void theStatementDoesNotTouchPendingPublishedOrUnknownEvents() throws IOException {
    UUID pending = insert("PENDING");
    UUID published = insert("PUBLISHED");

    assertThat(requeue(pending)).isZero();
    assertThat(requeue(published)).isZero();
    assertThat(requeue(UUID.randomUUID())).isZero();

    assertThat(status(pending)).isEqualTo("PENDING");
    assertThat(status(published)).isEqualTo("PUBLISHED");
  }

  @Test
  void theStatementReprocessesOnlyTheInformedEvent() throws IOException {
    UUID target = insert("FAILED");
    UUID other = insert("FAILED");

    assertThat(requeue(target)).isEqualTo(1);

    assertThat(status(target)).isEqualTo("PENDING");
    assertThat(status(other)).isEqualTo("FAILED");
  }

  private int requeue(UUID id) throws IOException {
    return jdbc.sql(runbookStatement()).param("event_id", id).update();
  }

  /** Extrai o SQL do runbook e troca a variável do psql pelo parâmetro nomeado do JDBC. */
  private static String runbookStatement() throws IOException {
    Path path = Path.of(RUNBOOK);
    if (!Files.exists(path)) {
      path = Path.of("..").resolve(RUNBOOK);
    }
    String markdown = Files.readString(path);
    int begin = markdown.indexOf("-- REQUEUE-SQL-BEGIN");
    int end = markdown.indexOf("-- REQUEUE-SQL-END");
    assertThat(begin).as("marcador de início no runbook").isPositive();
    assertThat(end).as("marcador de fim no runbook").isGreaterThan(begin);
    String sql = markdown.substring(begin + "-- REQUEUE-SQL-BEGIN".length(), end).strip();
    assertThat(sql).contains(":'event_id'::uuid");
    return sql.replace(":'event_id'::uuid", ":event_id");
  }

  private UUID insert(String status) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            "insert into outbox_events (id, aggregate_type, aggregate_id, event_type, "
                + "schema_version, payload, occurred_at, status, attempts, published_at, "
                + "last_error) values (:id, 'Employee', :aggregateId, 'EmployeeCreatedEvent', 1, "
                + "'{}', :now, :status, :attempts, :publishedAt, :lastError)")
        .param("id", id)
        .param("aggregateId", UUID.randomUUID())
        .param("now", OffsetDateTime.now(ZoneOffset.UTC))
        .param("status", status)
        .param("attempts", "FAILED".equals(status) ? 5 : 0)
        .param(
            "publishedAt",
            "PUBLISHED".equals(status) ? OffsetDateTime.now(ZoneOffset.UTC) : null,
            java.sql.Types.TIMESTAMP_WITH_TIMEZONE)
        .param(
            "lastError", "FAILED".equals(status) ? "erro sintético" : null, java.sql.Types.VARCHAR)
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

  private String lastError(UUID id) {
    return jdbc.sql("select last_error from outbox_events where id = :id")
        .param("id", id)
        .query(String.class)
        .single();
  }

  @TestConfiguration
  static class TogglePublisherConfig {

    @Bean
    @Primary
    TogglePublisher togglePublisher() {
      return new TogglePublisher();
    }
  }

  static class TogglePublisher implements MessagePublisher {

    final AtomicBoolean failing = new AtomicBoolean(false);
    final List<UUID> delivered = new CopyOnWriteArrayList<>();

    void reset() {
      failing.set(false);
      delivered.clear();
    }

    @Override
    public void publish(OutboundMessage message) {
      if (failing.get()) {
        throw new IllegalStateException("recusa sintética da mensagem");
      }
      delivered.add(message.eventId());
    }
  }
}
