---
name: event-driven-outbox
description: Mantém o fluxo ponta a ponta de eventos de domínio do People Management Service, hoje implementado e mergeado — captura via pullDomainEvents(), escrita no Outbox na mesma transação do caso de uso, contrato externo do envelope (desacoplado das classes de domínio), relay por polling com SELECT FOR UPDATE SKIP LOCKED, MessagePublisher (Kafka e em processo) com acks=all, consumidor idempotente, retry com backoff exponencial e DLT, e correlationId propagado do HTTP até o consumidor. Use ao adicionar ou publicar um evento de domínio, ao criar ou mudar o relay, um consumidor, ou ao decidir onde um evento é serializado/mapeado.
metadata:
  version: "2"
  owner: engineering
---

# event-driven-outbox — captura, Outbox, relay, Kafka e consumo, sem perder nem vazar evento

Problema: dupla escrita (banco + broker) perde ou duplica evento; evento publicado fora da transação do agregado; contrato externo acoplado à classe de domínio; `pullDomainEvents()` chamado duas vezes e um evento desaparece em silêncio; serialização manual sem escaping; broker fora do ar consumindo tentativas; correlação perdida entre HTTP, outbox e consumidor. Decisões: ADR-0006 (Outbox), ADR-0007 (Kafka/portas), ADR-0008 (idempotência), ADR-0015 (fronteira transacional), ADR-0013 (RN-11, sem PII), ADR-0018 (retry/DLT) e ADR-0019 (correlação), todas `Proposta` — cite, não trate como aceitas.

## Quando aplicar
- Novo evento de domínio a capturar e publicar; novo consumidor; mudança no relay ou no mapeador do envelope.
- Decidir onde mapear o envelope externo, política de retry/DLT, ou propagação do `correlationId`.

**Não aplique** para: regra de negócio que gera o evento (`domain-modeling`); caso de uso que não publica evento (`application-use-cases`); schema de tabela que não é `outbox_events`/`employee_events` (`persistence-and-migrations`); contrato HTTP (`api-contract`).

## Escopo (o que existe hoje)
**Implementado e mergeado** (fatias 4.4–4.6): captura e escrita do Outbox (`application.shared.DomainEventPublisher`, `infrastructure.outbox`), relay por polling, adaptadores Kafka e em processo (`infrastructure.messaging`), consumidor idempotente, retry + DLT, `correlationId` ponta a ponta. **Fora desta skill**: métricas Micrometer/Prometheus do fluxo (ainda não implementadas, fora da fatia 4.6).

## Padrões (código real)
1. **Captura uma única vez por agregado**: no caso de uso, salvar o agregado primeiro, depois `for (DomainEvent e : agregado.pullDomainEvents()) publisher.publish(e)`, as duas chamadas dentro do mesmo `execute()`. `AggregateRoot.pullDomainEvents()` é um dreno de uso único (`events.clear()`); uma segunda chamada no mesmo `execute()` (ex.: log/depuração) devolve lista vazia **sem erro** — o evento não é publicado e nada acusa.
2. **Outbox write sem `@Transactional` próprio**: `OutboxDomainEventPublisher` (`infrastructure.outbox`, implementa a porta `DomainEventPublisher`) **não** declara `@Transactional`: participa, por propagação `REQUIRED` padrão, da transação já aberta pelo advisor do caso de uso (ADR-0015). **Sem `try/catch`** ao redor do `saveAndFlush` que absorva a falha — se a gravação falhar, a exceção propaga e derruba a transação inteira (agregado incluído), a atomicidade que a ADR-0006 exige.
3. **Contrato externo desacoplado por mapeador explícito** (ADR-0007, item 4): `DomainEventEnvelopeMapper` nunca serializa o *record* de domínio direto; converte para o envelope (`eventId`, `eventType`, `schemaVersion`, `occurredAt`, `aggregateType`, `aggregateId`, `payload`), um ramo por tipo de evento. A serialização usa `tools.jackson.databind.ObjectMapper` — **o pacote de Jackson neste projeto é `tools.jackson`, não `com.fasterxml.jackson`** (Jackson 3.x, trazido pelo Spring Boot 4.2; achado real, confira o `import` antes de adicionar um novo mapeador ou DTO Jackson).
4. **Relay por polling** (`OutboxRelay`, `@Scheduled(fixedDelayString = "${people.outbox.relay.fixed-delay-ms:500}")`, desligado por padrão — `people.outbox.relay.enabled=false`, ligado em `application-docker.yml`): abre **transação própria** com `TransactionTemplate` (não o marcador do caso de uso — ADR-0015, L7: "código fora de caso de uso usa `TransactionTemplate` próprio, é o relay, não o write-path"); lê um lote com `SELECT ... FOR UPDATE SKIP LOCKED ORDER BY seq LIMIT :batchSize` via `JdbcClient` direto (não o repositório JPA — Spring Data não expressa `SKIP LOCKED` de forma portável); sucesso marca `PUBLISHED`, falha incrementa `attempts` e só vira `FAILED` ao esgotar `people.outbox.relay.max-attempts` (padrão 5) — uma linha com falha não bloqueia as demais do lote.
5. **Broker indisponível é tratado à parte**: `BrokerUnavailableException` (do `MessagePublisher`) não consome tentativa e **encerra o lote inteiro** no ponto onde ocorreu (evita publicar uma linha posterior do mesmo agregado fora de ordem); a linha fica `PENDING` até o próximo ciclo. `KafkaMessagePublisher.isTransient(...)` decide isso por tipo de causa (`RetriableException`, `ConfigException`, `InterruptException`, `TimeoutException`); o resto (registro grande demais, não serializável, sem autorização) é `MessagePublishException` e **consome** tentativa.
6. **Kafka**: produtor síncrono com `acks=all` e idempotente (`application.yml`), só marca `PUBLISHED` depois do ack; chave de partição é o `aggregateId` (ordem por colaborador); headers `event-id`, `event-type`, `schema-version` e, quando presente, `correlation-id` (`KafkaMessagePublisher.HEADER_*`) acompanham a mensagem até o DLT.
7. **Consumo**: `EmployeeEventsKafkaListener` (perfil `kafka`) delega a `EmployeeEventConsumer` (independente de transporte — também usado pelo adaptador em processo, `InProcessEmployeeEventsListener`) e só confirma a mensagem (`Acknowledgment.acknowledge()`) **depois** do processamento; falha propaga para o `DefaultErrorHandler` (`KafkaMessagingConfiguration`): `ExponentialBackOffWithMaxRetries` e, esgotadas as tentativas, `DeadLetterPublishingRecoverer` publica no tópico de DLT. Idempotência: o caso de uso (`RecordEmployeeHistory`) devolve `HistoryRecordResult.RECORDED`/`DUPLICATE_IGNORED` (unicidade de `eventId` na tabela `employee_events`, `ON CONFLICT DO NOTHING` **sem** lista de colunas no alvo — lição L19, `ON CONFLICT (coluna) DO NOTHING` não é portável para H2); o consumidor só loga a diferença, nunca decide a regra.
8. **`correlationId` ponta a ponta, mas nunca confundido com `eventId`** (ADR-0019): `OutboxDomainEventPublisher` grava o `correlationId` do MDC da requisição (`CorrelationId.MDC_KEY`) na coluna `correlation_id` (migration `V6`); o relay o lê de volta e abre um `CorrelationScope` (`infrastructure.logging`, publica no MDC e restaura o valor anterior ao fechar — essencial porque o relay/listener reaproveitam threads) antes de publicar; `KafkaMessagePublisher` o leva como header `correlation-id`; `EmployeeEventsKafkaListener` o lê de volta (`KafkaRecordHeaders.read`) e abre outro `CorrelationScope` antes de chamar o consumidor. Um evento sem `correlationId` (publicado fora de uma requisição) simplesmente não carrega o header — não é erro.
9. **Sem PII por construção, não por filtro**: os eventos de domínio já nascem sem nome/e-mail (RN-11) — o mapeador de envelope nunca *filtra* PII, porque nunca a recebe.

## Proibido
Publicar objeto de domínio serializado direto; `@Transactional`/`REQUIRES_NEW` no adaptador de escrita do outbox; `try/catch` ao redor da chamada de publicação que ignore a exceção; chamar `pullDomainEvents()` mais de uma vez por agregado dentro do mesmo caso de uso; nome/e-mail (ou qualquer dado pessoal) no payload do envelope (RN-11); confiar no Spring Data JPA para `SELECT ... FOR UPDATE SKIP LOCKED` (use `JdbcClient` direto); confundir `correlationId` com `eventId`.

## Como validar
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -pl app -am test -Dtest='OutboxRelayIT,OutboxAtomicityFailureIT,KafkaMessagePublisherIT,EmployeeEventsConsumerIT,OutboxToKafkaFlowIT,KafkaHealthIT,EmployeeOutboxIT' -Dsurefire.failIfNoSpecifiedTests=false
```
Todos contra PostgreSQL e Kafka reais (Testcontainers) — nunca H2/in-process para provar mensageria (`testing-and-verification`). `EmployeeEventsConsumerIT` prova a idempotência sob concorrência real; `CorrelationFlowIT` prova a propagação do `correlationId` pelo fluxo inteiro.

## Relação com outras skills
`domain-modeling` (o evento nasce no agregado, sem PII); `application-use-cases` (o caso de uso chama `pullDomainEvents()` + a porta, dentro do mesmo `execute()`); `persistence-and-migrations` (a tabela `outbox_events`, FKs e índices seguem as mesmas regras de migration imutável); `testing-and-verification` (mensageria só se prova em Kafka + PostgreSQL reais); `secure-data-handling` (RN-11, sem PII no payload); `api-contract` (o `correlationId` nasce no filtro HTTP; aqui só se propaga).

## Evoluir e manter
Um 3º ou 4º tipo de evento real ⇒ reavaliar o `switch`/`instanceof` do mapeador (item 3; ainda trivial com 2 tipos). Métricas Micrometer do fluxo (taxa de publicação, idade do lote pendente, DLT) são a extensão pendente, fora desta skill até existirem. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/event-driven-outbox.md`.
