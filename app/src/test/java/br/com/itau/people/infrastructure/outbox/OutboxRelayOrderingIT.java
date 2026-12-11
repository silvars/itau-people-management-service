package br.com.itau.people.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.itau.people.infrastructure.messaging.MessagePublisher;
import br.com.itau.people.infrastructure.messaging.OutboundMessage;
import br.com.itau.people.integration.AbstractPostgresIT;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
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
 * Ordem por agregado com <b>dois relays concorrentes</b> em PostgreSQL real (F56-14.A). O {@code
 * OutboxRelayConcurrencyIT} usa agregados distintos e só prova ausência de duplicata; aqui os dois
 * eventos são do <b>mesmo</b> agregado.
 *
 * <p>Sincronização por latches (nenhum {@code Thread.sleep}): o relay A fica preso dentro de {@code
 * publish(E1)} — logo, com a linha de E1 travada por {@code FOR UPDATE} na transação aberta —
 * enquanto o relay B roda um ciclo completo.
 *
 * <p><b>Os testes {@code knownLimitation*} caracterizam um defeito conhecido, não o comportamento
 * desejado.</b> {@code SKIP LOCKED} faz o relay B pular E1 (travada por A) e publicar E2, que
 * chegou depois do {@code SELECT} de A: E2 é publicada <b>antes</b> de E1, apesar de {@code seq} e
 * de a chave Kafka ser a mesma. A ADR-0006/spec §7.5 só prometem ordem por agregado com relay
 * único; o defeito está registrado em {@code docs/evidence/phase-5-6/outbox-kafka-review.md} com
 * alternativas (advisory lock por agregado, publicação serializada, relay único) e a decisão
 * pertence ao autor (ADR nova). Se uma correção for adotada, estes dois testes devem ser invertidos
 * (E1 antes de E2), não removidos.
 */
@SpringBootTest(
    properties = {
      "people.outbox.relay.enabled=true",
      "people.outbox.relay.initial-delay-ms=3600000",
      "people.outbox.relay.fixed-delay-ms=3600000"
    })
@Import(OutboxRelayOrderingIT.GatedPublisherConfig.class)
@DirtiesContext(classMode = ClassMode.AFTER_CLASS)
class OutboxRelayOrderingIT extends AbstractPostgresIT {

  @Autowired OutboxRelay relayA;
  @Autowired JdbcClient jdbc;
  @Autowired PlatformTransactionManager transactionManager;
  @Autowired ObjectMapper objectMapper;
  @Autowired GatedPublisher publisher;

  private OutboxRelay relayB;

  @BeforeEach
  void clean() {
    jdbc.sql("delete from outbox_events").update();
    publisher.reset();
    relayB = new OutboxRelay(jdbc, transactionManager, publisher, objectMapper, 50, 5);
  }

  @Test
  void aSingleRelayPublishesTheSameAggregateInSeqOrder() {
    UUID aggregate = UUID.randomUUID();
    UUID e1 = insert(aggregate, "EmployeeCreatedEvent");
    UUID e2 = insert(aggregate, "EmployeeInactivatedEvent");

    relayA.pollAndPublish();

    assertThat(publisher.publishedOrder).containsExactly(e1, e2);
  }

  @Test
  void twoRelaysNeverOvertakeWhenBothEventsAreInTheSameLockedBatch() throws Exception {
    UUID aggregate = UUID.randomUUID();
    UUID e1 = insert(aggregate, "EmployeeCreatedEvent");
    UUID e2 = insert(aggregate, "EmployeeInactivatedEvent");
    publisher.gate(e1, false);

    Future<?> running = startInBackground(relayA);
    assertThat(publisher.entered.await(10, TimeUnit.SECONDS))
        .as("A dentro de publish(E1)")
        .isTrue();
    relayB.pollAndPublish();
    assertThat(publisher.publishedOrder)
        .as("B não vê E1 nem E2: ambas estão travadas no lote de A")
        .isEmpty();
    publisher.release.countDown();
    running.get(30, TimeUnit.SECONDS);

    assertThat(publisher.publishedOrder).containsExactly(e1, e2);
  }

  @Test
  void knownLimitationALaterEventOvertakesWhileTheEarlierOneIsBeingPublishedByAnotherRelay()
      throws Exception {
    UUID aggregate = UUID.randomUUID();
    UUID e1 = insert(aggregate, "EmployeeCreatedEvent");
    publisher.gate(e1, false);

    Future<?> running = startInBackground(relayA);
    assertThat(publisher.entered.await(10, TimeUnit.SECONDS))
        .as("A dentro de publish(E1)")
        .isTrue();
    UUID e2 = insert(aggregate, "EmployeeInactivatedEvent");
    relayB.pollAndPublish();
    assertThat(publisher.publishedOrder)
        .as("B pulou E1 (SKIP LOCKED) e publicou E2 enquanto E1 ainda estava em voo")
        .containsExactly(e2);
    publisher.release.countDown();
    running.get(30, TimeUnit.SECONDS);

    assertThat(publisher.publishedOrder)
        .as("DEFEITO CONHECIDO: ordem de publicação invertida para o mesmo agregado")
        .containsExactly(e2, e1);
  }

  @Test
  void knownLimitationALaterEventOvertakesAnEarlierOneWhosePublishFailsAndIsRetried()
      throws Exception {
    UUID aggregate = UUID.randomUUID();
    UUID e1 = insert(aggregate, "EmployeeCreatedEvent");
    publisher.gate(e1, true);

    Future<?> running = startInBackground(relayA);
    assertThat(publisher.entered.await(10, TimeUnit.SECONDS))
        .as("A dentro de publish(E1)")
        .isTrue();
    UUID e2 = insert(aggregate, "EmployeeInactivatedEvent");
    relayB.pollAndPublish();
    publisher.release.countDown();
    running.get(30, TimeUnit.SECONDS);

    assertThat(attempts(e1)).as("a publicação de E1 falhou uma vez e segue PENDING").isEqualTo(1);
    relayA.pollAndPublish();

    assertThat(publisher.publishedOrder)
        .as("DEFEITO CONHECIDO: E1 só é entregue no retry, depois de E2")
        .containsExactly(e2, e1);
  }

  private Future<?> startInBackground(OutboxRelay relay) {
    ExecutorService pool = Executors.newSingleThreadExecutor();
    Future<?> future = pool.submit(relay::pollAndPublish);
    pool.shutdown();
    return future;
  }

  private int attempts(UUID id) {
    return jdbc.sql("select attempts from outbox_events where id = :id")
        .param("id", id)
        .query(Integer.class)
        .single();
  }

  private UUID insert(UUID aggregateId, String eventType) {
    UUID id = UUID.randomUUID();
    jdbc.sql(
            "insert into outbox_events (id, aggregate_type, aggregate_id, event_type, "
                + "schema_version, payload, occurred_at, status, attempts) values "
                + "(:id, 'Employee', :aggregateId, :eventType, 1, '{}', :now, 'PENDING', 0)")
        .param("id", id)
        .param("aggregateId", aggregateId)
        .param("eventType", eventType)
        .param("now", OffsetDateTime.now(ZoneOffset.UTC))
        .update();
    return id;
  }

  @TestConfiguration
  static class GatedPublisherConfig {

    @Bean
    @Primary
    GatedPublisher gatedPublisher() {
      return new GatedPublisher();
    }
  }

  /**
   * Publicador de teste: a primeira chamada para o evento "com portão" avisa que entrou, espera a
   * liberação e então conclui ou falha; as demais concluem na hora. {@code publishedOrder} registra
   * só as publicações que concluíram (equivalente ao ack do broker), na ordem real.
   */
  static class GatedPublisher implements MessagePublisher {

    final List<UUID> publishedOrder = new CopyOnWriteArrayList<>();
    volatile CountDownLatch entered = new CountDownLatch(1);
    volatile CountDownLatch release = new CountDownLatch(1);
    private volatile UUID gatedEvent;
    private volatile boolean failWhenReleased;
    private final AtomicBoolean gateUsed = new AtomicBoolean(false);

    void reset() {
      publishedOrder.clear();
      entered = new CountDownLatch(1);
      release = new CountDownLatch(1);
      gatedEvent = null;
      failWhenReleased = false;
      gateUsed.set(false);
    }

    void gate(UUID eventId, boolean failOnRelease) {
      this.gatedEvent = eventId;
      this.failWhenReleased = failOnRelease;
    }

    @Override
    public void publish(OutboundMessage message) {
      if (message.eventId().equals(gatedEvent) && gateUsed.compareAndSet(false, true)) {
        entered.countDown();
        try {
          if (!release.await(30, TimeUnit.SECONDS)) {
            throw new IllegalStateException("portão não liberado a tempo");
          }
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new IllegalStateException(e);
        }
        if (failWhenReleased) {
          throw new IllegalStateException("falha simulada de publicação");
        }
      }
      publishedOrder.add(message.eventId());
    }
  }
}
