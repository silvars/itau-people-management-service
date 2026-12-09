package br.com.itau.people.domain.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;

class SeniorityLevelTest {

  @Test
  void rejectsNullAndBlank() {
    assertThatThrownBy(() -> SeniorityLevel.from(null))
        .isInstanceOf(DomainValidationException.class);
    assertThatThrownBy(() -> SeniorityLevel.from("   "))
        .isInstanceOf(DomainValidationException.class);
  }

  @Test
  void acceptsTheThreeKnownLevelsCaseInsensitively() {
    assertThat(SeniorityLevel.from("JUNIOR")).isEqualTo(SeniorityLevel.JUNIOR);
    assertThat(SeniorityLevel.from("pleno")).isEqualTo(SeniorityLevel.PLENO);
    assertThat(SeniorityLevel.from(" Senior ")).isEqualTo(SeniorityLevel.SENIOR);
  }

  @Test
  void rejectsUnknownLevel() {
    assertThatThrownBy(() -> SeniorityLevel.from("ESTAGIARIO"))
        .isInstanceOf(DomainValidationException.class);
  }

  @Test
  void validationErrorNamesTheApiField() {
    assertThatThrownBy(() -> SeniorityLevel.from("ESTAGIARIO"))
        .isInstanceOfSatisfying(
            DomainValidationException.class, e -> assertThat(e.field()).isEqualTo("level"));
  }
}
