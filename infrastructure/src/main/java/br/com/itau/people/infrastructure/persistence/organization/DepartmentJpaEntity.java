package br.com.itau.people.infrastructure.persistence.organization;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Entidade de persistência; o modelo de domínio é {@code Department}, mapeado em
 * JpaDepartmentRepository.
 */
@Entity
@Table(name = "departments")
class DepartmentJpaEntity {

  @Id private UUID id;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(name = "name_key", nullable = false, length = 100)
  private String nameKey;

  @Column(name = "cost_center_code", nullable = false, length = 12)
  private String costCenterCode;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected DepartmentJpaEntity() {}

  DepartmentJpaEntity(
      UUID id, String name, String nameKey, String costCenterCode, Instant createdAt) {
    this.id = id;
    this.name = name;
    this.nameKey = nameKey;
    this.costCenterCode = costCenterCode;
    this.createdAt = createdAt;
  }
}
