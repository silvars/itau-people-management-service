package br.com.itau.people.interfaces.rest.organization;

import br.com.itau.people.application.organization.CreatePositionCommand;
import br.com.itau.people.application.organization.usecase.CreatePosition;
import br.com.itau.people.interfaces.rest.shared.ApiVersions;
import br.com.itau.people.interfaces.rest.shared.ProblemExamples;
import br.com.itau.people.interfaces.rest.shared.ProblemResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Positions")
class PositionController {

  private final CreatePosition createPosition;

  PositionController(CreatePosition createPosition) {
    this.createPosition = createPosition;
  }

  @Operation(
      summary = "Cadastra um cargo",
      description =
          "O par título e nível de senioridade (JUNIOR, PLENO ou SENIOR) é único. O título é"
              + " comparado sem distinguir caixa e acentos.")
  @ApiResponse(
      responseCode = "201",
      description = "Cargo criado.",
      content = @Content(schema = @Schema(implementation = PositionResponse.class)))
  @ApiResponse(
      responseCode = "400",
      description = "Campos inválidos, corpo malformado ou versão de API não suportada.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples = {
                @ExampleObject(name = "validation", value = ProblemExamples.VALIDATION_ERROR),
                @ExampleObject(name = "malformed", value = ProblemExamples.MALFORMED_REQUEST),
                @ExampleObject(
                    name = "unsupportedVersion",
                    value = ProblemExamples.UNSUPPORTED_API_VERSION)
              }))
  @ApiResponse(
      responseCode = "409",
      description = "Já existe cargo com o mesmo título e nível.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples =
                  @ExampleObject(
                      name = "duplicatePosition",
                      value = ProblemExamples.POSITION_ALREADY_REGISTERED)))
  @ApiResponse(
      responseCode = "415",
      description = "Content-Type diferente de application/json.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples =
                  @ExampleObject(
                      name = "unsupportedMediaType",
                      value = ProblemExamples.UNSUPPORTED_MEDIA_TYPE)))
  @PostMapping(path = "/positions", version = ApiVersions.V1)
  @ResponseStatus(HttpStatus.CREATED)
  PositionResponse create(@RequestBody CreatePositionRequest request) {
    return PositionResponse.from(
        createPosition.execute(new CreatePositionCommand(request.title(), request.level())));
  }
}
