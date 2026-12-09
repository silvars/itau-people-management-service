package br.com.itau.people.application.employee;

/** Resultado do registro de um evento no histórico: duplicata não é erro (ADR-0008). */
public enum HistoryRecordResult {
  RECORDED,
  DUPLICATE_IGNORED
}
