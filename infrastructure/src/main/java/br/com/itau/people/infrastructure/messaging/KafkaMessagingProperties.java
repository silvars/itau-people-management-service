package br.com.itau.people.infrastructure.messaging;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuração do transporte Kafka (perfil {@code kafka}). Os padrões são os de produção; os testes
 * encurtam os tempos por propriedade. Parâmetros do cliente Kafka em si (acks, idempotência,
 * timeouts do produtor) ficam em {@code spring.kafka.*} no {@code application.yml}.
 *
 * @param topic tópico dos eventos de colaborador (ADR-0007); o DLT é sempre {@code topic + ".dlt"}
 * @param partitions partições do tópico e do DLT (o DLT usa a mesma partição da mensagem original)
 * @param retention retenção do tópico principal (spec §7.6)
 * @param dltRetention retenção do DLT; maior que a do tópico para dar tempo de diagnosticar
 * @param publishTimeout quanto o relay espera o <i>ack</i> do broker antes de tratar como
 *     indisponibilidade
 */
@ConfigurationProperties(prefix = "people.messaging.kafka")
record KafkaMessagingProperties(
    @DefaultValue("people.employee-events.v1") String topic,
    @DefaultValue("3") int partitions,
    @DefaultValue("1") short replicas,
    @DefaultValue("7d") Duration retention,
    @DefaultValue("30d") Duration dltRetention,
    @DefaultValue("15s") Duration publishTimeout,
    @DefaultValue Consumer consumer) {

  String dltTopic() {
    return topic + ".dlt";
  }

  /**
   * @param groupId grupo de consumo do histórico (spec §7.3)
   * @param concurrency threads de consumo (no máximo o número de partições)
   * @param retry política de nova tentativa antes do DLT
   */
  record Consumer(
      @DefaultValue("people-history") String groupId,
      @DefaultValue("1") int concurrency,
      @DefaultValue Retry retry) {}

  /**
   * Nova tentativa com <i>backoff</i> exponencial e bloqueante (preserva a ordem por partição).
   * Total de entregas = {@code maxRetries + 1}; esgotadas, a mensagem vai ao DLT.
   */
  record Retry(
      @DefaultValue("4") int maxRetries,
      @DefaultValue("1s") Duration initialInterval,
      @DefaultValue("2.0") double multiplier,
      @DefaultValue("15s") Duration maxInterval) {}
}
