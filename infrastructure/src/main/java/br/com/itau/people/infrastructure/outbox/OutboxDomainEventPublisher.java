package br.com.itau.people.infrastructure.outbox;

import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.domain.shared.DomainEvent;
import br.com.itau.people.infrastructure.outbox.DomainEventEnvelopeMapper.Envelope;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/**
 * EXPERIMENTAL (fatia 4.3). Adaptador de escrita do Outbox (ADR-0006): grava a linha {@code
 * outbox_events} com status {@code PENDING}. Sem {@code @Transactional} aqui — participa da
 * transação já aberta pelo advisor do caso de uso que a chama (ADR-0015); um {@code @Transactional}
 * próprio seria redundante (propagação padrão {@code REQUIRED} já adere à transação em curso), mas
 * é fácil cogitar adicionar um "por hábito" vindo de `infrastructure` — ver achado P3.
 */
@Repository
class OutboxDomainEventPublisher implements DomainEventPublisher {

  private static final int SCHEMA_VERSION = 1;

  private final SpringDataOutboxEventRepository jpa;

  OutboxDomainEventPublisher(SpringDataOutboxEventRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public void publish(DomainEvent event) {
    Envelope envelope = DomainEventEnvelopeMapper.toEnvelope(event);
    jpa.save(
        new OutboxEventJpaEntity(
            UUID.randomUUID(),
            envelope.aggregateType(),
            envelope.aggregateId(),
            envelope.eventType(),
            SCHEMA_VERSION,
            envelope.payload(),
            event.occurredAt()));
  }
}
