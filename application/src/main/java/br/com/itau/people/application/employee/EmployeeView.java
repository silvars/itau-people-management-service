package br.com.itau.people.application.employee;

import br.com.itau.people.domain.employee.Employee;
import java.time.Instant;
import java.util.UUID;

/** Visão de saída de um colaborador: o agregado de domínio não chega às interfaces. */
public record EmployeeView(
    UUID id,
    String name,
    String email,
    UUID departmentId,
    UUID positionId,
    String status,
    Instant createdAt) {

  public static EmployeeView from(Employee employee) {
    return new EmployeeView(
        employee.id().value(),
        employee.name().value(),
        employee.email().value(),
        employee.departmentId().value(),
        employee.positionId().value(),
        employee.status().name(),
        employee.createdAt());
  }
}
