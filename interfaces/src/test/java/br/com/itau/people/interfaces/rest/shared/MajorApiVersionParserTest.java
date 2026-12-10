package br.com.itau.people.interfaces.rest.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class MajorApiVersionParserTest {

  private final MajorApiVersionParser parser = new MajorApiVersionParser();

  @Test
  void parsesAPositiveMajorVersion() {
    assertThat(parser.parseVersion("1")).isEqualTo(1);
    assertThat(parser.parseVersion("12")).isEqualTo(12);
  }

  @Test
  void versionsCompareNumericallyNotAlphabetically() {
    assertThat(parser.parseVersion("10")).isGreaterThan(parser.parseVersion("2"));
  }

  /** O parser semântico do Spring aceitaria vários destes como a versão 1; o contrato não. */
  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        " ", " 1", "1 ", "v1", "V1", "01", "-1", "+1", "0", "1.0", "1.0.0", "1+", "abc", "١"
      })
  void rejectsAnyOtherFormat(String version) {
    assertThatThrownBy(() -> parser.parseVersion(version))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsAVersionTooLargeToBeRealistic() {
    assertThatThrownBy(() -> parser.parseVersion("1000000"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
