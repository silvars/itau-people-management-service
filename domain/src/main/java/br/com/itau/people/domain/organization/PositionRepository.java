package br.com.itau.people.domain.organization;

/** Porta de persistência do agregado {@link Position}. */
public interface PositionRepository {

  void save(Position position);

  boolean existsByTitleAndLevel(PositionTitle title, SeniorityLevel level);

  boolean existsById(PositionId id);
}
