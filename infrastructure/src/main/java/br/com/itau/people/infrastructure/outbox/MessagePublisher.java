package br.com.itau.people.infrastructure.outbox;

/**
 * Porta interna da infraestrutura (spec §5.2): não é vista por {@code application}. O relay a chama
 * para cada linha pendente; a implementação real (Kafka/in-process) entra na fatia 4.5. Até lá,
 * {@link LoggingMessagePublisher} simula o envio.
 */
interface MessagePublisher {

  /**
   * @param partitionKey chave de partição (o {@code aggregateId}), para ordenação por colaborador
   *     quando o broker real existir (ADR-0007)
   * @param envelopeJson o envelope completo (spec §7.2), já serializado
   */
  void publish(String partitionKey, String envelopeJson);
}
