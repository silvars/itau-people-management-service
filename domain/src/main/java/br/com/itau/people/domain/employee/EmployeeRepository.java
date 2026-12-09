package br.com.itau.people.domain.employee;

import java.util.Optional;

/** Porta de persistência do agregado {@link Employee}. */
public interface EmployeeRepository {

  void save(Employee employee);

  Optional<Employee> findById(EmployeeId id);

  /** Considera todos os colaboradores, inclusive os inativos (RN-01). */
  boolean existsByEmail(Email email);
}
