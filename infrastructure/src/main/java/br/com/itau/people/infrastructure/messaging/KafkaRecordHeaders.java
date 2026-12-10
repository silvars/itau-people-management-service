package br.com.itau.people.infrastructure.messaging;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

/**
 * Leitura dos headers de metadados de uma mensagem consumida (ver {@link KafkaMessagePublisher}).
 */
final class KafkaRecordHeaders {

  private KafkaRecordHeaders() {}

  /** Último valor do header, ou {@code null} se a mensagem não o traz. */
  static String read(ConsumerRecord<?, ?> record, String name) {
    Header header = record.headers().lastHeader(name);
    return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
  }
}
