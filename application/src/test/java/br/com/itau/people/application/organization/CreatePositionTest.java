package br.com.itau.people.application.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.organization.usecase.CreatePosition;
import br.com.itau.people.application.shared.ConflictException;
import br.com.itau.people.application.shared.ErrorCode;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.InvalidRequestException.FieldError;
import br.com.itau.people.domain.organization.PositionRegistrationService;
import br.com.itau.people.domain.shared.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CreatePositionTest {

  private static final UUID ID = UUID.fromString("7b0f3c1e-5e0a-4f0e-9a43-0b7e9d0c1a22");
  private static final Instant NOW = Instant.parse("2026-12-08T22:00:00.123456789Z");

  private final InMemoryPositionRepository repository = new InMemoryPositionRepository();
  private final IdGenerator ids = () -> ID;
  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  private final CreatePosition useCase =
      new CreatePosition(repository, new PositionRegistrationService(repository), ids, clock);

  @Test
  void createsAndPersistsThePosition() {
    PositionView view =
        useCase.execute(new CreatePositionCommand("  Engenheiro de Software ", "senior"));

    assertThat(view.id()).isEqualTo(ID);
    assertThat(view.title()).isEqualTo("Engenheiro de Software");
    assertThat(view.level()).isEqualTo("SENIOR");
    assertThat(repository.saved).hasSize(1);
    assertThat(repository.saved.get(0).id().value()).isEqualTo(ID);
  }

  @Test
  void truncatesCreationTimeToMicroseconds() {
    PositionView view = useCase.execute(new CreatePositionCommand("Analista", "JUNIOR"));

    assertThat(view.createdAt()).isEqualTo(Instant.parse("2026-12-08T22:00:00.123456Z"));
  }

  @Test
  void reportsEveryInvalidFieldAtOnceAndPersistsNothing() {
    assertThatThrownBy(() -> useCase.execute(new CreatePositionCommand(" ", "ESTAGIARIO")))
        .isInstanceOfSatisfying(
            InvalidRequestException.class,
            e ->
                assertThat(e.errors())
                    .extracting(FieldError::field)
                    .containsExactly("title", "level"));
    assertThat(repository.saved).isEmpty();
  }

  @Test
  void rejectsDuplicateTitleAndLevelIgnoringCaseAndAccents() {
    useCase.execute(new CreatePositionCommand("Engenheiro de Software", "PLENO"));

    assertThatThrownBy(
            () -> useCase.execute(new CreatePositionCommand("ENGENHEIRO DE SOFTWARE", "pleno")))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.POSITION_ALREADY_REGISTERED));
    assertThat(repository.saved).hasSize(1);
  }

  @Test
  void allowsTheSameTitleAtADifferentLevel() {
    useCase.execute(new CreatePositionCommand("Engenheiro de Software", "JUNIOR"));

    PositionView view =
        useCase.execute(new CreatePositionCommand("Engenheiro de Software", "SENIOR"));

    assertThat(view.level()).isEqualTo("SENIOR");
    assertThat(repository.saved).hasSize(2);
  }

  @Test
  void aRaceDetectedByTheDatabaseIsTranslatedLikeThePreCheck() {
    InMemoryPositionRepository racing =
        new InMemoryPositionRepository() {
          @Override
          public void save(br.com.itau.people.domain.organization.Position position) {
            throw new br.com.itau.people.domain.organization.PositionAlreadyRegisteredException();
          }
        };
    CreatePosition racingUseCase =
        new CreatePosition(racing, new PositionRegistrationService(racing), ids, clock);

    assertThatThrownBy(() -> racingUseCase.execute(new CreatePositionCommand("Operações", "PLENO")))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.code()).isEqualTo(ErrorCode.POSITION_ALREADY_REGISTERED));
  }

  @Test
  void anUnmappedDomainExceptionIsNotTurnedIntoABusinessError() {
    DomainException unmapped = new DomainException("regra sem mapeamento") {};
    InMemoryPositionRepository failing =
        new InMemoryPositionRepository() {
          @Override
          public void save(br.com.itau.people.domain.organization.Position position) {
            throw unmapped;
          }
        };
    CreatePosition failingUseCase =
        new CreatePosition(failing, new PositionRegistrationService(failing), ids, clock);

    assertThatThrownBy(
            () -> failingUseCase.execute(new CreatePositionCommand("Operações", "PLENO")))
        .isSameAs(unmapped);
  }
}
