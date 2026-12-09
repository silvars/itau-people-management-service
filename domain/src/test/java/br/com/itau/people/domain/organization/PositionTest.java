package br.com.itau.people.domain.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PositionTest {

  private static final Instant NOW = Instant.parse("2026-12-08T22:00:00Z");

  private static Position position(UUID id, String title, SeniorityLevel level) {
    return Position.create(new PositionId(id), new PositionTitle(title), level, NOW);
  }

  @Test
  void createKeepsTheGivenValues() {
    UUID id = UUID.randomUUID();
    Position position = position(id, "Engenheiro de Software", SeniorityLevel.SENIOR);

    assertThat(position.id().value()).isEqualTo(id);
    assertThat(position.title().value()).isEqualTo("Engenheiro de Software");
    assertThat(position.level()).isEqualTo(SeniorityLevel.SENIOR);
    assertThat(position.createdAt()).isEqualTo(NOW);
  }

  @Test
  void equalityIsByIdentity() {
    UUID id = UUID.randomUUID();
    assertThat(position(id, "Analista", SeniorityLevel.JUNIOR))
        .isEqualTo(position(id, "Outro título", SeniorityLevel.SENIOR))
        .hasSameHashCodeAs(position(id, "Outro título", SeniorityLevel.SENIOR))
        .isNotEqualTo(position(UUID.randomUUID(), "Analista", SeniorityLevel.JUNIOR));
  }

  @Test
  void restoreRebuildsAPersistedPosition() {
    UUID id = UUID.randomUUID();
    Position restored =
        Position.restore(
            new PositionId(id), new PositionTitle("Analista"), SeniorityLevel.PLENO, NOW);
    assertThat(restored.title().value()).isEqualTo("Analista");
    assertThat(restored.level()).isEqualTo(SeniorityLevel.PLENO);
    assertThat(restored.createdAt()).isEqualTo(NOW);
  }

  @Test
  void rejectsMissingParts() {
    assertThatThrownBy(
            () -> Position.create(null, new PositionTitle("Analista"), SeniorityLevel.JUNIOR, NOW))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new PositionId(null))
        .isInstanceOf(br.com.itau.people.domain.shared.DomainValidationException.class);
  }
}
