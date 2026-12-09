package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.shared.DomainValidationException;

/** Nome do colaborador: 2 a 120 caracteres após {@code trim} (RN-02). */
public record PersonName(String value) {

  static final int MIN_LENGTH = 2;
  static final int MAX_LENGTH = 120;

  public PersonName {
    if (value == null || value.isBlank()) {
      throw new DomainValidationException("name", "é obrigatório");
    }
    value = value.trim();
    if (value.length() < MIN_LENGTH || value.length() > MAX_LENGTH) {
      throw new DomainValidationException(
          "name", "deve ter entre " + MIN_LENGTH + " e " + MAX_LENGTH + " caracteres");
    }
  }

  /** Dado pessoal: o {@code toString} gerado pelo record o exporia em logs (RN-11). */
  @Override
  public String toString() {
    return "PersonName[***]";
  }
}
