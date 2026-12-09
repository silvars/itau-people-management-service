package br.com.itau.people.infrastructure.messaging;

/**
 * O transporte está indisponível ou não confirmou a tempo (broker parado, rede, <i>timeout</i>).
 * Não é culpa da mensagem: o relay a mantém {@code PENDING}, sem consumir tentativas, e interrompe
 * o lote (insistir nas demais só repetiria o <i>timeout</i> e quebraria a ordem por agregado).
 */
public class BrokerUnavailableException extends RuntimeException {

  public BrokerUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
