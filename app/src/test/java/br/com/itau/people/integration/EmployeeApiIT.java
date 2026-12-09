package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Testes específicos de {@code /employees}. Comportamentos transversais do contrato (mídia não
 * suportada, rota/método inexistentes, versão não suportada) já estão provados contra o mesmo
 * {@code ApiExceptionHandler} em {@code DepartmentApiIT} e não são repetidos aqui (ADR-0009 é um
 * único advice compartilhado).
 */
@SpringBootTest
@AutoConfigureMockMvc
class EmployeeApiIT extends AbstractPostgresIT {

  private static final String TYPE_BASE = "https://people-management.example/problems/";

  @Autowired MockMvc mvc;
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

  private static String body(String name, String email, Object department, Object position) {
    return "{\"name\":\"%s\",\"email\":\"%s\",\"departmentId\":%s,\"positionId\":%s}"
        .formatted(name, email, quoted(department), quoted(position));
  }

  private static String quoted(Object value) {
    return value == null ? "null" : "\"" + value + "\"";
  }

  private ResultActions createEmployee(String json) throws Exception {
    return mvc.perform(post("/employees").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private String createValidEmployee(String email) throws Exception {
    String response =
        createEmployee(body("Ana Souza (sintético)", email, departmentId, positionId))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return JsonPath.read(response, "$.id");
  }

  private long count(String where) {
    return jdbc.sql("select count(*) from employees " + where).query(Long.class).single();
  }

  // POST /employees

  @Test
  void createsAnActiveEmployeeAndPersistsItNormalized() throws Exception {
    createEmployee(
            body("  Ana Souza (sintético) ", "  Ana.Souza@Example.TEST ", departmentId, positionId))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").isNotEmpty())
        .andExpect(jsonPath("$.name").value("Ana Souza (sintético)"))
        .andExpect(jsonPath("$.email").value("ana.souza@example.test"))
        .andExpect(jsonPath("$.departmentId").value(departmentId.toString()))
        .andExpect(jsonPath("$.positionId").value(positionId.toString()))
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andExpect(jsonPath("$.createdAt").isNotEmpty());

    assertThat(
            jdbc.sql("select status from employees where email = 'ana.souza@example.test'")
                .query(String.class)
                .single())
        .isEqualTo("ACTIVE");
  }

  @Test
  void rejectsInvalidFieldsReportingEachOne() throws Exception {
    createEmployee("{\"name\":\" \",\"email\":\"sem-arroba\"}")
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "validation-error"))
        .andExpect(jsonPath("$.errors[0].field").value("name"))
        .andExpect(jsonPath("$.errors[1].field").value("email"))
        .andExpect(jsonPath("$.errors[2].field").value("departmentId"))
        .andExpect(jsonPath("$.errors[3].field").value("positionId"));
    assertThat(count("")).isZero();
  }

  @Test
  void rejectsAMalformedReferenceIdAsAMalformedRequest() throws Exception {
    createEmployee(body("Ana Souza", "ana@example.test", "nao-e-uuid", positionId))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
  }

  @Test
  void rejectsAnUnknownDepartmentWith422() throws Exception {
    createEmployee(body("Ana Souza", "ana@example.test", UUID.randomUUID(), positionId))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("DEPARTMENT_NOT_FOUND"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "department-not-found"))
        .andExpect(jsonPath("$.instance").value("/employees"));
    assertThat(count("")).isZero();
  }

  @Test
  void rejectsAnUnknownPositionWith422() throws Exception {
    createEmployee(body("Ana Souza", "ana@example.test", departmentId, UUID.randomUUID()))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("POSITION_NOT_FOUND"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "position-not-found"))
        .andExpect(jsonPath("$.instance").value("/employees"));
    assertThat(count("")).isZero();
  }

  @Test
  void rejectsADuplicateEmailIgnoringCaseWithoutEchoingIt() throws Exception {
    createValidEmployee("ana@example.test");

    String response =
        createEmployee(body("Outra Pessoa", "ANA@Example.test", departmentId, positionId))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("EMPLOYEE_EMAIL_ALREADY_REGISTERED"))
            .andExpect(jsonPath("$.type").value(TYPE_BASE + "employee-email-already-registered"))
            .andExpect(jsonPath("$.instance").value("/employees"))
            .andExpect(jsonPath("$.detail").value("Já existe colaborador com este e-mail."))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(response).doesNotContainIgnoringCase("ana@example.test");
    assertThat(count("")).isEqualTo(1L);
  }

  @Test
  void rejectsTheEmailOfAnInactiveEmployee() throws Exception {
    String id = createValidEmployee("ana@example.test");
    mvc.perform(delete("/employees/" + id)).andExpect(status().isNoContent());

    createEmployee(body("Outra Pessoa", "ana@example.test", departmentId, positionId))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMPLOYEE_EMAIL_ALREADY_REGISTERED"));
  }

  // GET /employees

  @Test
  void listsEmployeesWithDefaultPagination() throws Exception {
    createValidEmployee("a1@example.test");
    createValidEmployee("a2@example.test");

    mvc.perform(get("/employees"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(2))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(20))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.totalPages").value(1))
        .andExpect(jsonPath("$.content[0].status").value("ACTIVE"));
  }

  @Test
  void paginatesWithoutRepeatingOrSkippingEmployees() throws Exception {
    createValidEmployee("a1@example.test");
    createValidEmployee("a2@example.test");
    createValidEmployee("a3@example.test");

    String first =
        mvc.perform(get("/employees").param("page", "0").param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(2))
            .andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String second =
        mvc.perform(get("/employees").param("page", "1").param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andReturn()
            .getResponse()
            .getContentAsString();

    List<String> ids = new ArrayList<>();
    ids.addAll(JsonPath.read(first, "$.content[*].id"));
    ids.addAll(JsonPath.read(second, "$.content[*].id"));
    assertThat(ids).doesNotHaveDuplicates().hasSize(3);
  }

  @Test
  void filtersByStatusIgnoringCase() throws Exception {
    createValidEmployee("ativo@example.test");
    String inactiveId = createValidEmployee("inativo@example.test");
    mvc.perform(delete("/employees/" + inactiveId)).andExpect(status().isNoContent());

    mvc.perform(get("/employees").param("status", "inactive"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.content[0].id").value(inactiveId))
        .andExpect(jsonPath("$.content[0].status").value("INACTIVE"));
    mvc.perform(get("/employees").param("status", "ACTIVE"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.content[0].status").value("ACTIVE"));
  }

  @Test
  void rejectsInvalidListParametersWithoutEchoingThem() throws Exception {
    String response =
        mvc.perform(get("/employees").param("status", "SUSPENSO"))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
            .andExpect(jsonPath("$.type").value(TYPE_BASE + "invalid-parameter"))
            .andExpect(jsonPath("$.instance").value("/employees"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(response).doesNotContain("SUSPENSO");
    mvc.perform(get("/employees").param("page", "-1"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    mvc.perform(get("/employees").param("size", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    mvc.perform(get("/employees").param("size", "101"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    mvc.perform(get("/employees").param("page", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
  }

  // GET /employees/search

  @Test
  void searchesByDepartmentNameIgnoringCase() throws Exception {
    String id = createValidEmployee("rh@example.test");
    UUID tech = EmployeeFixtures.department(jdbc, "Tecnologia", "TI001");
    createEmployee(body("Beto Lima", "ti@example.test", tech, positionId))
        .andExpect(status().isCreated());

    mvc.perform(get("/employees/search").param("department", "RECURSOS humanos"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.content[0].id").value(id))
        .andExpect(jsonPath("$.totalElements").value(1));
  }

  @Test
  void searchByAnUnknownDepartmentIsAnEmptyPage() throws Exception {
    createValidEmployee("rh@example.test");

    mvc.perform(get("/employees/search").param("department", "Inexistente"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(0))
        .andExpect(jsonPath("$.totalElements").value(0))
        .andExpect(jsonPath("$.totalPages").value(0));
  }

  @Test
  void searchRequiresANonBlankDepartment() throws Exception {
    mvc.perform(get("/employees/search"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
        .andExpect(jsonPath("$.instance").value("/employees/search"));
    mvc.perform(get("/employees/search").param("department", "   "))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
  }

  @Test
  void searchPaginates() throws Exception {
    createValidEmployee("a1@example.test");
    createValidEmployee("a2@example.test");
    createValidEmployee("a3@example.test");

    mvc.perform(
            get("/employees/search")
                .param("department", "Recursos Humanos")
                .param("page", "1")
                .param("size", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(1))
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(2));
  }

  // DELETE /employees/{id}

  @Test
  void deactivatesAnActiveEmployeeLogicallyWithoutRemovingIt() throws Exception {
    String id = createValidEmployee("ana@example.test");

    mvc.perform(delete("/employees/" + id)).andExpect(status().isNoContent());

    assertThat(count("where id = cast('" + id + "' as uuid) and status = 'INACTIVE'"))
        .isEqualTo(1L);
    assertThat(count("")).isEqualTo(1L);
  }

  @Test
  void deactivatingAnInactiveEmployeeIsIdempotentAndWritesNothing() throws Exception {
    String id = createValidEmployee("ana@example.test");
    mvc.perform(delete("/employees/" + id)).andExpect(status().isNoContent());
    long versionAfterFirst = version(id);

    mvc.perform(delete("/employees/" + id)).andExpect(status().isNoContent());

    assertThat(version(id)).isEqualTo(versionAfterFirst);
    assertThat(count("where id = cast('" + id + "' as uuid) and status = 'INACTIVE'"))
        .isEqualTo(1L);
  }

  private long version(String id) {
    return jdbc.sql("select version from employees where id = cast(:id as uuid)")
        .param("id", id)
        .query(Long.class)
        .single();
  }

  @Test
  void reportsAnUnknownEmployeeAs404() throws Exception {
    mvc.perform(delete("/employees/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("EMPLOYEE_NOT_FOUND"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "employee-not-found"));
  }

  @Test
  void rejectsAnIdThatIsNotAUuid() throws Exception {
    mvc.perform(delete("/employees/nao-e-uuid"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
        .andExpect(jsonPath("$.instance").value("/employees/nao-e-uuid"));
  }
}
