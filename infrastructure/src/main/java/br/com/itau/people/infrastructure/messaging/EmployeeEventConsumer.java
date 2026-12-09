package br.com.itau.people.infrastructure.messaging;

import br.com.itau.people.application.employee.HistoryRecordResult;
import br.com.itau.people.application.employee.RecordEmployeeHistoryCommand;
import br.com.itau.people.application.employee.usecase.RecordEmployeeHistory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Consumo de um evento de colaborador, independente do transporte: lê o envelope, chama o caso de
 * uso e emite o log estruturado (RF-09, ADR-0008). Os adaptadores de entrada (Kafka, em processo)
 * só entregam a mensagem aqui; nenhuma regra de negócio vive neles nem aqui — a única regra é do
 * caso de uso. O log fica neste adaptador porque {@code application} não tem logger
 * (bannedDependencies) e traz só identificadores e dados de transição (RN-11).
 *
 * <p>Falhas propagam: o adaptador de entrada decide entre nova tentativa e DLT. Só a confirmação da
 * mensagem ao broker, feita depois que {@link #consume} retorna, encerra a entrega.
 */
@Component
class EmployeeEventConsumer {

  private static final Logger log = LoggerFactory.getLogger(EmployeeEventConsumer.class);

  private final RecordEmployeeHistory recordEmployeeHistory;
  private final EmployeeEventEnvelopeReader reader;

  EmployeeEventConsumer(RecordEmployeeHistory recordEmployeeHistory, ObjectMapper objectMapper) {
    this.recordEmployeeHistory = recordEmployeeHistory;
    this.reader = new EmployeeEventEnvelopeReader(objectMapper);
  }

  /**
   * @throws MalformedEventException se a mensagem não for um envelope válido (não recuperável)
   * @throws br.com.itau.people.application.employee.UnsupportedEventException se o tipo ou a versão
   *     não forem suportados (não recuperável)
   */
  void consume(String envelopeJson) {
    RecordEmployeeHistoryCommand command = reader.read(envelopeJson);
    HistoryRecordResult result = recordEmployeeHistory.execute(command);
    if (result == HistoryRecordResult.RECORDED) {
      log.info(
          "event.recorded eventId={} eventType={} schemaVersion={} employeeId={} occurredAt={}",
          command.eventId(),
          command.eventType(),
          command.schemaVersion(),
          command.employeeId(),
          command.occurredAt());
    } else {
      log.info(
          "event.duplicate_ignored eventId={} eventType={} employeeId={}",
          command.eventId(),
          command.eventType(),
          command.employeeId());
    }
  }
}
