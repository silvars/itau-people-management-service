package br.com.itau.people.application.employee.usecase;

import br.com.itau.people.application.employee.EmployeeQueries;
import br.com.itau.people.application.employee.EmployeeView;
import br.com.itau.people.application.employee.SearchEmployeesQuery;
import br.com.itau.people.application.shared.InvalidParameterException;
import br.com.itau.people.application.shared.PageQuery;
import br.com.itau.people.application.shared.PageResult;
import br.com.itau.people.application.shared.QueryUseCase;
import br.com.itau.people.domain.organization.DepartmentName;
import br.com.itau.people.domain.shared.DomainValidationException;

/**
 * Busca colaboradores pelo nome do departamento (RF-04): comparação sem diferenciar caixa nem
 * acentos; departamento inexistente resulta em página vazia (RN-10).
 */
public class SearchEmployeesByDepartment implements QueryUseCase {

  private final EmployeeQueries queries;

  public SearchEmployeesByDepartment(EmployeeQueries queries) {
    this.queries = queries;
  }

  public PageResult<EmployeeView> execute(SearchEmployeesQuery query) {
    PageQuery page = new PageQuery(query.page(), query.size());
    if (query.department() == null || query.department().isBlank()) {
      throw new InvalidParameterException("department");
    }
    DepartmentName name;
    try {
      name = new DepartmentName(query.department());
    } catch (DomainValidationException e) {
      // Um nome fora dos limites de DepartmentName não pode existir: a busca é vazia, não inválida.
      return PageResult.empty(page);
    }
    return queries.findByDepartmentName(name, page);
  }
}
