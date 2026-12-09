# Sessão — Fase 4.5: Kafka, consumidores, idempotência e DLT

> Registro escrito a partir do que foi feito nesta sessão. **Não há transcrição exportada nem sanitizada. Nenhum Maven, Docker, Compose, teste, build, ArchUnit, G1–G3 ou smoke foi executado** (restrição explícita do pedido): tudo abaixo foi verificado por **leitura estática** e por inspeção de assinaturas de bibliotecas (`javap` contra os `.jar` já em `~/.m2`). O critério de conclusão do próprio pedido vale: **a fatia NÃO está concluída** só porque os componentes existem; a validação real com Kafka, PostgreSQL e Testcontainers é do autor e obrigatória. Relação com a nota anterior: [4.4 — Outbox](2026-12-09-phase-4-4-transactional-outbox.md).
>
> **Atualização (2026-12-09, validação real pelo autor):** o parágrafo acima descreve o estado **no momento desta sessão de implementação** (preservado como histórico). Numa sessão **posterior**, o autor executou a suíte completa e o Compose: `./mvnw verify` → `BUILD SUCCESS`, **305 testes aprovados, 0 falhas/erros/ignorados** (94 domain, 62 application, 19 infrastructure, 4 interfaces, 126 app); JaCoCo G1 100%/97,58%, G2 100%/100%, G3 agregado 97,82%; `make up` + `make smoke` → **15/15**, PostgreSQL/Kafka/app saudáveis, `outbox_events` com 4 linhas `PUBLISHED`, `employee_events` com `EmployeeCreatedEvent` e `EmployeeStatusChangedEvent` (idempotência íntegra); perfil `local` (H2) validado sem `BadSqlGrammarException` (ver [nota da correção](2026-12-09-phase-4-5-h2-postgresql-fix.md)). Detalhe por item: §10 abaixo. A fatia está validada; as decisões de design da ADR-0018 seguem aguardando revisão humana (não são fatos testáveis).

## Metadados

| Item | Valor |
|---|---|
| Ferramenta / modelo | Agente assistente usando Copilot SDK no VS Code / modelo não identificado |
| Branch | `feat/phase-4-5-kafka-consumers`, criada de `main` em `f37a5ee` (merge da PR #18 — Outbox 4.4). Nenhum commit, push, PR ou merge (não autorizados) |
| Execução | **Nenhuma** de Maven/Docker/testes/build/smoke. Executado: `javap` (assinaturas de Spring Kafka 4.2.0, Boot Kafka 4.2.0, Testcontainers Kafka 2.0.5, kafka-clients 4.4.0, Jackson 3, docker-java); `java -jar` do **formatador** google-java-format (a mesma versão do Spotless, direto do `~/.m2`, sem Maven) sobre os `.java` alterados — `--dry-run` final sem diferenças; `bash -n` nos 3 scripts alterados; parse de YAML (Ruby) dos 4 arquivos de configuração. ShellCheck **não** está instalado: o job `quality` do CI o roda e **não foi observado** |
| Fontes lidas antes de alterar | `AGENTS.md`; skill `event-driven-outbox` (`SKILL.md` e `docs/agent-kit/event-driven-outbox.md`); `execution-plan`; ADR-0006/0007/0008/0015/0016; spec §5–§10; nota da 4.4; todo o código do Outbox/relay/publisher/eventos; poms; configs; compose; smoke; ArchUnit; ITs existentes |
| Skill 8 | **Lida e seguida**, **não atualizada** (ver §9) |
| Desvio de processo | As 3 classes do adaptador em processo e o ajuste inicial do `OutboxRelay` foram escritos por *script* de shell em vez das ferramentas de criação/edição (contra a orientação da sessão); o conteúdo foi relido e formatado depois. Nenhuma outra escrita fora das ferramentas de edição |

## 0. Divergência documental encontrada (e corrigida)

O `execution-plan` (linha da 4.4) atribuía à **4.4** o `MessagePublisher` Kafka/in-process, os consumidores (log + `employee_events`) e os ITs de idempotência/concorrência contra Kafka real, com uma ressalva "escopo reduzido" que os empurrava para a 4.5; já a linha **4.5** só listava "adaptador Kafka, DLT, idempotência" e o Compose. Resultado: consumidores, `employee_events`, adaptador em processo e ITs de fluxo não estavam atribuídos de forma inequívoca a nenhuma fatia. A implementação entregue na 4.4 (nota §2, §10) deixou tudo isso para a 4.5. **Correção aplicada**: linha da 4.4 reescrita como "escopo reduzido, já entregue" (com o aviso da divergência) e linha da 4.5 expandida com o escopo real. Outras divergências tratadas: (i) ADR-0006 ("toda falha ⇒ `attempts++` ⇒ `FAILED`") × spec §7.5 ("broker fora ⇒ permanece `PENDING`") — resolvida na [ADR-0018](../adr/0018-kafka-retry-dlt-and-broker-unavailability.md) e anotada na ADR-0006; (ii) ADR-0008 ("o caso de uso … gera o log") × `application` sem logger — anotada na ADR-0008; (iii) ADR-0016 ("criação explícita do tópico" no compose) — ajustada para `NewTopic`, ADR-0016/0018; (iv) `repository-structure` previa `messaging/{kafka,inprocess}/` — ajustado ao pacote único. As ADRs seguem `Proposta`; nenhuma foi promovida.

## 1. Arquitetura implementada

- **Aplicação (Java puro, sem Spring/Kafka/Jackson/slf4j)**: caso de uso `RecordEmployeeHistory` (`CommandUseCase`; regra única: aceitar só `EmployeeCreatedEvent`/`EmployeeStatusChangedEvent` com `schemaVersion=1`, senão `UnsupportedEventException`; gravar uma vez por `eventId`), `RecordEmployeeHistoryCommand`, `HistoryRecordResult` (`RECORDED` | `DUPLICATE_IGNORED`), `EmployeeHistoryEntry`, porta `EmployeeHistoryRepository.appendIfAbsent`.
- **Persistência**: migration `V5__create_employee_events.sql`; `JdbcEmployeeHistoryRepository` (`INSERT … ON CONFLICT (event_id) DO NOTHING`, devolve se inseriu).
- **Mensageria** (`infrastructure.messaging`, pacote único, classes pacote-privadas exceto o contrato): `MessagePublisher.publish(OutboundMessage)` + `BrokerUnavailableException` (transitória) / `MessagePublishException` (recusa); `KafkaMessagePublisher` (perfil `kafka`; `acks=all`, idempotente, chave = `employeeId`, headers `event-id`/`event-type`/`schema-version`, espera o *ack*, classifica a falha); `InProcessMessagePublisher` + `InProcessEmployeeEventsListener` + `InProcessMessagingConfiguration` (perfil `inprocess`, `@Async`); `KafkaMessagingProperties`; `KafkaMessagingConfiguration` (tópicos `NewTopic`, `DefaultErrorHandler` com *backoff* exponencial, DLT, `commitRecovered`, fábrica de contêiner com `MANUAL_IMMEDIATE`); `EmployeeEventsKafkaListener` (fino: consome e **só então** confirma); `EmployeeEventConsumer` (compartilhado pelos dois transportes: lê o envelope, chama o caso de uso, loga); `EmployeeEventEnvelopeReader` + `MalformedEventException`; `EmployeeEventsRetryLogger` (logs `event.consume_failed` / `event.dead_lettered` / `event.dead_letter_failed`).
- **Relay (4.4, alterado, não reescrito)**: publica por `MessagePublisher`; `BrokerUnavailableException` ⇒ linha segue `PENDING`, `attempts` não muda, `last_error` gravado, lote interrompido; outras falhas, como antes. `LoggingMessagePublisher` (placeholder da 4.4) removido, como sua própria Javadoc previa.
- **Perfis**: `docker` ⇒ `kafka` e `local` ⇒ `inprocess` por **grupo de perfis** em `application.yml`; relay ligado em `docker` e agora também em `local`; sem perfil, sem transporte (relay desligado, como na 4.4).
- **Docker Compose**: serviço `kafka` (`apache/kafka:4.0.0`, KRaft, nó único) com healthcheck; `app` depende de `postgres` e `kafka` saudáveis; tópicos declarados pela API na subida; `fail-fast` no perfil `docker`.

## 2. Diagrama completo

Em [docs/architecture/event-flow.md](../architecture/event-flow.md) (visão geral, sequência, idempotência, retry/DLT, indisponibilidade, perfis). Resumo:

```mermaid
flowchart LR
  UC["Caso de uso"] -->|"mesma transação"| OB[("outbox_events PENDING")]
  OB --> RL["OutboxRelay<br/>SKIP LOCKED, ORDER BY seq"]
  RL -->|"MessagePublisher"| KP["KafkaMessagePublisher<br/>acks=all"]
  KP --> TP[["people.employee-events.v1"]]
  TP --> LS["EmployeeEventsKafkaListener"]
  LS --> EC["EmployeeEventConsumer"]
  EC --> RH["RecordEmployeeHistory"]
  RH -->|"ON CONFLICT DO NOTHING"| EV[("employee_events")]
  LS -. "erro" .-> DLT[["…v1.dlt"]]
  RL -->|"PUBLISHED / attempts"| OB
```

## 3. Fluxo de idempotência

`eventId` (= `outbox_events.id`) → `INSERT employee_events … ON CONFLICT (event_id) DO NOTHING`: 1 linha ⇒ `RECORDED` (log `event.recorded`); 0 ⇒ `DUPLICATE_IGNORED` (log `event.duplicate_ignored`). O controle e o efeito são a **mesma linha**, gravada por uma instrução atômica; o *ack* ao Kafka só ocorre depois do *commit*. Não se assume *exactly-once* do Kafka. Duplicatas nascem de: queda do relay antes de marcar `PUBLISHED`; queda do consumidor entre *commit* e *ack*; *timeout* do relay com o produtor ainda entregando; reprocessamento do DLT. Detalhe: [event-flow §3](../architecture/event-flow.md#3-idempotência).

## 4. Fluxo de retry e DLT

Erro **não recuperável** (`MalformedEventException`, `UnsupportedEventException`) ⇒ DLT na 1ª falha. Erro **recuperável** (padrão) ⇒ 4 novas entregas com *backoff* 1 s × 2 (teto 15 s), bloqueante; esgotado ⇒ DLT. DLT = `people.employee-events.v1.dlt`, mesma partição/chave/corpo, headers originais + `kafka_dlt-*`; o *offset* só é confirmado depois que o DLT recebeu o registro; se o DLT falhar, a mensagem volta (nunca é descartada). Log `ERROR event.dead_lettered`. Reprocessamento: republicar o corpo no tópico principal (idempotente). Detalhe: [event-flow §4](../architecture/event-flow.md#4-retry-e-dlt).

## 5. Arquivos

**Criados (produção)**
- `application/.../employee/{RecordEmployeeHistoryCommand,HistoryRecordResult,EmployeeHistoryEntry,EmployeeHistoryRepository,UnsupportedEventException}.java`, `usecase/RecordEmployeeHistory.java`
- `infrastructure/.../persistence/employee/JdbcEmployeeHistoryRepository.java`
- `infrastructure/.../messaging/{MessagePublisher,OutboundMessage,BrokerUnavailableException,MessagePublishException,KafkaMessagePublisher,KafkaMessagingProperties,KafkaMessagingConfiguration,EmployeeEventsKafkaListener,EmployeeEventConsumer,EmployeeEventEnvelopeReader,MalformedEventException,EmployeeEventsRetryLogger,InProcessMessagePublisher,InProcessEmployeeEventsListener,InProcessMessagingConfiguration}.java`
- `infrastructure/src/main/resources/db/migration/V5__create_employee_events.sql`

**Criados (testes)**
- `application/.../RecordEmployeeHistoryTest`, `InMemoryEmployeeHistoryRepository`
- `infrastructure/.../messaging/{EmployeeEventEnvelopeReaderTest,KafkaMessagePublisherTest,KafkaMessagingPropertiesTest}`
- `app/.../infrastructure/messaging/KafkaMessagePublisherIT`; `app/.../integration/{KafkaTestContainer,AbstractMessagingIT,EmployeeEventEnvelopes,EmployeeEventsConsumerIT,OutboxToKafkaFlowIT}`

**Criados (docs)**: `docs/adr/0018-kafka-retry-dlt-and-broker-unavailability.md`, `docs/architecture/event-flow.md`, esta nota.

**Alterados**: `infrastructure/.../outbox/OutboxRelay.java`; `infrastructure/pom.xml` (+`spring-boot-starter-kafka`, versão do BOM); `app/pom.xml` (+`testcontainers-kafka` de teste); `app/.../config/UseCaseConfiguration.java` (+bean `RecordEmployeeHistory`); `application.yml`, `application-docker.yml`, `application-local.yml`; `docker-compose.yml`; `scripts/{smoke,validate,verify-clean-start}.sh`; `Makefile` (texto do `help`); testes existentes: `OutboxRelayIT` (nova assinatura do `MessagePublisher`, testes de indisponibilidade, `DirtiesContext` e intervalo do agendador em 1 h), `EmployeeFixtures.clean` (+`employee_events`), `LocalModeSmokeTest` (+teste do adaptador em processo), `FrameworkIsolationRulesTest` (+2 regras: Kafka só em `infrastructure.messaging`, e fora de `domain`/`application`); docs: execution-plan, ADR-0006/0007/0008/0016 (seções "Atualização") e índice de ADRs, spec §5.1/§5.2/§6.1/§7.1/§7.3/§7.5/§9.1, README, requirements-matrix, development-environment, repository-structure, `docs/ai-sessions/README.md`, `AI_USAGE.md`.

**Removidos**: `outbox/MessagePublisher.java` (movido/ampliado para `messaging/`), `outbox/LoggingMessagePublisher.java` (placeholder da 4.4, "deve ser removido na 4.5").

**Não alterados**: `V1`–`V4` (nenhuma migration aplicada foi tocada), domínio, `CreateEmployee`/`DeactivateEmployee`, `.claude/`, `AGENTS.md`, `CLAUDE.md`, CI, skills, testes de arquitetura existentes (só **acrescentadas** regras).

## 6. Migrations

Uma: `V5__create_employee_events.sql` (`id` uuid PK; `event_id` uuid `not null` com `uk_employee_events_event_id`; `employee_id`, `event_type`, `schema_version`, `payload` (texto/JSON, sem PII), `occurred_at`, `recorded_at` `timestamptz`; índice `(employee_id, occurred_at)`), idêntica ao spec §6.1. Sem FK para `employees` (o histórico não pressupõe ordem de chegada; spec/ADR-0008). Imutabilidade: arquivo novo; `check-migrations-immutable.sh` **não executado**.

## 7. Testes escritos (NENHUM executado) e cenários

| Cenário do pedido | Onde |
|---|---|
| 1. Publicação no Kafka | `KafkaMessagePublisherIT#publishesTheEnvelopeWithPartitionKeyAndMetadataHeaders`, `…#messagesWithTheSameKeyKeepTheirOrder…`; `OutboxToKafkaFlowIT#anEmployeeCreatedEventTravels…` (lê o tópico) |
| 2. `EmployeeCreatedEvent` | `EmployeeEventsConsumerIT#consumesAnEmployeeCreatedEvent…` (inclui log `event.recorded`, RF-09/MSG-04) |
| 3. `EmployeeStatusChangedEvent` | `EmployeeEventsConsumerIT#consumesAnEmployeeStatusChangedEvent…`; `OutboxToKafkaFlowIT#deactivating…` |
| 4. Persistência em `employee_events` | idem + colunas conferidas (`employee_id`, tipo, versão, payload, `occurred_at`, `recorded_at`) |
| 5. Reentrega sem duplicação | `EmployeeEventsConsumerIT#aRedeliveredMessageProducesASingleHistoryRow`; `OutboxToKafkaFlowIT#aMessageRepublishedAfterACrash…` (2 mensagens no Kafka, 1 linha) |
| 6. Falha temporária → sucesso | `EmployeeEventsConsumerIT#aTemporaryFailureIsRetried…` (2 falhas + 1 sucesso, nada no DLT) |
| 7. Falha definitiva → DLT | `…#aMalformedMessageGoesStraight…`, `…#anUnsupportedSchemaVersion…`, `…#exhaustedRetriesOfARecoverableFailure…` (4 entregas), `…#aDeadLetteredMessageCanBeReprocessed…` |
| 8. Broker indisponível | `KafkaMessagePublisherIT#aBrokerThatStopsResponding…` (broker **pausado** via docker-java), `OutboxToKafkaFlowIT#whileTheBrokerIsDown…` (API segue, linha `PENDING`, `attempts=0`, `last_error` preenchido), `OutboxRelayIT#brokerUnavailableKeeps…` |
| 9. Recuperação | `KafkaMessagePublisherIT#publishingWorksAgainAfterTheBrokerRecovers`, `OutboxToKafkaFlowIT#whileTheBrokerIsDown…` (depois do `unpause`: `PUBLISHED` e histórico), `OutboxRelayIT#afterTheBrokerRecovers…` |
| 10. Isolamento entre mensagens | `EmployeeEventsConsumerIT#aPoisonMessageDoesNotBlockOrLoseTheMessagesAroundIt` (válida, veneno, válida na mesma chave + outra chave) |
| 11. Outbox → Relay → Kafka → Consumidor | `OutboxToKafkaFlowIT` (4 testes, relay agendado de verdade, sem simulação) |
| Extras | tópicos/partições/retenção (`EmployeeEventsConsumerIT#topicsAreDeclared…`); recusa permanente (`KafkaMessagePublisherIT#aMessageTheBrokerRejects…`); sem PII no envelope publicado (`OutboxToKafkaFlowIT`) |

Unitários (sem Docker): `RecordEmployeeHistoryTest` (6), `EmployeeEventEnvelopeReaderTest` (5), `KafkaMessagePublisherTest` (4, classificação transitória × permanente), `KafkaMessagingPropertiesTest` (2, nome do DLT fixado). ITs usam PostgreSQL **e** Kafka reais (Testcontainers); a falha de banco do consumidor é injetada por um **decorador** do repositório (o resto é real). O adaptador em processo tem teste próprio (`LocalModeSmokeTest`), que **não** conta como evidência de MSG-03/06/08.

## 8. Docker, perfis e configuração

Ver [event-flow §6](../architecture/event-flow.md#6-perfis-e-configuração) e o `docker-compose.yml`. Destaques: `kafka` com healthcheck (`kafka-broker-api-versions.sh`, até ~2,3 min), `depends_on: service_healthy`; `KAFKA_PORT` (9092) para depuração; **sem volume** novo e **nenhum volume existente tocado** (`people-pgdata` intacto); `verify-clean-start.sh` passou a exportar `KAFKA_PORT=19092`; `smoke.sh` cria departamento, cargo e colaborador, inativa-o e, no modo Compose, confere os 2 registros em `employee_events` (via `psql`) e os tópicos/retenção (via `kafka-topics.sh`); `validate.sh` passou à fase 4.5 (branch esperada parametrizável por `EXPECTED_BRANCH`) e coleta evidências de Outbox, histórico, tópicos e DLT.

## 9. Decisões e trade-offs

Todas em [ADR-0018](../adr/0018-kafka-retry-dlt-and-broker-unavailability.md) (**proposta, não revisada**) e [event-flow §7](../architecture/event-flow.md#7-decisões-e-trade-offs-resumo). As que mais merecem a revisão do autor: (a) broker indisponível **não consome tentativa** (mudança de comportamento do relay da 4.4, justificada pela contradição ADR-0006 × spec §7.5); (b) retry **bloqueante** (segura a partição ≈ 15 s; indisponibilidade longa do banco manda ao DLT); (c) DLT com **30 dias** de retenção (valor proposto); (d) tópicos por `NewTopic`, sem serviço *init* no Compose; (e) o relay e o adaptador em processo passam a rodar no perfil `local` (H2); (f) `OutboxRelayIT` ganhou `@DirtiesContext` e intervalo de agendador de 1 h para evitar o relay de fundo de um contexto em cache competir com outros ITs — alteração de teste existente, sem enfraquecer nenhuma asserção.

**Skill 8 (`event-driven-outbox`) não atualizada.** Há aprendizados candidatos a v2, todos **confirmados por execução real** em 2026-12-09 (`./mvnw verify`, 305 testes aprovados): (1) indisponibilidade do broker não pode consumir `attempts` — confirmado por `KafkaMessagePublisherIT`/`OutboxToKafkaFlowIT`; (2) idempotência por `ON CONFLICT DO NOTHING`, não por captura de violação (aborta a transação no PostgreSQL) — confirmado por `EmployeeEventsConsumerIT` e `JdbcEmployeeHistoryRepositoryH2Test`; (3) ack manual + `DefaultErrorHandler` exige `MANUAL_IMMEDIATE` + `commitRecovered` — confirmado pelos testes de DLT; (4) contextos Spring em cache mantêm relay/listener vivos — `@DirtiesContext(AFTER_CLASS)` nos ITs de mensageria, confirmado (sem interferência entre ITs na mesma rodada). Atualizar a skill (com CHANGELOG e `kit-lint`) fica como ação separada — não feita nesta rodada (fora do escopo pedido, que é só documentação de fechamento). O texto atual da skill ("Kafka, relay, consumidor ou DLT nesta v1 são da 4.4/4.5") fica desatualizado por natureza (é a v1).

## 10. Pendências que dependem de execução real (atualização: todas confirmadas em 2026-12-09, exceto onde indicado)

| Item | Status confirmado | Evidência |
|---|---|---|
| **Compilação** de todos os módulos (APIs de Spring Kafka 4.2, Jackson 3, Testcontainers 2, docker-java) | ✅ Confirmada — `./mvnw verify` `BUILD SUCCESS` | `validation-logs/phase-4-5-20261209-184914.log` |
| `maven-enforcer` (`dependencyConvergence`) com `spring-boot-starter-kafka` em `infrastructure` | ✅ Confirmada (build passou da fase `validate`) | idem |
| Todos os testes da §7 | ✅ **305 testes aprovados, 0 falhas/erros/ignorados** (94 domain, 62 application, 19 infrastructure, 4 interfaces, 126 app) | relatórios Surefire (`*/target/surefire-reports`), contados por 2 métodos independentes |
| ArchUnit (inclusive as 2 regras novas), Spotless, G1–G3 | ✅ Confirmados — `FrameworkIsolationRulesTest` 7/7; JaCoCo G1 100%/97,58%, G2 100%/100%, G3 97,82% | `*/target/site/jacoco*`, `*/target/spotless-index` |
| Binding de `KafkaMessagingProperties` e do YAML `spring.kafka.producer.properties.enable.idempotence` | ✅ Confirmado — `KafkaMessagingPropertiesTest` passou e o contexto subiu | Surefire |
| Injeção de `KafkaTemplate<String,String>` e `ConsumerFactory<Object,Object>`; recuo pelo nome `kafkaListenerContainerFactory` | ✅ Confirmado — ITs de consumo passaram | `EmployeeEventsConsumerIT` (11/11) |
| Semântica de `commitRecovered` + `MANUAL_IMMEDIATE`; headers `kafka_dlt-*` | ✅ Confirmado | `EmployeeEventsConsumerIT` (inclui os testes de DLT) |
| Pausar/retomar o contêiner Kafka e a reconexão do produtor/consumidor | ✅ Confirmado | `KafkaMessagePublisherIT` (5/5), `OutboxToKafkaFlowIT` (4/4) |
| `apache/kafka:4.0.0` + `KafkaContainer` 2.0.5 e a configuração KRaft do Compose | ✅ Confirmado — `docker compose up --wait` com `kafka` `healthy` | `docker ps`, log da validação |
| **H2** (perfil `local`): `ON CONFLICT DO NOTHING`, `SKIP LOCKED` com `LIMIT`, `seq` via `@Generated` | ✅ Confirmado — defeito real encontrado e corrigido (ver [nota da correção](2026-12-09-phase-4-5-h2-postgresql-fix.md)); `SKIP LOCKED`/`LIMIT`/`seq` sem defeito | `JdbcEmployeeHistoryRepositoryH2Test` (3/3), `LocalModeSmokeTest` (6/6), log do modo local sem `BadSqlGrammarException` |
| `scripts/smoke.sh` ampliado, `validate.sh` | ✅ Confirmados — `make smoke` 15/15 (local e Compose); `validate.sh` rodou de ponta a ponta | `validation-logs/phase-4-5-20261209-184914.log` |
| `scripts/verify-clean-start.sh` (com `KAFKA_PORT`) | ⏳ **Ainda não reexecutado** nesta fatia | pendência remanescente |
| Log de subida (`make local`/`make up`) sem avisos novos | ✅ Confirmado (só os avisos esperados: `PERFIL LOCAL`, SpringDoc) | logs de validação |
| Revisão do autor das decisões (a)–(f) da §9 e da ADR-0018 | ⏳ **Pendente** (decisão de design, não de execução) | revisão humana |

**Critério de conclusão**: **atingido** para a parte de execução (`make test` com Docker e `make up` + `make smoke` verdes, log de subida conferido — AGENTS.md, regras 3 e L8). Remanescente: rodar `scripts/verify-clean-start.sh` e a revisão humana das decisões de design da ADR-0018.

