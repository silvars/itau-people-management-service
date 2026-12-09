package br.com.itau.people.application.employee;

import java.time.Instant;
import java.util.UUID;

/**
 * Evento de colaborador já lido do envelope externo (spec §7.2) pelo adaptador de entrada. {@code
 * payload} é o JSON do campo {@code payload} do envelope, guardado como recebido: nunca carrega
 * nome nem e-mail (RN-11).
 */
public record RecordEmployeeHistoryCommand(
    UUID eventId,
    String eventType,
    int schemaVersion,
    UUID employeeId,
    Instant occurredAt,
    String payload) {}
