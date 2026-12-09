package br.com.itau.people.domain.organization;

/**
 * Serviço de domínio: a unicidade de nome e de centro de custo é uma regra sobre a coleção de
 * departamentos, não sobre um departamento isolado, e por isso não pertence ao agregado.
 */
public class DepartmentRegistrationService {

  private final DepartmentRepository departments;

  public DepartmentRegistrationService(DepartmentRepository departments) {
    this.departments = departments;
  }

  public void ensureCanRegister(Department department) {
    if (departments.existsByName(department.name())) {
      throw new DepartmentNameAlreadyRegisteredException();
    }
    if (departments.existsByCostCenterCode(department.costCenterCode())) {
      throw new CostCenterAlreadyRegisteredException();
    }
  }
}
