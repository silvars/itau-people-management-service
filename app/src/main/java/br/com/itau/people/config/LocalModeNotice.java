package br.com.itau.people.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Deixa explícito, em toda subida do perfil `local`, o que este modo não comprova (ADR-0016). */
@Component
@Profile("local")
class LocalModeNotice implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(LocalModeNotice.class);

  @Override
  public void run(ApplicationArguments args) {
    log.warn(
        "PERFIL LOCAL: H2 em memória, instância única, dados de demonstração. "
            + "Não prova concorrência, Outbox nem Kafka; use `docker compose` ou os testes com Testcontainers.");
  }
}
