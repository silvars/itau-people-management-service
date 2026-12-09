package br.com.itau.people.application.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.employee.usecase.ListEmployees;
import br.com.itau.people.application.shared.InvalidParameterException;
import br.com.itau.people.application.shared.PageResult;
import br.com.itau.people.domain.employee.EmployeeStatus;
import org.junit.jupiter.api.Test;

class ListEmployeesTest {

  private final RecordingEmployeeQueries queries = new RecordingEmployeeQueries();
  private final ListEmployees useCase = new ListEmployees(queries);

  @Test
  void listsWithoutFilterWhenNoStatusIsGiven() {
    PageResult<EmployeeView> result = useCase.execute(new ListEmployeesQuery(null, 2, 10));

    assertThat(queries.lastCall).isEqualTo("findAll");
    assertThat(queries.lastPage.page()).isEqualTo(2);
    assertThat(queries.lastPage.size()).isEqualTo(10);
    assertThat(result.content()).containsExactly(RecordingEmployeeQueries.VIEW);
  }

  @Test
  void filtersByStatusIgnoringCaseAndSurroundingSpaces() {
    useCase.execute(new ListEmployeesQuery(" inactive ", 0, 20));

    assertThat(queries.lastCall).isEqualTo("findByStatus");
    assertThat(queries.lastStatus).isEqualTo(EmployeeStatus.INACTIVE);
  }

  @Test
  void rejectsAnUnknownOrBlankStatus() {
    for (String status : new String[] {"SUSPENDED", "", "  "}) {
      assertThatThrownBy(() -> useCase.execute(new ListEmployeesQuery(status, 0, 20)))
          .isInstanceOfSatisfying(
              InvalidParameterException.class, e -> assertThat(e.parameter()).isEqualTo("status"));
    }
    assertThat(queries.lastCall).isNull();
  }

  @Test
  void rejectsPageAndSizeOutOfRange() {
    assertThatThrownBy(() -> useCase.execute(new ListEmployeesQuery(null, -1, 20)))
        .isInstanceOfSatisfying(
            InvalidParameterException.class, e -> assertThat(e.parameter()).isEqualTo("page"));
    assertThatThrownBy(() -> useCase.execute(new ListEmployeesQuery(null, 0, 0)))
        .isInstanceOfSatisfying(
            InvalidParameterException.class, e -> assertThat(e.parameter()).isEqualTo("size"));
    assertThatThrownBy(() -> useCase.execute(new ListEmployeesQuery(null, 0, 101)))
        .isInstanceOfSatisfying(
            InvalidParameterException.class, e -> assertThat(e.parameter()).isEqualTo("size"));
    assertThat(queries.lastCall).isNull();
  }

  @Test
  void acceptsTheMaximumPageSize() {
    useCase.execute(new ListEmployeesQuery(null, 0, 100));

    assertThat(queries.lastPage.size()).isEqualTo(100);
  }
}
