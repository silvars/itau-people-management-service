package br.com.itau.people.domain.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.shared.DomainEvent;
import br.com.itau.people.domain.shared.DomainValidationException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EmployeeTest {

  private static final Instant NOW = Instant.parse("2026-12-09T15:00:00Z");
  private static final Instant LATER = Instant.parse("2026-12-10T09:30:00Z");
  private static final UUID CREATED_EVENT_ID =
      UUID.fromString("00000000-0000-4000-8000-0000000000e1");
  private static final UUID CHANGED_EVENT_ID =
      UUID.fromString("00000000-0000-4000-8000-0000000000e2");

  private final EmployeeId id = new EmployeeId(UUID.randomUUID());
  private final DepartmentId departmentId = new DepartmentId(UUID.randomUUID());
  private final PositionId positionId = new PositionId(UUID.randomUUID());

  private Employee hire() {
    return Employee.hire(
        id,
        new PersonName("Ana Souza"),
        new Email("ana.souza@example.test"),
        departmentId,
        positionId,
        CREATED_EVENT_ID,
        NOW);
  }

  @Test
  void hireCreatesAnActiveEmployeeWithTheGivenValues() {
    Employee employee = hire();

    assertThat(employee.id()).isEqualTo(id);
    assertThat(employee.name().value()).isEqualTo("Ana Souza");
    assertThat(employee.email().value()).isEqualTo("ana.souza@example.test");
    assertThat(employee.departmentId()).isEqualTo(departmentId);
    assertThat(employee.positionId()).isEqualTo(positionId);
    assertThat(employee.status()).isEqualTo(EmployeeStatus.ACTIVE);
    assertThat(employee.createdAt()).isEqualTo(NOW);
  }

  @Test
  void hireRegistersExactlyOneCreatedEventWithoutPersonalData() {
    List<DomainEvent> events = hire().pullDomainEvents();

    assertThat(events)
        .containsExactly(
            new EmployeeCreatedEvent(
                CREATED_EVENT_ID, NOW, id, departmentId, positionId, EmployeeStatus.ACTIVE));
    assertThat(EmployeeCreatedEvent.class.getRecordComponents())
        .extracting(c -> c.getName())
        .containsExactly(
            "eventId", "occurredAt", "employeeId", "departmentId", "positionId", "status");
  }

  @Test
  void deactivateMovesFromActiveToInactiveAndRegistersTheTransition() {
    Employee employee = hire();
    employee.pullDomainEvents();

    boolean changed = employee.deactivate(CHANGED_EVENT_ID, LATER);

    assertThat(changed).isTrue();
    assertThat(employee.status()).isEqualTo(EmployeeStatus.INACTIVE);
    assertThat(employee.pullDomainEvents())
        .containsExactly(
            new EmployeeStatusChangedEvent(
                CHANGED_EVENT_ID, LATER, id, EmployeeStatus.ACTIVE, EmployeeStatus.INACTIVE));
    assertThat(EmployeeStatusChangedEvent.class.getRecordComponents())
        .extracting(c -> c.getName())
        .containsExactly("eventId", "occurredAt", "employeeId", "previousStatus", "newStatus");
  }

  @Test
  void deactivatingAnInactiveEmployeeIsIdempotentAndRegistersNothing() {
    Employee employee = hire();
    employee.deactivate(CHANGED_EVENT_ID, LATER);
    employee.pullDomainEvents();

    boolean changed = employee.deactivate(UUID.randomUUID(), LATER.plusSeconds(60));

    assertThat(changed).isFalse();
    assertThat(employee.status()).isEqualTo(EmployeeStatus.INACTIVE);
    assertThat(employee.pullDomainEvents()).isEmpty();
  }

  @Test
  void deactivateRequiresTheEventIdAndTheInstantEvenWhenAlreadyInactive() {
    Employee employee = hire();

    assertThatThrownBy(() -> employee.deactivate(null, LATER))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> employee.deactivate(CHANGED_EVENT_ID, null))
        .isInstanceOf(NullPointerException.class);
    assertThat(employee.status()).isEqualTo(EmployeeStatus.ACTIVE);
  }

  @Test
  void pullDomainEventsDeliversAccumulatedEventsAndClearsThem() {
    Employee employee = hire();
    employee.deactivate(CHANGED_EVENT_ID, LATER);

    List<DomainEvent> first = employee.pullDomainEvents();

    assertThat(first).hasSize(2);
    assertThat(first.get(0)).isInstanceOf(EmployeeCreatedEvent.class);
    assertThat(first.get(1)).isInstanceOf(EmployeeStatusChangedEvent.class);
    assertThat(employee.pullDomainEvents()).isEmpty();
  }

  @Test
  void deliveredEventsAreASnapshotUnaffectedByLaterChanges() {
    Employee employee = hire();
    List<DomainEvent> delivered = employee.pullDomainEvents();

    employee.deactivate(CHANGED_EVENT_ID, LATER);

    assertThat(delivered).hasSize(1);
    assertThatThrownBy(() -> delivered.add(delivered.get(0)))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void restoreRebuildsAPersistedEmployeeWithoutEvents() {
    Employee restored =
        Employee.restore(
            id,
            new PersonName("Ana Souza"),
            new Email("ana.souza@example.test"),
            departmentId,
            positionId,
            EmployeeStatus.INACTIVE,
            NOW);

    assertThat(restored.status()).isEqualTo(EmployeeStatus.INACTIVE);
    assertThat(restored.createdAt()).isEqualTo(NOW);
    assertThat(restored.pullDomainEvents()).isEmpty();
  }

  @Test
  void equalityIsByIdentity() {
    Employee other =
        Employee.hire(
            id,
            new PersonName("Outro Nome"),
            new Email("outro@example.test"),
            departmentId,
            positionId,
            UUID.randomUUID(),
            LATER);

    assertThat(hire())
        .isEqualTo(other)
        .hasSameHashCodeAs(other)
        .isNotEqualTo(
            Employee.hire(
                new EmployeeId(UUID.randomUUID()),
                new PersonName("Ana Souza"),
                new Email("ana.souza@example.test"),
                departmentId,
                positionId,
                UUID.randomUUID(),
                NOW));
  }

  @Test
  void rejectsMissingPartsAndInstants() {
    assertThatThrownBy(() ->
            Employee.hire(
                null,
                new PersonName("Ana Souza"),
                new Email("ana@example.test"),
                departmentId,
                positionId,
                CREATED_EVENT_ID,
                NOW))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() ->
            Employee.hire(
                id,
                new PersonName("Ana Souza"),
                new Email("ana@example.test"),
                departmentId,
                positionId,
                null,
                NOW))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new EmployeeId(null)).isInstanceOf(DomainValidationException.class);
  }
}
