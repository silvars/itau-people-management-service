package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Fase 5, etapa 5.1 (gap B2): hoje o corpo JSON não tem limite explícito; os limites de campo (nome
 * ≤ 120, título e nome de departamento ≤ 100) só são verificados <b>depois</b> de o corpo inteiro
 * ser lido e desserializado, então um corpo de megabytes ocupa memória antes de ser recusado.
 *
 * <p>Comportamento esperado (proposta para a etapa 5.2, a confirmar pelo autor): existe um limite
 * de tamanho do corpo, entre 8 KiB e cerca de 1 MiB (todo corpo legítimo cabe em poucos KiB), e um
 * corpo acima dele é recusado com <b>413</b> em {@code application/problem+json} com {@code code}
 * estável, sem eco do conteúdo e sem gravar nada. Abaixo do limite o fluxo normal segue: um corpo
 * de 8 KiB com nome longo demais continua sendo um 400 de validação, não um 413 (impede que o
 * limite escolhido seja pequeno demais).
 *
 * <p>Limite do teste: usa MockMvc (a pilha do Spring MVC e os filtros da aplicação), não o Tomcat;
 * um limite imposto só no conector do servidor não seria visto aqui.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RequestBodyLimitIT extends AbstractPostgresIT {

  private static final int OVERSIZED_CHARS = 1_100_000;
  private static final int EIGHT_KIB = 8 * 1024;

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;

  private UUID departmentId;
  private UUID positionId;

  @BeforeEach
  void prepare() {
    EmployeeFixtures.clean(jdbc);
    departmentId = EmployeeFixtures.department(jdbc, "Recursos Humanos", "RH001");
    positionId = EmployeeFixtures.position(jdbc, "Analista de Pessoas", "PLENO");
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
  }

  @Test
  void aBodyOfAboutOneMegabyteIsRejectedWith413AndNothingIsWritten() throws Exception {
    String huge = "a".repeat(OVERSIZED_CHARS);
    Map<String, String> requests = new LinkedHashMap<>();
    requests.put("/employees", employeeJson(huge));
    requests.put("/departments", "{\"name\":\"%s\",\"costCenterCode\":\"RH002\"}".formatted(huge));
    requests.put("/positions", "{\"title\":\"%s\",\"level\":\"PLENO\"}".formatted(huge));

    List<String> failures = new ArrayList<>();
    for (Map.Entry<String, String> request : requests.entrySet()) {
      MockHttpServletResponse response =
          mvc.perform(
                  post(request.getKey())
                      .contentType(MediaType.APPLICATION_JSON)
                      .content(request.getValue()))
              .andReturn()
              .getResponse();
      String body = response.getContentAsString();
      Object code = null;
      if (body.startsWith("{") && body.length() < 10_000) {
        Map<String, Object> problem = JsonPath.read(body, "$");
        code = problem.get("code");
      }
      boolean ok =
          response.getStatus() == 413
              && response.getContentType() != null
              && response.getContentType().startsWith("application/problem+json")
              && code != null
              && !body.contains("aaaaaaaaaa");
      if (!ok) {
        failures.add(
            "POST %s → %d %s code=%s (tamanho da resposta: %d)"
                .formatted(
                    request.getKey(),
                    response.getStatus(),
                    response.getContentType(),
                    code,
                    body.length()));
      }
    }

    SoftAssertions softly = new SoftAssertions();
    softly
        .assertThat(failures)
        .as("corpos de ~1 MiB que não foram recusados com 413 problem+json sem eco")
        .isEmpty();
    softly.assertThat(count("employees")).as("colaboradores gravados").isZero();
    softly.assertThat(count("departments")).as("departamentos (só o do teste)").isEqualTo(1L);
    softly.assertThat(count("positions")).as("cargos (só o do teste)").isEqualTo(1L);
    softly.assertAll();
  }

  @Test
  void aBodyOfEightKilobytesIsStillValidatedNormallyAsA400NotCutByTheLimit() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                post("/employees")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(employeeJson("a".repeat(EIGHT_KIB))))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).as("corpo de 8 KiB").isEqualTo(400);
    assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code"))
        .isEqualTo("VALIDATION_ERROR");
  }

  private String employeeJson(String name) {
    return ("{\"name\":\"%s\",\"email\":\"limite@example.test\","
            + "\"departmentId\":\"%s\",\"positionId\":\"%s\"}")
        .formatted(name, departmentId, positionId);
  }

  private long count(String table) {
    return jdbc.sql("select count(*) from " + table).query(Long.class).single();
  }
}
