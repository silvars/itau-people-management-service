package br.com.itau.people.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ExecutionException;
import org.apache.kafka.common.KafkaException;
import org.apache.kafka.common.config.ConfigException;
import org.apache.kafka.common.errors.AuthorizationException;
import org.apache.kafka.common.errors.DisconnectException;
import org.apache.kafka.common.errors.RecordTooLargeException;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.errors.TimeoutException;
import org.apache.kafka.common.errors.UnknownTopicOrPartitionException;
import org.junit.jupiter.api.Test;

/**
 * Classificação entre indisponibilidade do broker (transitória: o Outbox mantém a mensagem pendente
 * sem gastar tentativas) e recusa da mensagem (conta tentativas até {@code FAILED}). O
 * comportamento contra um broker real parado está em {@code KafkaMessagePublisherIT}.
 */
class KafkaMessagePublisherTest {

  @Test
  void brokerAndNetworkProblemsAreTransient() {
    assertThat(KafkaMessagePublisher.isTransient(new TimeoutException("metadata"))).isTrue();
    assertThat(KafkaMessagePublisher.isTransient(new DisconnectException())).isTrue();
    assertThat(KafkaMessagePublisher.isTransient(new UnknownTopicOrPartitionException())).isTrue();
    assertThat(KafkaMessagePublisher.isTransient(new java.util.concurrent.TimeoutException()))
        .isTrue();
  }

  @Test
  void aTransientCauseInsideAWrapperIsStillTransient() {
    Throwable wrapped = new ExecutionException(new KafkaException("envio", new TimeoutException()));

    assertThat(KafkaMessagePublisher.isTransient(wrapped)).isTrue();
  }

  @Test
  void aProducerThatCannotResolveTheBrokerAddressIsUnavailabilityNotAPoisonMessage() {
    Throwable failure =
        new KafkaException(
            "Failed to construct kafka producer",
            new ConfigException("No resolvable bootstrap urls given in bootstrap.servers"));

    assertThat(KafkaMessagePublisher.isTransient(failure)).isTrue();
  }

  @Test
  void rejectionsOfTheMessageItselfAreNotTransient() {
    assertThat(KafkaMessagePublisher.isTransient(new RecordTooLargeException("grande"))).isFalse();
    assertThat(KafkaMessagePublisher.isTransient(new SerializationException("inválido"))).isFalse();
    assertThat(KafkaMessagePublisher.isTransient(new AuthorizationException("negado"))).isFalse();
    assertThat(KafkaMessagePublisher.isTransient(new IllegalStateException("outro"))).isFalse();
  }
}
