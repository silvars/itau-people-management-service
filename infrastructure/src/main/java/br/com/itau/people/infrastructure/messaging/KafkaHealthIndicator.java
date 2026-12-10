package br.com.itau.people.infrastructure.messaging;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Saúde do broker (componente {@code kafka} do {@code /actuator/health}, perfil {@code kafka}). É
 * <b>diagnóstico</b>, não critério de disponibilidade: fica fora dos grupos {@code liveness} e
 * {@code readiness} (application.yml). Com o Outbox a API segue aceitando e gravando requisições
 * com o broker fora; derrubar a prontidão ou reiniciar a instância por isso só pioraria o cenário
 * (ADR-0006, ADR-0019).
 *
 * <p>Só expõe a contagem de brokers e, em falha, o <i>nome</i> da classe da exceção — nunca a
 * mensagem, que pode conter endereços internos.
 */
@Component
@Profile("kafka")
class KafkaHealthIndicator implements HealthIndicator {

  static final Duration TIMEOUT = Duration.ofSeconds(2);

  private static final Logger log = LoggerFactory.getLogger(KafkaHealthIndicator.class);

  private final BrokerProbe probe;

  KafkaHealthIndicator(BrokerProbe probe) {
    this.probe = probe;
  }

  @Override
  public Health health() {
    try {
      int brokers = probe.liveBrokers(TIMEOUT);
      if (brokers > 0) {
        return Health.up().withDetail("brokers", brokers).build();
      }
      return Health.down().withDetail("reason", "nenhum broker respondeu").build();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return Health.down().withDetail("error", e.getClass().getSimpleName()).build();
    } catch (Exception e) {
      log.warn("kafka.health.down error={}", e.getClass().getSimpleName());
      return Health.down().withDetail("error", e.getClass().getSimpleName()).build();
    }
  }
}
