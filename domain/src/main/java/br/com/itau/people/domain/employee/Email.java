package br.com.itau.people.domain.employee;

import br.com.itau.people.domain.shared.DomainValidationException;
import java.util.Locale;

/**
 * E-mail do colaborador (RN-01): normalizado para minúsculas e sem espaços nas pontas, no formato
 * {@code local@dominio}. A validação é deliberadamente simples e linear (sem expressão regular):
 * aceita só ASCII, que cobre os endereços do cadastro, e não pretende implementar a RFC 5322.
 */
public record Email(String value) {

  static final int MAX_LENGTH = 254;
  private static final int MAX_LOCAL_LENGTH = 64;
  private static final int MAX_LABEL_LENGTH = 63;
  private static final String LOCAL_SPECIALS = "._%+-";

  public Email {
    if (value == null || value.isBlank()) {
      throw new DomainValidationException("email", "é obrigatório");
    }
    value = value.trim().toLowerCase(Locale.ROOT);
    if (!isValid(value)) {
      throw new DomainValidationException("email", "deve ser um e-mail válido");
    }
  }

  private static boolean isValid(String email) {
    int at = email.indexOf('@');
    return email.length() <= MAX_LENGTH
        && at > 0
        && at == email.lastIndexOf('@')
        && isValidLocalPart(email.substring(0, at))
        && isValidDomain(email.substring(at + 1));
  }

  private static boolean isValidLocalPart(String local) {
    return local.length() <= MAX_LOCAL_LENGTH
        && local.charAt(0) != '.'
        && local.charAt(local.length() - 1) != '.'
        && !local.contains("..")
        && local.chars().allMatch(c -> isLetterOrDigit(c) || LOCAL_SPECIALS.indexOf(c) >= 0);
  }

  private static boolean isValidDomain(String domain) {
    String[] labels = domain.split("\\.", -1);
    if (labels.length < 2) {
      return false;
    }
    for (String label : labels) {
      if (!isValidLabel(label)) {
        return false;
      }
    }
    return true;
  }

  private static boolean isValidLabel(String label) {
    return !label.isEmpty()
        && label.length() <= MAX_LABEL_LENGTH
        && label.charAt(0) != '-'
        && label.charAt(label.length() - 1) != '-'
        && label.chars().allMatch(c -> isLetterOrDigit(c) || c == '-');
  }

  private static boolean isLetterOrDigit(int c) {
    return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
  }

  /** Dado pessoal: o {@code toString} gerado pelo record o exporia em logs (RN-11). */
  @Override
  public String toString() {
    return "Email[***]";
  }
}
