package br.com.itau.people.domain.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;

class DepartmentNameTest {

  @Test
  void trimsSurroundingWhitespace() {
    assertThat(new DepartmentName("  Recursos Humanos  ").value()).isEqualTo("Recursos Humanos");
  }

  @Test
  void rejectsNullAndBlank() {
    assertThatThrownBy(() -> new DepartmentName(null))
        .isInstanceOf(DomainValidationException.class);
    assertThatThrownBy(() -> new DepartmentName("   "))
        .isInstanceOf(DomainValidationException.class);
  }

  @Test
  void acceptsBoundaryLengths() {
    assertThat(new DepartmentName("RH").value()).isEqualTo("RH");
    assertThat(new DepartmentName("a".repeat(100)).value()).hasSize(100);
  }

  @Test
  void rejectsOutsideBoundaryLengths() {
    assertThatThrownBy(() -> new DepartmentName("a")).isInstanceOf(DomainValidationException.class);
    assertThatThrownBy(() -> new DepartmentName("a".repeat(101)))
        .isInstanceOf(DomainValidationException.class);
  }

  @Test
  void validationErrorNamesTheApiField() {
    assertThatThrownBy(() -> new DepartmentName(""))
        .isInstanceOfSatisfying(
            DomainValidationException.class, e -> assertThat(e.field()).isEqualTo("name"));
  }

  @Test
  void keyIgnoresCaseAccentsAndOuterSpaces() {
    assertThat(new DepartmentName(" Tecnologia da Informação ").key())
        .isEqualTo(new DepartmentName("TECNOLOGIA DA INFORMACAO").key())
        .isEqualTo("tecnologia da informacao");
  }
}
