package br.com.itau.people.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.domain.employee.EmployeeCreatedEvent;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.employee.EmployeeStatusChangedEvent;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.infrastructure.outbox.DomainEventEnvelopeMapper.Envelope;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * EXPERIMENTAL (fatia 4.3) — escrito para observar o mapeamento do envelope, **não executado**
 * nesta rodada (nenhum Maven foi rodado). Serve de evidência de leitura do código, não de
 * execução.
 *
 * <p><b>Achado real (não hipótese):</b> este teste fica no módulo {@code app}, não em {@code
 * infrastructure}, apesar de testar uma classe de {@code infrastructure.outbox} e de não precisar
 * de Spring nem de banco. Motivo: {@code infrastructure/pom.xml} não declara {@code
 * junit-jupiter}/{@code assertj-core} (nem de teste) — confirmado por leitura direta do arquivo.
 * O acesso ao {@code DomainEventEnvelopeMapper} (pacote-privado) funciona porque o classpath de
 * teste do `app` inclui o jar de `infrastructure` e o nome do pacote é idêntico; não é um padrão
 * já estabelecido no projeto, e sim um contorno desta baseline. A skill precisa decidir entre (a)
 * aceitar esse padrão, ou (b) dar a `infrastructure` suas próprias dependências de teste.
 */
class DomainEventEnvelopeMapperTest {

  private static final UUID EVENT_ID = UUID.randomUUID();
  private static final UUID EMPLOYEE_ID = UUID.randomUUID();
  private static final UUID DEPARTMENT_ID = UUID.randomUUID();
  private static final UUID POSITION_ID = UUID.randomUUID();
  private static final Instant NOW = Instant.parse("2026-12-09T22:10:00Z");

  @Test
  void mapsEmployeeCreatedEventToTheSpecEnvelopeShape() {
    EmployeeCreatedEvent event =
        new EmployeeCreatedEvent(
            EVENT_ID,
            NOW,
            new br.com.itau.people.domain.employee.EmployeeId(EMPLOYEE_ID),
            new DepartmentId(DEPARTMENT_ID),
            new PositionId(POSITION_ID),
            EmployeeStatus.ACTIVE);

    Envelope envelope = DomainEventEnvelopeMapper.toEnvelope(event);

    assertThat(envelope.eventId()).isEqualTo(EVENT_ID);
    assertThat(envelope.eventType()).isEqualTo("EmployeeCreatedEvent");
    assertThat(envelope.aggregateType()).isEqualTo("Employee");
    assertThat(envelope.aggregateId()).isEqualTo(EMPLOYEE_ID);
    assertThat(envelope.payload())
        .contains("\"employeeId\":\"" + EMPLOYEE_ID + "\"")
        .contains("\"departmentId\":\"" + DEPARTMENT_ID + "\"")
        .contains("\"positionId\":\"" + POSITION_ID + "\"")
        .contains("\"status\":\"ACTIVE\"");
  }

  @Test
  void mapsEmployeeStatusChangedEventWithoutTheEmployeeCreatedFields() {
    EmployeeStatusChangedEvent event =
        new EmployeeStatusChangedEvent(
            EVENT_ID,
            NOW,
            new br.com.itau.people.domain.employee.EmployeeId(EMPLOYEE_ID),
            EmployeeStatus.ACTIVE,
            EmployeeStatus.INACTIVE);

    Envelope envelope = DomainEventEnvelopeMapper.toEnvelope(event);

    assertThat(envelope.eventType()).isEqualTo("EmployeeStatusChangedEvent");
    assertThat(envelope.payload())
        .contains("\"previousStatus\":\"ACTIVE\"")
        .contains("\"newStatus\":\"INACTIVE\"")
        .doesNotContain("departmentId")
        .doesNotContain("positionId");
  }

  /**
   * Não há nenhum campo de nome/e-mail nos eventos de domínio (RN-11) — esta asserção prova a
   * ausência no envelope, não que o mapeador "sabe" filtrar PII (ele simplesmente nunca recebe
   * esses dados, porque o agregado já não os incluiu no evento desde a fatia 4.2).
   */
  @Test
  void payloadNeverContainsNameOrEmailBecauseTheDomainEventNeverCarriesThem() {
    EmployeeCreatedEvent event =
        new EmployeeCreatedEvent(
            EVENT_ID,
            NOW,
            new br.com.itau.people.domain.employee.EmployeeId(EMPLOYEE_ID),
            new DepartmentId(DEPARTMENT_ID),
            new PositionId(POSITION_ID),
            EmployeeStatus.ACTIVE);

    String payload = DomainEventEnvelopeMapper.toEnvelope(event).payload();

    assertThat(payload).doesNotContainIgnoringCase("name").doesNotContainIgnoringCase("email");
  }

  @Test
  void anUnknownEventTypeFailsLoudlyInsteadOfSilentlyDroppingTheEvent() {
    FakeDomainEvent unknown = () -> EVENT_ID;

    assertThatThrownBy(() -> DomainEventEnvelopeMapper.toEnvelope(unknown))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("sem mapeamento");
  }

  private interface FakeDomainEvent extends br.com.itau.people.domain.shared.DomainEvent {
    @Override
    default Instant occurredAt() {
      return NOW;
    }
  }
}
