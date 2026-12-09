package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.com.itau.people.application.employee.CreateEmployeeCommand;
import br.com.itau.people.application.employee.EmployeeView;
import br.com.itau.people.application.employee.usecase.CreateEmployee;
import br.com.itau.people.application.employee.usecase.DeactivateEmployee;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Fluxo completo e <b>real</b> (ADR-0006/0007/0008): caso de uso → Outbox (PostgreSQL) → relay →
 * Kafka → consumidor → {@code employee_events} (PostgreSQL). Nada é simulado: relay agendado de
 * verdade, broker e banco do Testcontainers. Prova também o comportamento sob falha: reenvio de uma
 * mensagem já publicada (queda entre publicar e marcar {@code PUBLISHED}) e broker indisponível
 * seguido de recuperação, sem que a API do colaborador seja afetada.
 */
@SpringBootTest(
    properties = {
      "people.outbox.relay.enabled=true",
      "people.outbox.relay.fixed-delay-ms=200",
      "people.messaging.kafka.topic=people.employee-events.v1.it-flow",
      "people.messaging.kafka.consumer.group-id=it-flow-group",
      "people.messaging.kafka.publish-timeout=6s",
      "people.messaging.kafka.consumer.retry.max-retries=2",
      "people.messaging.kafka.consumer.retry.initial-interval=100ms",
      "people.messaging.kafka.consumer.retry.max-interval=300ms",
      "spring.kafka.producer.properties.max.block.ms=2000",
      "spring.kafka.producer.properties.request.timeout.ms=2000",
      "spring.kafka.producer.properties.delivery.timeout.ms=4000"
    })
@ExtendWith(OutputCaptureExtension.class)
class OutboxToKafkaFlowIT extends AbstractMessagingIT {

  private static final String TOPIC = "people.employee-events.v1.it-flow";

  @Autowired CreateEmployee createEmployee;
  @Autowired DeactivateEmployee deactivateEmployee;
  @Autowired JdbcClient jdbc;

  private UUID departmentId;
  private UUID positionId;

  @BeforeEach
  void prepare() {
    EmployeeFixtures.clean(jdbc);
    departmentId = EmployeeFixtures.department(jdbc, "RH Fluxo", "FLW001");
    positionId = EmployeeFixtures.position(jdbc, "Analista Fluxo", "PLENO");
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
  }

  private EmployeeView hire(String email) {
    return createEmployee.execute(
        new CreateEmployeeCommand("Ana Fluxo (sintético)", email, departmentId, positionId));
  }

  private UUID outboxEventId(UUID employeeId, String eventType) {
    return jdbc.sql("select id from outbox_events where aggregate_id = :id and event_type = :type")
        .param("id", employeeId)
        .param("type", eventType)
        .query(UUID.class)
        .single();
  }

  private String outboxStatus(UUID eventId) {
    return jdbc.sql("select status from outbox_events where id = :id")
        .param("id", eventId)
        .query(String.class)
        .single();
  }

  private long historyRows(UUID eventId) {
    return jdbc.sql("select count(*) from employee_events where event_id = :id")
        .param("id", eventId)
        .query(Long.class)
        .single();
  }

  private static List<ConsumerRecord<String, String>> kafkaRecords(UUID eventId, int count) {
    return KafkaTestContainer.awaitRecords(
        TOPIC,
        record -> eventId.toString().equals(KafkaTestContainer.header(record, "event-id")),
        count,
        Duration.ofSeconds(45));
  }

  @Test
  void anEmployeeCreatedEventTravelsFromTheOutboxThroughKafkaToTheHistory() {
    EmployeeView employee = hire("ana.fluxo@example.test");
    UUID eventId = outboxEventId(employee.id(), "EmployeeCreatedEvent");

    await().untilAsserted(() -> assertThat(outboxStatus(eventId)).isEqualTo("PUBLISHED"));
    await().untilAsserted(() -> assertThat(historyRows(eventId)).isEqualTo(1L));

    assertThat(
            jdbc.sql("select employee_id from employee_events where event_id = :id")
                .param("id", eventId)
                .query(UUID.class)
                .single())
        .isEqualTo(employee.id());
    assertThat(
            jdbc.sql("select event_type from employee_events where event_id = :id")
                .param("id", eventId)
                .query(String.class)
                .single())
        .isEqualTo("EmployeeCreatedEvent");

    ConsumerRecord<String, String> published = kafkaRecords(eventId, 1).get(0);
    assertThat(published.key()).isEqualTo(employee.id().toString());
    assertThat(KafkaTestContainer.header(published, "event-type"))
        .isEqualTo("EmployeeCreatedEvent");
    assertThat(published.value())
        .as("RN-11: o evento não carrega nome nem e-mail")
        .doesNotContain("Ana")
        .doesNotContain("@example.test");
  }

  @Test
  void deactivatingAnEmployeeAddsAStatusChangedEntryAfterTheCreatedOne() {
    EmployeeView employee = hire("bia.fluxo@example.test");
    UUID createdEvent = outboxEventId(employee.id(), "EmployeeCreatedEvent");
    await().untilAsserted(() -> assertThat(historyRows(createdEvent)).isEqualTo(1L));

    deactivateEmployee.execute(employee.id());

    UUID changedEvent = outboxEventId(employee.id(), "EmployeeStatusChangedEvent");
    await().untilAsserted(() -> assertThat(historyRows(changedEvent)).isEqualTo(1L));
    assertThat(
            jdbc.sql(
                    "select event_type from employee_events where employee_id = :id "
                        + "order by occurred_at")
                .param("id", employee.id())
                .query(String.class)
                .list())
        .containsExactly("EmployeeCreatedEvent", "EmployeeStatusChangedEvent");
  }

  @Test
  void aMessageRepublishedAfterACrashIsDeliveredTwiceButRecordedOnce(CapturedOutput output) {
    EmployeeView employee = hire("caio.fluxo@example.test");
    UUID eventId = outboxEventId(employee.id(), "EmployeeCreatedEvent");
    await().untilAsserted(() -> assertThat(historyRows(eventId)).isEqualTo(1L));
    await().untilAsserted(() -> assertThat(outboxStatus(eventId)).isEqualTo("PUBLISHED"));

    // Simula a queda depois de publicar e antes de marcar PUBLISHED: a linha volta a PENDING.
    jdbc.sql("update outbox_events set status = 'PENDING', published_at = null where id = :id")
        .param("id", eventId)
        .update();

    await().untilAsserted(() -> assertThat(outboxStatus(eventId)).isEqualTo("PUBLISHED"));
    assertThat(kafkaRecords(eventId, 2)).hasSize(2);
    await()
        .untilAsserted(() ->
            assertThat(output.getAll()).contains("event.duplicate_ignored eventId=" + eventId));
    assertThat(historyRows(eventId)).isEqualTo(1L);
  }

  @Test
  void whileTheBrokerIsDownTheApiKeepsWorkingAndTheEventIsDeliveredAfterItRecovers() {
    KafkaTestContainer.pause();
    EmployeeView employee;
    UUID eventId;
    try {
      employee = hire("davi.fluxo@example.test"); // a API não depende do broker (ADR-0006)
      eventId = outboxEventId(employee.id(), "EmployeeCreatedEvent");

      // O relay tenta, percebe a indisponibilidade e registra — sem gastar tentativas.
      await()
          .untilAsserted(() ->
              assertThat(
                      jdbc.sql("select last_error from outbox_events where id = :id")
                          .param("id", eventId)
                          .query(String.class)
                          .optional())
                  .hasValueSatisfying(error -> assertThat(error).isNotBlank()));
      assertThat(outboxStatus(eventId)).isEqualTo("PENDING");
      assertThat(
              jdbc.sql("select attempts from outbox_events where id = :id")
                  .param("id", eventId)
                  .query(Integer.class)
                  .single())
          .isZero();
      assertThat(historyRows(eventId)).isZero();
    } finally {
      KafkaTestContainer.unpause();
    }

    UUID recovered = eventId;
    await().untilAsserted(() -> assertThat(outboxStatus(recovered)).isEqualTo("PUBLISHED"));
    await().untilAsserted(() -> assertThat(historyRows(recovered)).isEqualTo(1L));
  }
}
