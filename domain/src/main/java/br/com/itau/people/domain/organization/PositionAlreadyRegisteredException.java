package br.com.itau.people.domain.organization;

import br.com.itau.people.domain.shared.DomainException;

/** Regra de negócio (RN-07): já existe cargo com este título e nível de senioridade. */
public class PositionAlreadyRegisteredException extends DomainException {

  public PositionAlreadyRegisteredException() {
    super("Já existe cargo com este título e nível de senioridade");
  }
}
