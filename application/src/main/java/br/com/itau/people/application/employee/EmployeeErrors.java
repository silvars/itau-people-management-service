package br.com.itau.people.application.employee;

import br.com.itau.people.application.shared.ConflictException;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.InvalidRequestException.FieldError;
import br.com.itau.people.application.shared.ReferenceNotFoundException;
import br.com.itau.people.domain.employee.DepartmentNotFoundException;
import br.com.itau.people.domain.employee.EmployeeEmailAlreadyRegisteredException;
import br.com.itau.people.domain.employee.PositionNotFoundException;
import br.com.itau.people.domain.shared.DomainException;
import br.com.itau.people.domain.shared.DomainValidationException;
import java.util.List;

/**
 * Traduz as exceções de negócio do módulo employee para erros estáveis da aplicação. Uma exceção de
 * domínio sem mapeamento é devolvida como está: a interface a trata como erro inesperado (HTTP 500
 * genérico), nunca como resposta de negócio.
 */
public final class EmployeeErrors {

  private EmployeeErrors() {}

  public static RuntimeException translate(DomainException error) {
    if (error instanceof EmployeeEmailAlreadyRegisteredException) {
      return new ConflictException(ErrorCode.EMPLOYEE_EMAIL_ALREADY_REGISTERED);
    }
    if (error instanceof DepartmentNotFoundException) {
      return new ReferenceNotFoundException(ErrorCode.DEPARTMENT_NOT_FOUND);
    }
    if (error instanceof PositionNotFoundException) {
      return new ReferenceNotFoundException(ErrorCode.POSITION_NOT_FOUND);
    }
    if (error instanceof DomainValidationException validation) {
      return new InvalidRequestException(
          List.of(new FieldError(validation.field(), validation.getMessage())));
    }
    return error;
  }
}
