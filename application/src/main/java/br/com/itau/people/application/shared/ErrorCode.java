package br.com.itau.people.application.shared;

/**
 * Códigos estáveis dos erros da aplicação. A camada de interface os converte em respostas (spec
 * §8.3).
 */
public enum ErrorCode {
  DEPARTMENT_NAME_ALREADY_REGISTERED,
  DEPARTMENT_COST_CENTER_ALREADY_REGISTERED,
  POSITION_ALREADY_REGISTERED,
  EMPLOYEE_EMAIL_ALREADY_REGISTERED,
  EMPLOYEE_NOT_FOUND,
  DEPARTMENT_NOT_FOUND,
  POSITION_NOT_FOUND
}
