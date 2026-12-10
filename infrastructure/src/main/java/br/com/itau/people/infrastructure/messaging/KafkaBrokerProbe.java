package br.com.itau.people.infrastructure.messaging;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.DescribeClusterOptions;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Component;

/**
 * Sonda real do broker: um {@link Admin} de vida longa, criado no primeiro uso com a mesma
 * configuração do {@link KafkaAdmin} do Spring Boot (servidores, segurança). Reaproveitar o cliente
 * evita abrir uma conexão por consulta de saúde; se o broker cair, o cliente reconecta sozinho
 * quando ele voltar. Se a criação falhar (ex.: endereço não resolvível), nada fica em cache e a
 * próxima consulta tenta de novo.
 */
@Component
@Profile("kafka")
class KafkaBrokerProbe implements BrokerProbe, DisposableBean {

  private final KafkaAdmin kafkaAdmin;
  private Admin client;

  KafkaBrokerProbe(KafkaAdmin kafkaAdmin) {
    this.kafkaAdmin = kafkaAdmin;
  }

  @Override
  public int liveBrokers(Duration timeout) throws Exception {
    return client()
        .describeCluster(new DescribeClusterOptions().timeoutMs((int) timeout.toMillis()))
        .nodes()
        .get(timeout.toMillis(), TimeUnit.MILLISECONDS)
        .size();
  }

  private synchronized Admin client() {
    if (client == null) {
      client = Admin.create(kafkaAdmin.getConfigurationProperties());
    }
    return client;
  }

  @Override
  public synchronized void destroy() {
    if (client != null) {
      client.close(Duration.ofSeconds(2));
      client = null;
    }
  }
}
