package br.com.itau.people.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

/** O comportamento contra um broker real parado/ativo está em {@code KafkaHealthIT} (app). */
class KafkaHealthIndicatorTest {

  @Test
  void isUpWhenSomeBrokerAnswers() {
    Health health = new KafkaHealthIndicator(timeout -> 1).health();

    assertThat(health.getStatus()).isEqualTo(Status.UP);
    assertThat(health.getDetails()).containsEntry("brokers", 1);
  }

  @Test
  void isDownWhenNoBrokerAnswers() {
    Health health = new KafkaHealthIndicator(timeout -> 0).health();

    assertThat(health.getStatus()).isEqualTo(Status.DOWN);
  }

  @Test
  void aFailureIsDownAndExposesOnlyTheExceptionTypeNeverItsMessage() {
    BrokerProbe failing =
        timeout -> {
          throw new ExecutionException(
              "falha ao falar com broker-interno.corp:9092", new TimeoutException());
        };

    Health health = new KafkaHealthIndicator(failing).health();

    assertThat(health.getStatus()).isEqualTo(Status.DOWN);
    assertThat(health.getDetails()).containsEntry("error", "ExecutionException");
    assertThat(health.toString()).doesNotContain("broker-interno");
  }

  @Test
  void anInterruptedProbeIsDownAndKeepsTheInterruptFlag() {
    BrokerProbe interrupted =
        timeout -> {
          throw new InterruptedException();
        };

    try {
      Health health = new KafkaHealthIndicator(interrupted).health();

      assertThat(health.getStatus()).isEqualTo(Status.DOWN);
      assertThat(Thread.currentThread().isInterrupted()).isTrue();
    } finally {
      Thread.interrupted(); // limpa o flag para não afetar outros testes
    }
  }

  @Test
  void theProbeIsAskedWithABoundedTimeout() {
    long[] asked = new long[1];

    new KafkaHealthIndicator(
            timeout -> {
              asked[0] = timeout.toMillis();
              return 1;
            })
        .health();

    assertThat(asked[0]).isEqualTo(KafkaHealthIndicator.TIMEOUT.toMillis());
  }
}
