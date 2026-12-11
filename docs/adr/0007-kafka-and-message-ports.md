# ADR-0007 — Kafka, portas de mensageria e contrato de eventos

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RF-07, RF-08, RF-09, RNF-08

## Contexto
O desafio prefere Kafka e valoriza "mensageria desacoplada via interfaces de publicação/consumo". Também precisa rodar sem Docker (ADR-0005).

## Decisão
1. **Apache Kafka** (KRaft, 1 nó no compose) como broker padrão; tópico `people.employee-events.v1` (3 partições), chave = `employeeId`, headers `event-id`/`event-type`/`schema-version`/`correlation-id`; DLT **explícito** `people.employee-events.v1.dlt` (o padrão do Spring Kafka 4.x mudou para `-dlt`, constatado no spike; declaramos o destino e fixamos o nome em teste).
2. **Porta `MessagePublisher`** (infraestrutura) com adaptadores `KafkaMessagePublisher` e `InProcessMessagePublisher` (Spring Events + `@Async`). Seleção por perfil (`kafka` | `inprocess`).
   - **O adaptador em processo existe apenas para o perfil `local`** (demonstração sem Docker, instância única). **Não substitui** nenhum teste real de Kafka, Outbox, falha ou idempotência: esses rodam contra Kafka + PostgreSQL reais. O adaptador em processo tem testes próprios, que **não** contam como evidência de MSG-03/MSG-06/MSG-08.
3. Consumidores são **adaptadores finos** que chamam o caso de uso `RecordEmployeeHistory`; nenhuma lógica no listener.
4. **Contrato externo** (envelope JSON `schemaVersion=1`, [spec §7.2](../spec.md)) separado das classes de domínio: serialização por mapeador explícito (anti-corruption). Evolução: campos opcionais novos mantêm a versão; quebra ⇒ novo `schemaVersion`/tópico.
5. **Payload minimizado**: sem nome/e-mail (RN-11, ADR-0013).
6. Producer `acks=all` + idempotente; consumer com *manual ack* e `DefaultErrorHandler` + *backoff* + DLT.

## Alternativas consideradas
- RabbitMQ / Spring Cloud Stream: válidos, mas Kafka é o preferido e cobre ordenação por chave e replay.
- Somente Spring Events: não demonstra integração com outros sistemas do banco.
- Publicar o objeto de domínio serializado: acopla contrato externo à evolução interna.
- Um tópico por tipo de evento: mais granular; um tópico por agregado simplifica a ordem por colaborador (reavaliar com mais eventos).

## Consequências
- (+) Trocar broker = trocar adaptador; testes sem Docker possíveis.
- (−) Dois caminhos de transporte a testar. **Mitigação**: a suíte de correção (outbox, falhas, idempotência, DLT, contrato) roda **só** sobre Kafka real; o in-process tem apenas testes de unidade/fumaça do próprio adaptador.

## Proteção e skills
Teste de contrato do envelope (JSON de referência versionado); IT com Testcontainers Kafka; ArchUnit proíbe `domain`/`application` de importar `org.apache.kafka`/`spring.kafka`. Skill: `event-driven-outbox`.

## Atualização (fatia 4.5, 2026-12-09; proposta, não revisada pelo autor)
Implementado como decidido, com estes ajustes (detalhes em [ADR-0018](0018-kafka-retry-dlt-and-broker-unavailability.md)):
- `MessagePublisher.publish(OutboundMessage)` (chave, `eventId`, `eventType`, `schemaVersion`, corpo) em `infrastructure.messaging` — **sem** subpacotes `kafka/`/`inprocess/`: as classes são pacote-privadas num só pacote e o ArchUnit impede `org.apache.kafka`/`org.springframework.kafka` fora dele.
- Perfis `kafka` e `inprocess` ativados por **grupo de perfis** (`docker` ⇒ `kafka`; `local` ⇒ `inprocess`).
- O consumo é `EmployeeEventsKafkaListener` → `EmployeeEventConsumer` (lê o envelope, chama `RecordEmployeeHistory`, loga) — o *listener* só confirma a mensagem depois.
- Header `correlation-id`: *(texto da fatia 4.5, histórico: "**não** emitido ainda")* — **emitido desde a fatia 4.6** quando há correlação no MDC (`KafkaMessagePublisher`, ADR-0019; `CorrelationFlowIT`); `event-id`, `event-type` e `schema-version`, sim.
- O DLT usa a mesma partição da mensagem original e retenção de 30 dias (item 7 da ADR-0018, proposta).
