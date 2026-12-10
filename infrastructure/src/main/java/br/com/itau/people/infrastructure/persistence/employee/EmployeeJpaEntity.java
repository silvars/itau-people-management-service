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
 * JpaEmployeeRepository. {@code version} existe para a coluna do schema e para o {@code INSERT}
 * inicial (Hibernate a define como 0 automaticamente); a transição de status (a única mudança
 * permitida no agregado) **não** passa por ela — é um {@code UPDATE} condicional por SQL direto
 * (Fase 5.2, gap A2: ver {@code JpaEmployeeRepository}), porque uma falha de bloqueio otimista do
 * Hibernate invalida a transação inteira, sem possibilidade de recuperação na mesma transação.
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
}
