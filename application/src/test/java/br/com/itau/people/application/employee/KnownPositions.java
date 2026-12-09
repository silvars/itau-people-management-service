package br.com.itau.people.application.employee;

import br.com.itau.people.domain.organization.Position;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.organization.PositionRepository;
import br.com.itau.people.domain.organization.PositionTitle;
import br.com.itau.people.domain.organization.SeniorityLevel;
import java.util.HashSet;
import java.util.Set;

/** Fake da porta de cargos: só a consulta de existência por id é usada ao admitir. */
class KnownPositions implements PositionRepository {

  final Set<PositionId> existing = new HashSet<>();

  @Override
  public void save(Position position) {
    existing.add(position.id());
  }

  @Override
  public boolean existsByTitleAndLevel(PositionTitle title, SeniorityLevel level) {
    throw new UnsupportedOperationException("não usado ao admitir colaborador");
  }

  @Override
  public boolean existsById(PositionId id) {
    return existing.contains(id);
  }
}
