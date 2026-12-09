package br.com.itau.people.interfaces.rest.organization;

import br.com.itau.people.application.organization.PositionView;
import java.time.Instant;
import java.util.UUID;

record PositionResponse(UUID id, String title, String level, Instant createdAt) {

  static PositionResponse from(PositionView view) {
    return new PositionResponse(view.id(), view.title(), view.level(), view.createdAt());
  }
}
