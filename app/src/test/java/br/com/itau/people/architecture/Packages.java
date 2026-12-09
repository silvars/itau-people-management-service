package br.com.itau.people.architecture;

/**
 * Identificadores de pacote usados pelas regras de arquitetura (convenção: README e ADR-0015/0017).
 */
final class Packages {

  static final String BASE = "br.com.itau.people";
  static final String DOMAIN = BASE + ".domain..";
  static final String APPLICATION = BASE + ".application..";
  static final String INFRASTRUCTURE = BASE + ".infrastructure..";
  static final String INTERFACES = BASE + ".interfaces..";
  static final String CONFIG = BASE + ".config..";
  static final String USE_CASES = BASE + ".application..usecase..";

  static final String[] SPRING_AND_JAKARTA = {"org.springframework..", "jakarta.."};

  private Packages() {}
}
