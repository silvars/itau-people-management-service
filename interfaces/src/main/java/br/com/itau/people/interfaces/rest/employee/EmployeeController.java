package br.com.itau.people.interfaces.rest.employee;

import br.com.itau.people.application.employee.CreateEmployeeCommand;
import br.com.itau.people.application.employee.ListEmployeesQuery;
import br.com.itau.people.application.employee.SearchEmployeesQuery;
import br.com.itau.people.application.employee.usecase.CreateEmployee;
import br.com.itau.people.application.employee.usecase.DeactivateEmployee;
import br.com.itau.people.application.employee.usecase.ListEmployees;
import br.com.itau.people.application.employee.usecase.SearchEmployeesByDepartment;
import br.com.itau.people.interfaces.rest.shared.ApiVersions;
import br.com.itau.people.interfaces.rest.shared.PageResponse;
import br.com.itau.people.interfaces.rest.shared.ProblemExamples;
import br.com.itau.people.interfaces.rest.shared.ProblemResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Employees")
class EmployeeController {

  private static final String DEFAULT_PAGE = "0";
  private static final String DEFAULT_SIZE = "20";

  private final CreateEmployee createEmployee;
  private final DeactivateEmployee deactivateEmployee;
  private final ListEmployees listEmployees;
  private final SearchEmployeesByDepartment searchEmployees;

  EmployeeController(
      CreateEmployee createEmployee,
      DeactivateEmployee deactivateEmployee,
      ListEmployees listEmployees,
      SearchEmployeesByDepartment searchEmployees) {
    this.createEmployee = createEmployee;
    this.deactivateEmployee = deactivateEmployee;
    this.listEmployees = listEmployees;
    this.searchEmployees = searchEmployees;
  }

  @Operation(
      summary = "Cadastra um colaborador",
      description =
          "O colaborador nasce ACTIVE. O e-mail é único, inclusive entre inativos. Departamento e"
              + " cargo devem existir. Gera o evento EmployeeCreatedEvent pelo Outbox.")
  @ApiResponse(
      responseCode = "201",
      description = "Colaborador criado.",
      content = @Content(schema = @Schema(implementation = EmployeeResponse.class)))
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
      description = "Já existe colaborador com este e-mail.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples =
                  @ExampleObject(
                      name = "duplicateEmail",
                      value = ProblemExamples.EMPLOYEE_EMAIL_ALREADY_REGISTERED)))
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
  @ApiResponse(
      responseCode = "422",
      description = "O departamento ou o cargo informado no corpo não existe.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples = {
                @ExampleObject(
                    name = "departmentNotFound",
                    value = ProblemExamples.DEPARTMENT_NOT_FOUND),
                @ExampleObject(
                    name = "positionNotFound",
                    value = ProblemExamples.POSITION_NOT_FOUND)
              }))
  @PostMapping(path = "/employees", version = ApiVersions.V1)
  @ResponseStatus(HttpStatus.CREATED)
  EmployeeResponse create(@RequestBody CreateEmployeeRequest request) {
    return EmployeeResponse.from(
        createEmployee.execute(
            new CreateEmployeeCommand(
                request.name(), request.email(), request.departmentId(), request.positionId())));
  }

  @Operation(
      summary = "Lista colaboradores",
      description =
          "Paginada, com filtro opcional por status. Ordenação estável por createdAt e id.")
  @ApiResponse(
      responseCode = "200",
      description = "Página de colaboradores (vazia se nada corresponder).")
  @ApiResponse(
      responseCode = "400",
      description = "Status desconhecido, page ou size fora do intervalo, ou versão não suportada.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples = {
                @ExampleObject(
                    name = "invalidParameter",
                    value = ProblemExamples.INVALID_PARAMETER),
                @ExampleObject(
                    name = "unsupportedVersion",
                    value = ProblemExamples.UNSUPPORTED_API_VERSION)
              }))
  @GetMapping(path = "/employees", version = ApiVersions.V1)
  PageResponse<EmployeeResponse> list(
      @Parameter(
              description = "Filtra pela situação; sem valor, não filtra (aceita minúsculas).",
              schema = @Schema(allowableValues = {"ACTIVE", "INACTIVE"}))
          @RequestParam(name = "status", required = false)
          String status,
      @Parameter(description = "Página, a partir de 0.", schema = @Schema(minimum = "0"))
          @RequestParam(name = "page", defaultValue = DEFAULT_PAGE)
          int page,
      @Parameter(
              description = "Itens por página, de 1 a 100.",
              schema = @Schema(minimum = "1", maximum = "100"))
          @RequestParam(name = "size", defaultValue = DEFAULT_SIZE)
          int size) {
    return PageResponse.from(
        listEmployees.execute(new ListEmployeesQuery(status, page, size)), EmployeeResponse::from);
  }

  @Operation(
      summary = "Busca colaboradores por departamento",
      description =
          "Pelo nome do departamento, sem distinguir caixa e acentos. Departamento inexistente"
              + " resulta em página vazia, não em erro.")
  @ApiResponse(
      responseCode = "200",
      description = "Página de colaboradores do departamento (vazia se nada corresponder).")
  @ApiResponse(
      responseCode = "400",
      description =
          "department ausente ou em branco, page ou size fora do intervalo, ou versão"
              + " não suportada.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples = {
                @ExampleObject(
                    name = "invalidParameter",
                    value = ProblemExamples.INVALID_PARAMETER),
                @ExampleObject(
                    name = "unsupportedVersion",
                    value = ProblemExamples.UNSUPPORTED_API_VERSION)
              }))
  @GetMapping(path = "/employees/search", version = ApiVersions.V1)
  PageResponse<EmployeeResponse> search(
      @Parameter(
              description = "Nome do departamento (obrigatório, não pode ser em branco).",
              example = "Recursos Humanos")
          @RequestParam(name = "department", required = false)
          String department,
      @Parameter(description = "Página, a partir de 0.", schema = @Schema(minimum = "0"))
          @RequestParam(name = "page", defaultValue = DEFAULT_PAGE)
          int page,
      @Parameter(
              description = "Itens por página, de 1 a 100.",
              schema = @Schema(minimum = "1", maximum = "100"))
          @RequestParam(name = "size", defaultValue = DEFAULT_SIZE)
          int size) {
    return PageResponse.from(
        searchEmployees.execute(new SearchEmployeesQuery(department, page, size)),
        EmployeeResponse::from);
  }

  @Operation(
      summary = "Inativa um colaborador",
      description =
          "Inativação lógica: o colaborador e o histórico permanecem. Idempotente — inativar quem"
              + " já está inativo também responde 204, sem novo evento.")
  @ApiResponse(responseCode = "204", description = "Colaborador inativo.")
  @ApiResponse(
      responseCode = "400",
      description = "O id não é um UUID ou a versão de API não é suportada.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples = {
                @ExampleObject(
                    name = "invalidParameter",
                    value = ProblemExamples.INVALID_PARAMETER),
                @ExampleObject(
                    name = "unsupportedVersion",
                    value = ProblemExamples.UNSUPPORTED_API_VERSION)
              }))
  @ApiResponse(
      responseCode = "404",
      description = "Colaborador inexistente.",
      content =
          @Content(
              mediaType = ProblemExamples.PROBLEM_JSON,
              schema = @Schema(implementation = ProblemResponse.class),
              examples =
                  @ExampleObject(
                      name = "employeeNotFound",
                      value = ProblemExamples.EMPLOYEE_NOT_FOUND)))
  @DeleteMapping(path = "/employees/{id}", version = ApiVersions.V1)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void deactivate(
      @Parameter(description = "Identificador do colaborador.") @PathVariable("id") UUID id) {
    deactivateEmployee.execute(id);
  }
}
