package br.com.itau.people.infrastructure.messaging;

import br.com.itau.people.application.employee.UnsupportedEventException;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ContainerProperties.AckMode;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

/**
 * Infraestrutura Kafka (perfil {@code kafka}): tópicos, consumo com ack manual, nova tentativa e
 * DLT (ADR-0007; decisões de retry/DLT em ADR-0018). O cliente (servidores, serializadores, {@code
 * acks=all}, idempotência, timeouts) vem do {@code spring.kafka.*} do {@code application.yml}, via
 * autoconfiguração do Spring Boot.
 *
 * <p><b>Política de erro</b> (um {@link DefaultErrorHandler} por contêiner):
 *
 * <ul>
 *   <li><b>Recuperável</b> (padrão: banco indisponível, falha transitória de qualquer tipo): nova
 *       entrega com <i>backoff</i> exponencial, até {@code maxRetries}; esgotada, vai ao DLT.
 *   <li><b>Não recuperável</b> ({@link MalformedEventException}, {@link
 *       UnsupportedEventException}): reentregar não resolve; vai ao DLT na primeira falha.
 * </ul>
 *
 * Em ambos os casos o registro no DLT preserva chave, corpo e headers originais e acrescenta os de
 * exceção e de origem (tópico, partição, offset, grupo). Só depois de publicado no DLT o offset é
 * confirmado ({@code commitRecovered}, exige {@code MANUAL_IMMEDIATE}); se o DLT também falhar, a
 * mensagem <b>não</b> é confirmada e volta a ser entregue — nunca é descartada.
 */
@Configuration(proxyBeanMethods = false)
@Profile("kafka")
@EnableConfigurationProperties(KafkaMessagingProperties.class)
class KafkaMessagingConfiguration {

  @Bean
  NewTopic employeeEventsTopic(KafkaMessagingProperties props) {
    return TopicBuilder.name(props.topic())
        .partitions(props.partitions())
        .replicas(props.replicas())
        .config(TopicConfig.RETENTION_MS_CONFIG, Long.toString(props.retention().toMillis()))
        .build();
  }

  /** Mesmo número de partições do tópico: o DLT usa a partição da mensagem original. */
  @Bean
  NewTopic employeeEventsDeadLetterTopic(KafkaMessagingProperties props) {
    return TopicBuilder.name(props.dltTopic())
        .partitions(props.partitions())
        .replicas(props.replicas())
        .config(TopicConfig.RETENTION_MS_CONFIG, Long.toString(props.dltRetention().toMillis()))
        .build();
  }

  @Bean
  DefaultErrorHandler employeeEventsErrorHandler(
      KafkaTemplate<String, String> template, KafkaMessagingProperties props) {
    // Destino explícito: o padrão do Spring Kafka 4.x é "<tópico>-dlt" (spike §3.2), o nosso é
    // "<tópico>.dlt" (ADR-0007), fixado em teste.
    DeadLetterPublishingRecoverer recoverer =
        new DeadLetterPublishingRecoverer(
            template,
            (record, exception) -> new TopicPartition(props.dltTopic(), record.partition()));

    KafkaMessagingProperties.Retry retry = props.consumer().retry();
    ExponentialBackOffWithMaxRetries backOff =
        new ExponentialBackOffWithMaxRetries(retry.maxRetries());
    backOff.setInitialInterval(retry.initialInterval().toMillis());
    backOff.setMultiplier(retry.multiplier());
    backOff.setMaxInterval(retry.maxInterval().toMillis());

    DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
    handler.addNotRetryableExceptions(
        MalformedEventException.class, UnsupportedEventException.class);
    handler.setCommitRecovered(true);
    handler.setRetryListeners(new EmployeeEventsRetryLogger(props.dltTopic()));
    return handler;
  }

  /**
   * Nome fixo {@code kafkaListenerContainerFactory}: é o que o Spring Boot procura e o que faz a
   * sua fábrica padrão recuar. {@code MANUAL_IMMEDIATE}: o offset só avança quando o listener
   * confirma (ou quando o error handler recupera para o DLT).
   */
  @Bean
  ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory(
      ConsumerFactory<Object, Object> consumerFactory,
      DefaultErrorHandler employeeEventsErrorHandler,
      KafkaMessagingProperties props) {
    ConcurrentKafkaListenerContainerFactory<String, String> factory =
        new ConcurrentKafkaListenerContainerFactory<>();
    factory.setConsumerFactory(consumerFactory);
    factory.setCommonErrorHandler(employeeEventsErrorHandler);
    factory.setConcurrency(props.consumer().concurrency());
    factory.getContainerProperties().setAckMode(AckMode.MANUAL_IMMEDIATE);
    return factory;
  }
}
