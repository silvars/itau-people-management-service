package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.shared.DomainException;

/** Regra de negócio (RN-01): já existe colaborador com este e-mail, ativo ou inativo. */
public class EmployeeEmailAlreadyRegisteredException extends DomainException {

  public EmployeeEmailAlreadyRegisteredException() {
    super("Já existe colaborador com este e-mail");
  }
}
