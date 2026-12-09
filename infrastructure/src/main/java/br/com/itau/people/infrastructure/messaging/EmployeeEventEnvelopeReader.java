package br.com.itau.people.infrastructure.messaging;

import br.com.itau.people.application.employee.RecordEmployeeHistoryCommand;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Lê o envelope externo (spec §7.2) e o traduz no comando do caso de uso. Só traduz formato: tipos
 * e versões que a aplicação suporta são decisão de {@code RecordEmployeeHistory}. Campos
 * desconhecidos são ignorados (evolução compatível, spec §7.2). O colaborador do histórico é o
 * {@code aggregateId} do envelope.
 */
final class EmployeeEventEnvelopeReader {

  private final ObjectMapper objectMapper;

  EmployeeEventEnvelopeReader(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  RecordEmployeeHistoryCommand read(String envelopeJson) {
    if (envelopeJson == null) {
      throw new MalformedEventException("Mensagem sem corpo");
    }
    try {
      JsonNode root = objectMapper.readTree(envelopeJson);
      if (root == null || !root.isObject()) {
        throw new MalformedEventException("O envelope não é um objeto JSON");
      }
      JsonNode payload = root.get("payload");
      if (payload == null || !payload.isObject()) {
        throw new MalformedEventException("Campo obrigatório ausente ou inválido: payload");
      }
      return new RecordEmployeeHistoryCommand(
          uuid(root, "eventId"),
          text(root, "eventType"),
          integer(root, "schemaVersion"),
          uuid(root, "aggregateId"),
          instant(root, "occurredAt"),
          objectMapper.writeValueAsString(payload));
    } catch (JacksonException e) {
      throw new MalformedEventException("JSON inválido", e);
    }
  }

  private static String text(JsonNode root, String field) {
    JsonNode node = root.get(field);
    if (node == null || !node.isString() || node.stringValue().isBlank()) {
      throw new MalformedEventException("Campo obrigatório ausente ou inválido: " + field);
    }
    return node.stringValue();
  }

  private static int integer(JsonNode root, String field) {
    JsonNode node = root.get(field);
    if (node == null || !node.isInt()) {
      throw new MalformedEventException("Campo obrigatório ausente ou inválido: " + field);
    }
    return node.intValue();
  }

  private static UUID uuid(JsonNode root, String field) {
    String value = text(root, field);
    try {
      return UUID.fromString(value);
    } catch (IllegalArgumentException e) {
      throw new MalformedEventException("Campo com formato inválido (UUID): " + field, e);
    }
  }

  private static Instant instant(JsonNode root, String field) {
    String value = text(root, field);
    try {
      return Instant.parse(value);
    } catch (DateTimeParseException e) {
      throw new MalformedEventException("Campo com formato inválido (instante): " + field, e);
    }
  }
}
