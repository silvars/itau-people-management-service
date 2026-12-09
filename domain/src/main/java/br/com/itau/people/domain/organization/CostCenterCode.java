package br.com.itau.people.domain.organization;

import br.com.itau.people.domain.shared.DomainValidationException;
import java.util.Locale;
import java.util.regex.Pattern;

/** Código de centro de custo: 4 a 12 caracteres alfanuméricos, normalizado para maiúsculas. */
public record CostCenterCode(String value) {

  private static final Pattern FORMAT = Pattern.compile("^[A-Z0-9]{4,12}$");

  public CostCenterCode {
    if (value == null || value.isBlank()) {
      throw new DomainValidationException("costCenterCode", "é obrigatório");
    }
    value = value.trim().toUpperCase(Locale.ROOT);
    if (!FORMAT.matcher(value).matches()) {
      throw new DomainValidationException(
          "costCenterCode", "deve ter de 4 a 12 caracteres alfanuméricos");
    }
  }
}
