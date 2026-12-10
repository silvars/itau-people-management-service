package br.com.itau.people.infrastructure.messaging;

import br.com.itau.people.infrastructure.logging.CorrelationScope;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.listener.RetryListener;

/**
 * Observabilidade do consumo com falha: cada nova entrega e, sobretudo, o encaminhamento ao DLT
 * ficam registrados com os metadados do evento original (id, tipo, tópico, partição, offset). O DLT
 * nunca é um descarte silencioso: este log {@code ERROR} é o ponto de alerta, e o próprio registro
 * no DLT carrega os headers originais e os de exceção (spec §7.3).
 *
 * <p>Só nomes de classe de exceção são registrados aqui; a mensagem e a pilha completas vão nos
 * headers do DLT e no log do próprio error handler. Nunca o corpo da mensagem (RN-11).
 */
final class EmployeeEventsRetryLogger implements RetryListener {

  private static final Logger log = LoggerFactory.getLogger(EmployeeEventsRetryLogger.class);

  private final String deadLetterTopic;

  EmployeeEventsRetryLogger(String deadLetterTopic) {
    this.deadLetterTopic = deadLetterTopic;
  }

  @Override
  public void failedDelivery(
      ConsumerRecord<?, ?> record, Exception exception, int deliveryAttempt) {
    try (CorrelationScope ignored = correlationOf(record)) {
      log.warn(
          "event.consume_failed eventId={} eventType={} topic={} partition={} offset={} "
              + "attempt={} error={}",
          header(record, KafkaMessagePublisher.HEADER_EVENT_ID),
          header(record, KafkaMessagePublisher.HEADER_EVENT_TYPE),
          record.topic(),
          record.partition(),
          record.offset(),
          deliveryAttempt,
          rootCauseName(exception));
    }
  }

  @Override
  public void recovered(ConsumerRecord<?, ?> record, Exception exception) {
    try (CorrelationScope ignored = correlationOf(record)) {
      log.error(
          "event.dead_lettered eventId={} eventType={} topic={} partition={} offset={} dlt={} "
              + "error={}",
          header(record, KafkaMessagePublisher.HEADER_EVENT_ID),
          header(record, KafkaMessagePublisher.HEADER_EVENT_TYPE),
          record.topic(),
          record.partition(),
          record.offset(),
          deadLetterTopic,
          rootCauseName(exception));
    }
  }

  @Override
  public void recoveryFailed(ConsumerRecord<?, ?> record, Exception original, Exception failure) {
    try (CorrelationScope ignored = correlationOf(record)) {
      log.error(
          "event.dead_letter_failed eventId={} topic={} partition={} offset={} error={} "
              + "recoveryError={}",
          header(record, KafkaMessagePublisher.HEADER_EVENT_ID),
          record.topic(),
          record.partition(),
          record.offset(),
          rootCauseName(original),
          rootCauseName(failure));
    }
  }

  /** Estes callbacks rodam fora do listener, então a correlação da mensagem é reaberta aqui. */
  private static CorrelationScope correlationOf(ConsumerRecord<?, ?> record) {
    return CorrelationScope.open(
        KafkaRecordHeaders.read(record, KafkaMessagePublisher.HEADER_CORRELATION_ID));
  }

  private static String header(ConsumerRecord<?, ?> record, String name) {
    Header header = record.headers().lastHeader(name);
    return header == null ? "unknown" : new String(header.value(), StandardCharsets.UTF_8);
  }

  private static String rootCauseName(Throwable throwable) {
    Throwable root = throwable;
    while (root.getCause() != null && root.getCause() != root) {
      root = root.getCause();
    }
    return root.getClass().getSimpleName();
  }
}
