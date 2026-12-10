package br.com.itau.people.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Fase 5, etapa 5.1 (gaps A2 e a unicidade de e-mail sob corrida): requisições realmente
 * simultâneas contra PostgreSQL real, a mesma fronteira transacional de produção (ADR-0015). Cada
 * rodada usa um colaborador novo e solta as requisições juntas por um <i>latch</i>, para que as
 * duas leiam o estado antes de qualquer commit.
 *
 * <p>Comportamento esperado (decisão D1 da Fase 5, RN-05 e RN-01):
 *
 * <ul>
 *   <li>duas desativações simultâneas do mesmo colaborador terminam <b>ambas</b> em 204, sem 500 e
 *       sem efeito duplicado (um único {@code EmployeeStatusChangedEvent});
 *   <li>criações simultâneas com o mesmo e-mail terminam em <b>exatamente um</b> 201 e os demais
 *       409 ({@code EMPLOYEE_EMAIL_ALREADY_REGISTERED}), com uma única linha e um único evento.
 * </ul>
 *
 * <p>Causa raiz confirmada (etapa 5.2): o {@code @Version} da entidade faz o segundo {@code UPDATE}
 * falhar com uma exceção de bloqueio otimista do Hibernate — e essa falha, mesmo capturada,
 * invalida a transação inteira (o commit falha depois com {@code UnexpectedRollbackException},
 * porque o coordenador de transação do Hibernate já marca a transação física como rollback-only no
 * próprio flush). A correção evita Hibernate/{@code @Version} na transição de status, usando um
 * {@code UPDATE} condicional por SQL direto cujo resultado nunca lança exceção. A corrida é
 * probabilística por natureza: o teste prova o gap se ele ocorrer; passar não descarta, por si só,
 * a janela, e por isso há várias rodadas.
 */
@SpringBootTest
@AutoConfigureMockMvc
class EmployeeConcurrencyIT extends AbstractPostgresIT {

  private static final int DEACTIVATION_ROUNDS = 15;

  @Autowired MockMvc mvc;
  @Autowired JdbcClient jdbc;

  private UUID departmentId;
  private UUID positionId;

  /** Resultado de uma requisição; a exceção inesperada vira status -1 (também é evidência). */
  private record Outcome(int status, String body) {

    @Override
    public String toString() {
      return status + " " + body;
    }
  }

  @BeforeEach
  void cleanAndPrepareReferences() {
    EmployeeFixtures.clean(jdbc);
    departmentId = EmployeeFixtures.department(jdbc, "Recursos Humanos", "RH001");
    positionId = EmployeeFixtures.position(jdbc, "Analista de Pessoas", "PLENO");
  }

  @AfterEach
  void cleanUp() {
    EmployeeFixtures.clean(jdbc);
  }

  @Test
  void simultaneousDeactivationsOfTheSameEmployeeAllEndWith204AndRecordOneStatusChange()
      throws Exception {
    List<UUID> employees = new ArrayList<>();
    List<Outcome> outcomes = new ArrayList<>();
    for (int round = 0; round < DEACTIVATION_ROUNDS; round++) {
      UUID id = hire("race-deactivate-" + round + "@example.test");
      employees.add(id);
      outcomes.addAll(race(2, () -> deactivate(id)));
    }

    SoftAssertions softly = new SoftAssertions();
    softly
        .assertThat(outcomes.stream().filter(o -> o.status() != 204).toList())
        .as("respostas diferentes de 204 (RN-05: desativar é idempotente; D1 da Fase 5)")
        .isEmpty();
    for (UUID id : employees) {
      softly
          .assertThat(
              jdbc.sql("select status from employees where id = :id")
                  .param("id", id)
                  .query(String.class)
                  .single())
          .as("status final do colaborador %s", id)
          .isEqualTo("INACTIVE");
      softly
          .assertThat(
              jdbc.sql(
                      "select count(*) from outbox_events where aggregate_id = :id "
                          + "and event_type = 'EmployeeStatusChangedEvent'")
                  .param("id", id)
                  .query(Long.class)
                  .single())
          .as("EmployeeStatusChangedEvent do colaborador %s (efeito duplicado?)", id)
          .isEqualTo(1L);
    }
    softly.assertAll();
  }

  @Test
  void twoSimultaneousCreationsWithTheSameEmailYieldOneCreatedAndOneConflict() throws Exception {
    assertExactlyOneCreationWins(2, 12);
  }

  @Test
  void manySimultaneousCreationsWithTheSameEmailYieldExactlyOneCreated() throws Exception {
    assertExactlyOneCreationWins(6, 3);
  }

  private void assertExactlyOneCreationWins(int parallelism, int rounds) throws Exception {
    SoftAssertions softly = new SoftAssertions();
    for (int round = 0; round < rounds; round++) {
      String email = "race-create-" + parallelism + "-" + round + "@example.test";
      List<Outcome> outcomes = race(parallelism, () -> create(email));

      softly
          .assertThat(outcomes.stream().filter(o -> o.status() == 201).count())
          .as("quantos 201 (e-mail %s, %d em paralelo): %s", email, parallelism, outcomes)
          .isEqualTo(1L);
      softly
          .assertThat(outcomes.stream().filter(o -> o.status() == 409).toList())
          .as("os demais devem ser 409 (e-mail %s): %s", email, outcomes)
          .hasSize(parallelism - 1)
          .allSatisfy(o -> {
            assertThat(JsonPath.<String>read(o.body(), "$.code"))
                .isEqualTo("EMPLOYEE_EMAIL_ALREADY_REGISTERED");
            assertThat(o.body()).as("a resposta não ecoa o e-mail").doesNotContain(email);
          });
      softly
          .assertThat(
              jdbc.sql("select count(*) from employees where email = :email")
                  .param("email", email)
                  .query(Long.class)
                  .single())
          .as("linhas com o e-mail %s", email)
          .isEqualTo(1L);
    }
    softly
        .assertThat(
            jdbc.sql(
                    "select count(*) from outbox_events "
                        + "where event_type = 'EmployeeCreatedEvent'")
                .query(Long.class)
                .single())
        .as("um EmployeeCreatedEvent por colaborador criado, nenhum pelos perdedores")
        .isEqualTo((long) rounds);
    softly.assertAll();
  }

  private UUID hire(String email) throws Exception {
    Outcome outcome = create(email);
    assertThat(outcome.status()).as("pré-condição: criar %s", email).isEqualTo(201);
    return UUID.fromString(JsonPath.read(outcome.body(), "$.id"));
  }

  private Outcome create(String email) throws Exception {
    return outcomeOf(
        mvc.perform(
                post("/employees")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        ("{\"name\":\"Pessoa Sintética\",\"email\":\"%s\","
                                + "\"departmentId\":\"%s\",\"positionId\":\"%s\"}")
                            .formatted(email, departmentId, positionId)))
            .andReturn()
            .getResponse());
  }

  private Outcome deactivate(UUID id) throws Exception {
    return outcomeOf(mvc.perform(delete("/employees/" + id)).andReturn().getResponse());
  }

  private static Outcome outcomeOf(MockHttpServletResponse response) throws Exception {
    return new Outcome(response.getStatus(), response.getContentAsString());
  }

  /** Executa a mesma requisição em {@code parallelism} threads liberadas ao mesmo tempo. */
  private static List<Outcome> race(int parallelism, Callable<Outcome> request) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(parallelism);
    try {
      CountDownLatch ready = new CountDownLatch(parallelism);
      CountDownLatch go = new CountDownLatch(1);
      List<Future<Outcome>> futures = new ArrayList<>();
      for (int i = 0; i < parallelism; i++) {
        futures.add(
            pool.submit(() -> {
              ready.countDown();
              go.await();
              try {
                return request.call();
              } catch (Exception e) {
                return new Outcome(-1, e.toString());
              }
            }));
      }
      assertThat(ready.await(10, TimeUnit.SECONDS)).as("threads prontas").isTrue();
      go.countDown();
      List<Outcome> outcomes = new ArrayList<>();
      for (Future<Outcome> future : futures) {
        outcomes.add(future.get(30, TimeUnit.SECONDS));
      }
      return outcomes;
    } finally {
      pool.shutdownNow();
    }
  }
}
