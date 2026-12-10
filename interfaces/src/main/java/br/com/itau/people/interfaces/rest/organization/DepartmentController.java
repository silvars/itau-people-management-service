package br.com.itau.people.interfaces.rest.organization;

import br.com.itau.people.application.organization.CreateDepartmentCommand;
import br.com.itau.people.application.organization.usecase.CreateDepartment;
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
@Tag(name = "Departments")
class DepartmentController {

  private final CreateDepartment createDepartment;

  DepartmentController(CreateDepartment createDepartment) {
    this.createDepartment = createDepartment;
  }

  @Operation(
      summary = "Cadastra um departamento",
      description =
          "Nome e centro de custo são únicos. O nome é comparado sem distinguir caixa e acentos;"
              + " o código do centro de custo é normalizado para maiúsculas.")
  @ApiResponse(
      responseCode = "201",
      description = "Departamento criado.",
      content = @Content(schema = @Schema(implementation = DepartmentResponse.class)))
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
      description = "Já existe departamento com o mesmo nome ou o mesmo centro de custo.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples = {
                @ExampleObject(
                    name = "duplicateName",
                    value = ProblemExamples.DEPARTMENT_NAME_ALREADY_REGISTERED),
                @ExampleObject(
                    name = "duplicateCostCenter",
                    value = ProblemExamples.DEPARTMENT_COST_CENTER_ALREADY_REGISTERED)
              }))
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
  @PostMapping(path = "/departments", version = ApiVersions.V1)
  @ResponseStatus(HttpStatus.CREATED)
  DepartmentResponse create(@RequestBody CreateDepartmentRequest request) {
    return DepartmentResponse.from(
        createDepartment.execute(
            new CreateDepartmentCommand(request.name(), request.costCenterCode())));
  }
}
