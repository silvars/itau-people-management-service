package br.com.itau.people.application.employee.usecase;

import br.com.itau.people.application.employee.EmployeeErrors;
import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.application.shared.NotFoundException;
import br.com.itau.people.domain.employee.Employee;
import br.com.itau.people.domain.employee.EmployeeId;
import br.com.itau.people.domain.employee.EmployeeRepository;
import br.com.itau.people.domain.shared.DomainException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Inativa logicamente um colaborador (RF-03, RN-05). Colaborador já inativo é um sucesso sem
 * efeito: nada é gravado e nenhum evento é publicado. Numa transição real, publica {@code
 * EmployeeStatusChangedEvent} via Outbox (ADR-0006), depois de gravar o agregado, ainda dentro
 * desta transação (ADR-0015).
 *
 * <p>Duas inativações simultâneas do mesmo colaborador (Fase 5, gap A2, decisão D1): a que perde a
 * corrida recebe {@code false} de {@link EmployeeRepository#save} (a outra já aplicou a mesma
 * mudança) e também não publica evento — mesma regra de idempotência de RN-05, só que descoberta
 * depois da gravação em vez de antes dela.
 */
public class DeactivateEmployee implements CommandUseCase {

  private final EmployeeRepository employees;
  private final DomainEventPublisher eventPublisher;
  private final IdGenerator ids;
  private final Clock clock;

  public DeactivateEmployee(
      EmployeeRepository employees,
      DomainEventPublisher eventPublisher,
      IdGenerator ids,
      Clock clock) {
    this.employees = employees;
    this.eventPublisher = eventPublisher;
    this.ids = ids;
    this.clock = clock;
  }

  public void execute(UUID employeeId) {
    try {
      Employee employee =
          employees
              .findById(new EmployeeId(employeeId))
              .orElseThrow(() -> new NotFoundException(ErrorCode.EMPLOYEE_NOT_FOUND));
      if (employee.deactivate(ids.next(), clock.instant().truncatedTo(ChronoUnit.MICROS))
          && employees.save(employee)) {
        employee.pullDomainEvents().forEach(eventPublisher::publish);
      }
    } catch (DomainException e) {
      throw EmployeeErrors.translate(e);
    }
  }
}
