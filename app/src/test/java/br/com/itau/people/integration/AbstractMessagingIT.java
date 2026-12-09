package br.com.itau.people.integration;

import static org.awaitility.Awaitility.setDefaultPollInterval;
import static org.awaitility.Awaitility.setDefaultTimeout;

import java.time.Duration;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base dos ITs que provam mensageria contra PostgreSQL <b>e</b> Kafka reais (ADR-0006/0007: nada
 * disto é substituído por H2, mock ou adaptador em processo). Ativa o perfil {@code kafka} e aponta
 * o cliente para o broker do Testcontainers.
 *
 * <p>{@code @DirtiesContext(AFTER_CLASS)} é deliberado: o contexto Spring em cache manteria vivos o
 * relay agendado e o listener Kafka depois da classe, e eles continuariam a consumir as linhas e as
 * mensagens das classes seguintes (o relay e o consumidor de um contexto antigo "roubariam" o
 * trabalho do atual). Cada classe usa também tópico e grupo próprios.
 */
@ActiveProfiles("kafka")
@DirtiesContext(classMode = ClassMode.AFTER_CLASS)
public abstract class AbstractMessagingIT extends AbstractPostgresIT {

  static {
    setDefaultTimeout(Duration.ofSeconds(60));
    setDefaultPollInterval(Duration.ofMillis(200));
  }

  @DynamicPropertySource
  static void kafka(DynamicPropertyRegistry registry) {
    registry.add("spring.kafka.bootstrap-servers", KafkaTestContainer::bootstrapServers);
  }
}
