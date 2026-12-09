package br.com.itau.people.application.organization;

import br.com.itau.people.domain.organization.CostCenterCode;
import br.com.itau.people.domain.organization.Department;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.DepartmentName;
import br.com.itau.people.domain.organization.DepartmentRepository;
import java.util.ArrayList;
import java.util.List;

/** Fake em memória da porta (testa comportamento, não interações). */
class InMemoryDepartmentRepository implements DepartmentRepository {

  final List<Department> saved = new ArrayList<>();

  @Override
  public void save(Department department) {
    saved.add(department);
  }

  @Override
  public boolean existsByName(DepartmentName name) {
    return saved.stream().anyMatch(d -> d.name().key().equals(name.key()));
  }

  @Override
  public boolean existsByCostCenterCode(CostCenterCode costCenterCode) {
    return saved.stream().anyMatch(d -> d.costCenterCode().equals(costCenterCode));
  }

  @Override
  public boolean existsById(DepartmentId id) {
    return saved.stream().anyMatch(d -> d.id().equals(id));
  }
}
