package br.com.itau.people.infrastructure.messaging;

import br.com.itau.people.infrastructure.logging.CorrelationScope;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Adaptador de entrada Kafka (perfil {@code kafka}): fino de propósito (ADR-0007). Entrega o corpo
 * ao {@link EmployeeEventConsumer} e <b>só então</b> confirma a mensagem (ack manual): se o
 * processamento ou a gravação falharem, a exceção sobe ao {@code DefaultErrorHandler} (nova
 * tentativa e DLT, ver {@code KafkaMessagingConfiguration}) e nada é confirmado. Se o processo cair
 * entre a gravação e o ack, a mensagem volta e o consumo idempotente a ignora.
 *
 * <p>O {@code groupId} vem de {@code people.messaging.kafka.consumer.group-id} e o contêiner é o
 * {@code kafkaListenerContainerFactory} definido em {@code KafkaMessagingConfiguration}. O header
 * {@code correlation-id} da mensagem é publicado no MDC durante o processamento (ADR-0019) e
 * removido ao final, mesmo em falha: a thread do contêiner é reaproveitada.
 */
@Component
@Profile("kafka")
class EmployeeEventsKafkaListener {

  private final EmployeeEventConsumer consumer;

  EmployeeEventsKafkaListener(EmployeeEventConsumer consumer) {
    this.consumer = consumer;
  }

  @KafkaListener(
      id = "employee-events-history",
      topics = "${people.messaging.kafka.topic:people.employee-events.v1}",
      groupId = "${people.messaging.kafka.consumer.group-id:people-history}")
  void onMessage(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
    try (CorrelationScope ignored =
        CorrelationScope.open(
            KafkaRecordHeaders.read(record, KafkaMessagePublisher.HEADER_CORRELATION_ID))) {
      consumer.consume(record.value());
      acknowledgment.acknowledge();
    }
  }
}
