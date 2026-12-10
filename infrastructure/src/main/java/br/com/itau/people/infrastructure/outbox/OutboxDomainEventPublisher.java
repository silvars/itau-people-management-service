package br.com.itau.people.infrastructure.outbox;

import br.com.itau.people.application.shared.CorrelationId;
import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.domain.shared.DomainEvent;
import br.com.itau.people.infrastructure.outbox.DomainEventEnvelopeMapper.MappedEvent;
import org.slf4j.MDC;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

/**
 * Adaptador de escrita do Outbox (ADR-0006): grava a linha {@code outbox_events} com status {@code
 * PENDING}, na mesma transação do caso de uso que o chama.
 *
 * <p><b>Sem {@code @Transactional} aqui</b>: participa da transação já aberta pelo advisor do caso
 * de uso (ADR-0015) por propagação padrão ({@code REQUIRED}); declarar uma própria seria redundante
 * e confunde a leitura (skill `event-driven-outbox`, item 2). Também não há {@code try/catch} ao
 * redor do {@code saveAndFlush}: se a gravação falhar, a exceção propaga e derruba a transação
 * inteira (agregado incluído) — é exatamente a atomicidade que a ADR-0006 exige; um {@code
 * try/catch} que absorvesse essa falha quebraria a garantia (item "Proibido" da skill).
 */
@Repository
class OutboxDomainEventPublisher implements DomainEventPublisher {

  private static final int SCHEMA_VERSION = 1;

  private final SpringDataOutboxEventRepository jpa;
  private final DomainEventEnvelopeMapper mapper;

  OutboxDomainEventPublisher(SpringDataOutboxEventRepository jpa, ObjectMapper objectMapper) {
    this.jpa = jpa;
    this.mapper = new DomainEventEnvelopeMapper(objectMapper);
  }

  @Override
  public void publish(DomainEvent event) {
    MappedEvent mapped = mapper.toMappedEvent(event);
    jpa.saveAndFlush(
        new OutboxEventJpaEntity(
            event.eventId(),
            mapped.aggregateType(),
            mapped.aggregateId(),
            mapped.eventType(),
            SCHEMA_VERSION,
            mapped.payloadJson(),
            event.occurredAt(),
            currentCorrelationId()));
  }

  /** Correlação da requisição em curso (MDC, ADR-0019); nula fora de uma requisição. */
  private static String currentCorrelationId() {
    String correlationId = MDC.get(CorrelationId.MDC_KEY);
    return CorrelationId.isValid(correlationId) ? correlationId : null;
  }
}
