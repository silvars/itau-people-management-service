package br.com.itau.people.domain.employee;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Fake em memória da porta (testa comportamento, não interações). */
class InMemoryEmployeeRepository implements EmployeeRepository {

  final List<Employee> saved = new ArrayList<>();

  @Override
  public boolean save(Employee employee) {
    saved.add(employee);
    return true;
  }

  @Override
  public Optional<Employee> findById(EmployeeId id) {
    return saved.stream().filter(e -> e.id().equals(id)).findFirst();
  }

  @Override
  public boolean existsByEmail(Email email) {
    return saved.stream().anyMatch(e -> e.email().equals(email));
  }
}
