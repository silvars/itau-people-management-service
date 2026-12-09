package br.com.itau.people.domain.organization;

import br.com.itau.people.domain.shared.DomainValidationException;
import java.text.Normalizer;
import java.util.Locale;

/** Nome do departamento: 2 a 100 caracteres após {@code trim}. A unicidade usa {@link #key()}. */
public record DepartmentName(String value) {

  static final int MIN_LENGTH = 2;
  static final int MAX_LENGTH = 100;

  public DepartmentName {
    if (value == null || value.isBlank()) {
      throw new DomainValidationException("name", "é obrigatório");
    }
    value = value.trim();
    if (value.length() < MIN_LENGTH || value.length() > MAX_LENGTH) {
      throw new DomainValidationException(
          "name", "deve ter entre " + MIN_LENGTH + " e " + MAX_LENGTH + " caracteres");
    }
  }

  /** Forma normalizada (minúsculas, sem acentos) usada para unicidade sem diferenciar caixa. */
  public String key() {
    String decomposed = Normalizer.normalize(value, Normalizer.Form.NFD);
    return decomposed.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
  }
}
