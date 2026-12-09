package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.shared.DomainEvent;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Mudança de situação do colaborador. Sem nome nem e-mail (RN-11). */
public record EmployeeStatusChangedEvent(
    UUID eventId,
    Instant occurredAt,
    EmployeeId employeeId,
    EmployeeStatus previousStatus,
    EmployeeStatus newStatus)
    implements DomainEvent {

  public EmployeeStatusChangedEvent {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(employeeId, "employeeId");
    Objects.requireNonNull(previousStatus, "previousStatus");
    Objects.requireNonNull(newStatus, "newStatus");
  }
}
