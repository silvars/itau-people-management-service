package br.com.itau.people.application.organization;

import br.com.itau.people.domain.organization.Position;
import java.time.Instant;
import java.util.UUID;

public record PositionView(UUID id, String title, String level, Instant createdAt) {

  public static PositionView from(Position position) {
    return new PositionView(
        position.id().value(),
        position.title().value(),
        position.level().name(),
        position.createdAt());
  }
}
