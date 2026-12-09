package br.com.itau.people.application.shared;

/** O recurso identificado no caminho da requisição não existe (HTTP 404, spec §8.3). */
public class NotFoundException extends ApplicationException {

  private final ErrorCode code;

  public NotFoundException(ErrorCode code) {
    super(code.name());
    this.code = code;
  }

  public ErrorCode code() {
    return code;
  }
}
