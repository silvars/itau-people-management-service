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
}
