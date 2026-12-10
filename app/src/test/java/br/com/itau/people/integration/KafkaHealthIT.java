package br.com.itau.people.integration;

import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Saúde do PostgreSQL e do Kafka <b>reais</b> (ADR-0019). O Kafka é diagnóstico: com o broker
 * congelado o {@code /actuator/health} agregado fica DOWN, mas a liveness e a readiness seguem UP —
 * a API continua aceitando requisições (o Outbox guarda os eventos), então a instância não deve ser
 * reiniciada nem retirada do tráfego por causa do broker.
 */
@SpringBootTest(
    properties = {
      "management.endpoint.health.show-details=always",
      "people.messaging.kafka.topic=people.employee-events.v1.it-health",
      "people.messaging.kafka.consumer.group-id=it-health-group"
    })
@AutoConfigureMockMvc
class KafkaHealthIT extends AbstractMessagingIT {

  @Autowired MockMvc mvc;

  @Test
  void postgresAndKafkaAreUpAndReportedAsComponents() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components.db.status").value("UP"))
        .andExpect(jsonPath("$.components.db.details.database").value("PostgreSQL"))
        .andExpect(jsonPath("$.components.kafka.status").value("UP"))
        .andExpect(jsonPath("$.components.kafka.details.brokers").value(1));
  }

  @Test
  void kafkaIsNotPartOfLivenessOrReadiness() throws Exception {
    mvc.perform(get("/actuator/health/liveness"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.components.kafka").doesNotExist());
    mvc.perform(get("/actuator/health/readiness"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.components.db.status").value("UP"))
        .andExpect(jsonPath("$.components.kafka").doesNotExist());
  }

  @Test
  void aBrokerOutageIsDownInTheAggregateButDoesNotAffectLivenessOrReadiness() throws Exception {
    KafkaTestContainer.pause();
    try {
      mvc.perform(get("/actuator/health"))
          .andExpect(status().isServiceUnavailable())
          .andExpect(jsonPath("$.status").value("DOWN"))
          .andExpect(jsonPath("$.components.kafka.status").value("DOWN"))
          .andExpect(jsonPath("$.components.kafka.details.error").isNotEmpty())
          .andExpect(jsonPath("$.components.db.status").value("UP"));
      mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
      mvc.perform(get("/actuator/health/readiness"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value("UP"));
    } finally {
      KafkaTestContainer.unpause();
    }

    await()
        .atMost(Duration.ofSeconds(60))
        .untilAsserted(() ->
            mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.kafka.status").value("UP")));
  }
}
