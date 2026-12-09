package br.com.itau.people.application.employee;

import br.com.itau.people.application.shared.PageQuery;
import br.com.itau.people.application.shared.PageResult;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.organization.DepartmentName;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Fake da porta de leitura: devolve um resultado fixo e registra a última consulta recebida. */
class RecordingEmployeeQueries implements EmployeeQueries {

  static final EmployeeView VIEW =
      new EmployeeView(
          UUID.fromString("00000000-0000-4000-8000-0000000000a1"),
          "Ana Souza",
          "ana@example.test",
          UUID.fromString("00000000-0000-4000-8000-000000000001"),
          UUID.fromString("00000000-0000-4000-8000-0000000000b1"),
          "ACTIVE",
          Instant.parse("2026-12-09T15:00:00Z"));

  String lastCall;
  EmployeeStatus lastStatus;
  DepartmentName lastDepartmentName;
  PageQuery lastPage;

  @Override
  public PageResult<EmployeeView> findAll(PageQuery page) {
    lastCall = "findAll";
    lastPage = page;
    return result(page);
  }

  @Override
  public PageResult<EmployeeView> findByStatus(EmployeeStatus status, PageQuery page) {
    lastCall = "findByStatus";
    lastStatus = status;
    lastPage = page;
    return result(page);
  }

  @Override
  public PageResult<EmployeeView> findByDepartmentName(
      DepartmentName departmentName, PageQuery page) {
    lastCall = "findByDepartmentName";
    lastDepartmentName = departmentName;
    lastPage = page;
    return result(page);
  }

  private static PageResult<EmployeeView> result(PageQuery page) {
    return new PageResult<>(List.of(VIEW), page.page(), page.size(), 1);
  }
}
