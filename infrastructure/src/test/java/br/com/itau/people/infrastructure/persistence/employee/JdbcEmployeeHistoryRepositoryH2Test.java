package br.com.itau.people.infrastructure.persistence.employee;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.application.employee.EmployeeHistoryEntry;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

/**
 * Prova de portabilidade e concorrência do {@link JdbcEmployeeHistoryRepository} contra um H2 real
 * — o mesmo motor e o mesmo {@code MODE=PostgreSQL} do perfil {@code local} ({@code
 * application-local.yml}) — sem Spring e sem Docker. Motivo desta classe: o SQL anterior ({@code ON
 * CONFLICT (event_id) DO NOTHING}) compilava e passava nos ITs com PostgreSQL real, mas quebrava no
 * H2 com {@code BadSqlGrammarException}, porque o H2 só reconhece {@code ON CONFLICT DO NOTHING}
 * <b>sem</b> lista de colunas (confirmado lendo o bytecode do parser do H2 2.5.252, {@code
 * Mode.insertOnConflict}, e com um {@code INSERT} isolado contra o motor). Nenhum IT existente
 * cobria o perfil {@code local}/H2 para esta tabela — só PostgreSQL (Testcontainers). O SQL de
 * criação da tabela é lido da própria migration {@code V5}, para nunca divergir dela.
 *
 * <p>Decisão registrada (não mudamos o perfil {@code local} para PostgreSQL real): trocar H2 por
 * PostgreSQL no modo local exigiria Docker (ou um Postgres embarcado sem Docker, uma dependência
 * nova) e contrariaria o critério de aceite "roda sem Docker" (EXE-01, ADR-0016). Como o SQL
 * corrigido é portável e esta classe prova isso — inclusive sob concorrência real —, manter H2 é a
 * opção que preserva a arquitetura sem introduzir uma dependência nova.
 */
class JdbcEmployeeHistoryRepositoryH2Test {

  private JdbcEmployeeHistoryRepository repository;

  @BeforeEach
  void freshInMemoryDatabase() throws SQLException, IOException {
    SimpleDriverDataSource dataSource = new SimpleDriverDataSource();
    dataSource.setDriverClass(org.h2.Driver.class);
    dataSource.setUrl(
        "jdbc:h2:mem:employee-history-"
            + UUID.randomUUID()
            + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
    applyMigrationV5(dataSource);
    repository = new JdbcEmployeeHistoryRepository(JdbcClient.create(dataSource));
  }

  /** Executa a migration real (não uma cópia do schema) contra o H2, para nunca divergir da V5. */
  private static void applyMigrationV5(DataSource dataSource) throws SQLException, IOException {
    String sql;
    try (InputStream in =
        JdbcEmployeeHistoryRepositoryH2Test.class.getResourceAsStream(
            "/db/migration/V5__create_employee_events.sql")) {
      sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    try (Connection connection = dataSource.getConnection();
        Statement statement = connection.createStatement()) {
      for (String part : sql.split(";")) {
        String statementSql = part.strip();
        if (!statementSql.isEmpty()) {
          statement.execute(statementSql);
        }
      }
    }
  }

  private static EmployeeHistoryEntry entry(UUID id, UUID eventId) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
    return new EmployeeHistoryEntry(
        id, eventId, UUID.randomUUID(), "EmployeeCreatedEvent", 1, "{}", now, now);
  }

  @Test
  void aNewEventIsRecordedWithoutASyntaxError() {
    boolean recorded = repository.appendIfAbsent(entry(UUID.randomUUID(), UUID.randomUUID()));

    assertThat(recorded).isTrue();
  }

  @Test
  void theSameEventIdRecordedTwiceOnlyProducesOneRow() {
    UUID eventId = UUID.randomUUID();

    boolean first = repository.appendIfAbsent(entry(UUID.randomUUID(), eventId));
    boolean second = repository.appendIfAbsent(entry(UUID.randomUUID(), eventId));

    assertThat(first).isTrue();
    assertThat(second).isFalse();
  }

  /**
   * Garantia de concorrência real (não um {@code SELECT} seguido de {@code INSERT} protegido por
   * código): {@code N} threads, cada uma com sua própria conexão, tentam gravar o <b>mesmo</b>
   * {@code eventId} ao mesmo tempo (liberadas juntas por um {@link CountDownLatch}, só depois que
   * todas já estão prontas). A garantia vem da constraint {@code UNIQUE} do próprio banco:
   * exatamente uma chamada grava, as demais são ignoradas, sem exceção e sem linha duplicada.
   */
  @Test
  void concurrentAttemptsToRecordTheSameEventIdResultInExactlyOneRow() throws Exception {
    int attempts = 20;
    UUID eventId = UUID.randomUUID();
    ExecutorService pool = Executors.newFixedThreadPool(attempts);
    CountDownLatch allReady = new CountDownLatch(attempts);
    CountDownLatch release = new CountDownLatch(1);
    try {
      List<Callable<Boolean>> tasks =
          java.util.stream.IntStream.range(0, attempts)
              .<Callable<Boolean>>mapToObj(i ->
                  () -> {
                    allReady.countDown();
                    release.await();
                    return repository.appendIfAbsent(entry(UUID.randomUUID(), eventId));
                  })
              .toList();
      List<Future<Boolean>> futures = tasks.stream().map(pool::submit).toList();
      assertThat(allReady.await(5, TimeUnit.SECONDS)).as("todas as threads prontas").isTrue();
      release.countDown();

      long recorded = futures.stream().filter(JdbcEmployeeHistoryRepositoryH2Test::get).count();

      assertThat(recorded).as("exatamente uma tentativa deve gravar").isEqualTo(1L);
    } finally {
      pool.shutdown();
      assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
    }
  }

  private static boolean get(Future<Boolean> future) {
    try {
      return future.get();
    } catch (Exception e) {
      throw new AssertionError("tentativa concorrente lançou exceção (não deveria)", e);
    }
  }
}
