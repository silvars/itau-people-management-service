package br.com.itau.people.infrastructure.outbox;

import br.com.itau.people.infrastructure.logging.CorrelationScope;
import br.com.itau.people.infrastructure.messaging.BrokerUnavailableException;
import br.com.itau.people.infrastructure.messaging.MessagePublisher;
import br.com.itau.people.infrastructure.messaging.OutboundMessage;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Relay do Outbox (ADR-0006): a cada {@code fixed-delay-ms}, abre uma transação própria ({@link
 * TransactionTemplate}, não o marcador de caso de uso — ADR-0015, L7, "código fora de caso de uso
 * usa `TransactionTemplate` próprio"), seleciona um lote de linhas {@code PENDING} com {@code
 * SELECT ... FOR UPDATE SKIP LOCKED} (concorrência real só em PostgreSQL; H2 diverge, ADR-0006) e
 * tenta publicar cada uma. Sucesso marca {@code PUBLISHED}; falha incrementa {@code attempts} e
 * marca {@code FAILED} só ao esgotar o limite — uma linha com falha não bloqueia as demais do lote.
 * Exceção: {@link BrokerUnavailableException} (broker fora do ar) não consome tentativa e encerra o
 * lote; a linha segue {@code PENDING} até o broker voltar (spec §7.5).
 *
 * <p>Desligado por padrão ({@code people.outbox.relay.enabled=false} em `application.yml`): ativado
 * explicitamente em `application-docker.yml` e nos testes do próprio relay, para não mudar o
 * comportamento dos ITs existentes (que carregam o perfil padrão). {@code initial-delay-ms} (padrão
 * 0, igual ao comportamento anterior) existe só para os ITs do relay poderem suspender a 1ª
 * execução agendada: sem isso, ela dispara no boot do contexto independente de {@code
 * fixed-delay-ms} e pode competir, por {@code SKIP LOCKED}, com a chamada direta que o teste faz a
 * {@link #pollAndPublish()} (falha intermitente observada no CI: linha citada como publicada pelo
 * teste, mas vista ainda {@code PENDING} na asserção, porque o scheduler a processou primeiro e na
 * mesma transação de outro thread).
 *
 * <p>Usa {@code JdbcClient} direto (não o repositório JPA de escrita): o Spring Data JPA não
 * expressa {@code SKIP LOCKED} de forma natural/portável; a leitura e a atualização de estado do
 * relay são SQL explícito, separadas do {@code OutboxDomainEventPublisher} (que só insere).
 */
@Component
@ConditionalOnProperty(prefix = "people.outbox.relay", name = "enabled", havingValue = "true")
class OutboxRelay {

  private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

  private final JdbcClient jdbc;
  private final TransactionTemplate transactionTemplate;
  private final MessagePublisher publisher;
  private final ObjectMapper objectMapper;
  private final int batchSize;
  private final int maxAttempts;

  OutboxRelay(
      JdbcClient jdbc,
      PlatformTransactionManager transactionManager,
      MessagePublisher publisher,
      ObjectMapper objectMapper,
      @Value("${people.outbox.relay.batch-size:50}") int batchSize,
      @Value("${people.outbox.relay.max-attempts:5}") int maxAttempts) {
    this.jdbc = jdbc;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.publisher = publisher;
    this.objectMapper = objectMapper;
    this.batchSize = batchSize;
    this.maxAttempts = maxAttempts;
  }

  @Scheduled(
      initialDelayString = "${people.outbox.relay.initial-delay-ms:0}",
      fixedDelayString = "${people.outbox.relay.fixed-delay-ms:500}")
  void pollAndPublish() {
    transactionTemplate.executeWithoutResult(status -> processBatch());
  }

  private void processBatch() {
    // Fase 5, gap M1: uma linha que falha (não por broker indisponível) não pode ser ultrapassada
    // por uma linha posterior do MESMO agregado nesse processamento — só travaria a ordem da
    // publicação por agregado que a ADR-0006 promete. Agregados diferentes não são afetados.
    Set<UUID> aggregatesWithAFailureThisCycle = new HashSet<>();
    for (PendingRow row : selectPendingBatch()) {
      if (aggregatesWithAFailureThisCycle.contains(row.aggregateId())) {
        continue;
      }
      try (CorrelationScope ignored = CorrelationScope.open(row.correlationId())) {
        PublishOutcome outcome = publishRow(row);
        if (outcome == PublishOutcome.BROKER_UNAVAILABLE) {
          return;
        }
        if (outcome == PublishOutcome.FAILED) {
          aggregatesWithAFailureThisCycle.add(row.aggregateId());
        }
      }
    }
  }

  private enum PublishOutcome {
    PUBLISHED,
    FAILED,
    BROKER_UNAVAILABLE
  }

  private PublishOutcome publishRow(PendingRow row) {
    try {
      publisher.publish(toMessage(row));
      markPublished(row.id());
      log.info(
          "outbox.relay.published eventId={} eventType={} attempts={}",
          row.id(),
          row.eventType(),
          row.attempts() + 1);
      return PublishOutcome.PUBLISHED;
    } catch (BrokerUnavailableException e) {
      // Broker fora do ar não é falha da mensagem: sem consumir tentativa (senão uma queda longa
      // levaria tudo a FAILED) e sem seguir no lote (repetiria o timeout em cada linha e
      // publicaria uma linha posterior do mesmo agregado antes desta). O lote reinicia do
      // mesmo ponto no próximo ciclo, por seq.
      recordBrokerUnavailable(row, e);
      return PublishOutcome.BROKER_UNAVAILABLE;
    } catch (RuntimeException e) {
      // Uma linha com falha não impede as demais do lote (ADR-0006): o erro é absorvido aqui,
      // virando tentativa/estado, nunca propagado para derrubar a transação do relay inteira. As
      // linhas seguintes do MESMO agregado, porém, ficam para o próximo ciclo (processBatch,
      // acima).
      markFailedAttempt(row, e);
      return PublishOutcome.FAILED;
    }
  }

  private List<PendingRow> selectPendingBatch() {
    return jdbc.sql(
            "select id, aggregate_type, aggregate_id, event_type, schema_version, payload, "
                + "occurred_at, attempts, correlation_id from outbox_events "
                + "where status = 'PENDING' order by seq limit :batchSize for update skip locked")
        .param("batchSize", batchSize)
        .query((rs, rowNum) ->
            new PendingRow(
                rs.getObject("id", UUID.class),
                rs.getString("aggregate_type"),
                rs.getObject("aggregate_id", UUID.class),
                rs.getString("event_type"),
                rs.getInt("schema_version"),
                rs.getString("payload"),
                rs.getTimestamp("occurred_at").toInstant(),
                rs.getInt("attempts"),
                rs.getString("correlation_id")))
        .list();
  }

  private void markPublished(UUID id) {
    // published_at é timestamp with time zone (migration V4); o pgjdbc não infere o tipo SQL para
    // java.time.Instant via setObject — OffsetDateTime em UTC é o tipo que ele reconhece.
    jdbc.sql("update outbox_events set status = 'PUBLISHED', published_at = :now where id = :id")
        .param("now", OffsetDateTime.now(ZoneOffset.UTC))
        .param("id", id)
        .update();
  }

  private void markFailedAttempt(PendingRow row, RuntimeException error) {
    int attempts = row.attempts() + 1;
    String status = attempts >= maxAttempts ? "FAILED" : "PENDING";
    String message = truncate(String.valueOf(error.getMessage()), 500);
    log.warn(
        "outbox.relay.publish_failed id={} attempts={} status={}",
        row.id(),
        attempts,
        status,
        error);
    jdbc.sql(
            "update outbox_events set attempts = :attempts, last_error = :error, status = :status "
                + "where id = :id")
        .param("attempts", attempts)
        .param("error", message)
        .param("status", status)
        .param("id", row.id())
        .update();
  }

  private void recordBrokerUnavailable(PendingRow row, BrokerUnavailableException error) {
    log.warn(
        "outbox.relay.broker_unavailable id={} attempts={} (tentativa não consumida)",
        row.id(),
        row.attempts(),
        error);
    jdbc.sql("update outbox_events set last_error = :error where id = :id")
        .param("error", truncate(String.valueOf(error.getMessage()), 500))
        .param("id", row.id())
        .update();
  }

  private OutboundMessage toMessage(PendingRow row) {
    return new OutboundMessage(
        row.aggregateId().toString(),
        row.id(),
        row.eventType(),
        row.schemaVersion(),
        buildEnvelopeJson(row),
        row.correlationId());
  }

  private String buildEnvelopeJson(PendingRow row) {
    try {
      ObjectNode envelope = objectMapper.createObjectNode();
      envelope.put("eventId", row.id().toString());
      envelope.put("eventType", row.eventType());
      envelope.put("schemaVersion", row.schemaVersion());
      envelope.put("occurredAt", row.occurredAt().toString());
      envelope.put("aggregateType", row.aggregateType());
      envelope.put("aggregateId", row.aggregateId().toString());
      envelope.set("payload", objectMapper.readTree(row.payload()));
      return objectMapper.writeValueAsString(envelope);
    } catch (JacksonException e) {
      throw new IllegalStateException("Falha ao montar o envelope para publicação", e);
    }
  }

  private static String truncate(String value, int max) {
    return value.length() <= max ? value : value.substring(0, max);
  }

  private record PendingRow(
      UUID id,
      String aggregateType,
      UUID aggregateId,
      String eventType,
      int schemaVersion,
      String payload,
      Instant occurredAt,
      int attempts,
      String correlationId) {}
}
