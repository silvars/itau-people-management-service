package br.com.itau.people.interfaces.rest.organization;

import br.com.itau.people.application.organization.CreateDepartmentCommand;
import br.com.itau.people.application.organization.usecase.CreateDepartment;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DepartmentController {

  private final CreateDepartment createDepartment;

  DepartmentController(CreateDepartment createDepartment) {
    this.createDepartment = createDepartment;
  }

  @PostMapping(path = "/departments", version = "1")
  @ResponseStatus(HttpStatus.CREATED)
  DepartmentResponse create(@RequestBody CreateDepartmentRequest request) {
    return DepartmentResponse.from(
        createDepartment.execute(
            new CreateDepartmentCommand(request.name(), request.costCenterCode())));
  }
}
