package br.com.itau.people.application.employee.usecase;

import br.com.itau.people.application.employee.EmployeeQueries;
import br.com.itau.people.application.employee.EmployeeView;
import br.com.itau.people.application.employee.ListEmployeesQuery;
import br.com.itau.people.application.shared.InvalidParameterException;
import br.com.itau.people.application.shared.PageQuery;
import br.com.itau.people.application.shared.PageResult;
import br.com.itau.people.application.shared.QueryUseCase;
import br.com.itau.people.domain.employee.EmployeeStatus;
import java.util.Locale;

/** Lista colaboradores com paginação e filtro opcional por status (RF-02). */
public class ListEmployees implements QueryUseCase {

  private final EmployeeQueries queries;

  public ListEmployees(EmployeeQueries queries) {
    this.queries = queries;
  }

  public PageResult<EmployeeView> execute(ListEmployeesQuery query) {
    PageQuery page = new PageQuery(query.page(), query.size());
    if (query.status() == null) {
      return queries.findAll(page);
    }
    return queries.findByStatus(parseStatus(query.status()), page);
  }

  private static EmployeeStatus parseStatus(String status) {
    try {
      return EmployeeStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw new InvalidParameterException("status");
    }
  }
}
