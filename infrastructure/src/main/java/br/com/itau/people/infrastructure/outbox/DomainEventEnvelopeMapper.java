package br.com.itau.people.infrastructure.outbox;

import br.com.itau.people.domain.employee.EmployeeCreatedEvent;
import br.com.itau.people.domain.employee.EmployeeStatusChangedEvent;
import br.com.itau.people.domain.shared.DomainEvent;

/**
 * EXPERIMENTAL (fatia 4.3). Converte um {@link DomainEvent} no envelope externo (spec §7.2),
 * desacoplado das classes de domínio (ADR-0007, item 4). Serialização manual: o módulo
 * `infrastructure` **não declara Jackson hoje** (confirmado em `infrastructure/pom.xml` — só
 * `spring-boot-starter-data-jpa`/`flyway`/`postgresql`; `jackson-databind` só chega
 * transitivamente via `spring-boot-starter-webmvc`, dependência de `interfaces`, não de
 * `infrastructure`). Adicionar essa dependência é uma decisão de implementação real (fatia 4.4),
 * fora do escopo desta rodada ("não instalar dependências"); por isso o JSON é montado por
 * concatenação de string aqui — **não é o que a skill deve recomendar para produção** (ver achado
 * P2 da nota da sessão).
 *
 * <p>Cada tipo de evento precisa de um ramo aqui. Com 2 tipos isso é trivial; a skill precisa
 * decidir, com uma 3ª ou 4ª ocorrência real, se este {@code switch} cresce sem problema ou se
 * merece virar um registro de mapeadores por tipo (achado P4).
 */
final class DomainEventEnvelopeMapper {

  private DomainEventEnvelopeMapper() {}

  static Envelope toEnvelope(DomainEvent event) {
    if (event instanceof EmployeeCreatedEvent e) {
      String payload =
          json(
              "employeeId", e.employeeId().value(),
              "departmentId", e.departmentId().value(),
              "positionId", e.positionId().value(),
              "status", e.status().name());
      return new Envelope(e.eventId(), "EmployeeCreatedEvent", "Employee", e.employeeId().value(), payload);
    }
    if (event instanceof EmployeeStatusChangedEvent e) {
      String payload =
          json(
              "employeeId", e.employeeId().value(),
              "previousStatus", e.previousStatus().name(),
              "newStatus", e.newStatus().name());
      return new Envelope(
          e.eventId(), "EmployeeStatusChangedEvent", "Employee", e.employeeId().value(), payload);
    }
    // Nenhum evento de outro módulo existe ainda; um tipo desconhecido chegando aqui é uma falha
    // de programação (novo evento sem o ramo correspondente), não uma condição de negócio.
    throw new IllegalArgumentException("Tipo de evento sem mapeamento de envelope: " + event.getClass());
  }

  /**
   * Monta {@code {"k1":"v1","k2":"v2",...}} a partir de pares chave/valor. Deliberadamente sem
   * escaping genérico: todo valor aqui é {@code UUID} ou nome de {@code enum}, nunca texto livre
   * (nome/e-mail do colaborador nunca chegam a este método — RN-11).
   */
  private static String json(Object... pairs) {
    StringBuilder sb = new StringBuilder("{");
    for (int i = 0; i < pairs.length; i += 2) {
      if (i > 0) {
        sb.append(',');
      }
      sb.append('"').append(pairs[i]).append("\":\"").append(pairs[i + 1]).append('"');
    }
    return sb.append('}').toString();
  }

  record Envelope(
      java.util.UUID eventId, String eventType, String aggregateType, java.util.UUID aggregateId, String payload) {}
}
