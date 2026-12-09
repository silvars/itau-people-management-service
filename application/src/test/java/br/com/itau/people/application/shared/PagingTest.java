package br.com.itau.people.application.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PagingTest {

  @Test
  void pageQueryAcceptsTheBoundaries() {
    assertThat(new PageQuery(0, 1).size()).isEqualTo(1);
    assertThat(new PageQuery(7, PageQuery.MAX_SIZE).size()).isEqualTo(100);
  }

  @Test
  void pageQueryRejectsNegativePageAndSizeOutOfRange() {
    assertThatThrownBy(() -> new PageQuery(-1, 20))
        .isInstanceOfSatisfying(
            InvalidParameterException.class, e -> assertThat(e.parameter()).isEqualTo("page"));
    assertThatThrownBy(() -> new PageQuery(0, 0))
        .isInstanceOfSatisfying(
            InvalidParameterException.class, e -> assertThat(e.parameter()).isEqualTo("size"));
    assertThatThrownBy(() -> new PageQuery(0, 101))
        .isInstanceOfSatisfying(
            InvalidParameterException.class, e -> assertThat(e.parameter()).isEqualTo("size"));
  }

  @Test
  void totalPagesRoundsUp() {
    assertThat(new PageResult<>(List.of(), 0, 20, 0).totalPages()).isZero();
    assertThat(new PageResult<>(List.of(), 0, 20, 20).totalPages()).isEqualTo(1);
    assertThat(new PageResult<>(List.of(), 0, 20, 21).totalPages()).isEqualTo(2);
  }

  @Test
  void emptyKeepsThePageRequested() {
    PageResult<String> empty = PageResult.empty(new PageQuery(3, 7));

    assertThat(empty.content()).isEmpty();
    assertThat(empty.page()).isEqualTo(3);
    assertThat(empty.size()).isEqualTo(7);
    assertThat(empty.totalElements()).isZero();
  }

  @Test
  void contentIsACopyUnaffectedByLaterChangesToTheSource() {
    List<String> source = new ArrayList<>(List.of("a"));
    PageResult<String> result = new PageResult<>(source, 0, 20, 1);

    source.add("b");

    assertThat(result.content()).containsExactly("a");
  }
}
