package br.com.itau.people.domain.organization;

import br.com.itau.people.domain.shared.DomainValidationException;
import java.util.Locale;

/** Nível de senioridade do cargo (RN-07). Enumeração fechada: só os três valores do desafio. */
public enum SeniorityLevel {
  JUNIOR,
  PLENO,
  SENIOR;

  /**
   * Converte o valor recebido pela API (trim + maiúsculas) para o nível correspondente, ou falha
   * com {@link DomainValidationException} usando o nome do campo da API ({@code "level"}).
   */
  public static SeniorityLevel from(String value) {
    if (value == null || value.isBlank()) {
      throw new DomainValidationException("level", "é obrigatório");
    }
    String normalized = value.trim().toUpperCase(Locale.ROOT);
    try {
      return SeniorityLevel.valueOf(normalized);
    } catch (IllegalArgumentException e) {
      throw new DomainValidationException("level", "deve ser um de: JUNIOR, PLENO, SENIOR");
    }
  }
}
