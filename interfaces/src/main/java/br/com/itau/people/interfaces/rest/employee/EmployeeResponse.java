package br.com.itau.people.interfaces.rest.employee;

import br.com.itau.people.application.employee.EmployeeView;
import java.time.Instant;
import java.util.UUID;

record EmployeeResponse(
    UUID id,
    String name,
    String email,
    UUID departmentId,
    UUID positionId,
    String status,
    Instant createdAt) {

  static EmployeeResponse from(EmployeeView view) {
    return new EmployeeResponse(
        view.id(),
        view.name(),
        view.email(),
        view.departmentId(),
        view.positionId(),
        view.status(),
        view.createdAt());
  }
}
