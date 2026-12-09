package br.com.itau.people.domain.shared;

/** Valor inválido para um campo; {@code field} usa o nome do campo na API. */
public class DomainValidationException extends DomainException {

  private final String field;

  public DomainValidationException(String field, String message) {
    super(message);
    this.field = field;
  }

  public String field() {
    return field;
  }
}
