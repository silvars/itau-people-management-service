package br.com.itau.people.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Liveness ≠ readiness (ADR-0019): com o banco indisponível a aplicação deixa de estar
 * <i>pronta</i> (503, sai do balanceador) mas continua <i>viva</i> (200, não deve ser reiniciada:
 * reiniciar não traz o banco de volta). O banco é substituído por um indicador controlável, o único
 * jeito determinístico de derrubá-lo sem afetar os outros ITs que compartilham o contêiner.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(HealthProbeSemanticsIT.ControllableDatabaseHealth.class)
class HealthProbeSemanticsIT extends AbstractPostgresIT {

  static final AtomicBoolean DATABASE_UP = new AtomicBoolean(true);

  /** O Spring Boot só cria o seu indicador de banco se não houver um bean com este nome. */
  @TestConfiguration(proxyBeanMethods = false)
  static class ControllableDatabaseHealth {
    @Bean
    HealthIndicator dbHealthIndicator() {
      return () -> DATABASE_UP.get() ? Health.up().build() : Health.down().build();
    }
  }

  @Autowired MockMvc mvc;

  @AfterEach
  void restoreDatabase() {
    DATABASE_UP.set(true);
  }

  @Test
  void aDatabaseOutageMakesTheApplicationUnreadyButNotDead() throws Exception {
    DATABASE_UP.set(false);

    mvc.perform(get("/actuator/health/readiness"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.status").value("DOWN"))
        .andExpect(jsonPath("$.components.db.status").value("DOWN"));
    mvc.perform(get("/actuator/health/liveness"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
    mvc.perform(get("/actuator/health")).andExpect(status().isServiceUnavailable());
  }

  @Test
  void readinessRecoversWhenTheDatabaseComesBack() throws Exception {
    DATABASE_UP.set(false);
    mvc.perform(get("/actuator/health/readiness")).andExpect(status().isServiceUnavailable());

    DATABASE_UP.set(true);

    mvc.perform(get("/actuator/health/readiness"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
  }
}
