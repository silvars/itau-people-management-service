package br.com.itau.people.domain.organization;

import br.com.itau.people.domain.shared.DomainValidationException;
import java.util.UUID;

public record PositionId(UUID value) {

  public PositionId {
    if (value == null) {
      throw new DomainValidationException("id", "é obrigatório");
    }
  }
}
