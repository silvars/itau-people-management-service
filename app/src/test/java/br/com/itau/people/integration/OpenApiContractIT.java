package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.itau.people.application.shared.PageQuery;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Contrato OpenAPI gerado (ADR-0009, ADR-0019): todo endpoint existente — e só eles — está
 * documentado, com tags, cabeçalhos, respostas, erros em {@code application/problem+json} e
 * exemplos coerentes; e os esquemas refletem os DTOs <b>reais</b> (comparados por reflexão com os
 * componentes dos records, sem repetir nomes à mão). Não depende de arquivo-base: verifica a
 * estrutura do documento gerado. Os erros reais emitidos pela API estão em {@code
 * ApiErrorContractIT}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiContractIT extends AbstractPostgresIT {

  private static final String REST = "br.com.itau.people.interfaces.rest.";
  private static final String PROBLEM_JSON = "application/problem+json";
  private static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "patch", "delete");

  /** Spec §8.1: método, caminho e códigos de resposta de cada endpoint. */
  private static final Map<String, Set<String>> EXPECTED_RESPONSES =
      Map.of(
          "POST /departments", Set.of("201", "400", "409", "415", "500"),
          "POST /positions", Set.of("201", "400", "409", "415", "500"),
          "POST /employees", Set.of("201", "400", "409", "415", "422", "500"),
          "GET /employees", Set.of("200", "400", "500"),
          "GET /employees/search", Set.of("200", "400", "500"),
          "DELETE /employees/{id}", Set.of("204", "400", "404", "500"));

  /** Esquema OpenAPI → record real que ele deve refletir. */
  private static final Map<String, String> SCHEMA_TO_DTO =
      Map.of(
          "CreateDepartmentRequest", REST + "organization.CreateDepartmentRequest",
          "DepartmentResponse", REST + "organization.DepartmentResponse",
          "CreatePositionRequest", REST + "organization.CreatePositionRequest",
          "PositionResponse", REST + "organization.PositionResponse",
          "CreateEmployeeRequest", REST + "employee.CreateEmployeeRequest",
          "EmployeeResponse", REST + "employee.EmployeeResponse",
          "ProblemResponse", REST + "shared.ProblemResponse",
          "FieldProblem", REST + "shared.ProblemResponse$FieldProblem");

  @Autowired MockMvc mvc;

  private DocumentContext docs;

  @BeforeEach
  void loadDocument() throws Exception {
    String json =
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    docs = JsonPath.parse(json);
  }

  @Test
  void documentsExactlyTheExistingEndpoints() {
    assertThat(operations().keySet())
        .containsExactlyInAnyOrderElementsOf(EXPECTED_RESPONSES.keySet());
  }

  @Test
  void identifiesTheServiceAndOrganizesOperationsByTag() {
    assertThat((String) docs.read("$.info.title")).isEqualTo("People Management Service");
    assertThat((String) docs.read("$.info.description"))
        .contains("API-Version", "X-Correlation-ID");

    List<Map<String, Object>> declared = docs.read("$.tags");
    assertThat(declared)
        .extracting(tag -> tag.get("name"))
        .containsExactlyInAnyOrder("Departments", "Positions", "Employees");
    assertThat(declared)
        .allSatisfy(tag -> assertThat((String) tag.get("description")).isNotBlank());

    operations()
        .forEach((name, operation) -> {
          assertThat(asList(operation.get("tags")))
              .as("tags de %s", name)
              .isNotEmpty()
              .allSatisfy(tag -> assertThat(tag).isIn("Departments", "Positions", "Employees"));
          assertThat((String) operation.get("summary")).as("summary de %s", name).isNotBlank();
        });
  }

  @Test
  void everyOperationDocumentsItsResponseCodes() {
    operations()
        .forEach((name, operation) ->
            assertThat(asMap(operation.get("responses")).keySet())
                .as("respostas de %s", name)
                .containsAll(EXPECTED_RESPONSES.get(name)));
  }

  @Test
  void everyOperationDocumentsTheVersionAndCorrelationHeadersExactlyOnce() {
    operations()
        .forEach((name, operation) -> {
          List<String> headers = headerParameterNames(operation);
          assertThat(headers)
              .as("cabeçalhos de %s", name)
              .filteredOn("API-Version"::equals)
              .hasSize(1);
          assertThat(headers).filteredOn("X-Correlation-ID"::equals).hasSize(1);
        });
  }

  @Test
  void theVersionHeaderIsDocumentedAsOptionalWithTheDefaultVersion() {
    Map<String, Object> version =
        parameters(operations().get("GET /employees")).stream()
            .filter(parameter -> "API-Version".equals(parameter.get("name")))
            .findFirst()
            .orElseThrow();

    Map<String, Object> schema = asMap(version.get("schema"));
    assertThat(String.valueOf(schema.get("default")))
        .as("o cabeçalho é opcional: sem ele vale a versão padrão")
        .isEqualTo("1");
    assertThat(Boolean.TRUE.equals(version.get("required"))).isFalse();
  }

  @Test
  void everyResponseReturnsTheCorrelationHeader() {
    operations()
        .forEach((name, operation) ->
            asMap(operation.get("responses"))
                .forEach((code, response) ->
                    assertThat(asMap(asMap(response).get("headers")))
                        .as("cabeçalhos da resposta %s de %s", code, name)
                        .containsKey("X-Correlation-ID")));
  }

  @Test
  void everyErrorResponseIsAProblemDetailWithTheDocumentedSchema() {
    operations()
        .forEach((name, operation) ->
            asMap(operation.get("responses"))
                .forEach((code, response) -> {
                  if (code.compareTo("400") < 0) {
                    return;
                  }
                  Map<String, Object> content = asMap(asMap(response).get("content"));
                  assertThat(content.keySet())
                      .as("mídia do erro %s de %s", code, name)
                      .containsExactly(PROBLEM_JSON);
                  Map<String, Object> schema =
                      asMap(asMap(content.get(PROBLEM_JSON)).get("schema"));
                  assertThat((String) schema.get("$ref"))
                      .as("esquema do erro %s de %s", code, name)
                      .endsWith("/ProblemResponse");
                }));
  }

  @Test
  void errorExamplesAreValidInstancesOfTheProblemSchema() {
    Set<String> documentedFields = asMap(schema("ProblemResponse").get("properties")).keySet();
    Set<String> codes =
        enumValues(asMap(asMap(schema("ProblemResponse").get("properties")).get("code")));
    int[] checked = {0};

    operations()
        .forEach((name, operation) ->
            asMap(operation.get("responses"))
                .forEach((statusCode, response) -> {
                  Map<String, Object> content = asMap(asMap(response).get("content"));
                  Map<String, Object> problem = asMap(content.get(PROBLEM_JSON));
                  asMap(problem.get("examples"))
                      .forEach((exampleName, example) -> {
                        Map<String, Object> value = asExampleValue(asMap(example).get("value"));
                        String where = name + " " + statusCode + " " + exampleName;
                        assertThat(documentedFields).as(where).containsAll(value.keySet());
                        assertThat(value.keySet())
                            .as(where)
                            .contains(
                                "type",
                                "title",
                                "status",
                                "detail",
                                "instance",
                                "code",
                                "correlationId");
                        assertThat(String.valueOf(value.get("status")))
                            .as(where)
                            .isEqualTo(statusCode);
                        assertThat(codes).as(where).contains((String) value.get("code"));
                        assertThat((String) value.get("type"))
                            .as(where)
                            .endsWith(
                                "/"
                                    + ((String) value.get("code"))
                                        .toLowerCase(Locale.ROOT)
                                        .replace('_', '-'));
                        checked[0]++;
                      });
                }));

    assertThat(checked[0]).as("exemplos de erro verificados").isGreaterThanOrEqualTo(10);
  }

  @Test
  void schemasReflectTheRealDtos() throws Exception {
    for (Map.Entry<String, String> entry : SCHEMA_TO_DTO.entrySet()) {
      Set<String> components =
          Arrays.stream(Class.forName(entry.getValue()).getRecordComponents())
              .map(RecordComponent::getName)
              .collect(Collectors.toSet());

      assertThat(asMap(schema(entry.getKey()).get("properties")).keySet())
          .as("propriedades de %s", entry.getKey())
          .containsExactlyInAnyOrderElementsOf(components);
    }
  }

  @Test
  void theProblemCodeEnumMatchesTheCatalogOfTheApi() throws Exception {
    Object[] constants = Class.forName(REST + "shared.ProblemCode").getEnumConstants();
    Set<String> documented =
        enumValues(asMap(asMap(schema("ProblemResponse").get("properties")).get("code")));

    assertThat(documented)
        .containsExactlyInAnyOrderElementsOf(
            Arrays.stream(constants).map(Object::toString).collect(Collectors.toSet()));
  }

  @Test
  void requestBodiesAreRequiredAndPointToTheRealRequestSchemas() {
    Map<String, String> bodies =
        Map.of(
            "POST /departments", "CreateDepartmentRequest",
            "POST /positions", "CreatePositionRequest",
            "POST /employees", "CreateEmployeeRequest");

    bodies.forEach((name, schemaName) -> {
      Map<String, Object> body = asMap(operations().get(name).get("requestBody"));
      Map<String, Object> media = asMap(body.get("content"));
      Map<String, Object> schema = asMap(asMap(media.values().iterator().next()).get("schema"));
      assertThat((String) schema.get("$ref")).as(name).endsWith("/" + schemaName);
      assertThat(asList(schema(schemaName).get("required")))
          .as("campos obrigatórios de %s", schemaName)
          .isNotEmpty();
    });
  }

  @Test
  void theListingsDocumentPagingWithTheRealLimits() {
    for (String name : List.of("GET /employees", "GET /employees/search")) {
      Map<String, Object> size = parameter(name, "size");
      Map<String, Object> page = parameter(name, "page");

      Map<String, Object> sizeSchema = asMap(size.get("schema"));
      assertThat(String.valueOf(sizeSchema.get("maximum")))
          .as("size máximo de %s", name)
          .isEqualTo(String.valueOf(PageQuery.MAX_SIZE));
      assertThat(String.valueOf(sizeSchema.get("minimum"))).isEqualTo("1");
      assertThat(String.valueOf(asMap(page.get("schema")).get("minimum"))).isEqualTo("0");
    }
    assertThat(asList(asMap(parameter("GET /employees", "status").get("schema")).get("enum")))
        .containsExactlyInAnyOrder("ACTIVE", "INACTIVE");
    assertThat(parameter("GET /employees/search", "department")).isNotNull();
  }

  // --- apoio ---

  private Map<String, Map<String, Object>> operations() {
    Map<String, Map<String, Object>> operations = new TreeMap<>();
    asMap(docs.read("$.paths"))
        .forEach((path, item) ->
            asMap(item)
                .forEach((method, operation) -> {
                  if (HTTP_METHODS.contains(method)) {
                    operations.put(method.toUpperCase(Locale.ROOT) + " " + path, asMap(operation));
                  }
                }));
    return operations;
  }

  private Map<String, Object> schema(String name) {
    return asMap(docs.read("$.components.schemas['" + name + "']"));
  }

  private List<Map<String, Object>> parameters(Map<String, Object> operation) {
    return asList(operation.get("parameters")).stream().map(OpenApiContractIT::asMap).toList();
  }

  private Map<String, Object> parameter(String operationName, String parameterName) {
    return parameters(operations().get(operationName)).stream()
        .filter(parameter -> parameterName.equals(parameter.get("name")))
        .findFirst()
        .orElseThrow(() -> new AssertionError("sem parâmetro " + parameterName));
  }

  private List<String> headerParameterNames(Map<String, Object> operation) {
    return parameters(operation).stream()
        .filter(parameter -> "header".equals(parameter.get("in")))
        .map(parameter -> (String) parameter.get("name"))
        .toList();
  }

  /** Valores de um enum, inline ou por {@code $ref}. */
  private Set<String> enumValues(Map<String, Object> property) {
    Map<String, Object> resolved = property;
    if (property.get("$ref") != null) {
      String ref = (String) property.get("$ref");
      resolved = schema(ref.substring(ref.lastIndexOf('/') + 1));
    }
    return asList(resolved.get("enum")).stream().map(String::valueOf).collect(Collectors.toSet());
  }

  /** O springdoc entrega o exemplo como objeto JSON; aceita também o texto, por robustez. */
  private static Map<String, Object> asExampleValue(Object value) {
    return value instanceof String text ? asMap(JsonPath.parse(text).json()) : asMap(value);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> asMap(Object value) {
    return value == null ? Map.of() : (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  private static List<Object> asList(Object value) {
    return value == null ? List.of() : (List<Object>) value;
  }
}
