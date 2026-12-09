package br.com.itau.people.integration;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.function.Predicate;
import org.apache.kafka.clients.CommonClientConfigs;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.PartitionInfo;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.ConfigResource;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.testcontainers.kafka.KafkaContainer;

/**
 * Kafka real compartilhado pelos ITs de mensageria (contêiner único por execução, como o PostgreSQL
 * de {@link AbstractPostgresIT}). Imagem {@code apache/kafka:4.0.0}, a mesma do spike do Boot 4.2
 * (spike §1). Além de expor o endereço, oferece o essencial para provar comportamento real do
 * broker: pausar/retomar (indisponibilidade e recuperação sem mudar a porta), produzir uma mensagem
 * crua e ler um tópico de fora da aplicação.
 */
public final class KafkaTestContainer {

  private static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.0.0");

  static {
    KAFKA.start();
  }

  private KafkaTestContainer() {}

  public static String bootstrapServers() {
    return KAFKA.getBootstrapServers();
  }

  /**
   * Congela o broker (o endereço mapeado é mantido): simula indisponibilidade sem derrubar a porta.
   */
  public static void pause() {
    KAFKA.getDockerClient().pauseContainerCmd(KAFKA.getContainerId()).exec();
  }

  public static void unpause() {
    KAFKA.getDockerClient().unpauseContainerCmd(KAFKA.getContainerId()).exec();
  }

  public static void createTopic(String topic, int partitions) {
    try (AdminClient admin = admin()) {
      admin.createTopics(List.of(new NewTopic(topic, partitions, (short) 1))).all().get();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    } catch (ExecutionException e) {
      throw new IllegalStateException(e);
    }
  }

  public static int partitionCount(String topic) {
    try (AdminClient admin = admin()) {
      return admin
          .describeTopics(List.of(topic))
          .allTopicNames()
          .get()
          .get(topic)
          .partitions()
          .size();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    } catch (ExecutionException e) {
      throw new IllegalStateException(e);
    }
  }

  public static String topicConfig(String topic, String name) {
    try (AdminClient admin = admin()) {
      ConfigResource resource = new ConfigResource(ConfigResource.Type.TOPIC, topic);
      return admin.describeConfigs(List.of(resource)).all().get().get(resource).get(name).value();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    } catch (ExecutionException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Produz uma mensagem crua (fora da aplicação) e espera o ack do broker. */
  public static void send(String topic, String key, String value, Map<String, String> headers) {
    Properties props = new Properties();
    props.put(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers());
    props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
    props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
    props.put(ProducerConfig.ACKS_CONFIG, "all");
    try (KafkaProducer<String, String> producer = new KafkaProducer<>(props)) {
      ProducerRecord<String, String> record = new ProducerRecord<>(topic, key, value);
      headers.forEach((name, headerValue) ->
          record.headers().add(name, headerValue.getBytes(StandardCharsets.UTF_8)));
      producer.send(record).get();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    } catch (ExecutionException e) {
      throw new IllegalStateException(e);
    }
  }

  /**
   * Lê o tópico desde o início por {@code window} e devolve tudo o que encontrou. Usa um grupo
   * descartável e não cria o tópico se ele não existir.
   */
  public static List<ConsumerRecord<String, String>> read(String topic, Duration window) {
    return collect(topic, window, record -> false, 0);
  }

  /**
   * Espera até {@code count} registros que satisfaçam o predicado; falha com o que viu, se faltar.
   */
  public static List<ConsumerRecord<String, String>> awaitRecords(
      String topic,
      Predicate<ConsumerRecord<String, String>> matches,
      int count,
      Duration timeout) {
    List<ConsumerRecord<String, String>> found = collect(topic, timeout, matches, count);
    if (found.size() < count) {
      throw new AssertionError(
          "Esperava "
              + count
              + " registro(s) em "
              + topic
              + " em "
              + timeout
              + ", encontrei "
              + found.size());
    }
    return found;
  }

  public static String header(ConsumerRecord<?, ?> record, String name) {
    Header header = record.headers().lastHeader(name);
    return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
  }

  private static List<ConsumerRecord<String, String>> collect(
      String topic,
      Duration window,
      Predicate<ConsumerRecord<String, String>> matches,
      int stopCount) {
    Properties props = new Properties();
    props.put(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers());
    props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
    props.put(ConsumerConfig.ALLOW_AUTO_CREATE_TOPICS_CONFIG, "false");
    props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
    props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
    List<ConsumerRecord<String, String>> all = new ArrayList<>();
    List<ConsumerRecord<String, String>> matching = new ArrayList<>();
    Instant deadline = Instant.now().plus(window);
    try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
      // assign (sem grupo): lê desde o início sem esperar rebalance, então a janela é confiável
      List<TopicPartition> partitions = new ArrayList<>();
      List<PartitionInfo> infos = consumer.partitionsFor(topic);
      if (infos != null) {
        infos.forEach(info -> partitions.add(new TopicPartition(topic, info.partition())));
      }
      consumer.assign(partitions);
      consumer.seekToBeginning(partitions);
      while (!partitions.isEmpty() && Instant.now().isBefore(deadline)) {
        consumer
            .poll(Duration.ofMillis(250))
            .forEach(record -> {
              all.add(record);
              if (matches.test(record)) {
                matching.add(record);
              }
            });
        if (stopCount > 0 && matching.size() >= stopCount) {
          return matching;
        }
      }
    }
    return stopCount > 0 ? matching : all;
  }

  private static AdminClient admin() {
    return AdminClient.create(
        Map.of(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers()));
  }
}
