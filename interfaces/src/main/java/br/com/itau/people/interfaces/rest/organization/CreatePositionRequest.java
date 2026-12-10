package br.com.itau.people.interfaces.rest.organization;

import io.swagger.v3.oas.annotations.media.Schema;

/** Sem Bean Validation: as regras do campo vivem uma única vez, no domínio. */
@Schema(description = "Dados para cadastrar um cargo.")
record CreatePositionRequest(
    @Schema(
            description = "Título do cargo (2 a 100); único em conjunto com o nível.",
            example = "Analista de Sistemas",
            requiredMode = Schema.RequiredMode.REQUIRED)
        String title,
    @Schema(
            description = "Nível de senioridade (aceita minúsculas).",
            allowableValues = {"JUNIOR", "PLENO", "SENIOR"},
            example = "PLENO",
            requiredMode = Schema.RequiredMode.REQUIRED)
        String level) {}
