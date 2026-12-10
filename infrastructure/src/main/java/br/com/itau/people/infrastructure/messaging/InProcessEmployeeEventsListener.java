package br.com.itau.people.infrastructure.messaging;

import br.com.itau.people.infrastructure.logging.CorrelationScope;
import br.com.itau.people.infrastructure.messaging.InProcessMessagePublisher.InProcessEnvelope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Adaptador de entrada em processo (perfil {@code inprocess}): mesma entrega ao {@link
 * EmployeeEventConsumer} do listener Kafka, em outra thread. Sem broker não há DLT: uma falha é
 * registrada em {@code ERROR} (com o tipo da exceção, nunca o corpo) e a mensagem não é refeita.
 */
@Component
@Profile("inprocess")
class InProcessEmployeeEventsListener {

  private static final Logger log = LoggerFactory.getLogger(InProcessEmployeeEventsListener.class);

  private final EmployeeEventConsumer consumer;

  InProcessEmployeeEventsListener(EmployeeEventConsumer consumer) {
    this.consumer = consumer;
  }

  @Async
  @EventListener
  public void onEnvelope(InProcessEnvelope envelope) {
    try (CorrelationScope ignored = CorrelationScope.open(envelope.correlationId())) {
      try {
        consumer.consume(envelope.envelopeJson());
      } catch (RuntimeException e) {
        log.error("event.in_process_consume_failed error={}", e.getClass().getSimpleName(), e);
      }
    }
  }
}
