package br.com.itau.people.domain.organization;

/** Porta de persistência do agregado {@link Department}. */
public interface DepartmentRepository {

  void save(Department department);

  boolean existsByName(DepartmentName name);

  boolean existsByCostCenterCode(CostCenterCode costCenterCode);

  boolean existsById(DepartmentId id);
}
