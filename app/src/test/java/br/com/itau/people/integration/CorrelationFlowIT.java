package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.spi.ILoggingEvent;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Rastreabilidade ponta a ponta (ADR-0019) contra PostgreSQL e Kafka <b>reais</b>: o {@code
 * X-Correlation-ID} de uma requisição HTTP chega ao outbox, ao header {@code correlation-id} da
 * mensagem Kafka e aos logs do relay e do consumidor — sem alterar o envelope do evento e sem
 * confundir correlação com {@code eventId}. Prova também que nenhum log do fluxo contém dados de
 * pessoa (RN-11).
 */
@SpringBootTest(
    properties = {
      "people.outbox.relay.enabled=true",
      "people.outbox.relay.fixed-delay-ms=200",
      "people.messaging.kafka.topic=people.employee-events.v1.it-correlation",
      "people.messaging.kafka.consumer.group-id=it-correlation-group",
      "people.messaging.kafka.publish-timeout=6s",
      "spring.kafka.producer.properties.max.block.ms=2000",
      "spring.kafka.producer.properties.request.timeout.ms=2000",
      "spring.kafka.producer.properties.delivery.timeout.ms=4000"
    })
@AutoConfigureMockMvc
class CorrelationFlowIT extends AbstractMessagingIT {

  private static final String TOPIC = "people.employee-events.v1.it-correlation";
  private static final String HEADER = "X-Correlation-ID";
  private static final String PERSON_NAME = "Ana Rastreada Silva (sintético)";
  private static final String PERSON_EMAIL = "ana.rastreada@example.test";

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;

  private UUID departmentId;
  private UUID positionId;

  @BeforeEach
  void prepare() {
    EmployeeFixtures.clean(jdbc);
    departmentId = EmployeeFixtures.department(jdbc, "RH Rastreio", "TRC001");
    positionId = EmployeeFixtures.position(jdbc, "Analista Rastreio", "PLENO");
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
  }

  private UUID hire(String correlationId) throws Exception {
    String response =
        mvc.perform(
                post("/employees")
                    .header(HEADER, correlationId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        ("{\"name\":\"%s\",\"email\":\"%s\",\"departmentId\":\"%s\","
                                + "\"positionId\":\"%s\"}")
                            .formatted(PERSON_NAME, PERSON_EMAIL, departmentId, positionId)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return UUID.fromString(JsonPath.read(response, "$.id"));
  }

  private UUID outboxEventId(UUID employeeId, String eventType) {
    return jdbc.sql("select id from outbox_events where aggregate_id = :id and event_type = :type")
        .param("id", employeeId)
        .param("type", eventType)
        .query(UUID.class)
        .single();
  }

  private long historyRows(UUID eventId) {
    return jdbc.sql("select count(*) from employee_events where event_id = :id")
        .param("id", eventId)
        .query(Long.class)
        .single();
  }

  private static ILoggingEvent only(LogCapture logs, String message) {
    List<ILoggingEvent> found = logs.withMessage(message);
    assertThat(found).as(message).hasSize(1);
    return found.get(0);
  }

  @Test
  void theCorrelationOfAnHttpRequestReachesTheKafkaMessageAndTheAsynchronousLogs()
      throws Exception {
    try (LogCapture logs = LogCapture.all()) {
      UUID employeeId = hire("flow-corr-1");
      UUID eventId = outboxEventId(employeeId, "EmployeeCreatedEvent");

      // 1) HTTP → outbox
      assertThat(
              jdbc.sql("select correlation_id from outbox_events where id = :id")
                  .param("id", eventId)
                  .query(String.class)
                  .single())
          .isEqualTo("flow-corr-1");

      // 2) relay → Kafka: o header da mensagem; o envelope não muda e eventId ≠ correlationId
      ConsumerRecord<String, String> published =
          KafkaTestContainer.awaitRecords(
                  TOPIC,
                  record ->
                      eventId.toString().equals(KafkaTestContainer.header(record, "event-id")),
                  1,
                  Duration.ofSeconds(45))
              .get(0);
      assertThat(KafkaTestContainer.header(published, "correlation-id")).isEqualTo("flow-corr-1");
      assertThat(KafkaTestContainer.header(published, "event-id")).isEqualTo(eventId.toString());
      assertThat(published.value())
          .as("o contrato do evento não ganha campo de correlação")
          .doesNotContain("flow-corr-1")
          .doesNotContain("correlationId");

      // 3) Kafka → consumidor: histórico gravado e logs de cada etapa com a mesma correlação
      await().untilAsserted(() -> assertThat(historyRows(eventId)).isEqualTo(1L));
      await()
          .untilAsserted(() -> {
            assertThat(logs.withMessage("outbox.relay.published eventId=" + eventId)).hasSize(1);
            assertThat(logs.withMessage("event.recorded eventId=" + eventId)).hasSize(1);
          });

      assertThat(only(logs, "usecase.completed useCase=CreateEmployee").getMDCPropertyMap())
          .containsEntry("correlationId", "flow-corr-1");
      assertThat(only(logs, "outbox.relay.published eventId=" + eventId).getMDCPropertyMap())
          .containsEntry("correlationId", "flow-corr-1");
      assertThat(only(logs, "event.recorded eventId=" + eventId).getMDCPropertyMap())
          .containsEntry("correlationId", "flow-corr-1");
      assertThat(eventId.toString()).isNotEqualTo("flow-corr-1");
    }
  }

  @Test
  void eachRequestKeepsItsOwnCorrelationThroughTheWholeFlow() throws Exception {
    try (LogCapture logs = LogCapture.all()) {
      UUID employeeId = hire("flow-corr-A");
      mvc.perform(delete("/employees/" + employeeId).header(HEADER, "flow-corr-B"))
          .andExpect(status().isNoContent());
      UUID created = outboxEventId(employeeId, "EmployeeCreatedEvent");
      UUID changed = outboxEventId(employeeId, "EmployeeStatusChangedEvent");

      await()
          .untilAsserted(() -> {
            assertThat(historyRows(created)).isEqualTo(1L);
            assertThat(historyRows(changed)).isEqualTo(1L);
            assertThat(logs.withMessage("event.recorded eventId=" + created)).hasSize(1);
            assertThat(logs.withMessage("event.recorded eventId=" + changed)).hasSize(1);
          });

      assertThat(only(logs, "event.recorded eventId=" + created).getMDCPropertyMap())
          .containsEntry("correlationId", "flow-corr-A");
      assertThat(only(logs, "event.recorded eventId=" + changed).getMDCPropertyMap())
          .containsEntry("correlationId", "flow-corr-B");
      assertThat(
              jdbc.sql("select correlation_id from outbox_events where id = :id")
                  .param("id", changed)
                  .query(String.class)
                  .single())
          .isEqualTo("flow-corr-B");
    }
  }

  @Test
  void noLogOfTheFlowContainsPersonalData() throws Exception {
    try (LogCapture logs = LogCapture.all()) {
      UUID employeeId = hire("flow-pii-1");
      UUID eventId = outboxEventId(employeeId, "EmployeeCreatedEvent");
      await()
          .untilAsserted(
              () -> assertThat(logs.withMessage("event.recorded eventId=" + eventId)).hasSize(1));

      assertThat(logs.events()).as("eventos de log capturados").isNotEmpty();
      for (ILoggingEvent event : logs.events()) {
        String everything =
            event.getFormattedMessage()
                + " "
                + event.getMDCPropertyMap()
                + " "
                + (event.getThrowableProxy() == null ? "" : event.getThrowableProxy().getMessage());
        assertThat(everything)
            .as("log de %s", event.getLoggerName())
            .doesNotContain(PERSON_NAME)
            .doesNotContain(PERSON_EMAIL)
            .doesNotContain("ana.rastreada");
      }
    }
  }
}
