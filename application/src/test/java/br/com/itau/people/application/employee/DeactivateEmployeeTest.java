package br.com.itau.people.application.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.employee.usecase.DeactivateEmployee;
import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.application.shared.NotFoundException;
import br.com.itau.people.domain.employee.Email;
import br.com.itau.people.domain.employee.Employee;
import br.com.itau.people.domain.employee.EmployeeId;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.employee.EmployeeStatusChangedEvent;
import br.com.itau.people.domain.employee.PersonName;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.shared.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeactivateEmployeeTest {

  private static final UUID EMPLOYEE_ID = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
  private static final UUID EVENT_ID = UUID.fromString("00000000-0000-4000-8000-0000000000e2");
  private static final Instant CREATED = Instant.parse("2026-12-09T15:00:00Z");
  private static final Instant NOW = Instant.parse("2026-12-10T09:30:00.123456789Z");

  private final InMemoryEmployeeRepository employees = new InMemoryEmployeeRepository();
  private final RecordingDomainEventPublisher eventPublisher = new RecordingDomainEventPublisher();
  private final IdGenerator ids = () -> EVENT_ID;
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final DeactivateEmployee useCase =
      new DeactivateEmployee(employees, eventPublisher, ids, clock);

  private Employee employee(EmployeeStatus status) {
    return Employee.restore(
        new EmployeeId(EMPLOYEE_ID),
        new PersonName("Ana Souza"),
        new Email("ana@example.test"),
        new DepartmentId(UUID.randomUUID()),
        new PositionId(UUID.randomUUID()),
        status,
        CREATED);
  }

  @Test
  void deactivatesAnActiveEmployeeAndPersistsTheNewStatus() {
    employees.save(employee(EmployeeStatus.ACTIVE));

    useCase.execute(EMPLOYEE_ID);

    assertThat(employees.saved).hasSize(1);
    assertThat(employees.saved.get(0).status()).isEqualTo(EmployeeStatus.INACTIVE);
  }

  @Test
  void aTransitionPublishesTheStatusChangedEventAfterSaving() {
    employees.save(employee(EmployeeStatus.ACTIVE));

    useCase.execute(EMPLOYEE_ID);

    // pullDomainEvents() já foi drenado pelo próprio execute() (publicado), por isso a asserção é
    // sobre o publisher, não sobre o agregado salvo de novo (ver achado do baseline experimental
    // 4.3: pullDomainEvents() é dreno de uso único).
    assertThat(eventPublisher.published)
        .singleElement()
        .isInstanceOfSatisfying(
            EmployeeStatusChangedEvent.class,
            event -> {
              assertThat(event.eventId()).isEqualTo(EVENT_ID);
              assertThat(event.occurredAt())
                  .isEqualTo(Instant.parse("2026-12-10T09:30:00.123456Z"));
              assertThat(event.previousStatus()).isEqualTo(EmployeeStatus.ACTIVE);
              assertThat(event.newStatus()).isEqualTo(EmployeeStatus.INACTIVE);
            });
  }

  @Test
  void deactivatingAnInactiveEmployeeSucceedsWithoutSavingOrRegisteringEvents() {
    int[] saves = {0};
    InMemoryEmployeeRepository counting =
        new InMemoryEmployeeRepository() {
          @Override
          public boolean save(Employee employee) {
            saves[0]++;
            return super.save(employee);
          }
        };
    counting.saved.add(employee(EmployeeStatus.INACTIVE));
    DeactivateEmployee idempotent = new DeactivateEmployee(counting, eventPublisher, ids, clock);

    idempotent.execute(EMPLOYEE_ID);

    assertThat(saves[0]).isZero();
    assertThat(counting.saved.get(0).status()).isEqualTo(EmployeeStatus.INACTIVE);
    assertThat(counting.saved.get(0).pullDomainEvents()).isEmpty();
    assertThat(eventPublisher.published).isEmpty(); // idempotente: nenhum evento novo
  }

  /**
   * Fase 5, gap A2 (decisão D1): quando o repositório sinaliza que outra requisição já aplicou a
   * mesma mudança ({@code save} devolvendo {@code false}), o caso de uso não deve publicar o evento
   * de novo — mesma regra de RN-05 que já vale para "já estava inativo", só que descoberta depois
   * da tentativa de gravação em vez de antes dela.
   */
  @Test
  void losingTheOptimisticRaceToAnotherDeactivationDoesNotPublishAgain() {
    InMemoryEmployeeRepository racing =
        new InMemoryEmployeeRepository() {
          @Override
          public boolean save(Employee employee) {
            return false; // outra requisição já aplicou esta mesma mudança (Fase 5, gap A2)
          }
        };
    racing.saved.add(employee(EmployeeStatus.ACTIVE));
    DeactivateEmployee losingTheRace = new DeactivateEmployee(racing, eventPublisher, ids, clock);

    losingTheRace.execute(EMPLOYEE_ID);

    assertThat(eventPublisher.published).isEmpty();
  }

  @Test
  void reportsAnUnknownEmployeeAsNotFound() {
    assertThatThrownBy(() -> useCase.execute(UUID.randomUUID()))
        .isInstanceOfSatisfying(
            NotFoundException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.EMPLOYEE_NOT_FOUND));
  }

  @Test
  void anUnmappedDomainExceptionIsNotTurnedIntoABusinessError() {
    DomainException unmapped = new DomainException("regra sem mapeamento") {};
    InMemoryEmployeeRepository failing =
        new InMemoryEmployeeRepository() {
          @Override
          public boolean save(Employee employee) {
            throw unmapped;
          }
        };
    failing.saved.add(employee(EmployeeStatus.ACTIVE));

    assertThatThrownBy(
            () -> new DeactivateEmployee(failing, eventPublisher, ids, clock).execute(EMPLOYEE_ID))
        .isSameAs(unmapped);
  }

  @Test
  void aFailureWhilePublishingIsNotSwallowed() {
    employees.save(employee(EmployeeStatus.ACTIVE));
    RuntimeException publishFailure = new RuntimeException("falha simulada de publicação");
    DomainEventPublisher failingPublisher =
        event -> {
          throw publishFailure;
        };
    DeactivateEmployee useCaseWithFailingPublisher =
        new DeactivateEmployee(employees, failingPublisher, ids, clock);

    assertThatThrownBy(() -> useCaseWithFailingPublisher.execute(EMPLOYEE_ID))
        .isSameAs(publishFailure);
  }
}
