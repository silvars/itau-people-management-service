package br.com.itau.people.application.organization;

import br.com.itau.people.application.shared.ApplicationException;

public class DepartmentNameAlreadyRegisteredException extends ApplicationException {

  public DepartmentNameAlreadyRegisteredException() {
    super("Já existe departamento com este nome");
  }
}
