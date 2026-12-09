package br.com.itau.people.application.organization.usecase;

import br.com.itau.people.application.organization.CreateDepartmentCommand;
import br.com.itau.people.application.organization.DepartmentView;
import br.com.itau.people.application.organization.OrganizationErrors;
import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.InvalidRequestException.FieldError;
import br.com.itau.people.domain.organization.CostCenterCode;
import br.com.itau.people.domain.organization.Department;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.DepartmentName;
import br.com.itau.people.domain.organization.DepartmentRegistrationService;
import br.com.itau.people.domain.organization.DepartmentRepository;
import br.com.itau.people.domain.shared.DomainException;
import br.com.itau.people.domain.shared.DomainValidationException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Cadastra um departamento (RF-05, RN-06). */
public class CreateDepartment implements CommandUseCase {

  private final DepartmentRepository departments;
  private final DepartmentRegistrationService registration;
  private final IdGenerator ids;
  private final Clock clock;

  public CreateDepartment(
      DepartmentRepository departments,
      DepartmentRegistrationService registration,
      IdGenerator ids,
      Clock clock) {
    this.departments = departments;
    this.registration = registration;
    this.ids = ids;
    this.clock = clock;
  }

  public DepartmentView execute(CreateDepartmentCommand command) {
    List<FieldError> errors = new ArrayList<>();
    DepartmentName name = validated(errors, () -> new DepartmentName(command.name()));
    CostCenterCode costCenterCode =
        validated(errors, () -> new CostCenterCode(command.costCenterCode()));
    if (!errors.isEmpty()) {
      throw new InvalidRequestException(errors);
    }

    // O banco armazena microssegundos; truncar aqui mantém resposta e registro idênticos.
    Department department =
        Department.create(
            new DepartmentId(ids.next()),
            name,
            costCenterCode,
            clock.instant().truncatedTo(ChronoUnit.MICROS));
    try {
      registration.ensureCanRegister(department);
      departments.save(department);
    } catch (DomainException e) {
      throw OrganizationErrors.translate(e);
    }
    return DepartmentView.from(department);
  }

  private static <T> T validated(List<FieldError> errors, Supplier<T> factory) {
    try {
      return factory.get();
    } catch (DomainValidationException e) {
      errors.add(new FieldError(e.field(), e.getMessage()));
      return null;
    }
  }
}
