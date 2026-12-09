package br.com.itau.people.domain.organization;

import br.com.itau.people.domain.shared.DomainValidationException;
import java.util.UUID;

public record DepartmentId(UUID value) {

  public DepartmentId {
    if (value == null) {
      throw new DomainValidationException("id", "é obrigatório");
    }
  }
}
