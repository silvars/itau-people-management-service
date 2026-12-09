package br.com.itau.people.domain.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CostCenterCodeTest {

  @Test
  void normalizesToUpperCaseAndTrims() {
    assertThat(new CostCenterCode("  cc-01 ".replace("-", "")).value()).isEqualTo("CC01");
  }

  @ParameterizedTest
  @ValueSource(strings = {"ABCD", "ABCD12345678", "1234"})
  void acceptsBoundaryLengths(String code) {
    assertThat(new CostCenterCode(code).value()).isEqualTo(code);
  }

  @ParameterizedTest
  @ValueSource(strings = {"ABC", "ABCD123456789", "AB-CD", "AB CD", "ÇÇÇÇ"})
  void rejectsInvalidFormats(String code) {
    assertThatThrownBy(() -> new CostCenterCode(code))
        .isInstanceOfSatisfying(
            DomainValidationException.class,
            e -> assertThat(e.field()).isEqualTo("costCenterCode"));
  }

  @Test
  void rejectsNullAndBlank() {
    assertThatThrownBy(() -> new CostCenterCode(null))
        .isInstanceOf(DomainValidationException.class);
    assertThatThrownBy(() -> new CostCenterCode(" ")).isInstanceOf(DomainValidationException.class);
  }
}
