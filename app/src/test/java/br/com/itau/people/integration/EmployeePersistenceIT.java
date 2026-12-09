package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.itau.people.application.employee.EmployeeQueries;
import br.com.itau.people.application.employee.EmployeeView;
import br.com.itau.people.application.shared.PageQuery;
import br.com.itau.people.application.shared.PageResult;
import br.com.itau.people.domain.employee.Email;
import br.com.itau.people.domain.employee.Employee;
import br.com.itau.people.domain.employee.EmployeeEmailAlreadyRegisteredException;
import br.com.itau.people.domain.employee.EmployeeId;
import br.com.itau.people.domain.employee.EmployeeRepository;
import br.com.itau.people.domain.employee.EmployeeStatus;
import br.com.itau.people.domain.employee.PersonName;
import br.com.itau.people.domain.organization.DepartmentId;
import br.com.itau.people.domain.organization.DepartmentName;
import br.com.itau.people.domain.organization.DepartmentRepository;
import br.com.itau.people.domain.organization.PositionId;
import br.com.itau.people.domain.organization.PositionRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * O contexto sobe com Flyway aplicado e ddl-auto=validate: o schema da migration V3 casa com a
 * entidade {@code EmployeeJpaEntity}. Prova mapeamento, constraints e consultas contra PostgreSQL
 * real.
 */
@SpringBootTest
class EmployeePersistenceIT extends AbstractPostgresIT {

  private static final Instant T0 = Instant.parse("2026-12-09T10:00:00Z");

  @Autowired EmployeeRepository employees;
  @Autowired EmployeeQueries queries;
  @Autowired DepartmentRepository departmentRepository;
  @Autowired PositionRepository positionRepository;
  @Autowired JdbcClient jdbc;

  private UUID departmentId;
  private UUID positionId;

  @BeforeEach
  void cleanAndPrepareReferences() {
    EmployeeFixtures.clean(jdbc);
    departmentId = EmployeeFixtures.department(jdbc, "Recursos Humanos", "RH001");
    positionId = EmployeeFixtures.position(jdbc, "Analista de Pessoas", "PLENO");
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
  }

  private Employee employee(String email, UUID department, Instant createdAt) {
    return Employee.restore(
        new EmployeeId(UUID.randomUUID()),
        new PersonName("Ana Souza (sintético)"),
        new Email(email),
        new DepartmentId(department),
        new PositionId(positionId),
        EmployeeStatus.ACTIVE,
        createdAt);
  }

  private Employee employee(String email) {
    return employee(email, departmentId, T0);
  }

  @Test
  void flywayAppliedMigrationV3OnAnEmptyDatabase() {
    assertThat(
            jdbc.sql(
                    "select count(*) from flyway_schema_history "
                        + "where script like 'V3__%' and success = true")
                .query(Long.class)
                .single())
        .isEqualTo(1L);
  }

  @Test
  void createsTheDepartmentStatusIndex() {
    assertThat(
            jdbc.sql(
                    "select count(*) from pg_indexes where indexname = 'idx_employees_department_status'")
                .query(Long.class)
                .single())
        .isEqualTo(1L);
  }

  @Test
  void theOrganizationRepositoriesReportExistenceById() {
    assertThat(departmentRepository.existsById(new DepartmentId(departmentId))).isTrue();
    assertThat(departmentRepository.existsById(new DepartmentId(UUID.randomUUID()))).isFalse();
    assertThat(positionRepository.existsById(new PositionId(positionId))).isTrue();
    assertThat(positionRepository.existsById(new PositionId(UUID.randomUUID()))).isFalse();
  }

  @Test
  void savesAndRestoresEveryField() {
    Employee saved = employee("ana.souza@example.test");
    employees.save(saved);

    Employee found = employees.findById(saved.id()).orElseThrow();

    assertThat(found.id()).isEqualTo(saved.id());
    assertThat(found.name().value()).isEqualTo("Ana Souza (sintético)");
    assertThat(found.email().value()).isEqualTo("ana.souza@example.test");
    assertThat(found.departmentId().value()).isEqualTo(departmentId);
    assertThat(found.positionId().value()).isEqualTo(positionId);
    assertThat(found.status()).isEqualTo(EmployeeStatus.ACTIVE);
    assertThat(found.createdAt()).isEqualTo(T0);
    assertThat(employees.findById(new EmployeeId(UUID.randomUUID()))).isEmpty();
  }

  @Test
  void storesTheCreationInstantWithoutLoss() {
    Instant micros = Instant.parse("2026-12-09T10:00:00.123456Z");
    Employee saved = employee("micros@example.test", departmentId, micros);
    employees.save(saved);

    Instant stored =
        jdbc.sql("select created_at from employees where id = :id")
            .param("id", saved.id().value())
            .query(java.sql.Timestamp.class)
            .single()
            .toInstant();
    assertThat(stored).isEqualTo(micros);
  }

  @Test
  void aNewEmployeeStartsAtVersionZeroAndAStatusChangeIncrementsIt() {
    Employee saved = employee("ana@example.test");
    employees.save(saved);
    assertThat(version(saved)).isZero();

    Employee loaded = employees.findById(saved.id()).orElseThrow();
    loaded.deactivate(UUID.randomUUID(), T0.plusSeconds(60));
    employees.save(loaded);

    assertThat(version(saved)).isEqualTo(1L);
    assertThat(employees.findById(saved.id()).orElseThrow().status())
        .isEqualTo(EmployeeStatus.INACTIVE);
    assertThat(
            jdbc.sql("select status from employees where id = :id")
                .param("id", saved.id().value())
                .query(String.class)
                .single())
        .isEqualTo("INACTIVE");
  }

  private long version(Employee employee) {
    return jdbc.sql("select version from employees where id = :id")
        .param("id", employee.id().value())
        .query(Long.class)
        .single();
  }

  @Test
  void existsByEmailConsidersActiveAndInactiveEmployees() {
    Employee inactive = employee("inativo@example.test");
    inactive.deactivate(UUID.randomUUID(), T0);
    employees.save(inactive);
    employees.save(employee("ativo@example.test"));

    assertThat(employees.existsByEmail(new Email("INATIVO@example.test"))).isTrue();
    assertThat(employees.existsByEmail(new Email("ativo@example.test"))).isTrue();
    assertThat(employees.existsByEmail(new Email("outro@example.test"))).isFalse();
  }

  @Test
  void translatesAUniqueEmailViolationRaisedByTheDatabase() {
    employees.save(employee("ana@example.test"));

    assertThatThrownBy(() -> employees.save(employee("ana@example.test")))
        .isInstanceOf(EmployeeEmailAlreadyRegisteredException.class);
    assertThat(jdbc.sql("select count(*) from employees").query(Long.class).single()).isEqualTo(1L);
  }

  @Test
  void theDatabaseRejectsAnUnknownDepartmentOrPosition() {
    assertThatThrownBy(() -> employees.save(employee("a@example.test", UUID.randomUUID(), T0)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(jdbc.sql("select count(*) from employees").query(Long.class).single()).isZero();
  }

  @Test
  void listsInStableOrderWithPaginationTotals() {
    Employee first = employee("a1@example.test", departmentId, T0);
    Employee second = employee("a2@example.test", departmentId, T0.plusSeconds(10));
    Employee third = employee("a3@example.test", departmentId, T0.plusSeconds(20));
    employees.save(third);
    employees.save(first);
    employees.save(second);

    PageResult<EmployeeView> page0 = queries.findAll(new PageQuery(0, 2));
    PageResult<EmployeeView> page1 = queries.findAll(new PageQuery(1, 2));

    assertThat(ids(page0)).containsExactly(first.id().value(), second.id().value());
    assertThat(ids(page1)).containsExactly(third.id().value());
    assertThat(page0.totalElements()).isEqualTo(3);
    assertThat(page0.totalPages()).isEqualTo(2);
    assertThat(page1.page()).isEqualTo(1);
    assertThat(page1.size()).isEqualTo(2);
  }

  @Test
  void breaksCreationTimeTiesById() {
    UUID lowerId = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
    UUID higherId = UUID.fromString("00000000-0000-4000-8000-0000000000a2");
    employees.save(employeeWithId(higherId, "t2@example.test"));
    employees.save(employeeWithId(lowerId, "t1@example.test"));

    assertThat(ids(queries.findAll(new PageQuery(0, 10)))).containsExactly(lowerId, higherId);
  }

  private Employee employeeWithId(UUID id, String email) {
    return Employee.restore(
        new EmployeeId(id),
        new PersonName("Ana Souza (sintético)"),
        new Email(email),
        new DepartmentId(departmentId),
        new PositionId(positionId),
        EmployeeStatus.ACTIVE,
        T0);
  }

  @Test
  void filtersByStatus() {
    Employee active = employee("ativo@example.test");
    Employee inactive = employee("inativo@example.test");
    inactive.deactivate(UUID.randomUUID(), T0);
    employees.save(active);
    employees.save(inactive);

    PageResult<EmployeeView> actives =
        queries.findByStatus(EmployeeStatus.ACTIVE, new PageQuery(0, 10));
    PageResult<EmployeeView> inactives =
        queries.findByStatus(EmployeeStatus.INACTIVE, new PageQuery(0, 10));

    assertThat(ids(actives)).containsExactly(active.id().value());
    assertThat(ids(inactives)).containsExactly(inactive.id().value());
    assertThat(actives.totalElements()).isEqualTo(1);
  }

  @Test
  void searchesByDepartmentNameIgnoringCaseAndAccents() {
    UUID tech = EmployeeFixtures.department(jdbc, "Tecnologia da Informação", "TI001");
    Employee inHr = employee("rh@example.test", departmentId, T0);
    Employee inTech = employee("ti@example.test", tech, T0.plusSeconds(5));
    employees.save(inHr);
    employees.save(inTech);

    PageResult<EmployeeView> hr =
        queries.findByDepartmentName(new DepartmentName("RECURSOS HUMANOS"), new PageQuery(0, 10));
    PageResult<EmployeeView> technology =
        queries.findByDepartmentName(
            new DepartmentName("tecnologia da informacao"), new PageQuery(0, 10));

    assertThat(ids(hr)).containsExactly(inHr.id().value());
    assertThat(ids(technology)).containsExactly(inTech.id().value());
  }

  @Test
  void searchByAnUnknownDepartmentIsAnEmptyPage() {
    employees.save(employee("rh@example.test"));

    PageResult<EmployeeView> result =
        queries.findByDepartmentName(new DepartmentName("Inexistente"), new PageQuery(0, 10));

    assertThat(result.content()).isEmpty();
    assertThat(result.totalElements()).isZero();
  }

  @Test
  void searchPaginatesWithinTheDepartment() {
    for (int i = 0; i < 3; i++) {
      employees.save(employee("rh" + i + "@example.test", departmentId, T0.plusSeconds(i)));
    }

    PageResult<EmployeeView> page1 =
        queries.findByDepartmentName(new DepartmentName("Recursos Humanos"), new PageQuery(1, 2));

    assertThat(page1.content()).hasSize(1);
    assertThat(page1.totalElements()).isEqualTo(3);
    assertThat(page1.totalPages()).isEqualTo(2);
  }

  @Test
  void viewsExposeTheStoredValues() {
    Employee saved = employee("ana@example.test", departmentId, T0);
    employees.save(saved);

    EmployeeView view = queries.findAll(new PageQuery(0, 10)).content().get(0);

    assertThat(view.id()).isEqualTo(saved.id().value());
    assertThat(view.name()).isEqualTo("Ana Souza (sintético)");
    assertThat(view.email()).isEqualTo("ana@example.test");
    assertThat(view.departmentId()).isEqualTo(departmentId);
    assertThat(view.positionId()).isEqualTo(positionId);
    assertThat(view.status()).isEqualTo("ACTIVE");
    assertThat(view.createdAt()).isEqualTo(T0);
  }

  private static List<UUID> ids(PageResult<EmployeeView> page) {
    return page.content().stream().map(EmployeeView::id).toList();
  }
}
