package br.com.itau.people.interfaces.rest.employee;

import br.com.itau.people.application.employee.EmployeeView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Colaborador cadastrado.")
record EmployeeResponse(
    @Schema(description = "Identificador do colaborador.") UUID id,
    @Schema(description = "Nome do colaborador.", example = "Ana Souza (sintético)") String name,
    @Schema(description = "E-mail do colaborador.", example = "ana.souza@example.test")
        String email,
    @Schema(description = "Departamento do colaborador.") UUID departmentId,
    @Schema(description = "Cargo do colaborador.") UUID positionId,
    @Schema(
            description = "Situação; a inativação é lógica e sem volta.",
            allowableValues = {"ACTIVE", "INACTIVE"},
            example = "ACTIVE")
        String status,
    @Schema(description = "Instante do cadastro (UTC).", example = "2026-12-09T22:15:30Z")
        Instant createdAt) {

  static EmployeeResponse from(EmployeeView view) {
    return new EmployeeResponse(
        view.id(),
        view.name(),
        view.email(),
        view.departmentId(),
        view.positionId(),
        view.status(),
        view.createdAt());
  }
}
