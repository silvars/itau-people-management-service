package br.com.itau.people.infrastructure.persistence.employee;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/**
 * Entidade de persistência; o modelo de domínio é {@code Employee}, mapeado em
 * JpaEmployeeRepository. {@code version} é o controle de concorrência otimista do Hibernate: o
 * domínio não o conhece.
 */
@Entity
@Table(name = "employees")
class EmployeeJpaEntity {

  @Id private UUID id;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(nullable = false, length = 254)
  private String email;

  @Column(name = "department_id", nullable = false)
  private UUID departmentId;

  @Column(name = "position_id", nullable = false)
  private UUID positionId;

  @Column(nullable = false, length = 10)
  private String status;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Version private Long version;

  protected EmployeeJpaEntity() {}

  EmployeeJpaEntity(
      UUID id,
      String name,
      String email,
      UUID departmentId,
      UUID positionId,
      String status,
      Instant createdAt) {
    this.id = id;
    this.name = name;
    this.email = email;
    this.departmentId = departmentId;
    this.positionId = positionId;
    this.status = status;
    this.createdAt = createdAt;
  }

  UUID id() {
    return id;
  }

  String name() {
    return name;
  }

  String email() {
    return email;
  }

  UUID departmentId() {
    return departmentId;
  }

  UUID positionId() {
    return positionId;
  }

  String status() {
    return status;
  }

  Instant createdAt() {
    return createdAt;
  }

  void changeStatus(String status) {
    this.status = status;
  }
}
