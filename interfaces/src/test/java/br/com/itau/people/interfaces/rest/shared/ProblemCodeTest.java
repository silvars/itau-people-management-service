package br.com.itau.people.interfaces.rest.shared;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.application.shared.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ProblemCodeTest {

  @Test
  void everyApplicationErrorCodeHasAnHttpProblem() {
    for (ErrorCode code : ErrorCode.values()) {
      assertThat(ProblemCode.valueOf(code.name()))
          .as("ProblemCode para o ErrorCode %s", code)
          .isNotNull();
    }
  }

  @Test
  void uniquenessErrorsAreConflicts() {
    assertThat(ProblemCode.valueOf(ErrorCode.DEPARTMENT_NAME_ALREADY_REGISTERED.name()).status())
        .isEqualTo(HttpStatus.CONFLICT);
    assertThat(
            ProblemCode.valueOf(ErrorCode.DEPARTMENT_COST_CENTER_ALREADY_REGISTERED.name())
                .status())
        .isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void slugIsTheLowerKebabCaseOfTheCode() {
    assertThat(ProblemCode.DEPARTMENT_NAME_ALREADY_REGISTERED.slug())
        .isEqualTo("department-name-already-registered");
  }

  @Test
  void statusFollowsTheRuleOfThePathBodyAndParameter() {
    assertThat(ProblemCode.EMPLOYEE_NOT_FOUND.status()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(ProblemCode.DEPARTMENT_NOT_FOUND.status())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(ProblemCode.POSITION_NOT_FOUND.status()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    assertThat(ProblemCode.EMPLOYEE_EMAIL_ALREADY_REGISTERED.status())
        .isEqualTo(HttpStatus.CONFLICT);
    assertThat(ProblemCode.INVALID_PARAMETER.status()).isEqualTo(HttpStatus.BAD_REQUEST);
  }
}
