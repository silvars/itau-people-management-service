package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.shared.AggregateRoot;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Colaborador (raiz de agregado). Sem setters públicos: o estado só muda por {@link #hire} e {@link
 * #deactivate}, que registram os eventos de domínio. Identificador, identificador de evento e
 * instante entram por parâmetro; o domínio não usa relógio nem UUID aleatório (RN-04).
 */
public final class Employee extends AggregateRoot {

  private final EmployeeId id;
  private final PersonName name;
  private final Email email;
  private final DepartmentId departmentId;
  private final PositionId positionId;
  private final Instant createdAt;
  private EmployeeStatus status;

  private Employee(
      EmployeeId id,
      PersonName name,
      Email email,
      DepartmentId departmentId,
      PositionId positionId,
      EmployeeStatus status,
      Instant createdAt) {
    this.id = Objects.requireNonNull(id, "id");
    this.name = Objects.requireNonNull(name, "name");
    this.email = Objects.requireNonNull(email, "email");
    this.departmentId = Objects.requireNonNull(departmentId, "departmentId");
    this.positionId = Objects.requireNonNull(positionId, "positionId");
    this.status = Objects.requireNonNull(status, "status");
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
  }

  /** Admite um colaborador: nasce {@code ACTIVE} e registra {@link EmployeeCreatedEvent}. */
  public static Employee hire(
      EmployeeId id,
      PersonName name,
      Email email,
      DepartmentId departmentId,
      PositionId positionId,
      UUID eventId,
      Instant now) {
    Employee employee =
        new Employee(id, name, email, departmentId, positionId, EmployeeStatus.ACTIVE, now);
    employee.registerEvent(
        new EmployeeCreatedEvent(
            eventId, now, id, departmentId, positionId, EmployeeStatus.ACTIVE));
    return employee;
  }

  /** Reconstitui um colaborador já persistido, sem eventos (usado pelos adaptadores). */
  public static Employee restore(
      EmployeeId id,
      PersonName name,
      Email email,
      DepartmentId departmentId,
      PositionId positionId,
      EmployeeStatus status,
      Instant createdAt) {
    return new Employee(id, name, email, departmentId, positionId, status, createdAt);
  }

  /**
   * Inativa o colaborador (RN-05): {@code ACTIVE → INACTIVE} registra {@link
   * EmployeeStatusChangedEvent}. Se já estiver inativo, nada muda e nenhum evento é registrado
   * (idempotente).
   *
   * @return {@code true} se o estado mudou
   */
  public boolean deactivate(UUID eventId, Instant now) {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(now, "now");
    if (status == EmployeeStatus.INACTIVE) {
      return false;
    }
    EmployeeStatus previous = status;
    status = EmployeeStatus.INACTIVE;
    registerEvent(new EmployeeStatusChangedEvent(eventId, now, id, previous, status));
    return true;
  }

  public EmployeeId id() {
    return id;
  }

  public PersonName name() {
    return name;
  }

  public Email email() {
    return email;
  }

  public DepartmentId departmentId() {
    return departmentId;
  }

  public PositionId positionId() {
    return positionId;
  }

  public EmployeeStatus status() {
    return status;
  }

  public Instant createdAt() {
    return createdAt;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Employee employee && id.equals(employee.id);
  }

  @Override
  public int hashCode() {
    return id.hashCode();
  }
}
