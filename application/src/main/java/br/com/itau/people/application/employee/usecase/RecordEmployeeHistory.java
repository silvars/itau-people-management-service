package br.com.itau.people.application.employee.usecase;

import br.com.itau.people.application.employee.EmployeeHistoryEntry;
import br.com.itau.people.application.employee.EmployeeHistoryRepository;
import br.com.itau.people.application.employee.HistoryRecordResult;
import br.com.itau.people.application.employee.RecordEmployeeHistoryCommand;
import br.com.itau.people.application.employee.UnsupportedEventException;
import br.com.itau.people.application.shared.CommandUseCase;
import br.com.itau.people.application.shared.IdGenerator;
import br.com.itau.people.domain.employee.EmployeeCreatedEvent;
import br.com.itau.people.domain.employee.EmployeeStatusChangedEvent;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Set;

/**
 * Registra no histórico (RF-10) um evento de colaborador consumido do broker. É a única regra do
 * consumo: aceitar só tipos e versão de esquema conhecidos e gravar uma única vez por {@code
 * eventId} (ADR-0008). A idempotência é do banco ({@link
 * EmployeeHistoryRepository#appendIfAbsent}), não de memória: a reentrega do mesmo evento devolve
 * {@link HistoryRecordResult#DUPLICATE_IGNORED} sem efeito algum. Roda na transação de escrita do
 * marcador (ADR-0015); o adaptador só confirma a mensagem ao broker depois que ela termina.
 */
public class RecordEmployeeHistory implements CommandUseCase {

  private static final int SUPPORTED_SCHEMA_VERSION = 1;
  private static final Set<String> SUPPORTED_EVENT_TYPES =
      Set.of(
          EmployeeCreatedEvent.class.getSimpleName(),
          EmployeeStatusChangedEvent.class.getSimpleName());

  private final EmployeeHistoryRepository history;
  private final IdGenerator ids;
  private final Clock clock;

  public RecordEmployeeHistory(EmployeeHistoryRepository history, IdGenerator ids, Clock clock) {
    this.history = history;
    this.ids = ids;
    this.clock = clock;
  }

  public HistoryRecordResult execute(RecordEmployeeHistoryCommand command) {
    Objects.requireNonNull(command, "command");
    if (!SUPPORTED_EVENT_TYPES.contains(command.eventType())
        || command.schemaVersion() != SUPPORTED_SCHEMA_VERSION) {
      throw new UnsupportedEventException(command.eventType(), command.schemaVersion());
    }
    boolean recorded =
        history.appendIfAbsent(
            new EmployeeHistoryEntry(
                ids.next(),
                command.eventId(),
                command.employeeId(),
                command.eventType(),
                command.schemaVersion(),
                command.payload(),
                command.occurredAt(),
                clock.instant().truncatedTo(ChronoUnit.MICROS)));
    return recorded ? HistoryRecordResult.RECORDED : HistoryRecordResult.DUPLICATE_IGNORED;
  }
}
