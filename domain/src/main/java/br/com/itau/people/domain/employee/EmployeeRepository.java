package br.com.itau.people.domain.employee;

import java.util.Optional;

/** Porta de persistência do agregado {@link Employee}. */
public interface EmployeeRepository {

  /**
   * Grava o agregado. Devolve {@code true} quando esta chamada aplicou a mudança; {@code false}
   * quando uma gravação concorrente já deixou o registro no estado que esta chamada pretendia
   * persistir (Fase 5, gap A2) — o chamador não deve repetir efeitos colaterais (ex.: publicar
   * evento de novo) nesse caso. Um conflito concorrente que **não** resulte no estado esperado não
   * é resolvido aqui: o adaptador lança exceção.
   */
  boolean save(Employee employee);

  Optional<Employee> findById(EmployeeId id);

  /** Considera todos os colaboradores, inclusive os inativos (RN-01). */
  boolean existsByEmail(Email email);
}
