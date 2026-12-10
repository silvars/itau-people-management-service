package br.com.itau.people.interfaces.rest.shared;

/** Cabeçalho HTTP do identificador de correlação, de entrada e de saída (ADR-0019). */
public final class CorrelationHeader {

  public static final String NAME = "X-Correlation-ID";

  private CorrelationHeader() {}
}
