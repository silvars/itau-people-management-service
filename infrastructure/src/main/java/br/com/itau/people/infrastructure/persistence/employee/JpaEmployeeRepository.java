package br.com.itau.people.infrastructure.persistence.employee;

import br.com.itau.people.domain.employee.Email;
import br.com.itau.people.domain.employee.Employee;
import br.com.itau.people.domain.employee.EmployeeEmailAlreadyRegisteredException;
import br.com.itau.people.domain.employee.EmployeeId;
import br.com.itau.people.domain.employee.EmployeeRepository;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.employee.PersonName;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
class JpaEmployeeRepository implements EmployeeRepository {

  private final SpringDataEmployeeRepository jpa;

  JpaEmployeeRepository(SpringDataEmployeeRepository jpa) {
    this.jpa = jpa;
  }

  /**
   * Insere o colaborador novo ou atualiza o status do existente (a única mudança que o agregado
   * permite). Faz flush imediato: uma violação de UNIQUE só apareceria no commit, depois do caso de
   * uso (ADR-0015, L6), e não poderia ser traduzida aqui. A violação (corrida entre duas
   * requisições) vira a mesma exceção de negócio do domínio que a verificação prévia lançaria
   * (ADR-0017).
   */
  @Override
  public void save(Employee employee) {
    try {
      EmployeeJpaEntity entity =
          jpa.findById(employee.id().value())
              .map(existing -> withStatusOf(existing, employee))
              .orElseGet(() -> toEntity(employee));
      jpa.saveAndFlush(entity);
    } catch (DataIntegrityViolationException e) {
      throw translate(e);
    }
  }

  @Override
  public Optional<Employee> findById(EmployeeId id) {
    return jpa.findById(id.value()).map(JpaEmployeeRepository::toDomain);
  }

  @Override
  public boolean existsByEmail(Email email) {
    return jpa.existsByEmail(email.value());
  }

  private static EmployeeJpaEntity withStatusOf(EmployeeJpaEntity entity, Employee employee) {
    entity.changeStatus(employee.status().name());
    return entity;
  }

  private static EmployeeJpaEntity toEntity(Employee employee) {
    return new EmployeeJpaEntity(
        employee.id().value(),
        employee.name().value(),
        employee.email().value(),
        employee.departmentId().value(),
        employee.positionId().value(),
        employee.status().name(),
        employee.createdAt());
  }

  private static Employee toDomain(EmployeeJpaEntity entity) {
    return Employee.restore(
        new EmployeeId(entity.id()),
        new PersonName(entity.name()),
        new Email(entity.email()),
        new DepartmentId(entity.departmentId()),
        new PositionId(entity.positionId()),
        EmployeeStatus.valueOf(entity.status()),
        entity.createdAt());
  }

  private static RuntimeException translate(DataIntegrityViolationException e) {
    for (Throwable cause = e; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        String constraint = String.valueOf(violation.getConstraintName());
        if (constraint.contains("uk_employees_email")) {
          return new EmployeeEmailAlreadyRegisteredException();
        }
      }
    }
    return e;
  }
}
