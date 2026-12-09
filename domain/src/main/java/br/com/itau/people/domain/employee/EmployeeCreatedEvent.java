package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.shared.DomainEvent;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Colaborador admitido. Sem nome nem e-mail, por minimização de dados pessoais (RN-11). */
public record EmployeeCreatedEvent(
    UUID eventId,
    Instant occurredAt,
    EmployeeId employeeId,
    DepartmentId departmentId,
    PositionId positionId,
    EmployeeStatus status)
    implements DomainEvent {

  public EmployeeCreatedEvent {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(employeeId, "employeeId");
    Objects.requireNonNull(departmentId, "departmentId");
    Objects.requireNonNull(positionId, "positionId");
    Objects.requireNonNull(status, "status");
  }
}
