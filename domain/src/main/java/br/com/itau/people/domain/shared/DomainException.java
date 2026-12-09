package br.com.itau.people.domain.shared;

/**
 * Base das violações de regra de domínio. Não verificada, para que a transação faça rollback
 * (ADR-0015).
 */
public abstract class DomainException extends RuntimeException {

  protected DomainException(String message) {
    super(message);
  }
}
