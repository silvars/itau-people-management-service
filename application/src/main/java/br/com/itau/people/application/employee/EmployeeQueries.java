package br.com.itau.people.application.employee;

import br.com.itau.people.application.shared.PageQuery;
import br.com.itau.people.application.shared.PageResult;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.organization.DepartmentName;

/**
 * Porta de leitura de colaboradores (paginação e busca), implementada na infraestrutura. A ordem é
 * estável: {@code createdAt}, depois {@code id}.
 */
public interface EmployeeQueries {

  PageResult<EmployeeView> findAll(PageQuery page);

  PageResult<EmployeeView> findByStatus(EmployeeStatus status, PageQuery page);

  /** Compara pelo nome normalizado do departamento (sem diferenciar caixa nem acentos). */
  PageResult<EmployeeView> findByDepartmentName(DepartmentName departmentName, PageQuery page);
}
