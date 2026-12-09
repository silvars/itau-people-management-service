# Sessão — Fase 4.4: implementação definitiva do Transactional Outbox

> Registro escrito a partir do que foi feito nesta sessão. **Não há transcrição exportada nem
> sanitizada. Nenhum Maven, Docker, teste ou build foi executado nesta rodada** — toda a
> implementação foi verificada por leitura estática e, pontualmente, por inspeção do bytecode das
> bibliotecas (`javap`) para confirmar assinaturas de API que não poderiam ser adivinhadas com
> segurança (`@Generated`, `TransactionOperations.executeWithoutResult`, `JdbcClient.query(RowMapper)`).
> Relação com a nota anterior: [4.3 — baseline e skill](2026-12-09-phase-4-3-outbox-baseline.md).

## Metadados

| Item | Valor |
|---|---|
| Ferramenta / modelo | Agente assistente usando Copilot SDK no VS Code / modelo não identificado |
| Branch | `feat/phase-4-4-transactional-outbox`, criada de `main` em `4616976` (PR #16 — skill `event-driven-outbox` — mergeada) |
| Execução | Nenhuma (`Maven`, `Docker`, testes). Verificação só por leitura e `javap` contra os `.jar` já em `~/.m2` |
| Arquivo não criado por este agente | `scripts/validate-phase-4-4.sh` apareceu no working tree durante a sessão (provavelmente preparado pelo autor em paralelo); não foi tocado, criado, executado ou incluído nesta entrega |

## 1. Estado inicial e branch criada

`main` em `4616976` (merge da PR #16 — skill `event-driven-outbox` v1, fatia 4.3). Confirmado via `gh pr view 16` (`MERGED`) e `git log`. PR #17 (baseline experimental) segue aberta, sem merge, não tocada. Branch `feat/phase-4-4-transactional-outbox` criada a partir desse ponto.

## 2. Arquitetura implementada

- **Porta** `application.shared.DomainEventPublisher` (sem Spring/Jackson — confirmado por `bannedDependencies` do Maven em `application`, que já proibia `com.fasterxml.jackson*` mesmo antes desta fatia).
- **Persistência do write-path** (`infrastructure.outbox`): `OutboxStatus`, `OutboxEventJpaEntity` (com `seq` mapeado via `@Generated(event = EventType.INSERT)` + `insertable = false` — resolve o achado P5 do baseline 4.3), `SpringDataOutboxEventRepository`, `DomainEventEnvelopeMapper` (agora com Jackson real, não mais concatenação manual de string — resolve o achado P2), `OutboxDomainEventPublisher` (implementa a porta; `saveAndFlush`, sem `@Transactional` próprio, sem `try/catch` protetor).
- **Relay** (`OutboxRelay`, `infrastructure.outbox`): `@Scheduled`, `JdbcClient` + `TransactionTemplate` (ADR-0015, L7), `SELECT ... FOR UPDATE SKIP LOCKED`, atualização de estado por SQL direto. Desligado por padrão (`people.outbox.relay.enabled=false` em `application.yml`); ligado em `application-docker.yml` e nos testes do próprio relay — ver §9 (decisão de segurança para não afetar os ITs existentes).
- **`MessagePublisher`** (porta interna de infraestrutura, não vista por `application`) + `LoggingMessagePublisher` — placeholder **temporário** desta fatia (loga e "ack" sempre; substituído por Kafka/in-process na 4.5, por restrição explícita desta rodada).
- **Integração real**: `CreateEmployee` e `DeactivateEmployee` (já mergeados) alterados para publicar via a porta, depois de `save()`, dentro do mesmo `execute()`. `UseCaseConfiguration` religada.
- **`infrastructure/pom.xml`**: ganhou `jackson-databind` (compile) e `junit-jupiter`/`assertj-core` (test) — resolve o achado P3 do baseline 4.3 (o módulo não tinha dependências de teste próprias).

## 3. Diagrama do fluxo completo

```mermaid
sequenceDiagram
  autonumber
  participant C as Cliente
  participant UC as CreateEmployee/DeactivateEmployee (application)
  participant Dom as Employee (domain)
  participant Repo as EmployeeRepository (JPA)
  participant Pub as OutboxDomainEventPublisher
  participant DB as outbox_events (PostgreSQL)
  participant Relay as OutboxRelay (@Scheduled)
  participant MP as MessagePublisher (placeholder: log)

  C->>UC: POST /employees ou DELETE /employees/{id}
  UC->>Dom: hire(...) / deactivate(...)
  Dom-->>UC: evento acumulado em memória
  UC->>Repo: save(employee)
  Note over UC,Repo: mesma transação (advisor do caso de uso, ADR-0015)
  UC->>Dom: pullDomainEvents() — uma única vez
  Dom-->>UC: List<DomainEvent>
  loop por evento
    UC->>Pub: publish(event)
    Pub->>DB: INSERT outbox_events (PENDING)
  end
  Note over UC,DB: se qualquer passo acima falhar, tudo (incl. employees) sofre rollback
  UC-->>C: 201/204

  loop a cada fixed-delay-ms (transação própria do relay)
    Relay->>DB: SELECT ... WHERE status='PENDING' ORDER BY seq LIMIT :batch FOR UPDATE SKIP LOCKED
    loop por linha do lote
      Relay->>MP: publish(aggregateId, envelopeJson)
      alt sucesso
        Relay->>DB: UPDATE status=PUBLISHED, published_at=now
      else falha
        Relay->>DB: UPDATE attempts=attempts+1, last_error, status (PENDING ou FAILED)
      end
    end
  end
```

Kafka, consumidor e `employee_events` **não existem** neste diagrama — ficam para 4.5.

## 4. Fluxo transacional passo a passo

1. O controller chama o caso de uso; o advisor (`TransactionalUseCaseConfig`) abre a transação de escrita **antes** do primeiro método do caso de uso ser executado (CGLIB, `CommandUseCase`).
2. `hiring.hire(...)` (ou `employee.deactivate(...)`) só manipula memória: registra o evento no agregado, nada é persistido ainda.
3. `employees.save(employee)` grava o agregado (JPA, dentro da mesma transação).
4. `employee.pullDomainEvents()` drena os eventos acumulados — **uma única vez**; uma segunda chamada no mesmo agregado devolveria lista vazia sem erro (achado P1 do baseline 4.3, documentado também no Javadoc de `AggregateRoot`).
5. Para cada evento, `eventPublisher.publish(event)` (implementação real: `OutboxDomainEventPublisher`) grava a linha `outbox_events` (`saveAndFlush`), ainda na mesma transação — sem `@Transactional` próprio (participa por propagação `REQUIRED` padrão) e sem `try/catch` ao redor da chamada.
6. Se tudo correu bem, o advisor comita ao final de `execute()`: agregado e linha(s) de outbox ficam persistidos juntos.
7. Se qualquer coisa a partir do passo 3 lançar uma exceção não verificada (ex.: falha ao gravar a outbox), ela propaga para fora de `execute()` sem ser mascarada; o advisor detecta a `RuntimeException` e faz rollback de **tudo** dentro da transação — o agregado não fica persistido sozinho.
8. O relay roda **fora** dessa transação, numa transação própria (`TransactionTemplate`), tempos depois: lê um lote de linhas `PENDING`, tenta publicar cada uma, e atualiza o estado — falhas de uma linha não impedem as demais do mesmo lote (cada falha é capturada e vira `UPDATE` de tentativa, não uma exceção que aborta o lote inteiro).

## 5. Arquivos criados e alterados

**Criados:**
- `application/src/main/java/.../shared/DomainEventPublisher.java`
- `infrastructure/src/main/java/.../outbox/{OutboxStatus,OutboxEventJpaEntity,SpringDataOutboxEventRepository,DomainEventEnvelopeMapper,OutboxDomainEventPublisher,MessagePublisher,LoggingMessagePublisher,OutboxRelay,OutboxRelayConfig}.java`
- `infrastructure/src/main/resources/db/migration/V4__create_outbox_events.sql`
- `infrastructure/src/test/java/.../outbox/DomainEventEnvelopeMapperTest.java`
- `application/src/test/java/.../employee/RecordingDomainEventPublisher.java`
- `app/src/test/java/.../integration/{EmployeeOutboxIT,OutboxAtomicityFailureIT}.java`
- `app/src/test/java/.../infrastructure/outbox/OutboxRelayIT.java`

**Alterados:**
- `application/src/main/java/.../employee/usecase/{CreateEmployee,DeactivateEmployee}.java` — integração real.
- `application/src/test/java/.../employee/{CreateEmployeeTest,DeactivateEmployeeTest}.java` — novo parâmetro de construtor + testes novos de publicação/propagação de falha; um teste existente (`aTransitionRegistersTheStatusChangedEventOnTheAggregate`) foi **corrigido**, não só estendido: ele chamava `pullDomainEvents()` de novo sobre o mesmo agregado depois do `execute()`, o que agora devolve lista vazia (o evento já foi drenado e publicado dentro do próprio `execute()`) — exatamente o achado P1 do baseline, agora manifestado como uma mudança de teste necessária, não hipotética.
- `app/src/main/java/.../config/UseCaseConfiguration.java` — novo parâmetro nos beans de `CreateEmployee`/`DeactivateEmployee`.
- `app/src/main/resources/application.yml` — bloco `people.outbox.relay` (desligado por padrão).
- `app/src/main/resources/application-docker.yml` — `people.outbox.relay.enabled=true`.
- `app/src/test/java/.../integration/AbstractPostgresIT.java` — de pacote-privado para `public` (necessário para o IT do relay, em outro pacote, estendê-la).
- `app/src/test/java/.../integration/EmployeeFixtures.java` — `clean()` passou a limpar também `outbox_events`.
- `infrastructure/pom.xml` — `jackson-databind` (compile), `junit-jupiter`/`assertj-core` (test).

**Não alterados**: as 8 skills, qualquer ADR, `V1`/`V2`/`V3`, a branch experimental `experiment/phase-4-3-outbox-baseline`.

## 6. Migration e estrutura da tabela

`V4__create_outbox_events.sql` (idêntica em estrutura ao schema documentado em `docs/spec.md §6.1`): `id uuid pk`, `seq bigint generated by default as identity` com `uk_outbox_events_seq`, `aggregate_type varchar(50)`, `aggregate_id uuid`, `event_type varchar(100)`, `schema_version int`, `payload text`, `occurred_at timestamptz`, `status varchar(10)`, `attempts int default 0`, `last_error varchar(500)`, `published_at timestamptz`; índices `(status, seq)` e `(status, published_at)`. `V1`–`V3` intocadas (confirmável por `git diff main -- infrastructure/src/main/resources/db/migration/V1__*.sql infrastructure/src/main/resources/db/migration/V2__*.sql infrastructure/src/main/resources/db/migration/V3__*.sql`, sem saída).

**Pendência real, não escondida**: o mapeamento de `seq` via `@Generated(event = EventType.INSERT)` foi escrito seguindo a API confirmada do Hibernate 7.4 (`javap` contra o `.jar` em `~/.m2`), mas o comportamento **de execução** (o Hibernate relê corretamente o valor após o INSERT, com PostgreSQL e com H2) não foi confirmado — nenhum teste rodou.

## 7. Como o relay funciona

`@Scheduled(fixedDelayString = "${people.outbox.relay.fixed-delay-ms:500}")`, condicional a `people.outbox.relay.enabled=true` (`@ConditionalOnProperty`, desligado por padrão — ver §9). A cada execução: abre uma transação própria (`TransactionTemplate`, não o marcador de caso de uso — ADR-0015 L7), seleciona até `batch-size` (padrão 50) linhas `PENDING` com `SELECT ... ORDER BY seq LIMIT :n FOR UPDATE SKIP LOCKED` via `JdbcClient` (não o repositório JPA — Spring Data JPA não expressa `SKIP LOCKED` de forma natural). Para cada linha: monta o envelope completo (Jackson, combinando as colunas + o `payload` já serializado), chama `MessagePublisher.publish(...)`; sucesso marca `PUBLISHED` + `published_at`; falha incrementa `attempts` e marca `FAILED` só ao atingir `max-attempts` (padrão 5) — uma linha com falha não aborta a transação nem bloqueia as demais do lote (a exceção é capturada por linha, não propagada).

## 8. Testes escritos e o que cada um valida

| Arquivo | O que valida |
|---|---|
| `DomainEventEnvelopeMapperTest` (unidade, `infrastructure`) | Forma do payload por tipo de evento; ausência de nome/e-mail; payload é JSON válido; tipo de evento desconhecido falha alto (não ignora em silêncio) |
| `CreateEmployeeTest` (unidade, fakes) | Publica o evento certo depois do save; falha na publicação **não é mascarada** (propaga); falha de domínio (e-mail duplicado) não deixa evento publicado a mais |
| `DeactivateEmployeeTest` (unidade, fakes) | Publica `EmployeeStatusChangedEvent` depois do save; idempotência não publica nada; falha na publicação não é mascarada |
| `EmployeeOutboxIT` (PostgreSQL real) | Migration V4 aplicada; criação grava 1 linha `PENDING` com payload sem PII; inativação grava a 2ª linha; inativação idempotente não grava nada novo; falha de domínio não deixa linha de outbox a mais |
| `OutboxAtomicityFailureIT` (PostgreSQL real, publisher substituído) | **O requisito central da fatia**: falha ao gravar a outbox derruba o agregado também (0 linhas nas duas tabelas) |
| `OutboxRelayIT` (PostgreSQL real) | Publica e marca `PUBLISHED`; falha incrementa `attempts` e mantém `PENDING`; esgotar `max-attempts` marca `FAILED`; uma linha com falha não bloqueia outra do mesmo lote |

**Nenhum destes testes foi executado.**

## 9. Decisões da Skill 8 efetivamente aplicadas

1. **Item 1** (captura única de `pullDomainEvents()`): seguido literalmente nos dois casos de uso.
2. **Item 2** (sem `@Transactional`/`try-catch` protetor no write-path): seguido; documentado no Javadoc de `OutboxDomainEventPublisher`.
3. **Item 3** (mapeador explícito, `instanceof`, sem registro/visitor com só 2 tipos): seguido em `DomainEventEnvelopeMapper`.
4. **Item 4** (declarar Jackson em `infrastructure` quando a fatia real chegasse): feito — `infrastructure/pom.xml`.
5. **Item 5** (sem PII por construção): mantido; testado explicitamente.
6. **Item 6** (`seq` precisa de decisão própria, não é a PK): resolvido com `@Generated`.
7. **Item 7** (decidir dependências de teste de `infrastructure`): decidido — ganhou `junit-jupiter`/`assertj-core`.

## 10. Decisão de segurança não prevista no pedido original: relay desligado por padrão

`application.yml` carrega sem perfil ativo em **todos os ITs existentes** que não fazem `@ActiveProfiles` (confirmado por leitura: só `LocalModeSmokeTest` ativa `local`). Se o relay estivesse ligado por padrão ali, todo IT de `Department`/`Position`/`Employee` já existente passaria a rodar um `@Scheduled` de fundo contra o mesmo container Postgres estático, sem eu poder confirmar por execução que isso não quebraria nada. Por isso: `people.outbox.relay.enabled=false` em `application.yml` (o que a maioria dos ITs carrega), `=true` só em `application-docker.yml` e nos testes do próprio relay (`@SpringBootTest(properties=...)`). **Não ativei em `application-local.yml`**: a sintaxe `FOR UPDATE SKIP LOCKED` em H2 não foi confirmada nesta rodada, e o próprio arquivo já diz "NÃO é evidência de concorrência, Outbox nem Kafka" — risco desnecessário sem poder testar.

## 11. Pendências e pontos que dependem de execução

| Item | Por que não foi confirmado |
|---|---|
| Compilação (todos os módulos) | Nenhum `javac`/Maven rodou |
| `@Generated(event=EventType.INSERT)` relendo `seq` corretamente | API confirmada por `javap`; comportamento de runtime não |
| `SELECT ... FOR UPDATE SKIP LOCKED` sintaticamente aceito pelo PostgreSQL via `JdbcClient` | Não executado |
| Todos os testes listados em §8 | Escritos, não rodados |
| ArchUnit (`DesignConventionsRulesTest`, `FrameworkIsolationRulesTest`, `LayerRulesTest`) sobre as classes novas | Não executado; por inspeção de pacotes/imports, parecem conformes |
| `scripts/check-migrations-immutable.sh` contra V4 (nova, não deveria acusar nada) | Não executado |
| Log de subida (`make local`/`make up`) sem aviso novo | Não executado |
| Gates G1–G3 (cobertura) | Não executado |

## 12. Confirmação explícita de execução

**Nenhum build, teste, ArchUnit, Docker, Compose ou smoke foi executado nesta rodada.** Toda a implementação foi verificada por leitura estática do código e, onde a API de uma biblioteca não poderia ser adivinhada com segurança, por inspeção do bytecode já presente em `~/.m2` via `javap` (não é execução do projeto, é leitura da assinatura pública de uma classe já compilada de terceiros).

## 13. Correção pós-`make test`: `ObjectMapper` ausente no contexto (Jackson 2 → Jackson 3)

`make test` (executado pelo autor, não por este agente) reportou, na subida do contexto Spring:

```
No qualifying bean of type 'com.fasterxml.jackson.databind.ObjectMapper' available
```

**Causa raiz** (confirmada por leitura do `.jar` em `~/.m2` via `unzip`/`javap`, não por execução):
a partir do Spring Boot 4, `org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration`
(Jackson 2) deixou de existir — o `spring-boot-autoconfigure-4.2.0.jar` não tem mais pacote
`jackson` nenhum. A autoconfiguração de Jackson migrou para o artefato próprio
`org.springframework.boot:spring-boot-jackson` (trazido por `spring-boot-starter-jackson`, que por
sua vez vem de `spring-boot-starter-webmvc`), e a classe correspondente,
`org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration`, só declara bean de
`tools.jackson.databind.json.JsonMapper` — a classe do **Jackson 3** (`tools.jackson.*`), gerenciada
pelo BOM `tools.jackson:jackson-bom:3.1.8` importado em `spring-boot-dependencies:4.2.0`. Não existe
mais, por padrão, nenhum bean de `com.fasterxml.jackson.databind.ObjectMapper` (Jackson 2) no
contexto. `OutboxDomainEventPublisher`, `DomainEventEnvelopeMapper` e `OutboxRelay` tinham sido
escritos contra a API Jackson 2 (`com.fasterxml.jackson.databind.ObjectMapper`,
`com.fasterxml.jackson.databind.node.ObjectNode`, `com.fasterxml.jackson.core.JsonProcessingException`),
e `infrastructure/pom.xml` declarava `com.fasterxml.jackson.core:jackson-databind` — essa dependência
só coloca o Jackson 2 no classpath, não cria o bean que o publisher pedia no construtor.

**Solução escolhida**: migrar as três classes e o teste unitário para a API Jackson 3
(`tools.jackson.databind.ObjectMapper`, `tools.jackson.databind.node.ObjectNode`,
`tools.jackson.core.JacksonException`), injetando o bean que a autoconfiguração oficial do Spring
Boot já cria — nenhum `@Bean` próprio foi adicionado, nenhuma instância manual dentro do publisher.
Como `JacksonException` (Jackson 3) já é `RuntimeException`, os `catch` deixaram de capturar uma
exceção checada, mas a mensagem de domínio (`IllegalStateException` com texto explicativo) foi
preservada sem mudança de contrato. `infrastructure/pom.xml` trocou a dependência para
`tools.jackson.core:jackson-databind` (mesmo padrão de versão gerenciada pelo BOM, sem `<version>`
explícita). O comentário no `pom.xml` e no construtor de `OutboxDomainEventPublisher` foi atualizado
para registrar o porquê.

**Por que essa opção, e não um `@Bean ObjectMapper` manual com Jackson 2**: manter dois mapeadores
JSON concorrentes no classpath (Jackson 2 só para o Outbox, Jackson 3 para o resto da aplicação via
Spring MVC) duplicaria uma responsabilidade que o Spring Boot já resolve oficialmente, e exigiria uma
classe de configuração nova em `infrastructure` só para instanciar manualmente o que a
autoconfiguração já fornece — na contramão do item 4 do pedido ("preferir a autoconfiguração oficial
… e não instanciar `ObjectMapper` manualmente"). A API pública usada pelo Outbox (`writeValueAsString`,
`readTree`, `createObjectNode`, `put`/`set` em `ObjectNode`) existe de forma equivalente em
Jackson 3 — confirmado por `javap` em cada classe antes da troca.

**Arquivos alterados nesta correção**:

- `infrastructure/src/main/java/.../outbox/DomainEventEnvelopeMapper.java`
- `infrastructure/src/main/java/.../outbox/OutboxDomainEventPublisher.java`
- `infrastructure/src/main/java/.../outbox/OutboxRelay.java`
- `infrastructure/src/test/java/.../outbox/DomainEventEnvelopeMapperTest.java`
- `infrastructure/pom.xml` (groupId do `jackson-databind`)

**O que esta correção não prova**: a mudança foi verificada por leitura do bytecode das classes
Jackson 3 já resolvidas em `~/.m2` (`javap`), não por compilação nem execução do projeto. O autor
deve reexecutar `make test`/`./mvnw -B clean verify` para confirmar que a subida do contexto e os
testes de `DomainEventEnvelopeMapperTest`, `EmployeeOutboxIT`, `OutboxAtomicityFailureIT` e
`OutboxRelayIT` passam com a dependência corrigida.

## 14. Correção pós-`make test`: binding de `Instant` em coluna `timestamp with time zone`

`make test` (executado pelo autor) baixou os erros de 4 para apenas os 4 restantes, todos no
`OutboxRelayIT`, com a mensagem do driver PostgreSQL:

```
PSQLException: Não pode inferir um tipo SQL a ser usado para uma instância de java.time.Instant.
```

**Causa confirmada**: `occurred_at` e `published_at` são `timestamp with time zone` em
`V4__create_outbox_events.sql` (lida diretamente, inalterada por esta correção). O `JdbcClient`
delega o binding de parâmetro ao driver via `PreparedStatement.setObject(...)`; o pgjdbc reconhece
`java.time.OffsetDateTime`/`java.sql.Timestamp` para esse tipo de coluna, mas não
`java.time.Instant` — não há conversão implícita. Duas ocorrências do mesmo padrão:

1. `OutboxRelayIT.insertPendingRow()` — `.param("occurredAt", Instant.now()...)` (fixture de teste).
2. `OutboxRelay.markPublished()` — `.param("now", Instant.now())` (produção; seria o próximo erro a
   aparecer assim que o primeiro teste conseguisse inserir a linha, já que o relay real chama este
   método). Encontrada ao varrer o repositório por `.param(` com `Instant` (restrição do pedido, item 4);
   nenhuma outra ocorrência do padrão nos demais `*IT.java`/`EmployeeFixtures.java`.

**Correção aplicada**: conversão explícita para `OffsetDateTime` em UTC nos dois pontos —
`instant.atOffset(ZoneOffset.UTC)` no teste, `OffsetDateTime.now(ZoneOffset.UTC)` no relay. Nenhuma
mudança na migration, no contrato do evento (`occurred_at` continua vindo de `event.occurredAt()`,
um `Instant`, só convertido no limite do binding JDBC) ou no comportamento do relay — é só o tipo
usado para o parâmetro de escrita. Nenhuma assertion foi enfraquecida ou removida.

**Arquivos alterados nesta correção**:

- `app/src/test/java/br/com/itau/people/infrastructure/outbox/OutboxRelayIT.java` (`insertPendingRow`)
- `infrastructure/src/main/java/br/com/itau/people/infrastructure/outbox/OutboxRelay.java` (`markPublished`)

**O que esta correção não prova**: não executei `make test` nem qualquer Maven/Docker depois da
mudança — o autor confirmará se os 4 testes do `OutboxRelayIT` passam agora.

## 15. Próximos passos para a Fase 4.5

1. Validação completa (autor): `./mvnw -B clean verify`, ArchUnit, `check-migrations-immutable.sh`, `make local`/`make up`/`make smoke`.
2. Confirmar em execução real: mapeamento de `seq`, `SKIP LOCKED`, todos os ITs listados em §8.
3. Substituir `LoggingMessagePublisher` por `KafkaMessagePublisher`/`InProcessMessagePublisher` reais (ADR-0007); Kafka no `docker-compose.yml`.
4. Implementar o consumidor (`RecordEmployeeHistory`, tabela `employee_events`), idempotência por `event_id UNIQUE` (ADR-0008), DLT.
5. Decidir se `application-local.yml` liga o relay (depende da confirmação de `SKIP LOCKED` em H2).
6. Revisão humana desta fatia.
