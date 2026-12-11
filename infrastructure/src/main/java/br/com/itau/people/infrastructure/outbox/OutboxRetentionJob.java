package br.com.itau.people.infrastructure.outbox;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Retenção do Outbox (ADR-0006, spec §7.6): remove, em lotes, linhas {@code PUBLISHED} publicadas
 * há mais de {@code published-days} dias. {@code PENDING} e {@code FAILED} <b>nunca</b> são
 * removidos (perda silenciosa seria pior que acúmulo); a idempotência do consumidor não depende do
 * Outbox ({@code employee_events.event_id UNIQUE}, ADR-0008).
 *
 * <p>Cada lote roda em transação própria ({@link TransactionTemplate}, ADR-0015), o que limita o
 * tempo de bloqueio e o tamanho do WAL. A subconsulta usa {@code FOR UPDATE SKIP LOCKED}: duas
 * instâncias do job não esperam uma pela outra, e o relay (que só lê {@code PENDING}) nunca disputa
 * as mesmas linhas. O índice {@code (status, published_at)} (V4) apoia o filtro.
 *
 * <p>Desligado por padrão ({@code people.outbox.retention.enabled=false}), como o relay: perfis que
 * rodam de verdade o ativam explicitamente.
 */
@Component
@ConditionalOnProperty(prefix = "people.outbox.retention", name = "enabled", havingValue = "true")
class OutboxRetentionJob {

  private static final Logger log = LoggerFactory.getLogger(OutboxRetentionJob.class);

  private final JdbcClient jdbc;
  private final TransactionTemplate transactionTemplate;
  private final int publishedDays;
  private final int batchSize;

  OutboxRetentionJob(
      JdbcClient jdbc,
      PlatformTransactionManager transactionManager,
      @Value("${people.outbox.retention.published-days:7}") int publishedDays,
      @Value("${people.outbox.retention.batch-size:500}") int batchSize) {
    if (publishedDays < 1) {
      throw new IllegalArgumentException("people.outbox.retention.published-days deve ser >= 1");
    }
    if (batchSize < 1) {
      throw new IllegalArgumentException("people.outbox.retention.batch-size deve ser >= 1");
    }
    this.jdbc = jdbc;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.publishedDays = publishedDays;
    this.batchSize = batchSize;
  }

  @Scheduled(cron = "${people.outbox.retention.cron:0 0 * * * *}")
  void purgePublished() {
    OffsetDateTime cutoff = OffsetDateTime.now(ZoneOffset.UTC).minusDays(publishedDays);
    long total = 0;
    int removed;
    do {
      Integer deleted = transactionTemplate.execute(status -> deleteBatch(cutoff));
      removed = deleted == null ? 0 : deleted;
      total += removed;
    } while (removed == batchSize);
    if (total > 0) {
      log.info("outbox.retention.purged removed={} publishedDays={}", total, publishedDays);
    }
  }

  private int deleteBatch(OffsetDateTime cutoff) {
    return jdbc.sql(
            "delete from outbox_events where id in ("
                + "select id from outbox_events "
                + "where status = 'PUBLISHED' and published_at < :cutoff "
                + "order by published_at limit :batchSize for update skip locked)")
        .param("cutoff", cutoff)
        .param("batchSize", batchSize)
        .update();
  }
}
