package br.com.itau.people.integration;

import java.time.Instant;
import java.util.UUID;

/**
 * Envelopes de referência (spec §7.2) para os ITs de consumo: o mesmo formato que o relay publica.
 */
final class EmployeeEventEnvelopes {

  /** Instante fixo (precisão de microssegundos): permite comparar com o que foi gravado. */
  static final Instant OCCURRED_AT = Instant.parse("2026-01-15T12:00:00Z");

  private EmployeeEventEnvelopes() {}

  static String created(UUID eventId, UUID employeeId) {
    return envelope(
        eventId,
        "EmployeeCreatedEvent",
        1,
        employeeId,
        "{\"employeeId\":\"%s\",\"departmentId\":\"%s\",\"positionId\":\"%s\",\"status\":\"ACTIVE\"}"
            .formatted(employeeId, UUID.randomUUID(), UUID.randomUUID()));
  }

  static String statusChanged(UUID eventId, UUID employeeId) {
    return envelope(
        eventId,
        "EmployeeStatusChangedEvent",
        1,
        employeeId,
        "{\"employeeId\":\"%s\",\"previousStatus\":\"ACTIVE\",\"newStatus\":\"INACTIVE\"}"
            .formatted(employeeId));
  }

  static String withSchemaVersion(UUID eventId, UUID employeeId, int schemaVersion) {
    return envelope(eventId, "EmployeeCreatedEvent", schemaVersion, employeeId, "{}");
  }

  private static String envelope(
      UUID eventId, String eventType, int schemaVersion, UUID employeeId, String payload) {
    return ("{\"eventId\":\"%s\",\"eventType\":\"%s\",\"schemaVersion\":%d,"
            + "\"occurredAt\":\"%s\",\"aggregateType\":\"Employee\",\"aggregateId\":\"%s\","
            + "\"payload\":%s}")
        .formatted(eventId, eventType, schemaVersion, OCCURRED_AT, employeeId, payload);
  }
}
