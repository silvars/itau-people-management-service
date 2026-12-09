package br.com.itau.people.application.shared;

import java.util.List;

/** Uma página de resultados, independente de framework. */
public record PageResult<T>(List<T> content, int page, int size, long totalElements) {

  public PageResult {
    content = List.copyOf(content);
  }

  public static <T> PageResult<T> empty(PageQuery query) {
    return new PageResult<>(List.of(), query.page(), query.size(), 0);
  }

  public int totalPages() {
    return (int) ((totalElements + size - 1) / size);
  }
}
