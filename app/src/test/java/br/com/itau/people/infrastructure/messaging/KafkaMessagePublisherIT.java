package br.com.itau.people.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import br.com.itau.people.integration.KafkaTestContainer;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * Adaptador Kafka contra um broker <b>real</b> (Testcontainers), sem contexto Spring: publicação
 * com chave e headers, indisponibilidade (broker congelado), recuperação e recusa da mensagem. Os
 * tempos do produtor são encurtados para o teste ser rápido; os de produção estão em {@code
 * application.yml}. Mesmo pacote do adaptador (tipo pacote-privado), como {@code OutboxRelayIT}.
 */
class KafkaMessagePublisherIT {

  private String topic;
  private DefaultKafkaProducerFactory<String, String> producerFactory;
  private KafkaMessagePublisher publisher;

  @BeforeEach
  void startPublisher() {
    topic = "it.publisher." + UUID.randomUUID();
    KafkaTestContainer.createTopic(topic, 3);
    producerFactory =
        new DefaultKafkaProducerFactory<>(
            Map.<String, Object>of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                KafkaTestContainer.bootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class,
                ProducerConfig.ACKS_CONFIG,
                "all",
                ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG,
                true,
                ProducerConfig.MAX_BLOCK_MS_CONFIG,
                2000,
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG,
                2000,
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG,
                4000));
    KafkaMessagingProperties props =
        new Binder(
                new MapConfigurationPropertySource(
                    Map.of(
                        "people.messaging.kafka.topic",
                        topic,
                        "people.messaging.kafka.publish-timeout",
                        "6s")))
            .bindOrCreate("people.messaging.kafka", KafkaMessagingProperties.class);
    publisher = new KafkaMessagePublisher(new KafkaTemplate<>(producerFactory), props);
  }

  @AfterEach
  void stopPublisher() {
    producerFactory.destroy();
  }

  private OutboundMessage message(UUID eventId, UUID employeeId, String body) {
    return new OutboundMessage(
        employeeId.toString(), eventId, "EmployeeCreatedEvent", 1, body, null);
  }

  @Test
  void theCorrelationIdTravelsAsAHeaderAndIsOmittedWhenAbsent() {
    UUID withCorrelation = UUID.randomUUID();
    UUID withoutCorrelation = UUID.randomUUID();

    publisher.publish(
        new OutboundMessage(
            UUID.randomUUID().toString(),
            withCorrelation,
            "EmployeeCreatedEvent",
            1,
            "{}",
            "kafka-it-corr-1"));
    publisher.publish(message(withoutCorrelation, UUID.randomUUID(), "{}"));

    List<ConsumerRecord<String, String>> records =
        KafkaTestContainer.awaitRecords(topic, r -> true, 2, Duration.ofSeconds(30));
    ConsumerRecord<String, String> with = byEventId(records, withCorrelation);
    ConsumerRecord<String, String> without = byEventId(records, withoutCorrelation);
    assertThat(KafkaTestContainer.header(with, "correlation-id")).isEqualTo("kafka-it-corr-1");
    assertThat(without.headers().lastHeader("correlation-id")).isNull();
  }

  private static ConsumerRecord<String, String> byEventId(
      List<ConsumerRecord<String, String>> records, UUID eventId) {
    return records.stream()
        .filter(r -> eventId.toString().equals(KafkaTestContainer.header(r, "event-id")))
        .findFirst()
        .orElseThrow();
  }

  @Test
  void publishesTheEnvelopeWithPartitionKeyAndMetadataHeaders() {
    UUID eventId = UUID.randomUUID();
    UUID employeeId = UUID.randomUUID();

    publisher.publish(message(eventId, employeeId, "{\"eventId\":\"" + eventId + "\"}"));

    List<ConsumerRecord<String, String>> records =
        KafkaTestContainer.awaitRecords(topic, r -> true, 1, Duration.ofSeconds(30));
    ConsumerRecord<String, String> record = records.get(0);
    assertThat(record.key()).isEqualTo(employeeId.toString());
    assertThat(record.value()).isEqualTo("{\"eventId\":\"" + eventId + "\"}");
    assertThat(KafkaTestContainer.header(record, "event-id")).isEqualTo(eventId.toString());
    assertThat(KafkaTestContainer.header(record, "event-type")).isEqualTo("EmployeeCreatedEvent");
    assertThat(KafkaTestContainer.header(record, "schema-version")).isEqualTo("1");
  }

  @Test
  void messagesWithTheSameKeyKeepTheirOrderInTheSamePartition() {
    UUID employeeId = UUID.randomUUID();
    for (int i = 0; i < 5; i++) {
      publisher.publish(message(UUID.randomUUID(), employeeId, "{\"n\":" + i + "}"));
    }

    List<ConsumerRecord<String, String>> records =
        KafkaTestContainer.awaitRecords(topic, r -> true, 5, Duration.ofSeconds(30));

    assertThat(records)
        .extracting(ConsumerRecord::partition)
        .containsOnly(records.get(0).partition());
    assertThat(records)
        .extracting(ConsumerRecord::value)
        .containsExactly("{\"n\":0}", "{\"n\":1}", "{\"n\":2}", "{\"n\":3}", "{\"n\":4}");
  }

  @Test
  void aMessageTheBrokerRejectsIsAPermanentFailureNotUnavailability() {
    String tooLarge = "x".repeat(2_000_000); // acima do max.request.size padrão (1 MiB)

    assertThatThrownBy(
            () -> publisher.publish(message(UUID.randomUUID(), UUID.randomUUID(), tooLarge)))
        .isInstanceOf(MessagePublishException.class)
        .isNotInstanceOf(BrokerUnavailableException.class);
  }

  @Test
  void aBrokerThatStopsRespondingIsReportedAsUnavailable() {
    // Garante o produtor conectado antes de congelar o broker.
    publisher.publish(message(UUID.randomUUID(), UUID.randomUUID(), "{}"));

    KafkaTestContainer.pause();
    try {
      long start = System.nanoTime();
      assertThatThrownBy(
              () -> publisher.publish(message(UUID.randomUUID(), UUID.randomUUID(), "{}")))
          .isInstanceOf(BrokerUnavailableException.class);
      assertThat(Duration.ofNanos(System.nanoTime() - start))
          .as("a indisponibilidade é percebida dentro dos timeouts configurados")
          .isLessThan(Duration.ofSeconds(20));
    } finally {
      KafkaTestContainer.unpause();
    }
  }

  @Test
  void publishingWorksAgainAfterTheBrokerRecovers() {
    publisher.publish(message(UUID.randomUUID(), UUID.randomUUID(), "{}"));
    KafkaTestContainer.pause();
    try {
      assertThatThrownBy(
              () -> publisher.publish(message(UUID.randomUUID(), UUID.randomUUID(), "{}")))
          .isInstanceOf(BrokerUnavailableException.class);
    } finally {
      KafkaTestContainer.unpause();
    }

    UUID recoveredEvent = UUID.randomUUID();
    await()
        .atMost(Duration.ofSeconds(60))
        .ignoreExceptions()
        .untilAsserted(
            () -> publisher.publish(message(recoveredEvent, UUID.randomUUID(), "{\"ok\":true}")));

    assertThat(
            KafkaTestContainer.awaitRecords(
                topic,
                r -> recoveredEvent.toString().equals(KafkaTestContainer.header(r, "event-id")),
                1,
                Duration.ofSeconds(30)))
        .hasSize(1);
  }
}
