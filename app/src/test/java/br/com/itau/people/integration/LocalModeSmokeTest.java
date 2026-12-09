package br.com.itau.people.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Smoke do modo `local` (H2, sem Docker). Prova que o modo de demonstração sobe, migra, carrega o
 * seed sintético e expõe a API e o Swagger. NÃO prova concorrência, Outbox nem Kafka (ADR-0016).
 */
@SpringBootTest(properties = "info.probe.synthetic=valor-sintetico-de-teste")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class LocalModeSmokeTest {

  @Autowired MockMvc mvc;

  @Test
  void healthIsUpAndModeIsAnnouncedAsDemoOnly() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
    mvc.perform(get("/actuator/info"))
        .andExpect(status().isOk())
        .andExpect(
            jsonPath("$.people.mode").value(org.hamcrest.Matchers.containsString("NÃO prova")));
  }

  /** Só o modo é publicado: nenhuma outra propriedade `info.*` (nem variável `INFO_*`) vaza. */
  @Test
  void infoEndpointPublishesOnlyTheExecutionMode() throws Exception {
    mvc.perform(get("/actuator/info"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.probe").doesNotExist())
        .andExpect(jsonPath("$.people.mode").exists());
  }

  @Test
  void migrationsRanAndSyntheticSeedIsLoaded() throws Exception {
    mvc.perform(
            post("/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"recursos humanos\",\"costCenterCode\":\"ZZ9999\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DEPARTMENT_NAME_ALREADY_REGISTERED"));
  }

  @Test
  void aNewDepartmentCanBeCreatedOnH2() throws Exception {
    mvc.perform(
            post("/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Auditoria Interna\",\"costCenterCode\":\"aud01\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.costCenterCode").value("AUD01"));
  }

  @Test
  void swaggerUiAndOpenApiDocumentAreAvailable() throws Exception {
    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.paths['/departments']").exists())
        .andExpect(jsonPath("$.info.title").value("People Management Service"));
    mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
  }
}
