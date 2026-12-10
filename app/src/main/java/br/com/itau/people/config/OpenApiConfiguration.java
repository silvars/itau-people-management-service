package br.com.itau.people.config;

import br.com.itau.people.interfaces.rest.shared.ApiVersions;
import br.com.itau.people.interfaces.rest.shared.CorrelationHeader;
import br.com.itau.people.interfaces.rest.shared.ProblemExamples;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.List;
import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Contrato OpenAPI (ADR-0009, ADR-0019). O que é específico de uma rota (resumo, parâmetros,
 * respostas, exemplos) fica nas anotações dos controllers e DTOs de {@code interfaces}; aqui ficam
 * só os itens transversais, para que não sejam repetidos (nem esquecidos) em cada operação:
 * metadados e tags, os cabeçalhos {@code API-Version} e {@code X-Correlation-ID}, e a resposta 500.
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

  private static final String PROBLEM_SCHEMA = "ProblemResponse";

  @Bean
  OpenAPI openApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("People Management Service")
                .version("v1")
                .description(
                    """
                    Colaboradores, departamentos e cargos.

                    **Versionamento**: cabeçalho `API-Version` com a versão maior (`1`). Sem o \
                    cabeçalho, vale a versão padrão (`1`); valor inválido ou não suportado resulta \
                    em 400 `UNSUPPORTED_API_VERSION` com `supportedVersions`.

                    **Correlação**: envie `X-Correlation-ID` (até 64 caracteres: letras, dígitos e \
                    `. _ : -`) ou receba um gerado; o valor volta na resposta, aparece nos logs e é \
                    propagado ao Outbox e ao Kafka.

                    **Erros**: RFC 9457 (`application/problem+json`) com `code` estável e \
                    `correlationId`; nunca contêm detalhes internos nem dados enviados.\
                    """))
        .addTagsItem(new Tag().name("Departments").description("Departamentos da organização."))
        .addTagsItem(new Tag().name("Positions").description("Cargos e níveis de senioridade."))
        .addTagsItem(
            new Tag()
                .name("Employees")
                .description("Colaboradores: cadastro, consulta e inativação lógica."));
  }

  /** Itens que valem para toda operação; só acrescenta o que a operação ainda não declara. */
  @Bean
  GlobalOperationCustomizer commonContract(
      @Value("${spring.mvc.apiversion.supported}") List<String> supportedVersions,
      @Value("${spring.mvc.apiversion.default}") String defaultVersion) {
    return (operation, handlerMethod) -> {
      ensureHeaderParameter(operation, apiVersionHeader(supportedVersions, defaultVersion));
      ensureHeaderParameter(operation, correlationHeader());
      operation
          .getResponses()
          .values()
          .forEach(response -> response.addHeaderObject(CorrelationHeader.NAME, responseHeader()));
      addInternalError(operation.getResponses());
      return operation;
    };
  }

  /**
   * O springdoc já documenta o {@code API-Version} (nome, valores mapeados e padrão); aqui só se
   * acrescenta a descrição da política. Se por algum motivo ele não o tiver feito, o parâmetro é
   * criado — nunca duplicado.
   */
  private static void ensureHeaderParameter(Operation operation, Parameter wanted) {
    Parameter existing =
        operation.getParameters() == null
            ? null
            : operation.getParameters().stream()
                .filter(candidate ->
                    "header".equals(candidate.getIn())
                        && wanted.getName().equalsIgnoreCase(candidate.getName()))
                .findFirst()
                .orElse(null);
    if (existing == null) {
      operation.addParametersItem(wanted);
    } else if (existing.getDescription() == null) {
      existing.setDescription(wanted.getDescription());
    }
  }

  private static Parameter apiVersionHeader(List<String> supportedVersions, String defaultVersion) {
    StringSchema schema = new StringSchema();
    schema.setEnum(supportedVersions);
    schema.setDefault(defaultVersion);
    Parameter parameter = new HeaderParameter();
    parameter.setName(ApiVersions.HEADER);
    parameter.setRequired(false);
    parameter.setDescription(
        "Versão maior da API. Opcional: sem o cabeçalho vale a versão padrão. Outro formato ou"
            + " versão não suportada resulta em 400 UNSUPPORTED_API_VERSION.");
    parameter.setSchema(schema);
    return parameter;
  }

  private static Parameter correlationHeader() {
    StringSchema schema = new StringSchema();
    schema.setPattern("^[A-Za-z0-9._:-]{1,64}$");
    Parameter parameter = new HeaderParameter();
    parameter.setName(CorrelationHeader.NAME);
    parameter.setRequired(false);
    parameter.setDescription(
        "Identificador de correlação da chamada. Opcional: se ausente ou inválido, o serviço gera"
            + " um UUID. Devolvido na resposta e presente nos logs.");
    parameter.setSchema(schema);
    return parameter;
  }

  private static Header responseHeader() {
    Header header = new Header();
    header.setDescription("Identificador de correlação da requisição (o recebido ou o gerado).");
    header.setSchema(new StringSchema());
    return header;
  }

  private static void addInternalError(ApiResponses responses) {
    if (responses.containsKey("500")) {
      return;
    }
    Schema<?> problem = new Schema<>().$ref(PROBLEM_SCHEMA);
    ApiResponse response =
        new ApiResponse()
            .description("Falha inesperada; resposta genérica, sem detalhes internos.")
            .content(
                new Content()
                    .addMediaType(ProblemExamples.PROBLEM_JSON, new MediaType().schema(problem)));
    response.addHeaderObject(CorrelationHeader.NAME, responseHeader());
    responses.addApiResponse("500", response);
  }
}
