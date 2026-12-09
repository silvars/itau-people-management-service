package br.com.itau.people.interfaces.rest.organization;

import br.com.itau.people.application.organization.DepartmentView;
import java.time.Instant;
import java.util.UUID;

record DepartmentResponse(UUID id, String name, String costCenterCode, Instant createdAt) {

  static DepartmentResponse from(DepartmentView view) {
    return new DepartmentResponse(view.id(), view.name(), view.costCenterCode(), view.createdAt());
  }
}
