package br.com.itau.people.infrastructure.messaging;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.config.ConfigException;
import org.apache.kafka.common.errors.InterruptException;
import org.apache.kafka.common.errors.RetriableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Adaptador Kafka do {@link MessagePublisher} (perfil {@code kafka}, ADR-0007). Publica de forma
 * síncrona e só retorna depois do <i>ack</i> do broker ({@code acks=all}, produtor idempotente, em
 * {@code application.yml}): o relay marca a linha {@code PUBLISHED} somente depois disso, e uma
 * falha nunca passa em silêncio.
 *
 * <p>A chave da partição é o {@code aggregateId} (ordem por colaborador) e os headers {@code
 * event-id}, {@code event-type}, {@code schema-version} e, quando a mensagem tem, {@code
 * correlation-id} (ADR-0019) acompanham a mensagem até o DLT.
 */
@Component
@Profile("kafka")
class KafkaMessagePublisher implements MessagePublisher {

  static final String HEADER_EVENT_ID = "event-id";
  static final String HEADER_EVENT_TYPE = "event-type";
  static final String HEADER_SCHEMA_VERSION = "schema-version";
  static final String HEADER_CORRELATION_ID = "correlation-id";

  private static final Logger log = LoggerFactory.getLogger(KafkaMessagePublisher.class);

  private final KafkaTemplate<String, String> template;
  private final String topic;
  private final Duration publishTimeout;

  KafkaMessagePublisher(KafkaTemplate<String, String> template, KafkaMessagingProperties props) {
    this.template = template;
    this.topic = props.topic();
    this.publishTimeout = props.publishTimeout();
  }

  @Override
  public void publish(OutboundMessage message) {
    ProducerRecord<String, String> record =
        new ProducerRecord<>(topic, message.partitionKey(), message.body());
    record.headers().add(HEADER_EVENT_ID, utf8(message.eventId().toString()));
    record.headers().add(HEADER_EVENT_TYPE, utf8(message.eventType()));
    record.headers().add(HEADER_SCHEMA_VERSION, utf8(Integer.toString(message.schemaVersion())));
    if (message.correlationId() != null) {
      record.headers().add(HEADER_CORRELATION_ID, utf8(message.correlationId()));
    }
    try {
      RecordMetadata metadata =
          template
              .send(record)
              .get(publishTimeout.toMillis(), TimeUnit.MILLISECONDS)
              .getRecordMetadata();
      log.debug(
          "kafka.publish.acked eventId={} topic={} partition={} offset={}",
          message.eventId(),
          metadata.topic(),
          metadata.partition(),
          metadata.offset());
    } catch (TimeoutException e) {
      throw new BrokerUnavailableException(
          "Broker não confirmou a mensagem em " + publishTimeout.toMillis() + " ms", e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new BrokerUnavailableException("Publicação interrompida antes do ack do broker", e);
    } catch (ExecutionException e) {
      throw translate(e.getCause() == null ? e : e.getCause());
    } catch (RuntimeException e) {
      throw translate(e);
    }
  }

  private static RuntimeException translate(Throwable failure) {
    if (isTransient(failure)) {
      return new BrokerUnavailableException(
          "Broker indisponível: " + failure.getClass().getSimpleName(), failure);
    }
    return new MessagePublishException(
        "Broker recusou a mensagem: " + failure.getClass().getSimpleName(), failure);
  }

  /**
   * Indisponibilidade (transitória) = o Kafka classifica a falha como recuperável ({@link
   * RetriableException}, que inclui {@code TimeoutException}, desconexão e metadados
   * desatualizados), o produtor foi interrompido, ou o cliente não conseguiu nem resolver o
   * endereço do broker ({@link ConfigException} na criação do produtor). O resto (registro grande
   * demais, não serializável, sem autorização) é falha da mensagem ou da configuração e consome
   * tentativas, até o {@code FAILED} que exige ação humana.
   */
  static boolean isTransient(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof RetriableException
          || cause instanceof ConfigException
          || cause instanceof InterruptException
          || cause instanceof TimeoutException) {
        return true;
      }
    }
    return false;
  }

  private static byte[] utf8(String value) {
    return value.getBytes(StandardCharsets.UTF_8);
  }
}
