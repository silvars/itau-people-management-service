package br.com.itau.people.application.employee;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.application.shared.ConflictException;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.ReferenceNotFoundException;
import br.com.itau.people.domain.employee.DepartmentNotFoundException;
import br.com.itau.people.domain.employee.EmployeeEmailAlreadyRegisteredException;
import br.com.itau.people.domain.employee.PositionNotFoundException;
import br.com.itau.people.domain.shared.DomainException;
import br.com.itau.people.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;

class EmployeeErrorsTest {

  @Test
  void duplicateEmailBecomesAStableConflict() {
    assertThat(EmployeeErrors.translate(new EmployeeEmailAlreadyRegisteredException()))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.EMPLOYEE_EMAIL_ALREADY_REGISTERED));
  }

  @Test
  void unknownDepartmentBecomesAnUnknownReference() {
    assertThat(EmployeeErrors.translate(new DepartmentNotFoundException()))
        .isInstanceOfSatisfying(
            ReferenceNotFoundException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.DEPARTMENT_NOT_FOUND));
  }

  @Test
  void unknownPositionBecomesAnUnknownReference() {
    assertThat(EmployeeErrors.translate(new PositionNotFoundException()))
        .isInstanceOfSatisfying(
            ReferenceNotFoundException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.POSITION_NOT_FOUND));
  }

  @Test
  void validationFailureBecomesAnInvalidRequestWithTheField() {
    assertThat(EmployeeErrors.translate(new DomainValidationException("email", "é obrigatório")))
        .isInstanceOfSatisfying(
            InvalidRequestException.class,
            e -> {
              assertThat(e.errors()).hasSize(1);
              assertThat(e.errors().get(0).field()).isEqualTo("email");
              assertThat(e.errors().get(0).message()).isEqualTo("é obrigatório");
            });
  }

  @Test
  void anUnmappedDomainExceptionIsReturnedUntouched() {
    DomainException unmapped = new DomainException("sem mapeamento") {};

    assertThat(EmployeeErrors.translate(unmapped)).isSameAs(unmapped);
  }
}
