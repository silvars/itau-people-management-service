package br.com.itau.people.domain.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;

class PositionTitleTest {

  @Test
  void trimsSurroundingWhitespace() {
    assertThat(new PositionTitle("  Engenheiro de Software  ").value())
        .isEqualTo("Engenheiro de Software");
  }

  @Test
  void rejectsNullAndBlank() {
    assertThatThrownBy(() -> new PositionTitle(null)).isInstanceOf(DomainValidationException.class);
    assertThatThrownBy(() -> new PositionTitle("   "))
        .isInstanceOf(DomainValidationException.class);
  }

  @Test
  void acceptsBoundaryLengths() {
    assertThat(new PositionTitle("TI").value()).isEqualTo("TI");
    assertThat(new PositionTitle("a".repeat(100)).value()).hasSize(100);
  }

  @Test
  void rejectsOutsideBoundaryLengths() {
    assertThatThrownBy(() -> new PositionTitle("a")).isInstanceOf(DomainValidationException.class);
    assertThatThrownBy(() -> new PositionTitle("a".repeat(101)))
        .isInstanceOf(DomainValidationException.class);
  }

  @Test
  void validationErrorNamesTheApiField() {
    assertThatThrownBy(() -> new PositionTitle(""))
        .isInstanceOfSatisfying(
            DomainValidationException.class, e -> assertThat(e.field()).isEqualTo("title"));
  }

  @Test
  void keyIgnoresCaseAccentsAndOuterSpaces() {
    assertThat(new PositionTitle(" Engenheiro de Software ").key())
        .isEqualTo(new PositionTitle("ENGENHEIRO DE SOFTWARE").key())
        .isEqualTo("engenheiro de software");
  }
}
