package br.com.itau.people.infrastructure.messaging;

/**
 * Porta interna da infraestrutura (spec §5.2): o relay do Outbox publica por ela e não conhece o
 * broker. Implementações: {@code KafkaMessagePublisher} (perfil {@code kafka}) e {@code
 * InProcessMessagePublisher} (perfil {@code inprocess}, só demonstração local — ADR-0007).
 *
 * <p>Contrato: retornar normalmente significa que o transporte <b>confirmou</b> a mensagem (no
 * Kafka, <i>ack</i> do broker); só então o relay marca a linha como publicada. A falha é sempre
 * explícita, nunca silenciosa:
 *
 * <ul>
 *   <li>{@link BrokerUnavailableException}: o transporte está indisponível ou não respondeu a
 *       tempo. Transitória: o relay mantém a mensagem {@code PENDING} sem consumir tentativas.
 *   <li>qualquer outra {@link RuntimeException} (ex.: {@link MessagePublishException}): a mensagem
 *       em si foi recusada. O relay conta uma tentativa e, ao esgotá-las, marca {@code FAILED}.
 * </ul>
 */
public interface MessagePublisher {

  void publish(OutboundMessage message);
}
