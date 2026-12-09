package br.com.itau.people.infrastructure.messaging;

/**
 * O transporte recusou a mensagem em si (ex.: maior que o limite do broker, não serializável). Não
 * adianta esperar o broker voltar: o relay conta uma tentativa e, ao esgotá-las, marca a linha como
 * {@code FAILED} para ação humana (ADR-0006).
 */
public class MessagePublishException extends RuntimeException {

  public MessagePublishException(String message, Throwable cause) {
    super(message, cause);
  }
}
