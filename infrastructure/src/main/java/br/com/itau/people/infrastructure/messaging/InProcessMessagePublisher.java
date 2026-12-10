package br.com.itau.people.infrastructure.messaging;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Adaptador em processo do {@link MessagePublisher} (perfil {@code inprocess}, ativado pelo perfil
 * {@code local}): entrega o envelope a um {@code @Async @EventListener} da mesma JVM. Existe só
 * para a demonstração sem Docker, instância única (ADR-0007, ADR-0016). Não tem broker: sem
 * persistência, sem retry e sem DLT — se o consumo falhar, o erro é registrado em log e a mensagem
 * não volta. Por isso <b>não é evidência</b> de entrega confiável, idempotência ou DLT; essas
 * provas rodam só contra Kafka e PostgreSQL reais.
 */
@Component
@Profile("inprocess")
class InProcessMessagePublisher implements MessagePublisher {

  /** Evento de aplicação que transporta o envelope; interno a este transporte. */
  record InProcessEnvelope(String envelopeJson, String correlationId) {}

  private final ApplicationEventPublisher events;

  InProcessMessagePublisher(ApplicationEventPublisher events) {
    this.events = events;
  }

  @Override
  public void publish(OutboundMessage message) {
    events.publishEvent(new InProcessEnvelope(message.body(), message.correlationId()));
  }
}
