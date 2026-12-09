package br.com.itau.people.infrastructure.persistence.organization;

import br.com.itau.people.domain.organization.Position;
import br.com.itau.people.domain.organization.PositionAlreadyRegisteredException;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.organization.PositionRepository;
import br.com.itau.people.domain.organization.PositionTitle;
import br.com.itau.people.domain.organization.SeniorityLevel;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
class JpaPositionRepository implements PositionRepository {

  private final SpringDataPositionRepository jpa;

  JpaPositionRepository(SpringDataPositionRepository jpa) {
    this.jpa = jpa;
  }

  /**
   * Faz flush imediato: uma violação de UNIQUE só apareceria no commit, depois do caso de uso
   * (ADR-0015, L6), e não poderia ser traduzida aqui. A violação (corrida entre duas requisições)
   * vira a mesma exceção de negócio do domínio que a verificação prévia lançaria (ADR-0017).
   */
  @Override
  public void save(Position position) {
    try {
      jpa.saveAndFlush(toEntity(position));
    } catch (DataIntegrityViolationException e) {
      throw translate(e);
    }
  }

  @Override
  public boolean existsByTitleAndLevel(PositionTitle title, SeniorityLevel level) {
    return jpa.existsByTitleKeyAndLevel(title.key(), level.name());
  }

  @Override
  public boolean existsById(PositionId id) {
    return jpa.existsById(id.value());
  }

  private static PositionJpaEntity toEntity(Position position) {
    return new PositionJpaEntity(
        position.id().value(),
        position.title().value(),
        position.title().key(),
        position.level().name(),
        position.createdAt());
  }

  private static RuntimeException translate(DataIntegrityViolationException e) {
    for (Throwable cause = e; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation) {
        String constraint = String.valueOf(violation.getConstraintName());
        if (constraint.contains("uk_positions_title_key_level")) {
          return new PositionAlreadyRegisteredException();
        }
      }
    }
    return e;
  }
}
