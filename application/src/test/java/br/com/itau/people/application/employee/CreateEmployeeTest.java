package br.com.itau.people.application.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.employee.usecase.CreateEmployee;
import br.com.itau.people.application.shared.ConflictException;
import br.com.itau.people.application.shared.DomainEventPublisher;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.InvalidRequestException.FieldError;
import br.com.itau.people.application.shared.ReferenceNotFoundException;
import br.com.itau.people.domain.employee.Employee;
import br.com.itau.people.domain.employee.EmployeeEmailAlreadyRegisteredException;
import br.com.itau.people.domain.employee.EmployeeHiringService;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.shared.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CreateEmployeeTest {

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
  private final CreateEmployee useCase =
      new CreateEmployee(
          employees,
          new EmployeeHiringService(employees, departments, positions),
          eventPublisher,
          ids,
          clock);

  private CreateEmployeeCommand command(String email) {
    return new CreateEmployeeCommand("  Ana Souza (sintético) ", email, DEPARTMENT_ID, POSITION_ID);
  }

  private void knownReferences() {
    departments.existing.add(new DepartmentId(DEPARTMENT_ID));
    positions.existing.add(new PositionId(POSITION_ID));
  }

  @Test
  void hiresAndPersistsAnActiveEmployeeNormalizingNameAndEmail() {
    knownReferences();

    EmployeeView view = useCase.execute(command("  Ana.Souza@Example.TEST "));

    assertThat(view.id()).isEqualTo(EMPLOYEE_ID);
    assertThat(view.name()).isEqualTo("Ana Souza (sintético)");
    assertThat(view.email()).isEqualTo("ana.souza@example.test");
    assertThat(view.departmentId()).isEqualTo(DEPARTMENT_ID);
    assertThat(view.positionId()).isEqualTo(POSITION_ID);
    assertThat(view.status()).isEqualTo("ACTIVE");
    assertThat(employees.saved).hasSize(1);
    assertThat(employees.saved.get(0).status()).isEqualTo(EmployeeStatus.ACTIVE);
  }

  @Test
  void truncatesTheCreationInstantToMicroseconds() {
    knownReferences();

    EmployeeView view = useCase.execute(command("ana@example.test"));

    assertThat(view.createdAt()).isEqualTo(Instant.parse("2026-12-09T15:00:00.123456Z"));
  }

  @Test
  void usesTheGeneratedIdsForTheEmployeeAndForTheCreatedEvent() {
    knownReferences();

    useCase.execute(command("ana@example.test"));

    Employee saved = employees.saved.get(0);
    assertThat(saved.id().value()).isEqualTo(EMPLOYEE_ID);
    assertThat(saved.pullDomainEvents()).isEmpty(); // já publicado (e drenado) pelo execute()
  }

  @Test
  void publishesTheCreatedEventAfterSavingTheEmployee() {
    knownReferences();

    useCase.execute(command("ana@example.test"));

    assertThat(eventPublisher.published).hasSize(1);
    assertThat(eventPublisher.published.get(0))
        .isInstanceOfSatisfying(
            br.com.itau.people.domain.employee.EmployeeCreatedEvent.class,
            event -> {
              assertThat(event.eventId()).isEqualTo(EVENT_ID);
              assertThat(event.employeeId().value()).isEqualTo(EMPLOYEE_ID);
              assertThat(event.departmentId().value()).isEqualTo(DEPARTMENT_ID);
              assertThat(event.positionId().value()).isEqualTo(POSITION_ID);
              assertThat(event.status()).isEqualTo(EmployeeStatus.ACTIVE);
            });
  }

  /**
   * Prova por unidade (fake) que a exceção da publicação não é mascarada; a prova real de rollback
   * do agregado exige transação de verdade (ver {@code OutboxAtomicityIT}, PostgreSQL real).
   */
  @Test
  void aFailureWhilePublishingIsNotSwallowed() {
    knownReferences();
    RuntimeException publishFailure = new RuntimeException("falha simulada de publicação");
    DomainEventPublisher failingPublisher =
        event -> {
          throw publishFailure;
        };
    CreateEmployee useCaseWithFailingPublisher =
        new CreateEmployee(
            employees,
            new EmployeeHiringService(employees, departments, positions),
            failingPublisher,
            ids,
            clock);

    assertThatThrownBy(() -> useCaseWithFailingPublisher.execute(command("ana@example.test")))
        .isSameAs(publishFailure);
  }

  @Test
  void reportsEveryInvalidFieldAtOnceAndPersistsNothing() {
    assertThatThrownBy(
            () -> useCase.execute(new CreateEmployeeCommand(" ", "sem-arroba", null, null)))
        .isInstanceOfSatisfying(
            InvalidRequestException.class,
            e ->
                assertThat(e.errors())
                    .extracting(FieldError::field)
                    .containsExactly("name", "email", "departmentId", "positionId"));
    assertThat(employees.saved).isEmpty();
  }

  @Test
  void aMissingReferenceIsAValidationErrorNotAnUnknownReference() {
    assertThatThrownBy(() ->
            useCase.execute(
                new CreateEmployeeCommand("Ana Souza", "ana@example.test", null, POSITION_ID)))
        .isInstanceOfSatisfying(
            InvalidRequestException.class,
            e ->
                assertThat(e.errors())
                    .containsExactly(new FieldError("departmentId", "é obrigatório")));
  }

  @Test
  void rejectsAnUnknownDepartmentAsAnUnprocessableReference() {
    positions.existing.add(new PositionId(POSITION_ID));

    assertThatThrownBy(() -> useCase.execute(command("ana@example.test")))
        .isInstanceOfSatisfying(
            ReferenceNotFoundException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.DEPARTMENT_NOT_FOUND));
    assertThat(employees.saved).isEmpty();
  }

  @Test
  void rejectsAnUnknownPositionAsAnUnprocessableReference() {
    departments.existing.add(new DepartmentId(DEPARTMENT_ID));

    assertThatThrownBy(() -> useCase.execute(command("ana@example.test")))
        .isInstanceOfSatisfying(
            ReferenceNotFoundException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.POSITION_NOT_FOUND));
    assertThat(employees.saved).isEmpty();
  }

  @Test
  void rejectsADuplicateEmailIgnoringCase() {
    knownReferences();
    useCase.execute(command("ana@example.test"));
    generated.addAll(List.of(UUID.randomUUID(), UUID.randomUUID()));

    assertThatThrownBy(() -> useCase.execute(command("ANA@example.test")))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.EMPLOYEE_EMAIL_ALREADY_REGISTERED));
    assertThat(employees.saved).hasSize(1);
    assertThat(eventPublisher.published).hasSize(1); // só o 1º evento, da criação bem-sucedida
  }

  @Test
  void aRaceDetectedByTheDatabaseIsTranslatedLikeThePreCheck() {
    knownReferences();
    InMemoryEmployeeRepository racing =
        new InMemoryEmployeeRepository() {
          @Override
          public boolean save(Employee employee) {
            throw new EmployeeEmailAlreadyRegisteredException();
          }
        };
    RecordingDomainEventPublisher racingEventPublisher = new RecordingDomainEventPublisher();
    CreateEmployee racingUseCase =
        new CreateEmployee(
            racing,
            new EmployeeHiringService(racing, departments, positions),
            racingEventPublisher,
            ids,
            clock);

    assertThatThrownBy(() -> racingUseCase.execute(command("ana@example.test")))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.EMPLOYEE_EMAIL_ALREADY_REGISTERED));
    assertThat(racingEventPublisher.published).isEmpty(); // save() falhou antes do publish()
  }

  @Test
  void anUnmappedDomainExceptionIsNotTurnedIntoABusinessError() {
    knownReferences();
    DomainException unmapped = new DomainException("regra sem mapeamento") {};
    InMemoryEmployeeRepository failing =
        new InMemoryEmployeeRepository() {
          @Override
          public boolean save(Employee employee) {
            throw unmapped;
          }
        };
    CreateEmployee failingUseCase =
        new CreateEmployee(
            failing,
            new EmployeeHiringService(failing, departments, positions),
            new RecordingDomainEventPublisher(),
            ids,
            clock);

    assertThatThrownBy(() -> failingUseCase.execute(command("ana@example.test")))
        .isSameAs(unmapped);
  }
}
