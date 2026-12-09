package br.com.itau.people.infrastructure.persistence.employee;

import br.com.itau.people.application.employee.EmployeeHistoryEntry;
import br.com.itau.people.application.employee.EmployeeHistoryRepository;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Adaptador do histórico (ADR-0008). A idempotência é uma única instrução atômica: {@code INSERT …
 * ON CONFLICT DO NOTHING}. Capturar a violação de UNIQUE seria pior: no PostgreSQL ela aborta a
 * transação inteira, e o caso de uso teria de abandonar o que mais houvesse nela. Participa da
 * transação do caso de uso (o {@code JdbcClient} usa a conexão do gerenciador JPA).
 *
 * <p><b>Sem alvo de conflito explícito</b> (nada de {@code ON CONFLICT (event_id)}): o H2 (perfil
 * {@code local}, {@code MODE=PostgreSQL}) só reconhece a forma {@code ON CONFLICT DO NOTHING}, sem
 * lista de colunas — confirmado lendo o bytecode do parser do H2 2.5.252
 * (`org.h2.command.Parser#parseInsertCompatibility`, condicionado a `Mode.insertOnConflict`, que só
 * lê os tokens literais `ON CONFLICT DO NOTHING`) e, de forma executável, com um `INSERT` de teste
 * direto contra o motor H2: a forma com alvo lança {@code JdbcSQLSyntaxErrorException}; sem alvo,
 * funciona. O PostgreSQL aceita as duas formas — {@code conflict_target} é opcional na gramática do
 * `INSERT` (sem alvo, a cláusula vale para qualquer violação de índice único/exclusão da tabela).
 * Nesta tabela a única constraint de unicidade relevante ao negócio é {@code
 * uk_employee_events_event_id}; a PK ({@code id}) é um UUID gerado pela aplicação e não tem colisão
 * esperada, então omitir o alvo não muda o comportamento prático. Prova de portabilidade e de
 * concorrência real (sem SELECT-then-INSERT, sem capturar exceção): {@code
 * EmployeeHistoryIdempotencyTest} (H2 direto, sem Spring) e {@code EmployeeOutboxIT}/{@code
 * OutboxToKafkaFlowIT} (PostgreSQL real).
 *
 * <p>{@code occurred_at} e {@code recorded_at} são {@code timestamp with time zone}: o driver do
 * PostgreSQL não infere o tipo SQL de {@code Instant}, por isso o {@link OffsetDateTime} em UTC
 * (também aceito pelo H2, confirmado no mesmo teste direto).
 */
@Repository
class JdbcEmployeeHistoryRepository implements EmployeeHistoryRepository {

  private final JdbcClient jdbc;

  JdbcEmployeeHistoryRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public boolean appendIfAbsent(EmployeeHistoryEntry entry) {
    int inserted =
        jdbc.sql(
                "insert into employee_events (id, event_id, employee_id, event_type, "
                    + "schema_version, payload, occurred_at, recorded_at) values "
                    + "(:id, :eventId, :employeeId, :eventType, :schemaVersion, :payload, "
                    + ":occurredAt, :recordedAt) on conflict do nothing")
            .param("id", entry.id())
            .param("eventId", entry.eventId())
            .param("employeeId", entry.employeeId())
            .param("eventType", entry.eventType())
            .param("schemaVersion", entry.schemaVersion())
            .param("payload", entry.payload())
            .param("occurredAt", entry.occurredAt().atOffset(ZoneOffset.UTC))
            .param("recordedAt", entry.recordedAt().atOffset(ZoneOffset.UTC))
            .update();
    return inserted == 1;
  }
}
