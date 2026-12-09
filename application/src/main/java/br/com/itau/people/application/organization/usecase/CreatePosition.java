package br.com.itau.people.application.organization.usecase;

import br.com.itau.people.application.organization.CreatePositionCommand;
import br.com.itau.people.application.organization.OrganizationErrors;
import br.com.itau.people.application.organization.PositionView;
import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.application.shared.InvalidRequestException;
import br.com.itau.people.application.shared.InvalidRequestException.FieldError;
import br.com.itau.people.domain.organization.Position;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.organization.PositionRegistrationService;
import br.com.itau.people.domain.organization.PositionRepository;
import br.com.itau.people.domain.organization.PositionTitle;
import br.com.itau.people.domain.organization.SeniorityLevel;
import br.com.itau.people.domain.shared.DomainException;
import br.com.itau.people.domain.shared.DomainValidationException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Cadastra um cargo (RF-06, RN-07). */
public class CreatePosition implements CommandUseCase {

  private final PositionRepository positions;
  private final PositionRegistrationService registration;
  private final IdGenerator ids;
  private final Clock clock;

  public CreatePosition(
      PositionRepository positions,
      PositionRegistrationService registration,
      IdGenerator ids,
      Clock clock) {
    this.positions = positions;
    this.registration = registration;
    this.ids = ids;
    this.clock = clock;
  }

  public PositionView execute(CreatePositionCommand command) {
    List<FieldError> errors = new ArrayList<>();
    PositionTitle title = validated(errors, () -> new PositionTitle(command.title()));
    SeniorityLevel level = validated(errors, () -> SeniorityLevel.from(command.level()));
    if (!errors.isEmpty()) {
      throw new InvalidRequestException(errors);
    }

    // O banco armazena microssegundos; truncar aqui mantém resposta e registro idênticos.
    Position position =
        Position.create(
            new PositionId(ids.next()),
            title,
            level,
            clock.instant().truncatedTo(ChronoUnit.MICROS));
    try {
      registration.ensureCanRegister(position);
      positions.save(position);
    } catch (DomainException e) {
      throw OrganizationErrors.translate(e);
    }
    return PositionView.from(position);
  }

  private static <T> T validated(List<FieldError> errors, Supplier<T> factory) {
    try {
      return factory.get();
    } catch (DomainValidationException e) {
      errors.add(new FieldError(e.field(), e.getMessage()));
      return null;
    }
  }
}
