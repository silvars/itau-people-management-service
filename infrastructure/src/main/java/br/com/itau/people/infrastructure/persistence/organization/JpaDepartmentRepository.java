package br.com.itau.people.infrastructure.persistence.organization;

import br.com.itau.people.domain.organization.CostCenterAlreadyRegisteredException;
import br.com.itau.people.domain.organization.CostCenterCode;
import br.com.itau.people.domain.organization.Department;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.DepartmentName;
import br.com.itau.people.domain.organization.DepartmentNameAlreadyRegisteredException;
import br.com.itau.people.domain.organization.DepartmentRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
class JpaDepartmentRepository implements DepartmentRepository {

  private final SpringDataDepartmentRepository jpa;

  JpaDepartmentRepository(SpringDataDepartmentRepository jpa) {
    this.jpa = jpa;
  }

  /**
   * Faz flush imediato: uma violação de UNIQUE só apareceria no commit, depois do caso de uso
   * (ADR-0015, L6), e não poderia ser traduzida aqui. A violação (corrida entre duas requisições)
   * vira a mesma exceção de negócio do domínio que a verificação prévia lançaria (ADR-0017).
   */
  @Override
  public void save(Department department) {
    try {
      jpa.saveAndFlush(toEntity(department));
    } catch (DataIntegrityViolationException e) {
      throw translate(e);
    }
  }

  @Override
  public boolean existsByName(DepartmentName name) {
    return jpa.existsByNameKey(name.key());
  }

  @Override
  public boolean existsByCostCenterCode(CostCenterCode costCenterCode) {
    return jpa.existsByCostCenterCode(costCenterCode.value());
  }

  @Override
  public boolean existsById(DepartmentId id) {
    return jpa.existsById(id.value());
  }

  private static DepartmentJpaEntity toEntity(Department department) {
    return new DepartmentJpaEntity(
        department.id().value(),
        department.name().value(),
        department.name().key(),
        department.costCenterCode().value(),
        department.createdAt());
  }

  private static RuntimeException translate(DataIntegrityViolationException e) {
    for (Throwable cause = e; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        String constraint = String.valueOf(violation.getConstraintName());
        if (constraint.contains("uk_departments_name_key")) {
          return new DepartmentNameAlreadyRegisteredException();
        }
        if (constraint.contains("uk_departments_cost_center_code")) {
          return new CostCenterAlreadyRegisteredException();
        }
      }
    }
    return e;
  }
}
