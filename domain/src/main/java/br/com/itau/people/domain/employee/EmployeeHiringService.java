package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.DepartmentRepository;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.organization.PositionRepository;
import java.time.Instant;
import java.util.UUID;

/**
 * Serviço de domínio: admitir um colaborador cruza agregados (departamento, cargo e a coleção de
 * colaboradores para a unicidade do e-mail) e por isso não pertence ao {@link Employee}. Não
 * persiste: quem chama grava o agregado devolvido.
 */
public class EmployeeHiringService {

  private final EmployeeRepository employees;
  private final DepartmentRepository departments;
  private final PositionRepository positions;

  public EmployeeHiringService(
      EmployeeRepository employees,
      DepartmentRepository departments,
      PositionRepository positions) {
    this.employees = employees;
    this.departments = departments;
    this.positions = positions;
  }

  public Employee hire(
      EmployeeId id,
      PersonName name,
      Email email,
      DepartmentId departmentId,
      PositionId positionId,
      UUID eventId,
      Instant now) {
    if (!departments.existsById(departmentId)) {
      throw new DepartmentNotFoundException();
    }
    if (!positions.existsById(positionId)) {
      throw new PositionNotFoundException();
    }
    if (employees.existsByEmail(email)) {
      throw new EmployeeEmailAlreadyRegisteredException();
    }
    return Employee.hire(id, name, email, departmentId, positionId, eventId, now);
  }
}
