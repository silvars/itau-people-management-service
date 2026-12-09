package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.shared.DomainException;

/** Regra de negócio (RN-03): o cargo informado para o colaborador não existe. */
public class PositionNotFoundException extends DomainException {

  public PositionNotFoundException() {
    super("O cargo informado não existe");
  }
}
