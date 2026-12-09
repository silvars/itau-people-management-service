package br.com.itau.people.application.employee;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.application.employee.usecase.CreateEmployeeOutboxExperiment;
import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.domain.employee.EmployeeCreatedEvent;
import br.com.itau.people.domain.employee.EmployeeHiringService;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.shared.DomainEvent;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * EXPERIMENTAL (fatia 4.3) — escrito para observar o ponto de integração, **não executado** nesta
 * rodada. Reaproveita os fakes já existentes da fatia 4.2 ({@code InMemoryEmployeeRepository},
 * {@code KnownDepartments}, {@code KnownPositions}).
 *
 * <p>O que este teste **não** prova: atomicidade real (exige transação de verdade — ver
 * {@code OutboxAtomicityExperimentIT}, também não executado) e concorrência. Prova só a forma: o
 * evento certo chega ao publisher, uma vez, depois do save.
 */
class CreateEmployeeOutboxExperimentTest {

  private static final UUID EMPLOYEE_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
  private static final UUID EVENT_ID = UUID.fromString("00000000-0000-4000-8000-0000000000e1");
  private static final UUID DEPARTMENT_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
  private static final UUID POSITION_ID = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
  private static final Instant NOW = Instant.parse("2026-12-09T15:00:00.123456789Z");

  private final InMemoryEmployeeRepository employees = new InMemoryEmployeeRepository();
  private final KnownDepartments departments = new KnownDepartments();
  private final KnownPositions positions = new KnownPositions();
  private final RecordingDomainEventPublisher eventPublisher = new RecordingDomainEventPublisher();
  private final Deque<UUID> generated = new ArrayDeque<>(List.of(EMPLOYEE_ID, EVENT_ID));
  private final IdGenerator ids = generated::remove;
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final CreateEmployeeOutboxExperiment useCase =
      new CreateEmployeeOutboxExperiment(
          employees,
          new EmployeeHiringService(employees, departments, positions),
          eventPublisher,
          ids,
          clock);

  @Test
  void publishesExactlyOneCreatedEventAfterSavingTheEmployee() {
    departments.existing.add(new DepartmentId(DEPARTMENT_ID));
    positions.existing.add(new PositionId(POSITION_ID));

    useCase.execute(
        new CreateEmployeeCommand("Ana Souza", "ana@example.test", DEPARTMENT_ID, POSITION_ID));

    assertThat(eventPublisher.published).hasSize(1);
    assertThat(eventPublisher.published.get(0)).isInstanceOfSatisfying(
        EmployeeCreatedEvent.class,
        e -> {
          assertThat(e.eventId()).isEqualTo(EVENT_ID);
          assertThat(e.employeeId().value()).isEqualTo(EMPLOYEE_ID);
        });
  }

  /** Classe de teste (não a implementação real da fatia 4.4): grava em uma lista, sem outbox. */
  private static final class RecordingDomainEventPublisher implements DomainEventPublisher {
    final List<DomainEvent> published = new ArrayList<>();

    @Override
    public void publish(DomainEvent event) {
      published.add(event);
    }
  }
}
