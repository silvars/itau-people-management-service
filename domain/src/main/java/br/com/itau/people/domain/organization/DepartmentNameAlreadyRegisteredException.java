package br.com.itau.people.domain.organization;

import br.com.itau.people.domain.shared.DomainException;

/** Regra de negócio (RN-06): já existe departamento com este nome, ignorando caixa e acentos. */
public class DepartmentNameAlreadyRegisteredException extends DomainException {

  public DepartmentNameAlreadyRegisteredException() {
    super("Já existe departamento com este nome");
  }
}
