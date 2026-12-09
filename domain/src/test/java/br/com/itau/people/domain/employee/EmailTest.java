package br.com.itau.people.domain.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class EmailTest {

  @Test
  void normalizesToLowerCaseWithoutSurroundingSpaces() {
    assertThat(new Email("  Ana.Souza@Example.TEST ").value()).isEqualTo("ana.souza@example.test");
  }

  @Test
  void sameAddressInDifferentCaseIsTheSameEmail() {
    assertThat(new Email("ANA@example.test")).isEqualTo(new Email("ana@EXAMPLE.test"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"ana+rh@example.test", "a_b%c-d.e@sub.example.test", "1@a-b.example.test"})
  void acceptsValidAddresses(String address) {
    assertThat(new Email(address).value()).isEqualTo(address);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"   "})
  void requiresAValue(String address) {
    assertThatThrownBy(() -> new Email(address))
        .isInstanceOfSatisfying(
            DomainValidationException.class,
            e -> {
              assertThat(e.field()).isEqualTo("email");
              assertThat(e.getMessage()).isEqualTo("é obrigatório");
            });
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "sem-arroba.example.test",
        "@example.test",
        "ana@",
        "ana@@example.test",
        "ana@exa@mple.test",
        "ana@example",
        "ana@.example.test",
        "ana@example..test",
        "ana@example.test.",
        "ana@-example.test",
        "ana@example-.test",
        "ana@exa_mple.test",
        "ana souza@example.test",
        "ana@exam ple.test",
        ".ana@example.test",
        "ana.@example.test",
        "an..a@example.test",
        "ana!@example.test",
        "açúcar@example.test"
      })
  void rejectsMalformedAddresses(String address) {
    assertThatThrownBy(() -> new Email(address))
        .isInstanceOfSatisfying(
            DomainValidationException.class,
            e -> {
              assertThat(e.field()).isEqualTo("email");
              assertThat(e.getMessage()).isEqualTo("deve ser um e-mail válido");
            });
  }

  @Test
  void enforcesTheLocalPartAndLabelLimits() {
    assertThatCode(() -> new Email("a".repeat(64) + "@example.test")).doesNotThrowAnyException();
    assertThatCode(() -> new Email("ana@" + "b".repeat(63) + ".test")).doesNotThrowAnyException();

    assertThatThrownBy(() -> new Email("a".repeat(65) + "@example.test"))
        .isInstanceOf(DomainValidationException.class);
    assertThatThrownBy(() -> new Email("ana@" + "b".repeat(64) + ".test"))
        .isInstanceOf(DomainValidationException.class);
  }

  @Test
  void enforcesTheTotalLengthLimit() {
    String threeLabels = ("b".repeat(63) + ".").repeat(3); // 192 caracteres
    String at253 = "a@" + threeLabels + "c".repeat(59);
    String exactly254 = "a@" + threeLabels + "c".repeat(60);
    String at255 = "a@" + threeLabels + "c".repeat(61);

    assertThat(at253).hasSize(253);
    assertThat(exactly254).hasSize(254);
    assertThat(at255).hasSize(255);
    assertThatCode(() -> new Email(exactly254)).doesNotThrowAnyException();
    assertThatThrownBy(() -> new Email(at255)).isInstanceOf(DomainValidationException.class);
  }

  @Test
  void doesNotExposeTheAddressInToString() {
    assertThat(new Email("ana@example.test").toString()).doesNotContain("ana");
  }
}
