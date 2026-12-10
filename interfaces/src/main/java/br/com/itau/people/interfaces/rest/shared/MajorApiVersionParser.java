package br.com.itau.people.interfaces.rest.shared;

import java.util.regex.Pattern;
import org.springframework.web.accept.ApiVersionParser;

/**
 * Política de formato do {@code API-Version} (ADR-0019): somente a versão <i>maior</i>, como
 * inteiro positivo sem sinal, sem zeros à esquerda e sem prefixo ({@code 1}, {@code 2}, …). O
 * parser padrão do Spring (semântico) é leniente demais para um contrato: aceita {@code v1}, {@code
 * 01}, {@code -1} e {@code 1.0} como a versão 1, o que daria vários valores para a mesma versão.
 * Qualquer outro formato lança exceção, que o Spring converte em {@code InvalidApiVersionException}
 * e o {@link ApiExceptionHandler} em 400 {@code UNSUPPORTED_API_VERSION}.
 *
 * <p>O Spring Boot aplica este bean como parser de versões (requisições e mapeamentos).
 */
final class MajorApiVersionParser implements ApiVersionParser<Integer> {

  private static final Pattern MAJOR = Pattern.compile("[1-9][0-9]{0,5}");

  @Override
  public Integer parseVersion(String version) {
    if (version == null || !MAJOR.matcher(version).matches()) {
      throw new IllegalArgumentException("API version must be a positive integer");
    }
    return Integer.valueOf(version);
  }
}
