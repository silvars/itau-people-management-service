package br.com.itau.people.interfaces.rest.organization;

import io.swagger.v3.oas.annotations.media.Schema;

/** Sem Bean Validation: as regras do campo vivem uma única vez, no domínio. */
@Schema(description = "Dados para cadastrar um departamento.")
record CreateDepartmentRequest(
    @Schema(
            description = "Nome do departamento, único sem distinguir caixa e acentos (2 a 100).",
            example = "Tecnologia da Informação",
            requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
    @Schema(
            description =
                "Código do centro de custo, único; 4 a 12 caracteres alfanuméricos (normalizado"
                    + " para maiúsculas).",
            example = "TI001",
            requiredMode = Schema.RequiredMode.REQUIRED)
        String costCenterCode) {}
