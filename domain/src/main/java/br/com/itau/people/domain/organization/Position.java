package br.com.itau.people.domain.organization;

import java.time.Instant;
import java.util.Objects;

/** Cargo da estrutura organizacional (raiz de agregado). Imutável após a criação. */
public final class Position {

  private final PositionId id;
  private final PositionTitle title;
  private final SeniorityLevel level;
  private final Instant createdAt;

  private Position(PositionId id, PositionTitle title, SeniorityLevel level, Instant createdAt) {
    this.id = Objects.requireNonNull(id, "id");
    this.title = Objects.requireNonNull(title, "title");
    this.level = Objects.requireNonNull(level, "level");
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
  }

  public static Position create(
      PositionId id, PositionTitle title, SeniorityLevel level, Instant now) {
    return new Position(id, title, level, now);
  }

  /** Reconstitui um cargo já persistido (usado pelos adaptadores de persistência). */
  public static Position restore(
      PositionId id, PositionTitle title, SeniorityLevel level, Instant createdAt) {
    return new Position(id, title, level, createdAt);
  }

  public PositionId id() {
    return id;
  }

  public PositionTitle title() {
    return title;
  }

  public SeniorityLevel level() {
    return level;
  }

  public Instant createdAt() {
    return createdAt;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Position position && id.equals(position.id);
  }

  @Override
  public int hashCode() {
    return id.hashCode();
  }
}
