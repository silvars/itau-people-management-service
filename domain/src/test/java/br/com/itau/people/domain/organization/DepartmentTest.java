package br.com.itau.people.domain.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DepartmentTest {

  private static final Instant NOW = Instant.parse("2026-12-08T22:00:00Z");

  private static Department department(UUID id, String name, String code) {
    return Department.create(
        new DepartmentId(id), new DepartmentName(name), new CostCenterCode(code), NOW);
  }

  @Test
  void createKeepsTheGivenValues() {
    UUID id = UUID.randomUUID();
    Department department = department(id, "Recursos Humanos", "rh01");

    assertThat(department.id().value()).isEqualTo(id);
    assertThat(department.name().value()).isEqualTo("Recursos Humanos");
    assertThat(department.costCenterCode().value()).isEqualTo("RH01");
    assertThat(department.createdAt()).isEqualTo(NOW);
  }

  @Test
  void equalityIsByIdentity() {
    UUID id = UUID.randomUUID();
    assertThat(department(id, "Financeiro", "FIN01"))
        .isEqualTo(department(id, "Outro nome", "OUT01"))
        .hasSameHashCodeAs(department(id, "Outro nome", "OUT01"))
        .isNotEqualTo(department(UUID.randomUUID(), "Financeiro", "FIN01"));
  }

  @Test
  void restoreRebuildsAPersistedDepartment() {
    UUID id = UUID.randomUUID();
    Department restored =
        Department.restore(
            new DepartmentId(id), new DepartmentName("Jurídico"), new CostCenterCode("JUR01"), NOW);
    assertThat(restored.name().value()).isEqualTo("Jurídico");
    assertThat(restored.createdAt()).isEqualTo(NOW);
  }

  @Test
  void rejectsMissingParts() {
    assertThatThrownBy(() ->
            Department.create(null, new DepartmentName("RH"), new CostCenterCode("RH01"), NOW))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new DepartmentId(null))
        .isInstanceOf(br.com.itau.people.domain.shared.DomainValidationException.class);
  }
}
