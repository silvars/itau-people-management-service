package br.com.itau.people.application.employee;

import java.time.Instant;
import java.util.UUID;

/** Uma linha do histórico do colaborador (RF-10): o efeito durável de um evento consumido. */
public record EmployeeHistoryEntry(
    UUID id,
    UUID eventId,
    UUID employeeId,
    String eventType,
    int schemaVersion,
    String payload,
    Instant occurredAt,
    Instant recordedAt) {}
