package br.com.itau.people.infrastructure.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Placeholder TEMPORÁRIO desta fatia (4.4): simula o envio (loga e retorna, sempre "ack"), sem
 * broker nenhum — mantém o relay testável e a separação entre persistência e publicação (ADR-0006)
 * sem antecipar Kafka. Substituído por {@code KafkaMessagePublisher}/{@code
 * InProcessMessagePublisher} (ADR-0007) na fatia 4.5; esta classe deve ser removida então, não
 * mantida como um terceiro adaptador permanente.
 */
@Component
class LoggingMessagePublisher implements MessagePublisher {

  private static final Logger log = LoggerFactory.getLogger(LoggingMessagePublisher.class);

  @Override
  public void publish(String partitionKey, String envelopeJson) {
    log.info("outbox.relay.publish key={} envelope={}", partitionKey, envelopeJson);
  }
}
