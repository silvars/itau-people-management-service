package br.com.itau.people.infrastructure.logging;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.application.shared.CorrelationId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class CorrelationScopeTest {

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  void publishesTheCorrelationInsideTheScopeAndClearsItAfterwards() {
    try (CorrelationScope ignored = CorrelationScope.open("corr-1")) {
      assertThat(MDC.get(CorrelationId.MDC_KEY)).isEqualTo("corr-1");
    }

    assertThat(MDC.get(CorrelationId.MDC_KEY)).isNull();
  }

  @Test
  void clearsEvenWhenTheWorkFails() {
    try (CorrelationScope ignored = CorrelationScope.open("corr-1")) {
      throw new IllegalStateException("falha do trabalho");
    } catch (IllegalStateException expected) {
      assertThat(MDC.get(CorrelationId.MDC_KEY)).isNull();
    }
  }

  @Test
  void restoresThePreviousValueWhenScopesNest() {
    try (CorrelationScope outer = CorrelationScope.open("outer")) {
      try (CorrelationScope inner = CorrelationScope.open("inner")) {
        assertThat(MDC.get(CorrelationId.MDC_KEY)).isEqualTo("inner");
      }

      assertThat(MDC.get(CorrelationId.MDC_KEY)).isEqualTo("outer");
    }
  }

  @Test
  void aMissingOrInvalidValueDoesNotInheritAnotherJobsCorrelation() {
    MDC.put(CorrelationId.MDC_KEY, "left-over");

    try (CorrelationScope absent = CorrelationScope.open(null)) {
      assertThat(MDC.get(CorrelationId.MDC_KEY)).isNull();
    }
    assertThat(MDC.get(CorrelationId.MDC_KEY)).isEqualTo("left-over");

    try (CorrelationScope invalid = CorrelationScope.open("not valid\r\n")) {
      assertThat(MDC.get(CorrelationId.MDC_KEY)).isNull();
    }
    assertThat(MDC.get(CorrelationId.MDC_KEY)).isEqualTo("left-over");
  }
}
