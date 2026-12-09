package br.com.itau.people.application.shared;

import br.com.itau.people.domain.shared.DomainEvent;

/**
 * EXPERIMENTAL (fatia 4.3, baseline sem a skill `event-driven-outbox`). Porta de publicação de
 * eventos de domínio: o caso de uso a chama depois de gravar o agregado, na mesma transação
 * (ADR-0006). A implementação real (infrastructure) grava uma linha em {@code outbox_events}; não
 * publica em broker nenhum diretamente — o relay (fatia 4.4) faz isso depois, fora desta
 * transação.
 */
public interface DomainEventPublisher {

  void publish(DomainEvent event);
}
