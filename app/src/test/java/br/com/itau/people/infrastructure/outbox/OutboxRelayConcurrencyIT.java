package br.com.itau.people.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.infrastructure.messaging.MessagePublisher;
import br.com.itau.people.infrastructure.messaging.OutboundMessage;
import br.com.itau.people.integration.AbstractPostgresIT;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

/**
 * Fase 5, etapa 5.1 (gap A4): duas instâncias do relay contra PostgreSQL real. A spec §7.5 e a
 * ADR-0006 afirmam que {@code SELECT … FOR UPDATE SKIP LOCKED} evita o processamento duplo; este é
 * o IT de concorrência que essa afirmação cita e que não existia.
 *
 * <p>A segunda instância é um {@link OutboxRelay} construído à mão com as mesmas dependências (o
 * relay não tem estado; só uma instância é um bean agendado). Os dois {@code pollAndPublish()}
 * partem juntos, em threads distintas, e o publicador de teste só deixa cada chamada prosseguir
 * quando <b>as duas</b> estão dentro de {@code publish}: isso <b>prova a sobreposição real</b>. Sem
 * {@code SKIP LOCKED} a segunda instância ficaria bloqueada esperando o lote da primeira, o
 * encontro nunca ocorreria e o teste falharia com essa causa explícita.
 *
 * <p>Comportamento esperado: cada linha é entregue ao publicador <b>exatamente uma vez</b> no total
 * (nenhuma duplicata entre as instâncias), cada instância processa o seu lote de 10, e ao final
 * todas as 40 linhas estão {@code PUBLISHED} com {@code attempts = 0}. O Kafka real não é usado: a
 * propriedade provada (bloqueio de linhas) é do PostgreSQL; o fluxo com Kafka real já é coberto por
 * {@code OutboxToKafkaFlowIT}. {@code initial-delay-ms} em 1 h evita que a execução agendada da 1ª
 * instância (bean gerenciado pelo Spring) dispare sozinha antes do rendezvous controlado pelo teste
 * (mesmo achado documentado em {@code OutboxRelayIT}).
 */
@SpringBootTest(
    properties = {
      "people.outbox.relay.enabled=true",
      "people.outbox.relay.batch-size=10",
      "people.outbox.relay.initial-delay-ms=3600000",
      "people.outbox.relay.fixed-delay-ms=3600000"
    })
@Import(OutboxRelayConcurrencyIT.RendezvousPublisherConfig.class)
@DirtiesContext(classMode = ClassMode.AFTER_CLASS)
class OutboxRelayConcurrencyIT extends AbstractPostgresIT {

  private static final int ROWS = 40;
  private static final int BATCH_SIZE = 10;

  @Autowired OutboxRelay firstRelay;
  @Autowired JdbcClient jdbc;
  @Autowired PlatformTransactionManager transactionManager;
  @Autowired ObjectMapper objectMapper;
  @Autowired RendezvousPublisher publisher;

  @BeforeEach
  void clean() {
    jdbc.sql("delete from outbox_events").update();
    publisher.reset();
  }

  @Test
  void twoRelayInstancesPublishDisjointBatchesAtTheSameTimeWithoutDuplicates() throws Exception {
    List<UUID> ids = new ArrayList<>();
    for (int i = 0; i < ROWS; i++) {
      ids.add(insertPendingRow());
    }
    OutboxRelay secondRelay =
        new OutboxRelay(jdbc, transactionManager, publisher, objectMapper, BATCH_SIZE, 5);

    runTogether(firstRelay, secondRelay);

    SoftAssertions softly = new SoftAssertions();
    softly
        .assertThat(publisher.rendezvous.get())
        .as(
            "as duas instâncias estiveram dentro de publish() ao mesmo tempo; se não, a segunda"
                + " ficou bloqueada no lote da primeira (sem SKIP LOCKED)")
        .isTrue();
    softly
        .assertThat(publisher.deliveries.size())
        .as("linhas distintas entregues no 1º ciclo (2 instâncias × lote de %d)", BATCH_SIZE)
        .isEqualTo(2 * BATCH_SIZE);
    softly
        .assertThat(
            publisher.deliveries.entrySet().stream()
                .filter(e -> e.getValue().get() > 1)
                .map(Map.Entry::getKey)
                .toList())
        .as("linhas entregues mais de uma vez no mesmo ciclo")
        .isEmpty();
    softly
        .assertThat(publisher.threads.values().stream().distinct().count())
        .as("threads que publicaram (cada instância processa o seu lote)")
        .isEqualTo(2L);
    softly.assertAll();

    // O restante é drenado em ciclos sequenciais; ao final, nada se perde nem se repete.
    for (int cycle = 0; cycle < ROWS / BATCH_SIZE && pending() > 0; cycle++) {
      firstRelay.pollAndPublish();
    }

    SoftAssertions finalState = new SoftAssertions();
    finalState.assertThat(pending()).as("linhas ainda PENDING").isZero();
    finalState
        .assertThat(
            jdbc.sql("select count(*) from outbox_events where status = 'PUBLISHED'")
                .query(Long.class)
                .single())
        .as("linhas PUBLISHED")
        .isEqualTo((long) ROWS);
    finalState
        .assertThat(
            jdbc.sql("select count(*) from outbox_events where attempts <> 0")
                .query(Long.class)
                .single())
        .as("linhas com tentativas consumidas")
        .isZero();
    finalState.assertThat(publisher.deliveries.keySet()).containsExactlyInAnyOrderElementsOf(ids);
    finalState
        .assertThat(publisher.deliveries.values().stream().filter(c -> c.get() != 1).count())
        .as("linhas entregues um número de vezes diferente de 1")
        .isZero();
    finalState.assertAll();
  }

  private void runTogether(OutboxRelay first, OutboxRelay second) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      CountDownLatch ready = new CountDownLatch(2);
      CountDownLatch go = new CountDownLatch(1);
      List<Future<?>> futures = new ArrayList<>();
      for (OutboxRelay relay : List.of(first, second)) {
        futures.add(
            pool.submit(() -> {
              ready.countDown();
              go.await();
              relay.pollAndPublish();
              return null;
            }));
      }
      assertThat(ready.await(10, TimeUnit.SECONDS)).as("threads prontas").isTrue();
      go.countDown();
      for (Future<?> future : futures) {
        future.get(60, TimeUnit.SECONDS);
      }
    } finally {
      pool.shutdownNow();
    }
  }

  private long pending() {
    return jdbc.sql("select count(*) from outbox_events where status = 'PENDING'")
        .query(Long.class)
        .single();
  }

  private UUID insertPendingRow() {
    UUID id = UUID.randomUUID();
    OffsetDateTime occurredAt =
        Instant.now().truncatedTo(ChronoUnit.MICROS).atOffset(ZoneOffset.UTC);
    jdbc.sql(
            "insert into outbox_events (id, aggregate_type, aggregate_id, event_type, "
                + "schema_version, payload, occurred_at, status, attempts) values "
                + "(:id, 'Employee', :aggregateId, 'EmployeeCreatedEvent', 1, '{}', :occurredAt, "
                + "'PENDING', 0)")
        .param("id", id)
        .param("aggregateId", UUID.randomUUID())
        .param("occurredAt", occurredAt)
        .update();
    return id;
  }

  @TestConfiguration
  static class RendezvousPublisherConfig {

    @Bean
    @Primary
    RendezvousPublisher rendezvousPublisher() {
      return new RendezvousPublisher();
    }
  }

  /**
   * Publicador de teste: espera até que duas chamadas estejam simultaneamente em {@code publish}
   * (no máximo 10 s) e conta as entregas por {@code eventId} e a thread que as fez.
   */
  static class RendezvousPublisher implements MessagePublisher {

    final Map<UUID, AtomicInteger> deliveries = new ConcurrentHashMap<>();
    final Map<UUID, String> threads = new ConcurrentHashMap<>();
    final AtomicBoolean rendezvous = new AtomicBoolean(false);
    private final Set<String> insideThreads = ConcurrentHashMap.newKeySet();
    private volatile CountDownLatch bothInside = new CountDownLatch(2);

    void reset() {
      deliveries.clear();
      threads.clear();
      insideThreads.clear();
      rendezvous.set(false);
      bothInside = new CountDownLatch(2);
    }

    @Override
    public void publish(OutboundMessage message) {
      deliveries.computeIfAbsent(message.eventId(), id -> new AtomicInteger()).incrementAndGet();
      threads.put(message.eventId(), Thread.currentThread().getName());
      CountDownLatch latch = bothInside;
      // Conta por thread: o encontro exige duas instâncias, não duas chamadas de uma só.
      if (insideThreads.add(Thread.currentThread().getName())) {
        latch.countDown();
      }
      try {
        if (latch.await(10, TimeUnit.SECONDS)) {
          rendezvous.set(true);
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
  }
}
