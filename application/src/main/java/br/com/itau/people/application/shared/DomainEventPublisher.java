package br.com.itau.people.application.shared;

import br.com.itau.people.domain.shared.DomainEvent;

/**
 * Porta de publicação de eventos de domínio via Outbox (ADR-0006). O caso de uso a chama depois de
 * gravar o agregado, ainda dentro do mesmo {@code execute()} — a implementação real
 * (infrastructure) grava uma linha em {@code outbox_events} na mesma transação; não publica em
 * broker nenhum diretamente (o relay faz isso depois, fora desta transação).
 */
public interface DomainEventPublisher {

  void publish(DomainEvent event);
}
