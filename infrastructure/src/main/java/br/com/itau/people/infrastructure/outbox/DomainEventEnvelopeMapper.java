package br.com.itau.people.infrastructure.outbox;

import br.com.itau.people.domain.employee.EmployeeCreatedEvent;
import br.com.itau.people.domain.employee.EmployeeStatusChangedEvent;
import br.com.itau.people.domain.shared.DomainEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Converte um {@link DomainEvent} no payload do envelope externo (spec §7.2), desacoplado das
 * classes de domínio (ADR-0007, item 4): nunca serializa o <em>record</em> de domínio direto. Um
 * ramo por tipo de evento; com 2 tipos isso é trivial — decidir registro/visitor só na 3ª ou 4ª
 * ocorrência real (skill `event-driven-outbox`, item 3; AGENTS.md, "sem abstração especulativa").
 */
final class DomainEventEnvelopeMapper {

  record MappedEvent(
      String eventType, String aggregateType, UUID aggregateId, String payloadJson) {}

  private final ObjectMapper objectMapper;

  DomainEventEnvelopeMapper(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  MappedEvent toMappedEvent(DomainEvent event) {
    if (event instanceof EmployeeCreatedEvent e) {
      Map<String, Object> payload = new LinkedHashMap<>();
      payload.put("employeeId", e.employeeId().value());
      payload.put("departmentId", e.departmentId().value());
      payload.put("positionId", e.positionId().value());
      payload.put("status", e.status().name());
      return new MappedEvent(
          "EmployeeCreatedEvent", "Employee", e.employeeId().value(), writeJson(payload));
    }
    if (event instanceof EmployeeStatusChangedEvent e) {
      Map<String, Object> payload = new LinkedHashMap<>();
      payload.put("employeeId", e.employeeId().value());
      payload.put("previousStatus", e.previousStatus().name());
      payload.put("newStatus", e.newStatus().name());
      return new MappedEvent(
          "EmployeeStatusChangedEvent", "Employee", e.employeeId().value(), writeJson(payload));
    }
    // Nenhum evento de outro módulo existe ainda; um tipo desconhecido chegando aqui é falha de
    // programação (novo evento sem o ramo correspondente), não uma condição de negócio.
    throw new IllegalArgumentException(
        "Tipo de evento sem mapeamento de envelope: " + event.getClass());
  }

  private String writeJson(Object value) {
    try {
      return objectMapper.writeValueAsString(value);
    } catch (JacksonException e) {
      // Jackson 3 (tools.jackson) já lança exceção não verificada; ainda assim capturamos para dar
      // uma mensagem de domínio clara. Falha de programação (tipo não serializável), não um erro de
      // negócio: propaga sem traduzir, igual a um evento desconhecido acima.
      throw new IllegalStateException("Falha ao serializar o payload do evento", e);
    }
  }
}
