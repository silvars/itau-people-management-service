package br.com.itau.people.domain.organization;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PositionRegistrationServiceTest {

  private final InMemoryPositionRepository repository = new InMemoryPositionRepository();
  private final PositionRegistrationService service = new PositionRegistrationService(repository);

  private static Position position(String title, SeniorityLevel level) {
    return Position.create(
        new PositionId(UUID.randomUUID()),
        new PositionTitle(title),
        level,
        Instant.parse("2026-12-08T22:00:00Z"));
  }

  @Test
  void allowsAPositionWithNewTitleAndLevel() {
    repository.save(position("Analista", SeniorityLevel.JUNIOR));

    assertThatCode(() -> service.ensureCanRegister(position("Engenheiro", SeniorityLevel.PLENO)))
        .doesNotThrowAnyException();
  }

  @Test
  void rejectsDuplicateTitleAndLevelIgnoringCaseAndAccents() {
    repository.save(position("Engenheiro de Software", SeniorityLevel.SENIOR));

    assertThatThrownBy(() ->
            service.ensureCanRegister(position("ENGENHEIRO DE SOFTWARE", SeniorityLevel.SENIOR)))
        .isInstanceOf(PositionAlreadyRegisteredException.class);
  }

  @Test
  void allowsTheSameTitleAtADifferentLevel() {
    repository.save(position("Engenheiro de Software", SeniorityLevel.JUNIOR));

    assertThatCode(() ->
            service.ensureCanRegister(position("Engenheiro de Software", SeniorityLevel.SENIOR)))
        .doesNotThrowAnyException();
  }
}
