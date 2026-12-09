package br.com.itau.people.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.employee.RecordEmployeeHistoryCommand;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

/** Unitário puro: a tradução do envelope externo (spec §7.2) para o comando do caso de uso. */
class EmployeeEventEnvelopeReaderTest {

  private static final UUID EVENT_ID = UUID.fromString("00000000-0000-4000-8000-0000000000e1");
  private static final UUID EMPLOYEE_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a1");

  private final EmployeeEventEnvelopeReader reader =
      new EmployeeEventEnvelopeReader(new ObjectMapper());

  private static String validEnvelope() {
    return """
    {"eventId":"%s","eventType":"EmployeeCreatedEvent","schemaVersion":1,
     "occurredAt":"2026-12-09T22:10:00Z","aggregateType":"Employee","aggregateId":"%s",
     "payload":{"employeeId":"%s","status":"ACTIVE"}}
    """
        .formatted(EVENT_ID, EMPLOYEE_ID, EMPLOYEE_ID);
  }

  @Test
  void readsAValidEnvelopeIntoTheCommand() {
    RecordEmployeeHistoryCommand command = reader.read(validEnvelope());

    assertThat(command.eventId()).isEqualTo(EVENT_ID);
    assertThat(command.eventType()).isEqualTo("EmployeeCreatedEvent");
    assertThat(command.schemaVersion()).isEqualTo(1);
    assertThat(command.employeeId()).isEqualTo(EMPLOYEE_ID);
    assertThat(command.occurredAt()).isEqualTo(Instant.parse("2026-12-09T22:10:00Z"));
    assertThat(command.payload())
        .isEqualTo("{\"employeeId\":\"" + EMPLOYEE_ID + "\",\"status\":\"ACTIVE\"}");
  }

  @Test
  void ignoresUnknownFieldsForCompatibleEvolution() {
    String json =
        validEnvelope()
            .replace("EmployeeCreatedEvent", "EmployeeStatusChangedEvent")
            .replace("\"payload\":{", "\"newOptionalField\":\"x\",\"payload\":{");

    RecordEmployeeHistoryCommand command = reader.read(json);

    assertThat(command.eventType()).isEqualTo("EmployeeStatusChangedEvent");
  }

  @Test
  void leavesTheDecisionOnUnknownTypesAndVersionsToTheUseCase() {
    RecordEmployeeHistoryCommand command =
        reader.read(
            validEnvelope()
                .replace("EmployeeCreatedEvent", "OtherEvent")
                .replace("\"schemaVersion\":1", "\"schemaVersion\":7"));

    assertThat(command.eventType()).isEqualTo("OtherEvent");
    assertThat(command.schemaVersion()).isEqualTo(7);
  }

  @Test
  void rejectsMessagesThatAreNotAValidEnvelope() {
    String[] invalid = {
      null,
      "",
      "não é json",
      "[]",
      "\"texto\"",
      "{}",
      validEnvelope().replace(EVENT_ID.toString(), "não-é-uuid"),
      validEnvelope().replace("2026-12-09T22:10:00Z", "ontem"),
      validEnvelope().replace("\"schemaVersion\":1", "\"schemaVersion\":\"1\""),
      validEnvelope().replace("\"eventType\":\"EmployeeCreatedEvent\",", ""),
      validEnvelope().replace("\"payload\":{", "\"semPayload\":{"),
    };

    for (String json : invalid) {
      assertThatThrownBy(() -> reader.read(json))
          .as("mensagem inválida: %s", json)
          .isInstanceOf(MalformedEventException.class);
    }
  }

  @Test
  void theErrorMessageNeverEchoesTheMessageBody() {
    String body = "{\"eventId\":\"nome=Fulano de Tal\"}";

    assertThatThrownBy(() -> reader.read(body))
        .isInstanceOf(MalformedEventException.class)
        .hasMessageNotContaining("Fulano");
  }
}
