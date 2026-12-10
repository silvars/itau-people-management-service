package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Padrão único das respostas de erro (ADR-0009, ADR-0019): toda falha de cliente que a API produz
 * sai como {@code application/problem+json} com os mesmos campos, {@code type} derivado do {@code
 * code}, {@code correlationId} igual ao cabeçalho da resposta e nenhum detalhe interno. Os campos
 * emitidos são comparados com o esquema <b>documentado</b> ({@code ProblemResponse}). O erro 500
 * está em {@code UnexpectedErrorIT}; os detalhes de cada regra, nos ITs de cada recurso.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiErrorContractIT extends AbstractPostgresIT {

  private static final String TYPE_BASE = "https://people-management.example/problems/";
  private static final Set<String> ALWAYS_PRESENT =
      Set.of("type", "title", "status", "detail", "instance", "code", "correlationId");
  private static final List<String> NEVER_PRESENT =
      List.of("Exception", "org.springframework", "br.com.itau", "stackTrace", "trace", "select ");

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;

  private Set<String> documentedFields;

  @BeforeEach
  void prepare() throws Exception {
    EmployeeFixtures.clean(jdbc);
    String docs = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
    Map<String, Object> properties =
        JsonPath.read(docs, "$.components.schemas.ProblemResponse.properties");
    documentedFields = properties.keySet();
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
  }

  private void assertStandardProblem(
      MockHttpServletRequestBuilder request, HttpStatus status, String code) throws Exception {
    MvcResult result = mvc.perform(request).andReturn();
    String where = request.toString() + " → " + status + " " + code;
    String body = result.getResponse().getContentAsString();
    Map<String, Object> problem = JsonPath.read(body, "$");

    assertThat(result.getResponse().getStatus()).as(where).isEqualTo(status.value());
    assertThat(result.getResponse().getContentType())
        .as(where)
        .startsWith("application/problem+json");
    assertThat(problem.keySet()).as(where).containsAll(ALWAYS_PRESENT);
    assertThat(documentedFields)
        .as("campos fora do esquema documentado: " + where)
        .containsAll(problem.keySet());
    assertThat(problem.get("code")).as(where).isEqualTo(code);
    assertThat(problem.get("status")).as(where).isEqualTo(status.value());
    assertThat(problem.get("type"))
        .as(where)
        .isEqualTo(TYPE_BASE + code.toLowerCase(Locale.ROOT).replace('_', '-'));
    assertThat((String) problem.get("title")).as(where).isNotBlank();
    assertThat((String) problem.get("detail")).as(where).isNotBlank();
    assertThat((String) problem.get("instance")).as(where).startsWith("/").doesNotContain("?");
    assertThat(problem.get("correlationId"))
        .as(where)
        .isEqualTo(result.getResponse().getHeader("X-Correlation-ID"));
    assertThat(body).as(where).doesNotContain(NEVER_PRESENT.toArray(CharSequence[]::new));
  }

  private static MockHttpServletRequestBuilder json(
      MockHttpServletRequestBuilder request, String body) {
    return request.contentType(MediaType.APPLICATION_JSON).content(body);
  }

  @Test
  void invalidAndMalformedRequestsAreStandardProblems() throws Exception {
    assertStandardProblem(
        json(post("/departments"), "{}"), HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
    assertStandardProblem(
        json(post("/departments"), "{not-json"), HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST");
    assertStandardProblem(get("/employees?size=0"), HttpStatus.BAD_REQUEST, "INVALID_PARAMETER");
    assertStandardProblem(get("/employees?page=abc"), HttpStatus.BAD_REQUEST, "INVALID_PARAMETER");
    assertStandardProblem(
        get("/employees").header("API-Version", "v1"),
        HttpStatus.BAD_REQUEST,
        "UNSUPPORTED_API_VERSION");
  }

  @Test
  void missingResourcesAndUnsupportedUsageAreStandardProblems() throws Exception {
    assertStandardProblem(get("/nao-existe"), HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND");
    assertStandardProblem(
        delete("/employees/" + UUID.randomUUID()), HttpStatus.NOT_FOUND, "EMPLOYEE_NOT_FOUND");
    assertStandardProblem(put("/departments"), HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED");
    assertStandardProblem(
        post("/departments").contentType(MediaType.TEXT_PLAIN).content("x"),
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        "UNSUPPORTED_MEDIA_TYPE");
  }

  @Test
  void conflictsAndBrokenReferencesAreStandardProblems() throws Exception {
    String department = "{\"name\":\"Auditoria Padrão\",\"costCenterCode\":\"AUD001\"}";
    mvc.perform(json(post("/departments"), department));

    assertStandardProblem(
        json(post("/departments"), department),
        HttpStatus.CONFLICT,
        "DEPARTMENT_NAME_ALREADY_REGISTERED");

    String employeeWithUnknownReferences =
        "{\"name\":\"Ana Padrão (sintético)\",\"email\":\"ana.padrao@example.test\","
            + "\"departmentId\":\"%s\",\"positionId\":\"%s\"}"
                .formatted(UUID.randomUUID(), UUID.randomUUID());
    assertStandardProblem(
        json(post("/employees"), employeeWithUnknownReferences),
        HttpStatus.UNPROCESSABLE_ENTITY,
        "DEPARTMENT_NOT_FOUND");
  }

  @Test
  void errorsNeverEchoWhatTheClientSent() throws Exception {
    String body = "{\"name\":\"Pessoa Sintética Única\",\"email\":\"nao-e-um-email-unico\"}";

    MvcResult result = mvc.perform(json(post("/employees"), body)).andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(result.getResponse().getContentAsString())
        .doesNotContain("Pessoa Sintética Única")
        .doesNotContain("nao-e-um-email-unico");
  }
}
