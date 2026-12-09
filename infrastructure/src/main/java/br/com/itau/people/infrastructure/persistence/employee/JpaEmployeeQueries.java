package br.com.itau.people.infrastructure.persistence.employee;

import br.com.itau.people.application.employee.EmployeeQueries;
import br.com.itau.people.application.employee.EmployeeView;
import br.com.itau.people.application.shared.PageQuery;
import br.com.itau.people.application.shared.PageResult;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.organization.DepartmentName;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/** Leitura paginada de colaboradores, em ordem estável ({@code createdAt}, {@code id}). */
@Repository
class JpaEmployeeQueries implements EmployeeQueries {

  private static final Sort STABLE_ORDER = Sort.by("createdAt", "id");

  private final SpringDataEmployeeRepository jpa;

  JpaEmployeeQueries(SpringDataEmployeeRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  public PageResult<EmployeeView> findAll(PageQuery page) {
    return toResult(jpa.findAll(pageable(page)));
  }

  @Override
  public PageResult<EmployeeView> findByStatus(EmployeeStatus status, PageQuery page) {
    return toResult(jpa.findByStatus(status.name(), pageable(page)));
  }

  @Override
  public PageResult<EmployeeView> findByDepartmentName(
      DepartmentName departmentName, PageQuery page) {
    return toResult(jpa.findByDepartmentNameKey(departmentName.key(), pageable(page)));
  }

  private static Pageable pageable(PageQuery page) {
    return PageRequest.of(page.page(), page.size(), STABLE_ORDER);
  }

  private static PageResult<EmployeeView> toResult(Page<EmployeeJpaEntity> page) {
    return new PageResult<>(
        page.getContent().stream().map(JpaEmployeeQueries::toView).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements());
  }

  private static EmployeeView toView(EmployeeJpaEntity entity) {
    return new EmployeeView(
        entity.id(),
        entity.name(),
        entity.email(),
        entity.departmentId(),
        entity.positionId(),
        entity.status(),
        entity.createdAt());
  }
}
