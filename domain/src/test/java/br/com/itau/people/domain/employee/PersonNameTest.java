package br.com.itau.people.domain.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PersonNameTest {

  @Test
  void trimsSurroundingSpaces() {
    assertThat(new PersonName("  Ana Souza (sintético) ").value())
        .isEqualTo("Ana Souza (sintético)");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   "})
  void requiresAValue(String name) {
    assertThatThrownBy(() -> new PersonName(name))
        .isInstanceOfSatisfying(
            DomainValidationException.class,
            e -> {
              assertThat(e.field()).isEqualTo("name");
              assertThat(e.getMessage()).isEqualTo("é obrigatório");
            });
  }

  @Test
  void enforcesTheLengthBoundariesAfterTrim() {
    assertThatThrownBy(() -> new PersonName(" a "))
        .isInstanceOfSatisfying(
            DomainValidationException.class,
            e -> assertThat(e.getMessage()).isEqualTo("deve ter entre 2 e 120 caracteres"));
    assertThat(new PersonName(" ab ").value()).isEqualTo("ab");
    assertThat(new PersonName("a".repeat(120)).value()).hasSize(120);
    assertThatThrownBy(() -> new PersonName("a".repeat(121)))
        .isInstanceOf(DomainValidationException.class);
  }

  @Test
  void doesNotExposeTheNameInToString() {
    assertThat(new PersonName("Ana Souza").toString()).isEqualTo("PersonName[***]");
  }
}
