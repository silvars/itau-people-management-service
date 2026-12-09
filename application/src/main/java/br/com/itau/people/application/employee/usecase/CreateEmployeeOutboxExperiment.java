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
import br.com.itau.people.domain.shared.DomainEvent;
import br.com.itau.people.domain.shared.DomainException;
import br.com.itau.people.domain.shared.DomainValidationException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * EXPERIMENTAL (fatia 4.3) — NÃO é a implementação real. Cópia deliberada de {@link
 * CreateEmployee}, só para observar o ponto de integração do Outbox sem alterar o caso de uso já
 * integrado à `main`. Única diferença: a chamada a {@code eventPublisher.publish(...)} depois de
 * {@code employees.save(employee)}, ainda dentro de {@code execute} — logo, dentro da mesma
 * transação aberta pelo advisor (ADR-0015), sem nenhum mecanismo novo de transação.
 *
 * <p>Esta classe nunca deve ser registrada como bean nem usada fora desta branch experimental.
 */
public class CreateEmployeeOutboxExperiment implements CommandUseCase {

  private final EmployeeRepository employees;
  private final EmployeeHiringService hiring;
  private final DomainEventPublisher eventPublisher;
  private final IdGenerator ids;
  private final Clock clock;

  public CreateEmployeeOutboxExperiment(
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
      // Captura e publica DEPOIS do save, mas ainda no mesmo execute(): mesma transação.
      // Se save() falhar, a exceção propaga antes de chegar aqui — nada é publicado (correto).
      for (DomainEvent event : employee.pullDomainEvents()) {
        eventPublisher.publish(event);
      }
    } catch (DomainException e) {
      throw EmployeeErrors.translate(e);
    }
    return EmployeeView.from(employee);
  }

  private static java.util.UUID required(String field, java.util.UUID value) {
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
