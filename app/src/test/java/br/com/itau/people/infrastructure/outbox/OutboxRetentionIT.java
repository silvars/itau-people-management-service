package br.com.itau.people.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.integration.AbstractPostgresIT;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Retenção do Outbox (F56-14.B; spec §7.6, ADR-0006) contra PostgreSQL real. Prova que só {@code
 * PUBLISHED} mais antigo que o prazo é removido — {@code PENDING} e {@code FAILED} sobrevivem mesmo
 * com {@code published_at} antigo (cenário adversarial) —, que a remoção percorre vários lotes e
 * que duas instâncias concorrentes do job não se atrapalham nem removem de menos. O agendamento
 * fica suspenso ({@code cron} anual): o teste chama {@code purgePublished()}.
 */
@SpringBootTest(
    properties = {
      "people.outbox.retention.enabled=true",
      "people.outbox.retention.published-days=7",
      "people.outbox.retention.batch-size=3",
      "people.outbox.retention.cron=0 0 0 1 1 *"
    })
@DirtiesContext(classMode = ClassMode.AFTER_CLASS)
class OutboxRetentionIT extends AbstractPostgresIT {

  private static final int BATCH_SIZE = 3;

  @Autowired OutboxRetentionJob job;
  @Autowired JdbcClient jdbc;
  @Autowired PlatformTransactionManager transactionManager;

  @BeforeEach
  void clean() {
    jdbc.sql("delete from outbox_events").update();
  }

  @Test
  void removesOnlyPublishedRowsOlderThanTheRetentionAcrossSeveralBatches() {
    List<UUID> oldPublished = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      oldPublished.add(insert("PUBLISHED", daysAgo(8)));
    }
    UUID recentPublished = insert("PUBLISHED", daysAgo(6));
    UUID pending = insert("PENDING", null);
    UUID oldPending = insert("PENDING", daysAgo(30));
    UUID failed = insert("FAILED", null);
    UUID oldFailed = insert("FAILED", daysAgo(30));

    job.purgePublished();

    assertThat(remaining())
        .as("8 PUBLISHED antigos (3 lotes: 3+3+2) removidos; o resto intacto")
        .containsExactlyInAnyOrder(recentPublished, pending, oldPending, failed, oldFailed);
    assertThat(oldPublished).doesNotContainAnyElementsOf(remaining());
  }

  @Test
  void aBatchExactlyAsLargeAsTheLimitStillTerminates() {
    for (int i = 0; i < BATCH_SIZE; i++) {
      insert("PUBLISHED", daysAgo(10));
    }

    job.purgePublished();

    assertThat(remaining()).isEmpty();
  }

  @Test
  void twoConcurrentInstancesRemoveEveryEligibleRowAndNothingElse() throws Exception {
    int eligible = 30;
    for (int i = 0; i < eligible; i++) {
      insert("PUBLISHED", daysAgo(9));
    }
    UUID pending = insert("PENDING", null);
    UUID failed = insert("FAILED", null);
    UUID recent = insert("PUBLISHED", daysAgo(1));
    OutboxRetentionJob second = new OutboxRetentionJob(jdbc, transactionManager, 7, BATCH_SIZE);

    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      CountDownLatch ready = new CountDownLatch(2);
      CountDownLatch go = new CountDownLatch(1);
      List<Future<?>> futures = new ArrayList<>();
      for (OutboxRetentionJob instance : List.of(job, second)) {
        futures.add(
            pool.submit(() -> {
              ready.countDown();
              go.await();
              instance.purgePublished();
              return null;
            }));
      }
      assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
      go.countDown();
      for (Future<?> future : futures) {
        future.get(60, TimeUnit.SECONDS);
      }
    } finally {
      pool.shutdownNow();
    }

    assertThat(remaining()).containsExactlyInAnyOrder(pending, failed, recent);
  }

  @Test
  void rejectsAnInvalidConfiguration() {
    assertThatThrownBy(() -> new OutboxRetentionJob(jdbc, transactionManager, 0, 10))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new OutboxRetentionJob(jdbc, transactionManager, 7, 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static OffsetDateTime daysAgo(int days) {
    return OffsetDateTime.now(ZoneOffset.UTC).minusDays(days);
  }

  private List<UUID> remaining() {
    return jdbc.sql("select id from outbox_events").query(UUID.class).list();
  }

  private UUID insert(String status, OffsetDateTime publishedAt) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            "insert into outbox_events (id, aggregate_type, aggregate_id, event_type, "
                + "schema_version, payload, occurred_at, status, attempts, published_at) values "
                + "(:id, 'Employee', :aggregateId, 'EmployeeCreatedEvent', 1, '{}', :now, "
                + ":status, 0, :publishedAt)")
        .param("id", id)
        .param("aggregateId", UUID.randomUUID())
        .param("now", OffsetDateTime.now(ZoneOffset.UTC))
        .param("status", status)
        .param("publishedAt", publishedAt, java.sql.Types.TIMESTAMP_WITH_TIMEZONE)
        .update();
    return id;
  }
}
