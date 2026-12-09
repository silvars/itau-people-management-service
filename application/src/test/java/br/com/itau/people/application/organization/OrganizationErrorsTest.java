package br.com.itau.people.application.organization;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.application.shared.ConflictException;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.domain.organization.CostCenterAlreadyRegisteredException;
import br.com.itau.people.domain.organization.DepartmentNameAlreadyRegisteredException;
import br.com.itau.people.domain.organization.PositionAlreadyRegisteredException;
import br.com.itau.people.domain.shared.DomainException;
import br.com.itau.people.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;

class OrganizationErrorsTest {

  @Test
  void duplicateNameBecomesAStableConflict() {
    assertThat(OrganizationErrors.translate(new DepartmentNameAlreadyRegisteredException()))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.DEPARTMENT_NAME_ALREADY_REGISTERED));
  }

  @Test
  void duplicateCostCenterBecomesAStableConflict() {
    assertThat(OrganizationErrors.translate(new CostCenterAlreadyRegisteredException()))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e ->
                assertThat(e.code())
                    .isEqualTo(ErrorCode.DEPARTMENT_COST_CENTER_ALREADY_REGISTERED));
  }

  @Test
  void duplicatePositionBecomesAStableConflict() {
    assertThat(OrganizationErrors.translate(new PositionAlreadyRegisteredException()))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.POSITION_ALREADY_REGISTERED));
  }

  @Test
  void validationFailureBecomesAnInvalidRequestWithTheField() {
    assertThat(OrganizationErrors.translate(new DomainValidationException("name", "é obrigatório")))
        .isInstanceOfSatisfying(
            InvalidRequestException.class,
            e -> {
              assertThat(e.errors()).hasSize(1);
              assertThat(e.errors().get(0).field()).isEqualTo("name");
              assertThat(e.errors().get(0).message()).isEqualTo("é obrigatório");
            });
  }

  @Test
  void anUnmappedDomainExceptionIsReturnedUntouched() {
    DomainException unmapped = new DomainException("sem mapeamento") {};

    assertThat(OrganizationErrors.translate(unmapped)).isSameAs(unmapped);
  }
}
