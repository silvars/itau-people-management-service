package br.com.itau.people.interfaces.rest.organization;

import br.com.itau.people.application.organization.DepartmentView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Departamento cadastrado.")
record DepartmentResponse(
    @Schema(description = "Identificador do departamento.") UUID id,
    @Schema(
            description = "Nome normalizado (sem espaços nas pontas).",
            example = "Recursos Humanos")
        String name,
    @Schema(description = "Código do centro de custo, em maiúsculas.", example = "RH01")
        String costCenterCode,
    @Schema(description = "Instante do cadastro (UTC).", example = "2026-12-09T22:15:30Z")
        Instant createdAt) {

  static DepartmentResponse from(DepartmentView view) {
    return new DepartmentResponse(view.id(), view.name(), view.costCenterCode(), view.createdAt());
  }
}
