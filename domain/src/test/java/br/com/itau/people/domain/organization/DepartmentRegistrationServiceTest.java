package br.com.itau.people.domain.organization;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DepartmentRegistrationServiceTest {

  private final InMemoryDepartmentRepository repository = new InMemoryDepartmentRepository();
  private final DepartmentRegistrationService service =
      new DepartmentRegistrationService(repository);

  private static Department department(String name, String code) {
    return Department.create(
        new DepartmentId(UUID.randomUUID()),
        new DepartmentName(name),
        new CostCenterCode(code),
        Instant.parse("2026-12-08T22:00:00Z"));
  }

  @Test
  void allowsADepartmentWithNewNameAndCostCenter() {
    repository.save(department("Financeiro", "FIN01"));

    assertThatCode(() -> service.ensureCanRegister(department("Jurídico", "JUR01")))
        .doesNotThrowAnyException();
  }

  @Test
  void rejectsDuplicateNameIgnoringCaseAndAccents() {
    repository.save(department("Tecnologia da Informação", "TI001"));

    assertThatThrownBy(
            () -> service.ensureCanRegister(department("TECNOLOGIA DA INFORMACAO", "TI002")))
        .isInstanceOf(DepartmentNameAlreadyRegisteredException.class);
  }

  @Test
  void rejectsDuplicateCostCenter() {
    repository.save(department("Jurídico", "JUR01"));

    assertThatThrownBy(() -> service.ensureCanRegister(department("Contencioso", "jur01")))
        .isInstanceOf(CostCenterAlreadyRegisteredException.class);
  }

  @Test
  void nameConflictIsReportedBeforeCostCenterConflict() {
    repository.save(department("Financeiro", "FIN01"));

    assertThatThrownBy(() -> service.ensureCanRegister(department("financeiro", "FIN01")))
        .isInstanceOf(DepartmentNameAlreadyRegisteredException.class);
  }
}
