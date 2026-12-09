package br.com.itau.people.application.shared;

/**
 * Parâmetro de consulta ou de caminho inválido (spec §8.3, {@code INVALID_PARAMETER}). Não carrega
 * o valor recebido, para que ele não chegue a respostas nem a logs.
 */
public class InvalidParameterException extends ApplicationException {

  private final String parameter;

  public InvalidParameterException(String parameter) {
    super("Parâmetro inválido: " + parameter);
    this.parameter = parameter;
  }

  public String parameter() {
    return parameter;
  }
}
