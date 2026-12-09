package br.com.itau.people.application.shared;

/** Base dos erros de aplicação. Não verificada, para que a transação faça rollback (ADR-0015). */
public abstract class ApplicationException extends RuntimeException {

  protected ApplicationException(String message) {
    super(message);
  }
}
