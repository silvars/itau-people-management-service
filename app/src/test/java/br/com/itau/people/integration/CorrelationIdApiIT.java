package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.itau.people.application.shared.CorrelationId;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Correlação na borda HTTP (ADR-0019): recebida quando válida, gerada quando não, devolvida na
 * resposta (inclusive nos erros), presente nos logs dos casos de uso, gravada no outbox e sempre
 * removida do MDC ao fim da requisição. O trecho assíncrono (relay, Kafka, consumidor) está em
 * {@code CorrelationFlowIT}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CorrelationIdApiIT extends AbstractPostgresIT {

  private static final String HEADER = "X-Correlation-ID";
  private static final String USE_CASE_LOGGER =
      "br.com.itau.people.infrastructure.logging.UseCaseLoggingInterceptor";

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;

  @BeforeEach
  void clean() {
    EmployeeFixtures.clean(jdbc);
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
    MDC.clear();
  }

  private String correlationOf(MvcResult result) {
    return result.getResponse().getHeader(HEADER);
  }

  @Test
  void generatesAUuidWhenTheHeaderIsAbsent() throws Exception {
    MvcResult result = mvc.perform(get("/employees")).andExpect(status().isOk()).andReturn();

    String generated = correlationOf(result);
    assertThat(generated).isNotBlank();
    assertThat(UUID.fromString(generated)).isNotNull();
  }

  @Test
  void echoesAValidClientValue() throws Exception {
    MvcResult result =
        mvc.perform(get("/employees").header(HEADER, "client-req.123:abc"))
            .andExpect(status().isOk())
            .andReturn();

    assertThat(correlationOf(result)).isEqualTo("client-req.123:abc");
  }

  @Test
  void replacesAnInvalidClientValueInsteadOfRejectingTheRequest() throws Exception {
    String tooLong = "a".repeat(CorrelationId.MAX_LENGTH + 1);

    for (String invalid : new String[] {"has spaces", "ação", "a/b", tooLong, " "}) {
      MvcResult result =
          mvc.perform(get("/employees").header(HEADER, invalid))
              .andExpect(status().isOk())
              .andReturn();

      String replaced = correlationOf(result);
      assertThat(replaced).isNotEqualTo(invalid);
      assertThat(UUID.fromString(replaced)).isNotNull();
    }
  }

  @Test
  void theSameValueIsInTheErrorBodyAndTheResponseHeader() throws Exception {
    MvcResult validation =
        mvc.perform(
                post("/departments")
                    .header(HEADER, "err-validation-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.correlationId").value("err-validation-1"))
            .andReturn();
    assertThat(correlationOf(validation)).isEqualTo("err-validation-1");

    MvcResult unknownRoute =
        mvc.perform(get("/does-not-exist").header(HEADER, "err-404-1"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.correlationId").value("err-404-1"))
            .andReturn();
    assertThat(correlationOf(unknownRoute)).isEqualTo("err-404-1");

    String generated =
        JsonPath.read(
            mvc.perform(get("/does-not-exist")).andReturn().getResponse().getContentAsString(),
            "$.correlationId");
    assertThat(UUID.fromString(generated)).isNotNull();
  }

  @Test
  void requestsDoNotLeakTheirCorrelationIntoTheNextOneOrTheThread() throws Exception {
    mvc.perform(get("/employees").header(HEADER, "first-request")).andExpect(status().isOk());
    assertThat(MDC.get(CorrelationId.MDC_KEY)).as("MDC após a 1ª requisição").isNull();

    MvcResult second = mvc.perform(get("/employees")).andExpect(status().isOk()).andReturn();

    assertThat(correlationOf(second)).isNotEqualTo("first-request");
    assertThat(MDC.get(CorrelationId.MDC_KEY)).as("MDC após a 2ª requisição").isNull();
  }

  @Test
  void aFailingRequestAlsoClearsTheMdc() throws Exception {
    mvc.perform(get("/does-not-exist").header(HEADER, "will-fail"))
        .andExpect(status().isNotFound());

    assertThat(MDC.get(CorrelationId.MDC_KEY)).isNull();
  }

  @Test
  void useCaseLogsCarryTheRequestCorrelation() throws Exception {
    try (LogCapture logs = LogCapture.of(USE_CASE_LOGGER)) {
      mvc.perform(
              post("/departments")
                  .header(HEADER, "log-corr-1")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"name\":\"Logística Correlação\",\"costCenterCode\":\"LOG001\"}"))
          .andExpect(status().isCreated());
      mvc.perform(
              post("/departments")
                  .header(HEADER, "log-corr-2")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"name\":\"Logística Correlação\",\"costCenterCode\":\"LOG002\"}"))
          .andExpect(status().isConflict());

      var completed = logs.withMessage("usecase.completed useCase=CreateDepartment");
      var rejected = logs.withMessage("usecase.rejected useCase=CreateDepartment");
      assertThat(completed).hasSize(1);
      assertThat(completed.get(0).getMDCPropertyMap()).containsEntry("correlationId", "log-corr-1");
      assertThat(rejected).hasSize(1);
      assertThat(rejected.get(0).getMDCPropertyMap()).containsEntry("correlationId", "log-corr-2");
    }
  }

  @Test
  void theOutboxRowKeepsTheCorrelationOfTheRequestThatCreatedTheEvent() throws Exception {
    UUID departmentId = EmployeeFixtures.department(jdbc, "RH Correlação", "COR001");
    UUID positionId = EmployeeFixtures.position(jdbc, "Analista Correlação", "PLENO");

    String response =
        mvc.perform(
                post("/employees")
                    .header(HEADER, "outbox-corr-1")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"name\":\"Ana Correlação"
                            + " (sintético)\",\"email\":\"ana.corr@example.test\","
                            + "\"departmentId\":\"%s\",\"positionId\":\"%s\"}"
                                .formatted(departmentId, positionId)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    UUID employeeId = UUID.fromString(JsonPath.read(response, "$.id"));

    assertThat(
            jdbc.sql("select correlation_id from outbox_events where aggregate_id = :id")
                .param("id", employeeId)
                .query(String.class)
                .single())
        .isEqualTo("outbox-corr-1");
  }
}
