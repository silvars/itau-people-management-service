package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.organization.CostCenterCode;
import br.com.itau.people.domain.organization.Department;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.DepartmentName;
import br.com.itau.people.domain.organization.DepartmentRepository;
import java.util.HashSet;
import java.util.Set;

/** Fake da porta de departamentos: só a consulta de existência por id é usada pelo serviço. */
class FakeDepartments implements DepartmentRepository {

  final Set<DepartmentId> existing = new HashSet<>();

  @Override
  public void save(Department department) {
    existing.add(department.id());
  }

  @Override
  public boolean existsByName(DepartmentName name) {
    throw new UnsupportedOperationException("não usado pelo serviço de contratação");
  }

  @Override
  public boolean existsByCostCenterCode(CostCenterCode costCenterCode) {
    throw new UnsupportedOperationException("não usado pelo serviço de contratação");
  }

  @Override
  public boolean existsById(DepartmentId id) {
    return existing.contains(id);
  }
}
