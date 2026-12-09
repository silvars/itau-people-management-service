package br.com.itau.people.application.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.organization.usecase.CreateDepartment;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.InvalidRequestException.FieldError;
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
  private final CreateDepartment useCase = new CreateDepartment(repository, ids, clock);

  @Test
  void createsAndPersistsTheDepartment() {
    DepartmentView view = useCase.execute(new CreateDepartmentCommand("  Recursos Humanos ", "rh01"));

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
        .isInstanceOf(DepartmentNameAlreadyRegisteredException.class);
    assertThat(repository.saved).hasSize(1);
  }

  @Test
  void rejectsDuplicateCostCenterCode() {
    useCase.execute(new CreateDepartmentCommand("Jurídico", "JUR01"));

    assertThatThrownBy(() -> useCase.execute(new CreateDepartmentCommand("Contencioso", "jur01")))
        .isInstanceOf(CostCenterAlreadyRegisteredException.class);
    assertThat(repository.saved).hasSize(1);
  }
}
