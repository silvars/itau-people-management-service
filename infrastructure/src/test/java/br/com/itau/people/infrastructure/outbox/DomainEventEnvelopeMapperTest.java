package br.com.itau.people.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.employee.EmployeeCreatedEvent;
import br.com.itau.people.domain.employee.EmployeeId;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.employee.EmployeeStatusChangedEvent;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.shared.DomainEvent;
import br.com.itau.people.infrastructure.outbox.DomainEventEnvelopeMapper.MappedEvent;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

/**
 * Unitário puro (sem Spring/banco): agora possível porque {@code infrastructure/pom.xml} passou a
 * declarar {@code junit-jupiter}/{@code assertj-core} nesta fatia (resolve o achado P3 do baseline
 * experimental 4.3, que tinha colocado este tipo de teste em {@code app/src/test} por falta dessas
 * dependências aqui).
 */
class DomainEventEnvelopeMapperTest {

  private static final UUID EVENT_ID = UUID.randomUUID();
  private static final UUID EMPLOYEE_ID = UUID.randomUUID();
  private static final UUID DEPARTMENT_ID = UUID.randomUUID();
  private static final UUID POSITION_ID = UUID.randomUUID();
  private static final Instant NOW = Instant.parse("2026-12-09T22:10:00Z");

  private final DomainEventEnvelopeMapper mapper =
      new DomainEventEnvelopeMapper(new ObjectMapper());

  @Test
  void mapsEmployeeCreatedEventToTheSpecPayloadShape() {
    EmployeeCreatedEvent event =
        new EmployeeCreatedEvent(
            EVENT_ID,
            NOW,
            new EmployeeId(EMPLOYEE_ID),
            new DepartmentId(DEPARTMENT_ID),
            new PositionId(POSITION_ID),
            EmployeeStatus.ACTIVE);

    MappedEvent mapped = mapper.toMappedEvent(event);

    assertThat(mapped.eventType()).isEqualTo("EmployeeCreatedEvent");
    assertThat(mapped.aggregateType()).isEqualTo("Employee");
    assertThat(mapped.aggregateId()).isEqualTo(EMPLOYEE_ID);
    assertThat(mapped.payloadJson())
        .contains("\"employeeId\":\"" + EMPLOYEE_ID + "\"")
        .contains("\"departmentId\":\"" + DEPARTMENT_ID + "\"")
        .contains("\"positionId\":\"" + POSITION_ID + "\"")
        .contains("\"status\":\"ACTIVE\"");
  }

  @Test
  void mapsEmployeeStatusChangedEventWithoutTheEmployeeCreatedFields() {
    EmployeeStatusChangedEvent event =
        new EmployeeStatusChangedEvent(
            EVENT_ID,
            NOW,
            new EmployeeId(EMPLOYEE_ID),
            EmployeeStatus.ACTIVE,
            EmployeeStatus.INACTIVE);

    MappedEvent mapped = mapper.toMappedEvent(event);

    assertThat(mapped.eventType()).isEqualTo("EmployeeStatusChangedEvent");
    assertThat(mapped.payloadJson())
        .contains("\"previousStatus\":\"ACTIVE\"")
        .contains("\"newStatus\":\"INACTIVE\"")
        .doesNotContain("departmentId")
        .doesNotContain("positionId");
  }

  @Test
  void payloadNeverContainsNameOrEmailBecauseTheDomainEventNeverCarriesThem() {
    EmployeeCreatedEvent event =
        new EmployeeCreatedEvent(
            EVENT_ID,
            NOW,
            new EmployeeId(EMPLOYEE_ID),
            new DepartmentId(DEPARTMENT_ID),
            new PositionId(POSITION_ID),
            EmployeeStatus.ACTIVE);

    String payload = mapper.toMappedEvent(event).payloadJson();

    assertThat(payload).doesNotContainIgnoringCase("name").doesNotContainIgnoringCase("email");
  }

  @Test
  void payloadIsValidJson() {
    EmployeeCreatedEvent event =
        new EmployeeCreatedEvent(
            EVENT_ID,
            NOW,
            new EmployeeId(EMPLOYEE_ID),
            new DepartmentId(DEPARTMENT_ID),
            new PositionId(POSITION_ID),
            EmployeeStatus.ACTIVE);

    String payload = mapper.toMappedEvent(event).payloadJson();

    org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> new ObjectMapper().readTree(payload));
  }

  @Test
  void anUnknownEventTypeFailsLoudlyInsteadOfSilentlyDroppingTheEvent() {
    FakeDomainEvent unknown = () -> EVENT_ID;

    assertThatThrownBy(() -> mapper.toMappedEvent(unknown))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("sem mapeamento");
  }

  private interface FakeDomainEvent extends DomainEvent {
    @Override
    default Instant occurredAt() {
      return NOW;
    }
  }
}
