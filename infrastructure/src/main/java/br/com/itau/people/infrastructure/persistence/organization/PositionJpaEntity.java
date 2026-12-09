package br.com.itau.people.infrastructure.persistence.organization;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Entidade de persistência; o modelo de domínio é {@code Position}, mapeado em
 * JpaPositionRepository.
 */
@Entity
@Table(name = "positions")
class PositionJpaEntity {

  @Id private UUID id;

  @Column(nullable = false, length = 100)
  private String title;

  @Column(name = "title_key", nullable = false, length = 100)
  private String titleKey;

  @Column(nullable = false, length = 10)
  private String level;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected PositionJpaEntity() {}

  PositionJpaEntity(UUID id, String title, String titleKey, String level, Instant createdAt) {
    this.id = id;
    this.title = title;
    this.titleKey = titleKey;
    this.level = level;
    this.createdAt = createdAt;
  }
}
