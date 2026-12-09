package br.com.itau.people.domain.organization;

/**
 * Serviço de domínio: a unicidade do par (título, nível) é uma regra sobre a coleção de cargos, não
 * sobre um cargo isolado, e por isso não pertence ao agregado. Mesmo padrão de {@link
 * DepartmentRegistrationService}, mas com uma única exceção porque a unicidade aqui é um único par
 * composto (RN-07), não duas regras independentes.
 */
public class PositionRegistrationService {

  private final PositionRepository positions;

  public PositionRegistrationService(PositionRepository positions) {
    this.positions = positions;
  }

  public void ensureCanRegister(Position position) {
    if (positions.existsByTitleAndLevel(position.title(), position.level())) {
      throw new PositionAlreadyRegisteredException();
    }
  }
}
