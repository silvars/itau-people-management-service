package br.com.itau.people.application.organization;

import br.com.itau.people.application.shared.ApplicationException;

public class CostCenterAlreadyRegisteredException extends ApplicationException {

  public CostCenterAlreadyRegisteredException() {
    super("Já existe departamento com este centro de custo");
  }
}
