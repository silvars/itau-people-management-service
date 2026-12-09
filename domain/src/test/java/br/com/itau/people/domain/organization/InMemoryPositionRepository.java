package br.com.itau.people.domain.organization;

import java.util.ArrayList;
import java.util.List;

/** Fake em memória da porta (testa comportamento, não interações). */
class InMemoryPositionRepository implements PositionRepository {

  final List<Position> saved = new ArrayList<>();

  @Override
  public void save(Position position) {
    saved.add(position);
  }

  @Override
  public boolean existsByTitleAndLevel(PositionTitle title, SeniorityLevel level) {
    return saved.stream().anyMatch(p -> p.title().key().equals(title.key()) && p.level() == level);
  }

  @Override
  public boolean existsById(PositionId id) {
    return saved.stream().anyMatch(p -> p.id().equals(id));
  }
}
