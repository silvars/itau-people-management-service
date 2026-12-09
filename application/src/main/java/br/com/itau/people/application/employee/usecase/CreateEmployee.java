package br.com.itau.people.application.employee.usecase;

import br.com.itau.people.application.employee.CreateEmployeeCommand;
import br.com.itau.people.application.employee.EmployeeErrors;
import br.com.itau.people.application.employee.EmployeeView;
import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.InvalidRequestException.FieldError;
import br.com.itau.people.domain.employee.Email;
import br.com.itau.people.domain.employee.Employee;
import br.com.itau.people.domain.employee.EmployeeHiringService;
import br.com.itau.people.domain.employee.EmployeeId;
import br.com.itau.people.domain.employee.EmployeeRepository;
import br.com.itau.people.domain.employee.PersonName;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.shared.DomainException;
import br.com.itau.people.domain.shared.DomainValidationException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Cadastra um colaborador (RF-01, RN-01…RN-04). Publica {@code EmployeeCreatedEvent} via Outbox
 * (ADR-0006) depois de gravar o agregado, ainda dentro desta transação (ADR-0015).
 */
public class CreateEmployee implements CommandUseCase {

  private final EmployeeRepository employees;
  private final EmployeeHiringService hiring;
  private final DomainEventPublisher eventPublisher;
  private final IdGenerator ids;
  private final Clock clock;

  public CreateEmployee(
      EmployeeRepository employees,
      EmployeeHiringService hiring,
      DomainEventPublisher eventPublisher,
      IdGenerator ids,
      Clock clock) {
    this.employees = employees;
    this.hiring = hiring;
    this.eventPublisher = eventPublisher;
    this.ids = ids;
    this.clock = clock;
  }

  public EmployeeView execute(CreateEmployeeCommand command) {
    List<FieldError> errors = new ArrayList<>();
    PersonName name = validated(errors, () -> new PersonName(command.name()));
    Email email = validated(errors, () -> new Email(command.email()));
    DepartmentId departmentId =
        validated(errors, () -> new DepartmentId(required("departmentId", command.departmentId())));
    PositionId positionId =
        validated(errors, () -> new PositionId(required("positionId", command.positionId())));
    if (!errors.isEmpty()) {
      throw new InvalidRequestException(errors);
    }

    // O banco armazena microssegundos; truncar aqui mantém resposta e registro idênticos.
    Employee employee;
    try {
      employee =
          hiring.hire(
              new EmployeeId(ids.next()),
              name,
              email,
              departmentId,
              positionId,
              ids.next(),
              clock.instant().truncatedTo(ChronoUnit.MICROS));
      employees.save(employee);
      // pullDomainEvents() uma única vez, depois do save: mesma transação do caso de uso: se a
      // escrita do outbox falhar, a exceção propaga e o agregado também sofre rollback.
      employee.pullDomainEvents().forEach(eventPublisher::publish);
    } catch (DomainException e) {
      throw EmployeeErrors.translate(e);
    }
    return EmployeeView.from(employee);
  }

  private static UUID required(String field, UUID value) {
    if (value == null) {
      throw new DomainValidationException(field, "é obrigatório");
    }
    return value;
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
