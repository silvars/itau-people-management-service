package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.shared.DomainException;

/** Regra de negócio (RN-03): o departamento informado para o colaborador não existe. */
public class DepartmentNotFoundException extends DomainException {

  public DepartmentNotFoundException() {
    super("O departamento informado não existe");
  }
}
