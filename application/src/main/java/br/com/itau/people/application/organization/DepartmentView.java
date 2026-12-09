package br.com.itau.people.application.organization;

import br.com.itau.people.domain.organization.Department;
import java.time.Instant;
import java.util.UUID;

public record DepartmentView(UUID id, String name, String costCenterCode, Instant createdAt) {

  public static DepartmentView from(Department department) {
    return new DepartmentView(
        department.id().value(),
        department.name().value(),
        department.costCenterCode().value(),
        department.createdAt());
  }
}
