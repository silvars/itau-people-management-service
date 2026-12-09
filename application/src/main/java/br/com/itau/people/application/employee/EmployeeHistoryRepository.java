package br.com.itau.people.application.employee;

/** Porta do histórico de eventos do colaborador (ADR-0008). */
public interface EmployeeHistoryRepository {

  /**
   * Grava a entrada só se nenhuma outra com o mesmo {@code eventId} existir. A verificação e a
   * gravação são uma única operação atômica do banco (UNIQUE em {@code event_id}): é ela que torna
   * o consumo idempotente, inclusive entre instâncias concorrentes.
   *
   * @return {@code true} se a entrada foi gravada; {@code false} se o evento já estava registrado
   */
  boolean appendIfAbsent(EmployeeHistoryEntry entry);
}
