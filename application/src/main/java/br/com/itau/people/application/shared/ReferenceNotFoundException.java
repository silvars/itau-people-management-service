package br.com.itau.people.application.shared;

/**
 * Uma referência dentro do corpo da requisição aponta para um registro inexistente (HTTP 422, spec
 * §8.3). Diferente de {@link NotFoundException}, em que o recurso inexistente é o do caminho.
 */
public class ReferenceNotFoundException extends ApplicationException {

  private final ErrorCode code;

  public ReferenceNotFoundException(ErrorCode code) {
    super(code.name());
    this.code = code;
  }

  public ErrorCode code() {
    return code;
  }
}
