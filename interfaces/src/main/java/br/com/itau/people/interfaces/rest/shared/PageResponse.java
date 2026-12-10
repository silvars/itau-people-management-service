package br.com.itau.people.interfaces.rest.shared;

import br.com.itau.people.application.shared.PageResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.function.Function;

/** Página de resultados na API; {@code page} é 0-based. Mesma forma para todas as listagens. */
@Schema(description = "Página de resultados; ordenação estável por createdAt e id.")
public record PageResponse<T>(
    @Schema(description = "Itens da página.") List<T> content,
    @Schema(description = "Página atual, a partir de 0.", example = "0") int page,
    @Schema(description = "Tamanho pedido da página.", example = "20") int size,
    @Schema(description = "Total de itens em todas as páginas.", example = "1") long totalElements,
    @Schema(description = "Total de páginas.", example = "1") int totalPages) {

  public static <S, T> PageResponse<T> from(PageResult<S> result, Function<S, T> mapper) {
    return new PageResponse<>(
        result.content().stream().map(mapper).toList(),
        result.page(),
        result.size(),
        result.totalElements(),
        result.totalPages());
  }
}
