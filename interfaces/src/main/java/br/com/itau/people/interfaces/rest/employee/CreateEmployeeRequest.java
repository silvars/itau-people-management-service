package br.com.itau.people.interfaces.rest.employee;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Sem Bean Validation: as regras do campo vivem uma única vez, no domínio. */
@Schema(description = "Dados para cadastrar um colaborador.")
record CreateEmployeeRequest(
    @Schema(
            description = "Nome do colaborador (2 a 120 caracteres).",
            example = "Ana Souza (sintético)",
            requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
    @Schema(
            description = "E-mail único, mesmo entre colaboradores inativos (até 254 caracteres).",
            example = "ana.souza@example.test",
            requiredMode = Schema.RequiredMode.REQUIRED)
        String email,
    @Schema(
            description = "Departamento existente do colaborador.",
            requiredMode = Schema.RequiredMode.REQUIRED)
        UUID departmentId,
    @Schema(
            description = "Cargo existente do colaborador.",
            requiredMode = Schema.RequiredMode.REQUIRED)
        UUID positionId) {}
