package br.com.itau.people.interfaces.rest.organization;

import br.com.itau.people.application.organization.PositionView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Cargo cadastrado.")
record PositionResponse(
    @Schema(description = "Identificador do cargo.") UUID id,
    @Schema(description = "Título normalizado.", example = "Analista de Sistemas") String title,
    @Schema(
            description = "Nível de senioridade.",
            allowableValues = {"JUNIOR", "PLENO", "SENIOR"},
            example = "PLENO")
        String level,
    @Schema(description = "Instante do cadastro (UTC).", example = "2026-12-09T22:15:30Z")
        Instant createdAt) {

  static PositionResponse from(PositionView view) {
    return new PositionResponse(view.id(), view.title(), view.level(), view.createdAt());
  }
}
