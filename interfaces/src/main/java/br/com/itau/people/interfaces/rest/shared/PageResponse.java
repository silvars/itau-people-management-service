package br.com.itau.people.interfaces.rest.shared;

import br.com.itau.people.application.shared.PageResult;
import java.util.List;
import java.util.function.Function;

/** Página de resultados na API; {@code page} é 0-based. Mesma forma para todas as listagens. */
public record PageResponse<T>(
    List<T> content, int page, int size, long totalElements, int totalPages) {

  public static <S, T> PageResponse<T> from(PageResult<S> result, Function<S, T> mapper) {
    return new PageResponse<>(
        result.content().stream().map(mapper).toList(),
        result.page(),
        result.size(),
        result.totalElements(),
        result.totalPages());
  }
}
