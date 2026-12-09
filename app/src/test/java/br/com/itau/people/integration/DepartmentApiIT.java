package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class DepartmentApiIT extends AbstractPostgresIT {

  private static final String TYPE_BASE = "https://people-management.example/problems/";

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;

  @BeforeEach
  void cleanDatabase() {
    jdbc.sql("delete from departments").update();
  }

  private ResultActions createDepartment(String json, String... headerNameAndValue)
      throws Exception {
    var request = post("/departments").contentType(MediaType.APPLICATION_JSON).content(json);
    for (int i = 0; i < headerNameAndValue.length; i += 2) {
      request.header(headerNameAndValue[i], headerNameAndValue[i + 1]);
    }
    return mvc.perform(request);
  }

  @Test
  void createsADepartmentAndPersistsIt() throws Exception {
    createDepartment("{\"name\":\"  Recursos Humanos \",\"costCenterCode\":\"rh01\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").isNotEmpty())
        .andExpect(jsonPath("$.name").value("Recursos Humanos"))
        .andExpect(jsonPath("$.costCenterCode").value("RH01"))
        .andExpect(jsonPath("$.createdAt").isNotEmpty());

    assertThat(
            jdbc.sql("select name_key from departments where cost_center_code = 'RH01'")
                .query(String.class)
                .single())
        .isEqualTo("recursos humanos");
  }

  @Test
  void acceptsTheExplicitDefaultApiVersion() throws Exception {
    createDepartment("{\"name\":\"Financeiro\",\"costCenterCode\":\"FIN01\"}", "API-Version", "1")
        .andExpect(status().isCreated());
  }

  @Test
  void rejectsAnUnsupportedApiVersionWithoutEchoingIt() throws Exception {
    createDepartment("{\"name\":\"Financeiro\",\"costCenterCode\":\"FIN01\"}", "API-Version", "2")
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("UNSUPPORTED_API_VERSION"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "unsupported-api-version"))
        .andExpect(jsonPath("$.supportedVersions[0]").value("1"))
        .andExpect(
            jsonPath("$.detail")
                .value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("2"))));
  }

  @Test
  void rejectsInvalidFieldsReportingEachOne() throws Exception {
    createDepartment("{\"name\":\"\",\"costCenterCode\":\"x\"}")
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "validation-error"))
        .andExpect(jsonPath("$.errors[0].field").value("name"))
        .andExpect(jsonPath("$.errors[1].field").value("costCenterCode"));
    assertThat(jdbc.sql("select count(*) from departments").query(Long.class).single()).isZero();
  }

  @Test
  void rejectsMissingFields() throws Exception {
    createDepartment("{}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors.length()").value(2));
  }

  @Test
  void rejectsMalformedJson() throws Exception {
    createDepartment("{not-json")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "malformed-request"));
  }

  @Test
  void rejectsAnotherMediaType() throws Exception {
    mvc.perform(post("/departments").contentType(MediaType.TEXT_PLAIN).content("x"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
  }

  @Test
  void rejectsDuplicateNameIgnoringCaseAndAccents() throws Exception {
    createDepartment("{\"name\":\"Tecnologia da Informação\",\"costCenterCode\":\"TI001\"}")
        .andExpect(status().isCreated());

    createDepartment("{\"name\":\"TECNOLOGIA DA INFORMACAO\",\"costCenterCode\":\"TI002\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DEPARTMENT_NAME_ALREADY_REGISTERED"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "department-name-already-registered"))
        .andExpect(jsonPath("$.instance").value("/departments"));
    assertThat(jdbc.sql("select count(*) from departments").query(Long.class).single())
        .isEqualTo(1L);
  }

  @Test
  void rejectsDuplicateCostCenter() throws Exception {
    createDepartment("{\"name\":\"Jurídico\",\"costCenterCode\":\"JUR01\"}")
        .andExpect(status().isCreated());

    createDepartment("{\"name\":\"Contencioso\",\"costCenterCode\":\"jur01\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DEPARTMENT_COST_CENTER_ALREADY_REGISTERED"));
  }

  @Test
  void unknownPathIsAProblemDetailNotFound() throws Exception {
    mvc.perform(get("/does-not-exist"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
        .andExpect(jsonPath("$.instance").value("/does-not-exist"));
  }

  @Test
  void unsupportedMethodIsAProblemDetail() throws Exception {
    mvc.perform(get("/departments"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
  }
}
