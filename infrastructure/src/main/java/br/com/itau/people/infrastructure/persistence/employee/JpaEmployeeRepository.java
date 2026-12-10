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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JpaEmployeeRepository implements EmployeeRepository {

  private final SpringDataEmployeeRepository jpa;
  private final JdbcClient jdbc;

  JpaEmployeeRepository(SpringDataEmployeeRepository jpa, JdbcClient jdbc) {
    this.jpa = jpa;
    this.jdbc = jdbc;
  }

  /**
   * Insere o colaborador novo, ou atualiza o status do existente (a única mudança que o agregado
   * permite) — ver {@link #updateStatus}.
   */
  @Override
  public boolean save(Employee employee) {
    if (jpa.existsById(employee.id().value())) {
      return updateStatus(employee);
    }
    try {
      jpa.saveAndFlush(toEntity(employee));
      return true;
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

  /**
   * Fase 5.2, gap A2: a transição de status é um {@code UPDATE} condicional por SQL direto, não
   * pelo Hibernate/{@code @Version}. Uma falha de bloqueio otimista detectada pelo Hibernate no
   * flush invalida a transação inteira — capturar a exceção dentro do método não evita que o {@code
   * commit} do caso de uso falhe depois com {@code UnexpectedRollbackException} (o coordenador de
   * transação do Hibernate já marcou a transação física como rollback-only no momento do flush,
   * antes mesmo de qualquer {@code catch} de aplicação rodar). Por isso a idempotência de RN-05 é
   * garantida aqui por uma única instrução SQL cujo resultado (linhas afetadas) nunca lança
   * exceção: {@code true} quando esta chamada aplicou a mudança; {@code false} quando a linha já
   * estava no status pretendido (outra requisição já aplicou a mesma mudança antes) — o chamador
   * não deve publicar evento nem repetir efeito colateral nesse caso.
   */
  private boolean updateStatus(Employee employee) {
    int updated =
        jdbc.sql(
                "update employees set status = :status, version = version + 1 "
                    + "where id = :id and status <> :status")
            .param("status", employee.status().name())
            .param("id", employee.id().value())
            .update();
    return updated == 1;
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
