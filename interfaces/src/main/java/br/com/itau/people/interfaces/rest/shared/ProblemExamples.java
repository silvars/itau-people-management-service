package br.com.itau.people.interfaces.rest.shared;

/**
 * Corpos de exemplo do contrato OpenAPI (spec §8.3). Literais (blocos de texto) porque as anotações
 * do Swagger exigem constantes de compilação; seguem o catálogo de {@link ProblemCode} e todos os
 * identificadores são sintéticos.
 */
public final class ProblemExamples {

  public static final String PROBLEM_JSON = "application/problem+json";

  public static final String VALIDATION_ERROR =
      """
      {
        "type": "https://people-management.example/problems/validation-error",
        "title": "Requisição inválida",
        "status": 400,
        "detail": "Um ou mais campos são inválidos.",
        "instance": "/departments",
        "code": "VALIDATION_ERROR",
        "errors": [
          { "field": "costCenterCode", "message": "deve ter de 4 a 12 caracteres alfanuméricos" }
        ],
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String MALFORMED_REQUEST =
      """
      {
        "type": "https://people-management.example/problems/malformed-request",
        "title": "Corpo da requisição malformado",
        "status": 400,
        "detail": "O corpo da requisição não pôde ser lido.",
        "instance": "/departments",
        "code": "MALFORMED_REQUEST",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String INVALID_PARAMETER =
      """
      {
        "type": "https://people-management.example/problems/invalid-parameter",
        "title": "Parâmetro inválido",
        "status": 400,
        "detail": "Um ou mais parâmetros da requisição são inválidos.",
        "instance": "/employees",
        "code": "INVALID_PARAMETER",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String UNSUPPORTED_API_VERSION =
      """
      {
        "type": "https://people-management.example/problems/unsupported-api-version",
        "title": "Versão de API não suportada",
        "status": 400,
        "detail": "A versão solicitada em API-Version não é suportada.",
        "instance": "/departments",
        "code": "UNSUPPORTED_API_VERSION",
        "supportedVersions": ["1"],
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String EMPLOYEE_NOT_FOUND =
      """
      {
        "type": "https://people-management.example/problems/employee-not-found",
        "title": "Colaborador não encontrado",
        "status": 404,
        "detail": "O colaborador solicitado não existe.",
        "instance": "/employees/3b241101-e2bb-4255-8caf-4136c566a962",
        "code": "EMPLOYEE_NOT_FOUND",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String DEPARTMENT_NAME_ALREADY_REGISTERED =
      """
      {
        "type": "https://people-management.example/problems/department-name-already-registered",
        "title": "Nome de departamento já cadastrado",
        "status": 409,
        "detail": "Já existe departamento com este nome.",
        "instance": "/departments",
        "code": "DEPARTMENT_NAME_ALREADY_REGISTERED",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String DEPARTMENT_COST_CENTER_ALREADY_REGISTERED =
      """
      {
        "type": "https://people-management.example/problems/department-cost-center-already-registered",
        "title": "Centro de custo já cadastrado",
        "status": 409,
        "detail": "Já existe departamento com este centro de custo.",
        "instance": "/departments",
        "code": "DEPARTMENT_COST_CENTER_ALREADY_REGISTERED",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String POSITION_ALREADY_REGISTERED =
      """
      {
        "type": "https://people-management.example/problems/position-already-registered",
        "title": "Cargo já cadastrado",
        "status": 409,
        "detail": "Já existe cargo com este título e nível de senioridade.",
        "instance": "/positions",
        "code": "POSITION_ALREADY_REGISTERED",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String EMPLOYEE_EMAIL_ALREADY_REGISTERED =
      """
      {
        "type": "https://people-management.example/problems/employee-email-already-registered",
        "title": "E-mail já cadastrado",
        "status": 409,
        "detail": "Já existe colaborador com este e-mail.",
        "instance": "/employees",
        "code": "EMPLOYEE_EMAIL_ALREADY_REGISTERED",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String UNSUPPORTED_MEDIA_TYPE =
      """
      {
        "type": "https://people-management.example/problems/unsupported-media-type",
        "title": "Tipo de mídia não suportado",
        "status": 415,
        "detail": "Use Content-Type: application/json.",
        "instance": "/departments",
        "code": "UNSUPPORTED_MEDIA_TYPE",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String DEPARTMENT_NOT_FOUND =
      """
      {
        "type": "https://people-management.example/problems/department-not-found",
        "title": "Departamento não encontrado",
        "status": 422,
        "detail": "O departamento informado não existe.",
        "instance": "/employees",
        "code": "DEPARTMENT_NOT_FOUND",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  public static final String POSITION_NOT_FOUND =
      """
      {
        "type": "https://people-management.example/problems/position-not-found",
        "title": "Cargo não encontrado",
        "status": 422,
        "detail": "O cargo informado não existe.",
        "instance": "/employees",
        "code": "POSITION_NOT_FOUND",
        "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c"
      }
      """;

  private ProblemExamples() {}
}
