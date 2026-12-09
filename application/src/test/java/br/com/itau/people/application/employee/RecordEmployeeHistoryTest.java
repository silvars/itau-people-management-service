package br.com.itau.people.application.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.employee.usecase.RecordEmployeeHistory;
import br.com.itau.people.application.shared.IdGenerator;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecordEmployeeHistoryTest {

  private static final UUID ENTRY_ID = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
  private static final UUID EVENT_ID = UUID.fromString("00000000-0000-4000-8000-0000000000e1");
  private static final UUID EMPLOYEE_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
  private static final Instant OCCURRED_AT = Instant.parse("2026-12-09T15:00:00Z");
  private static final Instant NOW = Instant.parse("2026-12-09T15:00:01.123456789Z");
  private static final String PAYLOAD = "{\"employeeId\":\"" + EMPLOYEE_ID + "\"}";

  private final InMemoryEmployeeHistoryRepository history = new InMemoryEmployeeHistoryRepository();
  private final IdGenerator ids = () -> ENTRY_ID;
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final RecordEmployeeHistory useCase = new RecordEmployeeHistory(history, ids, clock);

  private RecordEmployeeHistoryCommand command(String eventType, int schemaVersion) {
    return new RecordEmployeeHistoryCommand(
        EVENT_ID, eventType, schemaVersion, EMPLOYEE_ID, OCCURRED_AT, PAYLOAD);
  }

  @Test
  void recordsAnEmployeeCreatedEvent() {
    HistoryRecordResult result = useCase.execute(command("EmployeeCreatedEvent", 1));

    assertThat(result).isEqualTo(HistoryRecordResult.RECORDED);
    assertThat(history.entries)
        .containsExactly(
            new EmployeeHistoryEntry(
                ENTRY_ID,
                EVENT_ID,
                EMPLOYEE_ID,
                "EmployeeCreatedEvent",
                1,
                PAYLOAD,
                OCCURRED_AT,
                Instant.parse("2026-12-09T15:00:01.123456Z")));
  }

  @Test
  void recordsAnEmployeeStatusChangedEvent() {
    HistoryRecordResult result = useCase.execute(command("EmployeeStatusChangedEvent", 1));

    assertThat(result).isEqualTo(HistoryRecordResult.RECORDED);
    assertThat(history.entries).hasSize(1);
    assertThat(history.entries.get(0).eventType()).isEqualTo("EmployeeStatusChangedEvent");
  }

  @Test
  void aRedeliveredEventIsIgnoredWithoutASecondEntry() {
    useCase.execute(command("EmployeeCreatedEvent", 1));

    HistoryRecordResult second = useCase.execute(command("EmployeeCreatedEvent", 1));

    assertThat(second).isEqualTo(HistoryRecordResult.DUPLICATE_IGNORED);
    assertThat(history.entries).hasSize(1);
  }

  @Test
  void anUnknownEventTypeIsRejectedAndNothingIsRecorded() {
    assertThatThrownBy(() -> useCase.execute(command("EmployeeTeleportedEvent", 1)))
        .isInstanceOf(UnsupportedEventException.class)
        .hasMessageContaining("EmployeeTeleportedEvent");
    assertThat(history.entries).isEmpty();
  }

  @Test
  void anUnsupportedSchemaVersionIsRejectedAndNothingIsRecorded() {
    assertThatThrownBy(() -> useCase.execute(command("EmployeeCreatedEvent", 2)))
        .isInstanceOf(UnsupportedEventException.class)
        .hasMessageContaining("schemaVersion=2");
    assertThat(history.entries).isEmpty();
  }

  @Test
  void aFailureWritingTheHistoryPropagatesSoTheMessageIsRetried() {
    EmployeeHistoryRepository failing =
        entry -> {
          throw new IllegalStateException("banco indisponível (teste)");
        };
    RecordEmployeeHistory failingUseCase = new RecordEmployeeHistory(failing, ids, clock);

    assertThatThrownBy(() -> failingUseCase.execute(command("EmployeeCreatedEvent", 1)))
        .isInstanceOf(IllegalStateException.class);
  }
}
