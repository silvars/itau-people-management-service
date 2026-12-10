package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Smoke do modo `local` (H2, sem Docker). Prova que o modo de demonstração sobe, migra, carrega o
 * seed sintético e expõe a API e o Swagger. NÃO prova concorrência, Outbox nem Kafka (ADR-0016).
 */
@SpringBootTest(properties = "info.probe.synthetic=valor-sintetico-de-teste")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class LocalModeSmokeTest {

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;

  private String create(String path, String json) throws Exception {
    String body =
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return JsonPath.read(body, "$.id");
  }

  private long historyRows(String employeeId) {
    return jdbc.sql("select count(*) from employee_events where employee_id = :id")
        .param("id", UUID.fromString(employeeId))
        .query(Long.class)
        .single();
  }

  /**
   * Adaptador em processo (perfil {@code inprocess}, ativado pelo grupo do perfil {@code local}):
   * criar e inativar um colaborador chega ao histórico sem broker. Só prova que a demonstração
   * local funciona — NÃO conta como evidência de entrega confiável, idempotência ou DLT (ADR-0007).
   */
  @Test
  void theInProcessTransportDeliversEmployeeEventsToTheHistory() throws Exception {
    String departmentId =
        create(
            "/departments",
            "{\"name\":\"Departamento Evento Local\",\"costCenterCode\":\"EVL01\"}");
    String positionId =
        create("/positions", "{\"title\":\"Analista Evento Local\",\"level\":\"PLENO\"}");
    String employeeId =
        create(
            "/employees",
            "{\"name\":\"Ana Local (sintético)\",\"email\":\"ana.local@example.test\","
                + "\"departmentId\":\"%s\",\"positionId\":\"%s\"}"
                    .formatted(departmentId, positionId));

    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(() -> assertThat(historyRows(employeeId)).isEqualTo(1L));

    mvc.perform(delete("/employees/" + employeeId)).andExpect(status().isNoContent());

    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(() -> assertThat(historyRows(employeeId)).isEqualTo(2L));
  }

  @Test
  void healthIsUpAndModeIsAnnouncedAsDemoOnly() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
    mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
    mvc.perform(get("/actuator/health/readiness"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.components.db.status").value("UP"));
    mvc.perform(get("/actuator/info"))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.people.mode").value(org.hamcrest.Matchers.containsString("NÃO prova")));
  }

  /**
   * Correlação no transporte em processo (ADR-0019): o relay entrega o identificador junto do
   * envelope à thread assíncrona do consumidor, cujo MDC é aberto e fechado a cada mensagem.
   */
  @Test
  void theInProcessTransportKeepsTheCorrelationOfTheRequest() throws Exception {
    try (LogCapture logs =
        LogCapture.of("br.com.itau.people.infrastructure.messaging.EmployeeEventConsumer")) {
      String departmentId =
          create(
              "/departments",
              "{\"name\":\"Departamento Correlação Local\",\"costCenterCode\":\"CRL01\"}");
      String positionId =
          create("/positions", "{\"title\":\"Analista Correlação Local\",\"level\":\"PLENO\"}");
      mvc.perform(
              post("/employees")
                  .header("X-Correlation-ID", "local-corr-1")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      ("{\"name\":\"Bia Local (sintético)\",\"email\":\"bia.local@example.test\","
                              + "\"departmentId\":\"%s\",\"positionId\":\"%s\"}")
                          .formatted(departmentId, positionId)))
          .andExpect(status().isCreated());

      await()
          .atMost(Duration.ofSeconds(30))
          .untilAsserted(() ->
              assertThat(logs.withMessage("event.recorded"))
                  .anySatisfy(event ->
                      assertThat(event.getMDCPropertyMap())
                          .containsEntry("correlationId", "local-corr-1")));
    }
  }

  /** Só o modo é publicado: nenhuma outra propriedade `info.*` (nem variável `INFO_*`) vaza. */
  @Test
  void infoEndpointPublishesOnlyTheExecutionMode() throws Exception {
    mvc.perform(get("/actuator/info"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.probe").doesNotExist())
        .andExpect(jsonPath("$.people.mode").exists());
  }

  @Test
  void migrationsRanAndSyntheticSeedIsLoaded() throws Exception {
    mvc.perform(
            post("/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"recursos humanos\",\"costCenterCode\":\"ZZ9999\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DEPARTMENT_NAME_ALREADY_REGISTERED"));
  }

  @Test
  void aNewDepartmentCanBeCreatedOnH2() throws Exception {
    mvc.perform(
            post("/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Auditoria Interna\",\"costCenterCode\":\"aud01\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.costCenterCode").value("AUD01"));
  }

  @Test
  void swaggerUiAndOpenApiDocumentAreAvailable() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.paths['/departments']").exists())
        .andExpect(jsonPath("$.info.title").value("People Management Service"));
    mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
  }
}
