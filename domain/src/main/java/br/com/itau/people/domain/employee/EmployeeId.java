package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.shared.DomainValidationException;
import java.util.UUID;

public record EmployeeId(UUID value) {

  public EmployeeId {
    if (value == null) {
      throw new DomainValidationException("id", "é obrigatório");
    }
  }
}
