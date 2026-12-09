package br.com.itau.people.application.organization;

import br.com.itau.people.application.shared.ConflictException;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.InvalidRequestException.FieldError;
import br.com.itau.people.domain.organization.CostCenterAlreadyRegisteredException;
import br.com.itau.people.domain.organization.DepartmentNameAlreadyRegisteredException;
import br.com.itau.people.domain.organization.PositionAlreadyRegisteredException;
import br.com.itau.people.domain.shared.DomainException;
import br.com.itau.people.domain.shared.DomainValidationException;
import java.util.List;

/**
 * Traduz as exceções de negócio do módulo organization para erros estáveis da aplicação. Uma
 * exceção de domínio sem mapeamento é devolvida como está: a interface a trata como erro inesperado
 * (HTTP 500 genérico), nunca como resposta de negócio.
 */
public final class OrganizationErrors {

  private OrganizationErrors() {}

  public static RuntimeException translate(DomainException error) {
    if (error instanceof DepartmentNameAlreadyRegisteredException) {
      return new ConflictException(ErrorCode.DEPARTMENT_NAME_ALREADY_REGISTERED);
    }
    if (error instanceof CostCenterAlreadyRegisteredException) {
      return new ConflictException(ErrorCode.DEPARTMENT_COST_CENTER_ALREADY_REGISTERED);
    }
    if (error instanceof PositionAlreadyRegisteredException) {
      return new ConflictException(ErrorCode.POSITION_ALREADY_REGISTERED);
    }
    if (error instanceof DomainValidationException validation) {
      return new InvalidRequestException(
          List.of(new FieldError(validation.field(), validation.getMessage())));
    }
    return error;
  }
}
