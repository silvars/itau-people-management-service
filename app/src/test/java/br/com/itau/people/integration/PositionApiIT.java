package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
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

/**
 * Testes específicos de {@code /positions}. Comportamentos transversais do contrato (JSON
 * malformado, mídia não suportada, rota/método inexistentes, versão não suportada) já estão
 * provados contra o mesmo {@code ApiExceptionHandler} em {@code DepartmentApiIT} e não são
 * repetidos aqui (ADR-0009 é um único advice compartilhado).
 */
@SpringBootTest
@AutoConfigureMockMvc
class PositionApiIT extends AbstractPostgresIT {

  private static final String TYPE_BASE = "https://people-management.example/problems/";

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;

  @BeforeEach
  void cleanDatabase() {
    jdbc.sql("delete from positions").update();
  }

  private ResultActions createPosition(String json) throws Exception {
    return mvc.perform(post("/positions").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  @Test
  void createsAPositionAndPersistsIt() throws Exception {
    createPosition("{\"title\":\"  Engenheiro de Software \",\"level\":\"senior\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").isNotEmpty())
        .andExpect(jsonPath("$.title").value("Engenheiro de Software"))
        .andExpect(jsonPath("$.level").value("SENIOR"))
        .andExpect(jsonPath("$.createdAt").isNotEmpty());

    assertThat(
            jdbc.sql("select title_key from positions where level = 'SENIOR'")
                .query(String.class)
                .single())
        .isEqualTo("engenheiro de software");
  }

  @Test
  void rejectsInvalidFieldsReportingEachOne() throws Exception {
    createPosition("{\"title\":\"\",\"level\":\"ESTAGIARIO\"}")
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "validation-error"))
        .andExpect(jsonPath("$.errors[0].field").value("title"))
        .andExpect(jsonPath("$.errors[1].field").value("level"));
    assertThat(jdbc.sql("select count(*) from positions").query(Long.class).single()).isZero();
  }

  @Test
  void rejectsMissingFields() throws Exception {
    createPosition("{}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors.length()").value(2));
  }

  @Test
  void rejectsDuplicateTitleAndLevelIgnoringCaseAndAccents() throws Exception {
    createPosition("{\"title\":\"Arquiteto de Soluções\",\"level\":\"PLENO\"}")
        .andExpect(status().isCreated());

    createPosition("{\"title\":\"ARQUITETO DE SOLUCOES\",\"level\":\"pleno\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("POSITION_ALREADY_REGISTERED"))
        .andExpect(jsonPath("$.type").value(TYPE_BASE + "position-already-registered"))
        .andExpect(jsonPath("$.instance").value("/positions"));
    assertThat(jdbc.sql("select count(*) from positions").query(Long.class).single()).isEqualTo(1L);
  }

  @Test
  void allowsTheSameTitleAtADifferentLevel() throws Exception {
    createPosition("{\"title\":\"Analista\",\"level\":\"JUNIOR\"}").andExpect(status().isCreated());

    createPosition("{\"title\":\"Analista\",\"level\":\"SENIOR\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.level").value("SENIOR"));
    assertThat(jdbc.sql("select count(*) from positions").query(Long.class).single()).isEqualTo(2L);
  }
}
