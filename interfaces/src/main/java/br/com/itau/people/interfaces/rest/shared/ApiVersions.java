package br.com.itau.people.interfaces.rest.shared;

/**
 * Versões de API do serviço (ADR-0009, ADR-0019). {@code V1} é o único valor aceito pelas rotas de
 * negócio hoje; as versões <i>suportadas</i> pelo servidor vêm de {@code
 * spring.mvc.apiversion.supported} e o cabeçalho é {@value #HEADER}.
 *
 * <p>Toda rota de negócio declara {@code version = ApiVersions.V1}: uma rota sem versão responderia
 * a qualquer versão pedida, e o teste {@code ApiVersioningIT} reprova esse caso.
 */
public final class ApiVersions {

  public static final String HEADER = "API-Version";

  public static final String V1 = "1";

  private ApiVersions() {}
}
