# Fluxo de eventos: Outbox → Relay → Kafka → Consumidor → PostgreSQL

> Fatia 4.5. **Implementado e validado por execução real** (`./mvnw verify` → `BUILD SUCCESS`, 305 testes; `make up` + `make smoke` → 15/15 com PostgreSQL e Kafka reais em Docker Compose): os diagramas abaixo refletem o fluxo efetivamente exercitado, não apenas o desenho. Detalhe em §8. Decisões: [ADR-0006](../adr/0006-transactional-outbox.md), [ADR-0007](../adr/0007-kafka-and-message-ports.md), [ADR-0008](../adr/0008-idempotent-consumers-and-history.md), [ADR-0018](../adr/0018-kafka-retry-dlt-and-broker-unavailability.md) (todas `Proposta` — a validação de testes confirma o comportamento implementado, não aprova as decisões de design em aberto). Contrato do envelope: [spec §7.2](../spec.md).

> **Atualização (Fase 5.6, 2026-12-10):** o cabeçalho abaixo ("testes escritos, não executados") está desatualizado: `CorrelationFlowIT` e o restante da fatia 4.6 foram mergeados (PR #20) com o CI verde. A correlação HTTP → Outbox → Kafka → consumidor está desenhada em [diagrams/sequence-flow.mmd](diagrams/sequence-flow.mmd); garantias, limites e testes por cenário: [outbox-kafka-review](../evidence/phase-5-6/outbox-kafka-review.md).

> **Fatia 4.6 (testes escritos, não executados):** a correlação da requisição HTTP (`X-Correlation-ID`) é gravada em `outbox_events.correlation_id` (migration `V6`), viaja como header Kafka `correlation-id` (também preservado no DLT) e é aberta no MDC pelo relay, pelo listener e pelo logger de retry/DLT. O envelope do evento **não** muda. Detalhe: [observability](observability.md).

## 1. Visão geral

```mermaid
flowchart LR
  subgraph TX["Transação do caso de uso (PostgreSQL)"]
    UC["CreateEmployee / DeactivateEmployee"] --> E[("employees")]
    UC --> O[("outbox_events<br/>PENDING")]
  end
  O -- "SELECT … FOR UPDATE SKIP LOCKED<br/>ORDER BY seq" --> R["OutboxRelay<br/>@Scheduled 500 ms"]
  R -- "MessagePublisher.publish(OutboundMessage)" --> P{{"perfil"}}
  P -- "kafka" --> K["KafkaMessagePublisher<br/>acks=all, idempotente"]
  P -- "inprocess (local)" --> IP["InProcessMessagePublisher<br/>@Async"]
  K --> T[["people.employee-events.v1<br/>3 partições, chave = employeeId"]]
  T --> L["EmployeeEventsKafkaListener<br/>ack manual"]
  IP --> L2["InProcessEmployeeEventsListener"]
  L --> C["EmployeeEventConsumer<br/>lê envelope + log"]
  L2 --> C
  C --> U["RecordEmployeeHistory<br/>(caso de uso, @CommandUseCase)"]
  U --> H[("employee_events<br/>event_id UNIQUE")]
  L -. "falha definitiva ou<br/>retries esgotados" .-> D[["people.employee-events.v1.dlt"]]
  R -- "PUBLISHED / attempts / last_error" --> O
```

Camadas (ArchUnit): `domain` e `application` não conhecem Kafka; o `OutboxRelay` conhece só `MessagePublisher`; `org.apache.kafka`/`org.springframework.kafka` existem apenas em `infrastructure.messaging`. O listener não tem regra de negócio: a única regra do consumo (tipos/versão suportados e gravar uma vez por `eventId`) está em `RecordEmployeeHistory`.

## 2. Sequência de publicação e consumo

```mermaid
sequenceDiagram
  autonumber
  participant UC as Caso de uso
  participant DB as PostgreSQL
  participant R as OutboxRelay
  participant MP as KafkaMessagePublisher
  participant K as Kafka
  participant L as Listener Kafka
  participant EC as EmployeeEventConsumer
  participant RH as RecordEmployeeHistory

  UC->>DB: INSERT employees + INSERT outbox_events (PENDING) — mesma transação
  loop a cada poll (transação própria do relay)
    R->>DB: SELECT … PENDING ORDER BY seq LIMIT n FOR UPDATE SKIP LOCKED
    R->>MP: publish(key=employeeId, headers event-id/type/schema-version + correlation-id (4.6), envelope)
    MP->>K: send + aguarda ack (acks=all)
    K-->>MP: ack
    R->>DB: UPDATE status=PUBLISHED, published_at
  end
  K-->>L: registro (chave, headers, envelope)
  L->>EC: consume(envelope)
  EC->>RH: execute(command)
  RH->>DB: INSERT employee_events … ON CONFLICT DO NOTHING
  Note over RH,DB: transação do caso de uso (marcador CommandUseCase, ADR-0015)
  RH-->>EC: RECORDED | DUPLICATE_IGNORED
  EC->>EC: log event.recorded / event.duplicate_ignored
  EC-->>L: retorna
  L->>K: ack (MANUAL_IMMEDIATE)
```

## 3. Idempotência

```mermaid
flowchart TD
  A["Mensagem entregue<br/>(at-least-once)"] --> B["EmployeeEventEnvelopeReader<br/>lê o envelope"]
  B -->|inválida| X["MalformedEventException<br/>não recuperável → DLT"]
  B --> C["RecordEmployeeHistory.execute"]
  C -->|tipo ou schemaVersion desconhecidos| Y["UnsupportedEventException<br/>não recuperável → DLT"]
  C --> D["INSERT employee_events<br/>ON CONFLICT DO NOTHING (sem alvo)"]
  D -->|"1 linha inserida"| E["RECORDED<br/>log event.recorded"]
  D -->|"0 linhas (já existia)"| F["DUPLICATE_IGNORED<br/>log event.duplicate_ignored"]
  E --> G["commit → ack ao Kafka"]
  F --> G
```

- **Chave de idempotência**: `eventId` (= `outbox_events.id`, gerado pelo domínio), `UNIQUE` em `employee_events.event_id`. Nada em memória; sobrevive a reinício e a várias instâncias.
- **Atomicidade**: o controle de idempotência *é* o efeito (a própria linha de `employee_events`), gravado por **uma** instrução atômica do banco. Não há janela entre "marcar como processado" e "aplicar o efeito".
- **Por que `ON CONFLICT` e não capturar a violação**: no PostgreSQL uma violação de UNIQUE aborta a transação toda (ADR-0018, item 4).
- **Por que sem lista de colunas no alvo do conflito** (correção pós-validação, 2026-12-09): o H2 (perfil `local`) só reconhece `ON CONFLICT DO NOTHING`; `ON CONFLICT (event_id) DO NOTHING` quebrava com `BadSqlGrammarException` no modo local e passava despercebido nos ITs (só rodam contra PostgreSQL). Sem o alvo, a cláusula vale para qualquer violação de índice único da tabela — aqui, só `uk_employee_events_event_id` importa ao negócio. Prova de portabilidade e concorrência: `JdbcEmployeeHistoryRepositoryH2Test` (H2) e `EmployeeEventsConsumerIT#concurrentAttemptsToRecordTheSameEventIdResultInExactlyOneRowInPostgres` (PostgreSQL). Detalhe: [ADR-0018 item 12](../adr/0018-kafka-retry-dlt-and-broker-unavailability.md), [nota da correção](../ai-sessions/2026-12-09-phase-4-5-h2-postgresql-fix.md).
- **Onde a duplicata nasce**: (a) queda do relay entre publicar e marcar `PUBLISHED` (a linha volta a `PENDING` e é reenviada); (b) queda do consumidor entre o *commit* e o *ack*; (c) *timeout* do relay com o produtor ainda entregando em segundo plano; (d) reprocessamento manual do DLT. Todas terminam em `event.duplicate_ignored`, sem efeito.
- O Kafka **não** é tratado como *exactly-once*: a garantia vem da aplicação.

## 4. Retry e DLT

```mermaid
flowchart TD
  M["Registro recebido pelo listener"] --> P["EmployeeEventConsumer.consume"]
  P -->|sucesso| OK["ack imediato (commit do offset)"]
  P -->|"erro"| Q{"classificação<br/>DefaultErrorHandler"}
  Q -->|"não recuperável<br/>(Malformed/Unsupported)"| DL["publica no DLT"]
  Q -->|"recuperável (padrão)"| BO["backoff bloqueante<br/>1s, 2s, 4s, 8s (teto 15s)"]
  BO --> P
  BO -->|"4 retries esgotados"| DL
  DL -->|"publicado no DLT"| CM["commit do offset original<br/>log ERROR event.dead_lettered"]
  DL -->|"falha ao publicar no DLT"| NA["NÃO confirma:<br/>volta a ser entregue<br/>log ERROR event.dead_letter_failed"]
```

| Aspecto | Comportamento |
|---|---|
| Entregas | 1 + `max-retries` (padrão 4) |
| *Backoff* | exponencial 1 s × 2, teto 15 s (bloqueante: preserva a ordem por partição) |
| Não recuperável | JSON inválido, campo ausente/malformado, tipo ou `schemaVersion` não suportado → DLT na 1ª falha |
| Recuperável | qualquer outra exceção (banco fora, *timeout*, inesperada) |
| DLT | `people.employee-events.v1.dlt`, mesma partição, mesma chave e corpo, headers originais + `kafka_dlt-*` (tópico/partição/*offset*/grupo de origem; classe, causa, mensagem e pilha da exceção) |
| Retenção | tópico 7 dias; DLT 30 dias (proposta) |
| Observabilidade | logs `event.consume_failed` (WARN, por tentativa), `event.dead_lettered` (ERROR) e `event.dead_letter_failed` (ERROR), com id, tipo, tópico, partição, *offset* e classe do erro — nunca o corpo (RN-11) |

**Falha do próprio DLT (provada por execução, `EmployeeEventsDeadLetterFailureIT`, 2026-12-11):** o Spring chama `recoveryFailed` → `event.dead_letter_failed` (ERROR, sem corpo/PII); o offset **não** é confirmado, a mensagem é reentregue e os retries **recomeçam do zero**; só quando o DLT volta é que `event.dead_lettered` é registrado. O ciclo se repete enquanto o DLT estiver indisponível (a partição fica bloqueada, o que preserva a ordem).

### Reprocessamento a partir do DLT

O DLT preserva tudo o que é preciso. Depois de corrigir a causa (por exemplo, o banco voltou):

1. Diagnosticar: `docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server kafka:29092 --topic people.employee-events.v1.dlt --from-beginning --property print.key=true --property print.headers=true` (os headers `kafka_dlt-exception-*` dizem por que falhou; `kafka_dlt-original-*` dizem de onde veio).
2. Republicar o **corpo** do registro (com a mesma chave `employeeId`) em `people.employee-events.v1`. É seguro: se o evento já tiver sido gravado, vira `event.duplicate_ignored`.
3. Confirmar em `employee_events` (e no log `event.recorded`).

Não há *tooling* automático de reprocessamento nesta fatia (ADR-0018, Consequências); o procedimento acima é exercitado em `EmployeeEventsConsumerIT#aDeadLetteredMessageCanBeReprocessedAfterTheCauseIsFixed`.

## 5. Indisponibilidade do broker

```mermaid
stateDiagram-v2
  [*] --> PENDING: caso de uso grava (mesma transação)
  PENDING --> PUBLISHED: ack do broker
  PENDING --> PENDING: BrokerUnavailableException<br/>(attempts NÃO muda; last_error; lote interrompido)
  PENDING --> PENDING: outra falha, attempts < max<br/>(attempts++)
  PENDING --> FAILED: outra falha, attempts = max<br/>(ação humana)
  PUBLISHED --> [*]
  FAILED --> [*]
```

A API de colaborador **não** depende do broker: o caso de uso termina com o evento em `PENDING`. Quando o broker volta, o relay retoma do mesmo ponto (`ORDER BY seq`).

## 6. Perfis e configuração

| Perfil | Banco | `MessagePublisher` | Consumidor | Relay |
|---|---|---|---|---|
| *(nenhum)* — ITs gerais | PostgreSQL | nenhum | nenhum | desligado |
| `local` (⇒ `inprocess`) | H2 | `InProcessMessagePublisher` | `@Async @EventListener` | ligado |
| `docker` (⇒ `kafka`) | PostgreSQL | `KafkaMessagePublisher` | `@KafkaListener` | ligado |
| ITs de mensageria | PostgreSQL (Testcontainers) | `KafkaMessagePublisher` | `@KafkaListener` | conforme o IT |

O adaptador em processo roda sobre o **mesmo** `JdbcEmployeeHistoryRepository` do perfil `docker` (nenhum código dialeto-específico): o SQL de idempotência (§3) é portável entre H2 e PostgreSQL desde a correção de 2026-12-09 (antes, quebrava só no H2 — `JdbcEmployeeHistoryRepositoryH2Test` prova a portabilidade e a concorrência).

| Propriedade | Padrão | Observação |
|---|---|---|
| `spring.kafka.bootstrap-servers` | `${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}` | no Compose: `kafka:29092` |
| `spring.kafka.producer.acks` / `enable.idempotence` | `all` / `true` | ADR-0007 |
| `max.block.ms` / `request.timeout.ms` / `delivery.timeout.ms` | 5 s / 5 s / 10 s | indisponibilidade curta e explícita |
| `people.messaging.kafka.topic` | `people.employee-events.v1` | DLT = `<topic>.dlt` |
| `…partitions` / `…replicas` | 3 / 1 | 1 réplica: Compose de nó único |
| `…retention` / `…dlt-retention` | 7d / 30d | spec §7.6; DLT proposto |
| `…publish-timeout` | 15 s | espera do *ack* pelo relay |
| `…consumer.group-id` / `…concurrency` | `people-history` / 1 | spec §7.3 |
| `…consumer.retry.*` | 4 retries, 1 s × 2, teto 15 s | ADR-0018 |
| `people.outbox.relay.*` | `initial-delay-ms=0`, `fixed-delay-ms=500`, `batch-size=50`, `max-attempts=5` | ADR-0006 |

O adaptador em processo é *at-most-once* e **não** é evidência de entrega confiável, idempotência nem DLT (ADR-0007, ADR-0016).

## 7. Decisões e trade-offs (resumo)

| Decisão | Ganho | Custo / risco |
|---|---|---|
| Idempotência na própria `employee_events` (`ON CONFLICT`) | Atômica, sem tabela extra, sem cache | A tabela cresce (sem expurgo, ADR-0008) |
| Retry bloqueante | Preserva a ordem por colaborador; simples | Segura a partição por ≈ 15 s; indisponibilidade longa do banco manda ao DLT |
| Broker fora não consome tentativa | Nada vai a `FAILED` por queda do broker | Linha pode ficar `PENDING` indefinidamente com broker mal configurado (visível em `last_error` e log) |
| Tópicos por `NewTopic` | Uma só fonte (mesmo nos ITs); sem serviço *init* | A API precisa do broker para subir (`fail-fast` no `docker`) |
| DLT com mesma partição e 30 dias | Diagnóstico e reprocessamento com a ordem original | Mais um tópico a operar; prazo é proposta |
| Relay síncrono (1 `send().get()` por linha) | Ordem por `seq` e *ack* por mensagem | Throughput limitado por round-trip; aceitável para o volume do desafio |

## 8. Validação e pendências

A suíte completa foi executada pelo autor em 2026-12-09: `./mvnw verify` → `BUILD SUCCESS`, **305 testes aprovados, 0 falhas/erros/ignorados** (94 domain, 62 application, 19 infrastructure, 4 interfaces, 126 app); JaCoCo G1 100%/97,58%, G2 100%/100%, G3 agregado 97,82%. `make up` + `make smoke` confirmaram PostgreSQL, Kafka e a aplicação saudáveis, `outbox_events` com 4 linhas `PUBLISHED`, `employee_events` com `EmployeeCreatedEvent` e `EmployeeStatusChangedEvent` (idempotência íntegra, um `event_id` distinto por linha), e os tópicos (3 partições, retenção 7 dias; DLT declarado). O perfil `local` (H2) foi validado **sem** `BadSqlGrammarException` (o defeito descrito abaixo está corrigido e confirmado). Redelivery e idempotência sob concorrência real estão cobertas por `JdbcEmployeeHistoryRepositoryH2Test` (H2) e `EmployeeEventsConsumerIT`/`OutboxToKafkaFlowIT` (PostgreSQL+Kafka). Evidência completa: [nota da sessão 4.5](../ai-sessions/2026-12-09-phase-4-5-kafka-consumers.md#10-pendências-que-dependem-de-execução-real-atualização-todas-confirmadas-em-2026-12-09-exceto-onde-indicado).

**Histórico do defeito do H2** (já corrigido e validado): o item "perfil `local` (H2): `ON CONFLICT … DO NOTHING` em modo PostgreSQL… não confirmado em execução" **se confirmou como defeito real** (`BadSqlGrammarException`) ao ser executado pela primeira vez; detalhe em [nota da correção](../ai-sessions/2026-12-09-phase-4-5-h2-postgresql-fix.md).

**O que a validação de testes não substitui**: as decisões de design da ADR-0018 (retry bloqueante, retenção do DLT de 30 dias, comportamento sob indisponibilidade do broker, criação de tópicos pela própria aplicação) são escolhas de arquitetura, não fatos testáveis — seguem **aguardando revisão humana** e a ADR permanece `Proposta`. `scripts/verify-clean-start.sh` (clone novo) ainda não foi reexecutado com o `KAFKA_PORT` desta fatia.
