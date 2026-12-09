package br.com.itau.people.domain.organization;

import br.com.itau.people.domain.shared.DomainException;

/** Regra de negócio (RN-06): já existe departamento com este centro de custo. */
public class CostCenterAlreadyRegisteredException extends DomainException {

  public CostCenterAlreadyRegisteredException() {
    super("Já existe departamento com este centro de custo");
  }
}
