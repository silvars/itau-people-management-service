package br.com.itau.people.application.shared;

/** Paginação pedida pelo cliente: {@code page} começa em 0; {@code size} vai de 1 a 100. */
public record PageQuery(int page, int size) {

  public static final int MAX_SIZE = 100;

  public PageQuery {
    if (page < 0) {
      throw new InvalidParameterException("page");
    }
    if (size < 1 || size > MAX_SIZE) {
      throw new InvalidParameterException("size");
    }
  }
}
