package br.com.itau.people.interfaces.rest.employee;

import br.com.itau.people.application.employee.CreateEmployeeCommand;
import br.com.itau.people.application.employee.ListEmployeesQuery;
import br.com.itau.people.application.employee.SearchEmployeesQuery;
import br.com.itau.people.application.employee.usecase.CreateEmployee;
import br.com.itau.people.application.employee.usecase.DeactivateEmployee;
import br.com.itau.people.application.employee.usecase.ListEmployees;
import br.com.itau.people.application.employee.usecase.SearchEmployeesByDepartment;
import br.com.itau.people.interfaces.rest.shared.PageResponse;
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

  @PostMapping(path = "/employees", version = "1")
  @ResponseStatus(HttpStatus.CREATED)
  EmployeeResponse create(@RequestBody CreateEmployeeRequest request) {
    return EmployeeResponse.from(
        createEmployee.execute(
            new CreateEmployeeCommand(
                request.name(), request.email(), request.departmentId(), request.positionId())));
  }

  @GetMapping(path = "/employees", version = "1")
  PageResponse<EmployeeResponse> list(
      @RequestParam(name = "status", required = false) String status,
      @RequestParam(name = "page", defaultValue = DEFAULT_PAGE) int page,
      @RequestParam(name = "size", defaultValue = DEFAULT_SIZE) int size) {
    return PageResponse.from(
        listEmployees.execute(new ListEmployeesQuery(status, page, size)), EmployeeResponse::from);
  }

  @GetMapping(path = "/employees/search", version = "1")
  PageResponse<EmployeeResponse> search(
      @RequestParam(name = "department", required = false) String department,
      @RequestParam(name = "page", defaultValue = DEFAULT_PAGE) int page,
      @RequestParam(name = "size", defaultValue = DEFAULT_SIZE) int size) {
    return PageResponse.from(
        searchEmployees.execute(new SearchEmployeesQuery(department, page, size)),
        EmployeeResponse::from);
  }

  @DeleteMapping(path = "/employees/{id}", version = "1")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void deactivate(@PathVariable("id") UUID id) {
    deactivateEmployee.execute(id);
  }
}
