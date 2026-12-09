package br.com.itau.people.application.shared;

import java.util.List;

/** Entrada inválida segundo as regras de domínio; carrega um erro por campo. */
public class InvalidRequestException extends ApplicationException {

  public record FieldError(String field, String message) {}

  private final List<FieldError> errors;

  public InvalidRequestException(List<FieldError> errors) {
    super("Requisição inválida");
    this.errors = List.copyOf(errors);
  }

  public List<FieldError> errors() {
    return errors;
  }
}
