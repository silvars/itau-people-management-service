package br.com.itau.people.application.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.organization.usecase.CreateDepartment;
import br.com.itau.people.application.shared.ConflictException;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.InvalidRequestException.FieldError;
import br.com.itau.people.domain.organization.DepartmentRegistrationService;
import br.com.itau.people.domain.shared.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CreateDepartmentTest {

  private static final UUID ID = UUID.fromString("7b0f3c1e-5e0a-4f0e-9a43-0b7e9d0c1a11");
  private static final Instant NOW = Instant.parse("2026-12-08T22:00:00.123456789Z");

  private final InMemoryDepartmentRepository repository = new InMemoryDepartmentRepository();
  private final IdGenerator ids = () -> ID;
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final CreateDepartment useCase =
      new CreateDepartment(repository, new DepartmentRegistrationService(repository), ids, clock);

  @Test
  void createsAndPersistsTheDepartment() {
    DepartmentView view =
        useCase.execute(new CreateDepartmentCommand("  Recursos Humanos ", "rh01"));

    assertThat(view.id()).isEqualTo(ID);
    assertThat(view.name()).isEqualTo("Recursos Humanos");
    assertThat(view.costCenterCode()).isEqualTo("RH01");
    assertThat(repository.saved).hasSize(1);
    assertThat(repository.saved.get(0).id().value()).isEqualTo(ID);
  }

  @Test
  void truncatesCreationTimeToMicroseconds() {
    DepartmentView view = useCase.execute(new CreateDepartmentCommand("Financeiro", "FIN01"));

    assertThat(view.createdAt()).isEqualTo(Instant.parse("2026-12-08T22:00:00.123456Z"));
  }

  @Test
  void reportsEveryInvalidFieldAtOnceAndPersistsNothing() {
    assertThatThrownBy(() -> useCase.execute(new CreateDepartmentCommand(" ", "x")))
        .isInstanceOfSatisfying(
            InvalidRequestException.class,
            e ->
                assertThat(e.errors())
                    .extracting(FieldError::field)
                    .containsExactly("name", "costCenterCode"));
    assertThat(repository.saved).isEmpty();
  }

  @Test
  void rejectsDuplicateNameIgnoringCaseAndAccents() {
    useCase.execute(new CreateDepartmentCommand("Tecnologia da Informação", "TI001"));

    assertThatThrownBy(
            () -> useCase.execute(new CreateDepartmentCommand("TECNOLOGIA DA INFORMACAO", "TI002")))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.DEPARTMENT_NAME_ALREADY_REGISTERED));
    assertThat(repository.saved).hasSize(1);
  }

  @Test
  void rejectsDuplicateCostCenterCode() {
    useCase.execute(new CreateDepartmentCommand("Jurídico", "JUR01"));

    assertThatThrownBy(() -> useCase.execute(new CreateDepartmentCommand("Contencioso", "jur01")))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e ->
                assertThat(e.code())
                    .isEqualTo(ErrorCode.DEPARTMENT_COST_CENTER_ALREADY_REGISTERED));
    assertThat(repository.saved).hasSize(1);
  }

  @Test
  void aRaceDetectedByTheDatabaseIsTranslatedLikeThePreCheck() {
    InMemoryDepartmentRepository racing =
        new InMemoryDepartmentRepository() {
          @Override
          public void save(br.com.itau.people.domain.organization.Department department) {
            throw new br.com.itau.people.domain.organization
                .DepartmentNameAlreadyRegisteredException();
          }
        };
    CreateDepartment racingUseCase =
        new CreateDepartment(racing, new DepartmentRegistrationService(racing), ids, clock);

    assertThatThrownBy(
            () -> racingUseCase.execute(new CreateDepartmentCommand("Operações", "OPE01")))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.DEPARTMENT_NAME_ALREADY_REGISTERED));
  }

  @Test
  void anUnmappedDomainExceptionIsNotTurnedIntoABusinessError() {
    DomainException unmapped = new DomainException("regra sem mapeamento") {};
    InMemoryDepartmentRepository failing =
        new InMemoryDepartmentRepository() {
          @Override
          public void save(br.com.itau.people.domain.organization.Department department) {
            throw unmapped;
          }
        };
    CreateDepartment failingUseCase =
        new CreateDepartment(failing, new DepartmentRegistrationService(failing), ids, clock);

    assertThatThrownBy(
            () -> failingUseCase.execute(new CreateDepartmentCommand("Operações", "OPE01")))
        .isSameAs(unmapped);
  }
}
