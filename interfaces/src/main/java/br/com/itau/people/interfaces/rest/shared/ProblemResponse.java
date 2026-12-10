package br.com.itau.people.interfaces.rest.shared;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Forma documentada das respostas de erro ({@code application/problem+json}, RFC 9457, ADR-0009).
 * Existe só para o contrato OpenAPI: o corpo real é um {@code ProblemDetail} montado pelo {@link
 * ApiExceptionHandler}, e {@code ApiErrorContractIT} garante que nenhum campo emitido fica fora
 * deste esquema.
 */
@Schema(
    name = "ProblemResponse",
    description = "Erro no formato RFC 9457 (application/problem+json) com extensões do serviço.")
public record ProblemResponse(
    @Schema(
            description =
                "Identificador do tipo do problema: base configurável + código em minúsculas com"
                    + " hífens. URI não resolvível por desenho.",
            example =
                "https://people-management.example/problems/department-name-already-registered")
        String type,
    @Schema(description = "Resumo fixo do tipo do problema.", example = "Requisição inválida")
        String title,
    @Schema(description = "Status HTTP da resposta.", example = "400") int status,
    @Schema(
            description = "Explicação específica da ocorrência; nunca ecoa dados enviados.",
            example = "Um ou mais campos são inválidos.")
        String detail,
    @Schema(description = "Caminho da requisição, sem query string.", example = "/departments")
        String instance,
    @Schema(description = "Código estável do erro (parte do contrato).") ProblemCode code,
    @Schema(
            description =
                "Identificador de correlação da requisição; é o mesmo do cabeçalho X-Correlation-ID"
                    + " da resposta e dos logs.",
            example = "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c")
        String correlationId,
    @Schema(description = "Somente em VALIDATION_ERROR: um item por campo inválido.")
        List<FieldProblem> errors,
    @Schema(
            description = "Somente em UNSUPPORTED_API_VERSION: versões aceitas em API-Version.",
            example = "[\"1\"]")
        List<String> supportedVersions) {

  @Schema(name = "FieldProblem", description = "Campo inválido e o motivo.")
  public record FieldProblem(
      @Schema(description = "Nome do campo no corpo da requisição.", example = "costCenterCode")
          String field,
      @Schema(
              description = "Motivo da rejeição.",
              example = "deve ter de 4 a 12 caracteres alfanuméricos")
          String message) {}
}
