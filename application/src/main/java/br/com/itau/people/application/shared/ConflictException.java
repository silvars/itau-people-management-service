package br.com.itau.people.application.shared;

/** Conflito de negócio (ex.: unicidade). Erro estável da aplicação, sem tipo de domínio. */
public class ConflictException extends ApplicationException {

  private final ErrorCode code;

  public ConflictException(ErrorCode code) {
    super(code.name());
    this.code = code;
  }

  public ErrorCode code() {
    return code;
  }
}
