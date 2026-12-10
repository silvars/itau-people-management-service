package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Fase 5, etapa 5.1 (gap B1): exceções do Spring MVC que o {@code ApiExceptionHandler} não mapeia
 * explicitamente herdam o corpo padrão do {@code ResponseEntityExceptionHandler}, sem o {@code
 * code} estável exigido pela RN-12 e pela ADR-0009. O caso real é a negociação de conteúdo: {@code
 * Accept} que a API não produz → 406. Os demais testes são salvaguardas de que corpos malformados
 * nunca viram 5xx e sempre saem como problema padronizado.
 *
 * <p>Comportamento esperado do 406: {@code application/problem+json} com {@code type} do catálogo,
 * {@code code}, {@code instance} e {@code correlationId} iguais ao cabeçalho da resposta. O teste
 * fica vermelho se o 406 sair sem {@code code} (ou sem corpo); a correção é da etapa 5.2.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MvcErrorMappingIT extends AbstractPostgresIT {

  private static final String TYPE_BASE = "https://people-management.example/problems/";

  @Autowired MockMvc mvc;

  @Test
  void anAcceptHeaderTheApiCannotProduceIsA406StandardProblemWithAStableCode() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(get("/employees").accept(MediaType.APPLICATION_XML)).andReturn().getResponse();
    String body = response.getContentAsString();

    SoftAssertions softly = new SoftAssertions();
    softly.assertThat(response.getStatus()).as("status").isEqualTo(406);
    softly
        .assertThat(response.getContentType())
        .as("Content-Type do erro")
        .isNotNull()
        .startsWith("application/problem+json");
    softly.assertThat(body).as("corpo do erro 406 (RFC 9457)").startsWith("{");
    if (body.startsWith("{")) {
      Map<String, Object> problem = JsonPath.read(body, "$");
      softly.assertThat(problem.get("code")).as("code estável (RN-12)").isNotNull();
      softly
          .assertThat(String.valueOf(problem.get("type")))
          .as("type derivado do catálogo")
          .startsWith(TYPE_BASE);
      softly.assertThat(problem.get("instance")).as("instance").isEqualTo("/employees");
      softly
          .assertThat(problem.get("correlationId"))
          .as("correlationId igual ao cabeçalho da resposta")
          .isEqualTo(response.getHeader("X-Correlation-ID"));
    }
    softly.assertAll();
  }

  @Test
  void contentNegotiationStillServesJsonWhenItIsAcceptableAmongOthers() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(get("/employees").header("Accept", "application/xml, application/json;q=0.5"))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentType()).startsWith("application/json");
  }

  @Test
  void malformedRequestBodiesNeverBecomeServerErrorsAndAlwaysCarryAStableCode() throws Exception {
    Map<String, String> bodies = new LinkedHashMap<>();
    bodies.put("corpo vazio", "");
    bodies.put("JSON null", "null");
    bodies.put("array no lugar de objeto", "[]");
    bodies.put("string no lugar de objeto", "\"texto\"");
    bodies.put("número no lugar de objeto", "42");
    bodies.put("JSON truncado", "{\"name\":");
    bodies.put("nome como objeto", "{\"name\":{\"a\":1},\"email\":\"x@example.test\"}");
    bodies.put("departmentId numérico", "{\"name\":\"Ana\",\"departmentId\":123}");

    List<String> failures = new ArrayList<>();
    for (Map.Entry<String, String> entry : bodies.entrySet()) {
      MockHttpServletResponse response =
          mvc.perform(
                  post("/employees")
                      .contentType(MediaType.APPLICATION_JSON)
                      .content(entry.getValue()))
              .andReturn()
              .getResponse();
      String body = response.getContentAsString();
      Map<String, Object> problem = body.startsWith("{") ? JsonPath.read(body, "$") : Map.of();
      String code = String.valueOf(problem.get("code"));
      boolean ok =
          response.getStatus() == 400
              && response.getContentType() != null
              && response.getContentType().startsWith("application/problem+json")
              && Set.of("MALFORMED_REQUEST", "VALIDATION_ERROR").contains(code);
      if (!ok) {
        failures.add(
            "%s → %d %s code=%s"
                .formatted(entry.getKey(), response.getStatus(), response.getContentType(), code));
      }
    }

    assertThat(failures).as("corpos que não viraram 400 problem+json com code estável").isEmpty();
  }
}
