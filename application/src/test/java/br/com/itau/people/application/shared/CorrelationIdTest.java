package br.com.itau.people.application.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CorrelationIdTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c",
        "req_123",
        "trace:abc.def-1",
        "A",
        "0123456789012345678901234567890123456789012345678901234567890123"
      })
  void acceptsUuidsAndSimpleTokensUpToTheMaximumLength(String value) {
    assertThat(CorrelationId.isValid(value)).isTrue();
    assertThat(CorrelationId.resolve(value)).isEqualTo(value);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        " ",
        " abc",
        "abc ",
        "a b",
        "id\r\nX-Injected: 1",
        "ação",
        "a/b",
        "01234567890123456789012345678901234567890123456789012345678901234"
      })
  void rejectsBlankOversizedOrUnsafeValues(String value) {
    assertThat(CorrelationId.isValid(value)).isFalse();
  }

  @Test
  void resolveGeneratesAFreshUuidWhenTheValueIsMissingOrInvalid() {
    String fromNull = CorrelationId.resolve(null);
    String fromInvalid = CorrelationId.resolve("not valid!");

    assertThat(UUID.fromString(fromNull)).isNotNull();
    assertThat(UUID.fromString(fromInvalid)).isNotNull();
    assertThat(fromNull).isNotEqualTo(fromInvalid);
    assertThat(CorrelationId.isValid(fromNull)).isTrue();
  }
}
