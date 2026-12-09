package br.com.itau.people.application.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.employee.usecase.SearchEmployeesByDepartment;
import br.com.itau.people.application.shared.InvalidParameterException;
import br.com.itau.people.application.shared.PageResult;
import org.junit.jupiter.api.Test;

class SearchEmployeesByDepartmentTest {

  private final RecordingEmployeeQueries queries = new RecordingEmployeeQueries();
  private final SearchEmployeesByDepartment useCase = new SearchEmployeesByDepartment(queries);

  @Test
  void searchesByTheNormalizedDepartmentName() {
    PageResult<EmployeeView> result =
        useCase.execute(new SearchEmployeesQuery("  Recursos Humanos ", 1, 5));

    assertThat(queries.lastCall).isEqualTo("findByDepartmentName");
    assertThat(queries.lastDepartmentName.value()).isEqualTo("Recursos Humanos");
    assertThat(queries.lastDepartmentName.key()).isEqualTo("recursos humanos");
    assertThat(queries.lastPage.page()).isEqualTo(1);
    assertThat(queries.lastPage.size()).isEqualTo(5);
    assertThat(result.content()).containsExactly(RecordingEmployeeQueries.VIEW);
  }

  @Test
  void rejectsAMissingOrBlankDepartment() {
    for (String department : new String[] {null, "", "   "}) {
      assertThatThrownBy(() -> useCase.execute(new SearchEmployeesQuery(department, 0, 20)))
          .isInstanceOfSatisfying(
              InvalidParameterException.class,
              e -> assertThat(e.parameter()).isEqualTo("department"));
    }
    assertThat(queries.lastCall).isNull();
  }

  @Test
  void aNameThatCannotExistYieldsAnEmptyPageWithoutQuerying() {
    PageResult<EmployeeView> tooShort = useCase.execute(new SearchEmployeesQuery("R", 3, 7));
    PageResult<EmployeeView> tooLong =
        useCase.execute(new SearchEmployeesQuery("x".repeat(101), 0, 20));

    assertThat(tooShort.content()).isEmpty();
    assertThat(tooShort.totalElements()).isZero();
    assertThat(tooShort.page()).isEqualTo(3);
    assertThat(tooShort.size()).isEqualTo(7);
    assertThat(tooLong.content()).isEmpty();
    assertThat(queries.lastCall).isNull();
  }

  @Test
  void rejectsPageAndSizeOutOfRange() {
    assertThatThrownBy(() -> useCase.execute(new SearchEmployeesQuery("RH", -1, 20)))
        .isInstanceOfSatisfying(
            InvalidParameterException.class, e -> assertThat(e.parameter()).isEqualTo("page"));
    assertThatThrownBy(() -> useCase.execute(new SearchEmployeesQuery("RH", 0, 101)))
        .isInstanceOfSatisfying(
            InvalidParameterException.class, e -> assertThat(e.parameter()).isEqualTo("size"));
  }
}
