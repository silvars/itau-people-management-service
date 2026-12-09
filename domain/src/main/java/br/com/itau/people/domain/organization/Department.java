package br.com.itau.people.domain.organization;

import java.time.Instant;
import java.util.Objects;

/** Departamento da estrutura organizacional (raiz de agregado). Imutável após a criação. */
public final class Department {

  private final DepartmentId id;
  private final DepartmentName name;
  private final CostCenterCode costCenterCode;
  private final Instant createdAt;

  private Department(
      DepartmentId id, DepartmentName name, CostCenterCode costCenterCode, Instant createdAt) {
    this.id = Objects.requireNonNull(id, "id");
    this.name = Objects.requireNonNull(name, "name");
    this.costCenterCode = Objects.requireNonNull(costCenterCode, "costCenterCode");
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
  }

  public static Department create(
      DepartmentId id, DepartmentName name, CostCenterCode costCenterCode, Instant now) {
    return new Department(id, name, costCenterCode, now);
  }

  /** Reconstitui um departamento já persistido (usado pelos adaptadores de persistência). */
  public static Department restore(
      DepartmentId id, DepartmentName name, CostCenterCode costCenterCode, Instant createdAt) {
    return new Department(id, name, costCenterCode, createdAt);
  }

  public DepartmentId id() {
    return id;
  }

  public DepartmentName name() {
    return name;
  }

  public CostCenterCode costCenterCode() {
    return costCenterCode;
  }

  public Instant createdAt() {
    return createdAt;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Department department && id.equals(department.id);
  }

  @Override
  public int hashCode() {
    return id.hashCode();
  }
}
