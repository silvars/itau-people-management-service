package br.com.itau.people.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Endpoints operacionais com o PostgreSQL real (ADR-0014, ADR-0019): liveness e readiness como
 * grupos distintos, o banco só na prontidão, componentes visíveis sem detalhes, e nenhum outro
 * endpoint do Actuator exposto. A semântica sob falha de dependência está em {@code
 * HealthProbeSemanticsIT}; o Kafka, em {@code KafkaHealthIT}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HealthEndpointsIT extends AbstractPostgresIT {

  @Autowired MockMvc mvc;

  @Test
  void livenessIsUpAndDependsOnNoExternalComponent() throws Exception {
    mvc.perform(get("/actuator/health/liveness"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components.db").doesNotExist())
        .andExpect(jsonPath("$.components.kafka").doesNotExist());
  }

  @Test
  void readinessIsUpAndIncludesTheDatabase() throws Exception {
    mvc.perform(get("/actuator/health/readiness"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components.readinessState.status").value("UP"))
        .andExpect(jsonPath("$.components.db.status").value("UP"))
        .andExpect(jsonPath("$.components.kafka").doesNotExist());
  }

  @Test
  void theAggregateHealthShowsTheComponentsButHidesTheirDetails() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components.db.status").value("UP"))
        .andExpect(jsonPath("$.components.db.details").doesNotExist());
  }

  @Test
  void onlyHealthAndInfoAreExposed() throws Exception {
    for (String endpoint : new String[] {"env", "beans", "loggers", "heapdump", "metrics"}) {
      mvc.perform(get("/actuator/" + endpoint)).andExpect(status().isNotFound());
    }
    mvc.perform(get("/actuator/info")).andExpect(status().isOk());
  }
}
