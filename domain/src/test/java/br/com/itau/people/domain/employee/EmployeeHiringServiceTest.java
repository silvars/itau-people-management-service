package br.com.itau.people.domain.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EmployeeHiringServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-09T15:00:00Z");

  private final InMemoryEmployeeRepository employees = new InMemoryEmployeeRepository();
  private final FakeDepartments departments = new FakeDepartments();
  private final FakePositions positions = new FakePositions();
  private final EmployeeHiringService service =
      new EmployeeHiringService(employees, departments, positions);

  private final DepartmentId departmentId = new DepartmentId(UUID.randomUUID());
  private final PositionId positionId = new PositionId(UUID.randomUUID());

  private Employee hire(String email, DepartmentId department, PositionId position) {
    return service.hire(
        new EmployeeId(UUID.randomUUID()),
        new PersonName("Ana Souza"),
        new Email(email),
        department,
        position,
        UUID.randomUUID(),
        NOW);
  }

  @Test
  void hiresAnActiveEmployeeWhenDepartmentPositionAndEmailAreValid() {
    departments.existing.add(departmentId);
    positions.existing.add(positionId);

    Employee employee = hire("ana@example.test", departmentId, positionId);

    assertThat(employee.status()).isEqualTo(EmployeeStatus.ACTIVE);
    assertThat(employee.departmentId()).isEqualTo(departmentId);
    assertThat(employee.positionId()).isEqualTo(positionId);
    assertThat(employee.pullDomainEvents()).hasSize(1);
  }

  @Test
  void doesNotPersistTheEmployee() {
    departments.existing.add(departmentId);
    positions.existing.add(positionId);

    hire("ana@example.test", departmentId, positionId);

    assertThat(employees.saved).isEmpty();
  }

  @Test
  void rejectsAnUnknownDepartment() {
    positions.existing.add(positionId);

    assertThatThrownBy(() -> hire("ana@example.test", departmentId, positionId))
        .isInstanceOf(DepartmentNotFoundException.class);
  }

  @Test
  void rejectsAnUnknownPosition() {
    departments.existing.add(departmentId);

    assertThatThrownBy(() -> hire("ana@example.test", departmentId, positionId))
        .isInstanceOf(PositionNotFoundException.class);
  }

  @Test
  void rejectsAnEmailAlreadyInUseIgnoringCase() {
    departments.existing.add(departmentId);
    positions.existing.add(positionId);
    employees.save(hire("ana@example.test", departmentId, positionId));

    assertThatThrownBy(() -> hire("ANA@Example.Test", departmentId, positionId))
        .isInstanceOf(EmployeeEmailAlreadyRegisteredException.class);
  }

  @Test
  void rejectsAnEmailUsedByAnInactiveEmployee() {
    departments.existing.add(departmentId);
    positions.existing.add(positionId);
    Employee inactive = hire("ana@example.test", departmentId, positionId);
    inactive.deactivate(UUID.randomUUID(), NOW);
    employees.save(inactive);

    assertThatThrownBy(() -> hire("ana@example.test", departmentId, positionId))
        .isInstanceOf(EmployeeEmailAlreadyRegisteredException.class);
  }

  @Test
  void checksTheDepartmentBeforeThePositionAndTheEmail() {
    employees.save(
        Employee.restore(
            new EmployeeId(UUID.randomUUID()),
            new PersonName("Outra Pessoa"),
            new Email("ana@example.test"),
            departmentId,
            positionId,
            EmployeeStatus.ACTIVE,
            NOW));

    assertThatThrownBy(() -> hire("ana@example.test", departmentId, positionId))
        .isInstanceOf(DepartmentNotFoundException.class);

    departments.existing.add(departmentId);
    assertThatThrownBy(() -> hire("ana@example.test", departmentId, positionId))
        .isInstanceOf(PositionNotFoundException.class);
  }
}
