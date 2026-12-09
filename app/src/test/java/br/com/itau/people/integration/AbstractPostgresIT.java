package br.com.itau.people.integration;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL real compartilhado por todos os ITs (contêiner único por execução). Público (fatia
 * 4.4): o IT do relay do outbox fica em {@code infrastructure.outbox} (precisa acessar tipos
 * pacote-privados dessa package) e precisa estender esta classe de outro pacote.
 */
public abstract class AbstractPostgresIT {

  private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

  static {
    POSTGRES.start();
  }

  @DynamicPropertySource
  static void datasource(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
  }
}
