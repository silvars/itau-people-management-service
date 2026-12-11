# SPEC — People Management Service

> Status: **Consolidada v0.2 — aguardando revisão final** · Fase 1
> Pré-requisito: [prd.md](prd.md). Decisões: [adr/](adr/README.md). Rastreabilidade: [engineering/requirements-matrix.md](engineering/requirements-matrix.md).
> Versões de bibliotecas **validadas no [spike de 2026-12-08](engineering/spikes/boot-4.2-spike.md)** (Java 21 + Boot 4.2.0).

## 1. Escopo

Serviço backend (modular monolith) com:

- API REST para colaboradores, departamentos e cargos.
- Eventos de domínio `EmployeeCreatedEvent` e `EmployeeStatusChangedEvent` publicados via **Transactional Outbox**, com broker Kafka (padrão) e adaptador em processo **apenas para o perfil `local`**.
- Consumidores internos: log estruturado + histórico `employee_events`.

Fora de escopo: ver PRD §2.

## 2. Arquitetura

### 2.1 Visão de camadas e módulos Maven

```mermaid
flowchart LR
  subgraph app["app (Spring Boot, composição)"]
    direction LR
    subgraph interfaces["interfaces (REST)"]
    end
    subgraph infrastructure["infrastructure (JPA, Flyway, Outbox, Kafka)"]
    end
    subgraph application["application (casos de uso, portas)"]
    end
    subgraph domain["domain (puro Java)"]
    end
  end
  interfaces --> application
  infrastructure --> application
  infrastructure --> domain
  application --> domain
```

Regra única: **dependências apontam para dentro**. `domain` não depende de nada além do JDK. `interfaces` e `infrastructure` não se conhecem; só `app` os conhece e os compõe.

| Módulo Maven | Pode depender de | Não pode depender de | Conteúdo |
|---|---|---|---|
| `domain` | JDK | tudo mais (Spring, JPA, Jackson, Kafka, SLF4J) | Agregados, VOs, eventos de domínio, serviços de domínio, **portas de repositório** (interfaces) |
| `application` | `domain` (**nada de Spring/Jakarta**) | JPA, Kafka, web, Spring, `infrastructure`, `interfaces` | Casos de uso (marcadores `CommandUseCase`/`QueryUseCase`), comandos/views, `PageQuery`/`PageResult`, portas de saída não-repositório |
| `infrastructure` | `application`, `domain`, Spring Data JPA, Flyway, Kafka, Jackson | `interfaces` | Adaptadores de persistência, outbox, relay, publicadores, consumidores |
| `interfaces` | `application` | `domain` (direto), `infrastructure`, JPA | Controllers, DTOs, validação, mapeamento de erros, OpenAPI |
| `app` | todos | — | `@SpringBootApplication`, configuração/wiring, perfis, testes de arquitetura e de integração fim a fim, `Dockerfile` |

> Fronteira transacional: **sem Spring em `application`** — a transação é aplicada pela infraestrutura sobre os marcadores `CommandUseCase`/`QueryUseCase` ([ADR-0015](adr/0015-transaction-boundary-without-spring-in-application.md), validado no [spike §4](engineering/spikes/boot-4.2-spike.md)). Ver §5.4.

### 2.2 Módulos de negócio (modular monolith)

Dentro de cada camada, o código é separado por **módulo de negócio** (pacote):

| Módulo | Agregados | Depende de |
|---|---|---|
| `organization` | `Department`, `Position` | `shared` |
| `employee` | `Employee` | `organization` (somente IDs/VOs e portas de leitura), `shared` |
| `shared` | `DomainEvent`, `AggregateRoot`, utilitários de VO | — |

Regras (ArchUnit `slices`): sem ciclos; `organization` nunca importa `employee`.

Pacote base: `br.com.itau.people.<camada>.<módulo>` — ex.: `...domain.employee`, `...application.employee`, `...infrastructure.persistence.employee`, `...interfaces.rest.employee`.

### 2.3 Fluxo principal — `POST /employees`

```mermaid
sequenceDiagram
  autonumber
  participant C as Cliente
  participant API as interfaces.rest
  participant UC as application: CreateEmployee
  participant D as domain: Employee
  participant DB as PostgreSQL
  participant R as Outbox Relay
  participant K as Kafka (people.employee-events.v1)
  participant H as Consumidor (histórico + log)

  C->>API: POST /employees
  API->>UC: CreateEmployeeCommand
  UC->>D: Employee.hire(...) (valida invariantes)
  Note over UC,DB: Uma única transação
  UC->>DB: INSERT employees
  UC->>DB: INSERT outbox_events (PENDING)
  UC-->>API: EmployeeView
  API-->>C: 201
  loop a cada poll
    R->>DB: SELECT PENDING ... FOR UPDATE SKIP LOCKED
    R->>K: send(key=employeeId) + aguarda ack
    R->>DB: UPDATE status=PUBLISHED
  end
  K-->>H: EmployeeCreatedEvent
  H->>DB: INSERT employee_events (event_id UNIQUE)
  H->>H: log estruturado
```

Se o broker estiver indisponível, o evento **permanece `PENDING`** e é reentregue; nada se perde.

## 3. Estrutura do repositório

Ver [engineering/repository-structure.md](engineering/repository-structure.md).

## 4. Modelo de domínio

### 4.1 Linguagem ubíqua

| Termo | Significado |
|---|---|
| Colaborador (`Employee`) | Pessoa vinculada a um departamento e a um cargo. |
| Departamento (`Department`) | Unidade organizacional com centro de custo. |
| Cargo (`Position`) | Título + nível de senioridade. |
| Inativar | Mudar status de `ACTIVE` para `INACTIVE` (lógico). |

### 4.2 Agregados e invariantes

**`Employee` (raiz)** — `EmployeeId` (UUID), `PersonName`, `Email`, `DepartmentId`, `PositionId`, `EmployeeStatus {ACTIVE, INACTIVE}`, `createdAt: Instant`.

| Operação | Invariantes / efeitos |
|---|---|
| `Employee.hire(id, name, email, departmentId, positionId, now)` | Status `ACTIVE`; valida VOs; registra `EmployeeCreatedEvent`. |
| `deactivate(now)` | `ACTIVE → INACTIVE` registra `EmployeeStatusChangedEvent(previous=ACTIVE, current=INACTIVE)`; se já `INACTIVE`, **não altera nem registra** (RN-05). |
| `pullDomainEvents()` | Entrega e limpa eventos acumulados (padrão *collect-and-publish*). |

Nenhum *setter* público. `Employee` não conhece Spring, JPA, relógio do sistema nem UUID aleatório: recebe `now` e `id` por parâmetro (porta `Clock`/`IdGenerator` na camada `application`).

**`Department`** — `DepartmentId`, `DepartmentName` (2–100), `CostCenterCode` (`^[A-Z0-9]{4,12}$`).
**`Position`** — `PositionId`, `PositionTitle` (2–100), `SeniorityLevel {JUNIOR, PLENO, SENIOR}`.

**Value Objects**: `EmployeeId`, `DepartmentId`, `PositionId`, `PersonName`, `Email`, `DepartmentName`, `CostCenterCode`, `PositionTitle` — `record`s imutáveis com validação no construtor. IDs são UUID v4 gerados na aplicação (permite emitir evento antes do `INSERT` e evita dependência de sequência do banco).

Erros de domínio: `DomainException` (sem dependência de framework) com subclasses semânticas (ex.: `InvalidEmailException`). Inativar um colaborador já inativo não é erro: a operação é idempotente (RN-05).

### 4.3 Serviço de domínio

`EmployeeHiringService` — regra que **cruza agregados** e não pertence a nenhum deles: garantir que (a) `Department` existe, (b) `Position` existe, (c) e-mail não está em uso, e então chamar `Employee.hire`. Usa as portas `DepartmentRepository`, `PositionRepository`, `EmployeeRepository` (definidas em `domain`). A unicidade também é garantida por **constraint única no banco** (defesa em profundidade; violação concorrente é traduzida para o mesmo erro de domínio).

> Justificativa de existir (e de não criar outros): AGENT_EXECUTION §5 — serviço de domínio só quando a regra não pertence naturalmente a uma entidade.
>
> **Também é serviço de domínio** (revisão do baseline, ADR-0017): `DepartmentRegistrationService`, que verifica a unicidade de nome e de centro de custo — regra sobre a *coleção* de departamentos, não sobre um departamento. Segue o mesmo padrão do `EmployeeHiringService`.

### 4.4 Eventos de domínio

| Evento (domínio) | Disparado por | Campos |
|---|---|---|
| `EmployeeCreatedEvent` | `Employee.hire` | `eventId`, `occurredAt`, `employeeId`, `departmentId`, `positionId`, `status` |
| `EmployeeStatusChangedEvent` | `Employee.deactivate` | `eventId`, `occurredAt`, `employeeId`, `previousStatus`, `newStatus` |

Sem nome/e-mail (RN-11). O contrato **externo** (JSON) é definido na infraestrutura, desacoplado da classe de domínio (§7.2).

## 5. Camada de aplicação

### 5.1 Casos de uso

| Caso de uso | Entrada | Saída | Transação | Eventos |
|---|---|---|---|---|
| `CreateDepartment` | name, costCenterCode | `DepartmentView` | sim | — |
| `CreatePosition` | title, level | `PositionView` | sim | — |
| `CreateEmployee` | name, email, departmentId, positionId | `EmployeeView` | sim | `EmployeeCreatedEvent` → outbox |
| `DeactivateEmployee` | employeeId | — | sim | `EmployeeStatusChangedEvent` → outbox (se mudou) |
| `ListEmployees` | status?, page | `Page<EmployeeView>` | somente leitura | — |
| `SearchEmployeesByDepartment` | departmentName, page | `Page<EmployeeView>` | somente leitura | — |
| `RecordEmployeeHistory` | `RecordEmployeeHistoryCommand` (lido do envelope pelo adaptador de entrada) | `HistoryRecordResult` (`RECORDED` \| `DUPLICATE_IGNORED`) | sim | — (idempotente por `eventId`; rejeita tipo/`schemaVersion` desconhecidos com `UnsupportedEventException`) |
| *(C)* `ListDepartments`, `ListPositions` | page | `Page<…View>` | leitura | — |

Cada caso de uso é uma classe **Java pura** com um método público (`execute`) que implementa `CommandUseCase` ou `QueryUseCase` (§5.4). Comandos e views são `record`s da camada `application` (não vazam `domain` para `interfaces`); paginação usa `PageQuery`/`PageResult` próprios.

### 5.2 Portas

| Porta | Camada | Implementação |
|---|---|---|
| `EmployeeRepository`, `DepartmentRepository`, `PositionRepository` | `domain` | `infrastructure.persistence` (JPA) |
| `DomainEventPublisher` | `application` | `infrastructure.outbox.OutboxDomainEventPublisher` (INSERT na mesma tx) |
| `EmployeeQueries` (leitura/paginação/busca) | `application` | JPA (projeções) |
| `EmployeeHistoryRepository` | `application` | `infrastructure.persistence.employee.JdbcEmployeeHistoryRepository` (`INSERT … ON CONFLICT DO NOTHING` via `JdbcClient`; devolve se inseriu — **sem** lista de colunas no alvo: forma portável entre PostgreSQL e H2, §6.2) |
| `Clock`, `IdGenerator` | `application` | `java.time.Clock`, UUID v4 |

Portas **internas da infraestrutura** (não são vistas por `application`): `MessagePublisher` (relay → broker; `publish(OutboundMessage)`; distingue `BrokerUnavailableException` de recusa da mensagem — [ADR-0018](adr/0018-kafka-retry-dlt-and-broker-unavailability.md)) com adaptadores `KafkaMessagePublisher` e `InProcessMessagePublisher`, todos em `infrastructure.messaging`; os consumidores (`EmployeeEventsKafkaListener`, `InProcessEmployeeEventsListener` → `EmployeeEventConsumer`) chamam o caso de uso `RecordEmployeeHistory`. Fluxos e diagramas: [event-flow](architecture/event-flow.md).

### 5.3 Modelo de erro e responsabilidade por camada

Decisão e alternativas: [ADR-0017](adr/0017-error-translation-by-layer.md).

| Camada | Responsabilidade |
|---|---|
| **Domain** | **Identifica e lança** exceções de negócio (`DomainException` e subtipos; unicidade via serviço de domínio). Sem HTTP/Spring |
| **Application** | **Traduz** exceções de domínio para **erros estáveis** (`InvalidRequestException`, `ConflictException` + `ErrorCode`) em um tradutor por módulo (`OrganizationErrors`). Exceção de domínio sem mapeamento é devolvida como está |
| **Interfaces** | **Converte** erros da aplicação em respostas HTTP / Problem Details RFC 9457 (`ProblemCode`). **Não depende de `domain`** |
| *Inesperado* | HTTP **500** `INTERNAL_ERROR` genérico, sem detalhes internos (o detalhe só vai ao log) |

**Exemplo: departamento com nome duplicado → HTTP 409.** `POST /departments` com nome já existente (ignorando caixa/acentos): o `DepartmentRegistrationService` (domínio) lança `DepartmentNameAlreadyRegisteredException`; `CreateDepartment` (aplicação) a traduz para `ConflictException(DEPARTMENT_NAME_ALREADY_REGISTERED)` e a transação faz rollback; `ApiExceptionHandler` (interfaces) responde `409 application/problem+json` com `code=DEPARTMENT_NAME_ALREADY_REGISTERED`, `type=…/department-name-already-registered` e `instance=/departments`. Se a duplicidade só for detectada pelo banco (corrida), o adaptador JPA lança a mesma exceção de domínio e o fluxo é idêntico. Passo a passo e testes: ADR-0017.

Catálogo de códigos/status: §8.3.

### 5.4 Fronteira transacional

Decisão e alternativas: [ADR-0015](adr/0015-transaction-boundary-without-spring-in-application.md).

- Todo caso de uso (pacote `..application.<módulo>.usecase`) é uma **classe Java pura, não-`final`**, que implementa exatamente um marcador: `CommandUseCase` (transação de escrita) ou `QueryUseCase` (somente leitura). Sem anotações de Spring.
- A `infrastructure` (`TransactionalUseCaseConfig`) declara os casos de uso como `@Bean` e aplica dois *advisors* de transação por filtro de classe (proxy CGLIB).
- A gravação do agregado, a gravação no outbox (`DomainEventPublisher`) e o histórico do consumidor (`RecordEmployeeHistory`, também `CommandUseCase`) participam da **mesma** transação.
- Casos de uso **não** chamam outros casos de uso (a chamada interna não passa pelo proxy) — imposto por ArchUnit.
- Controllers e consumidores **não** abrem transação.

## 6. Persistência

JPA/Hibernate com **entidades de persistência separadas** das de domínio (mapeadores explícitos na `infrastructure`). Motivo: manter o domínio puro (ADR-0002) e evitar vazamento de anotações/proxy lazy. Custo aceito: código de mapeamento.

### 6.1 Esquema (Flyway, `resources/db/migration`)

```sql
-- V1__create_departments.sql   (✅ implementado na Fase 2)
departments(id uuid pk, name varchar(100) not null, name_key varchar(100) not null,
            cost_center_code varchar(12) not null, created_at timestamptz not null,
            constraint uk_departments_name_key unique (name_key),
            constraint uk_departments_cost_center_code unique (cost_center_code))

-- V2__create_positions.sql
positions  (id uuid pk, title varchar(100) not null, title_key varchar(100) not null,
            level varchar(10) not null, created_at timestamptz not null,
            unique (title_key, level))

-- V3__create_employees.sql
employees(id uuid pk, name varchar(120) not null, email varchar(254) not null unique,
          department_id uuid not null references departments(id),
          position_id uuid not null references positions(id),
          status varchar(10) not null, created_at timestamptz not null,
          version bigint not null)
index employees(department_id, status)

-- V4__create_outbox_events.sql
outbox_events(id uuid pk, seq bigint generated by default as identity unique,
              aggregate_type varchar(50) not null, aggregate_id uuid not null,
              event_type varchar(100) not null, schema_version int not null,
              payload text not null, occurred_at timestamptz not null,
              status varchar(10) not null, attempts int not null default 0,
              last_error varchar(500), published_at timestamptz)
index outbox_events(status, seq)
index outbox_events(status, published_at)   -- apoio à retenção (§7.6)

-- V5__create_employee_events.sql   (histórico, consumidor; ✅ implementado na 4.5, constraint uk_employee_events_event_id)
employee_events(id uuid pk, event_id uuid not null unique, employee_id uuid not null,
                event_type varchar(100) not null, schema_version int not null,
                payload text not null, occurred_at timestamptz not null, recorded_at timestamptz not null)
index employee_events(employee_id, occurred_at)

-- V6__add_correlation_id_to_outbox_events.sql   (fatia 4.6, ADR-0019)
alter table outbox_events add column correlation_id varchar(64)   -- nulo: linhas antigas e eventos fora de requisição HTTP
```

**Ajustes feitos na Fase 2 (observados no baseline, ver [baseline findings](ai-sessions/baseline-findings.md))**: (i) uma migration por tabela, criada **quando a tabela passa a ser usada** (V1 só `departments`; `positions` desloca para V2 e a numeração seguinte avança), porque migrations são imutáveis; (ii) colunas de instante são `timestamp with time zone`, o mapeamento que o Hibernate 7 espera para `Instant` com `ddl-auto=validate` e que o H2 também aceita; (iii) as constraints UNIQUE têm nome explícito (`uk_<tabela>_<coluna>`), pois o adaptador traduz a violação pelo nome.

`*_key` = valor normalizado (minúsculas/sem acentos) para unicidade *case-insensitive* portável entre PostgreSQL e H2.

### 6.2 Regras de migration

1. Versionadas e **imutáveis** após merge em `main` (CI falha se arquivo existente for alterado).
2. Somente *forward*; correção = nova migration.
3. SQL no **subconjunto portável** PostgreSQL/H2 (sem `jsonb`, `serial`, extensões); `payload` é `text` contendo JSON. **Caso concreto (fatia 4.5):** `ON CONFLICT DO NOTHING` é portável; `ON CONFLICT (coluna) DO NOTHING` (com lista de colunas no alvo) **não é** — o H2 só reconhece a forma sem alvo. Ver [ADR-0005](adr/0005-database-and-migrations.md), [ADR-0018 item 12](adr/0018-kafka-retry-dlt-and-broker-unavailability.md).
4. Hibernate `ddl-auto=validate` em todos os perfis; schema só nasce via Flyway.
5. Dados de exemplo ficam em `db/seed` e só são carregados nos perfis `local`/`docker` (RF-12).

## 7. Mensageria

### 7.1 Visão

1. **Escrita**: `OutboxDomainEventPublisher` serializa o envelope e faz `INSERT` em `outbox_events` **na mesma transação** do caso de uso.
2. **Relay** (`@Scheduled`, `fixedDelay` configurável, padrão 500 ms): em transação, `SELECT … WHERE status='PENDING' ORDER BY seq LIMIT :batch FOR UPDATE SKIP LOCKED`; para cada linha chama `MessagePublisher.publish` e aguarda *ack*; marca `PUBLISHED` + `published_at`. Falha da mensagem → `attempts++`, `last_error`; após `max-attempts` → `FAILED` (métrica + alerta) sem bloquear os demais. **Broker indisponível** (`BrokerUnavailableException`) → a linha permanece `PENDING`, `last_error` é gravado, `attempts` **não** muda e o lote é interrompido (ADR-0018).
3. **Consumo**: adaptador (Kafka listener ou `@Async` `@EventListener`) → `EmployeeEventConsumer` → `RecordEmployeeHistory` → `INSERT … ON CONFLICT DO NOTHING` em `employee_events`; 0 linhas inseridas = duplicata ignorada (log `event.duplicate_ignored`). O *ack* ao Kafka só ocorre depois do *commit*.

Garantia: **at-least-once** + consumidor idempotente ⇒ efeito *exactly-once* no histórico.

### 7.2 Contrato do evento (envelope JSON, `schemaVersion = 1`)

```json
{
  "eventId": "7b0f3c1e-5e0a-4f0e-9a43-0b7e9d0c1a11",
  "eventType": "EmployeeCreatedEvent",
  "schemaVersion": 1,
  "occurredAt": "2026-12-08T22:10:00Z",
  "aggregateType": "Employee",
  "aggregateId": "d2a1b0f4-0f0f-4a60-8e0b-6a3d9b1c2e33",
  "payload": {
    "employeeId": "d2a1b0f4-0f0f-4a60-8e0b-6a3d9b1c2e33",
    "departmentId": "…", "positionId": "…", "status": "ACTIVE"
  }
}
```

`EmployeeStatusChangedEvent.payload`: `{ "employeeId", "previousStatus", "newStatus" }`.

Evolução: campos novos **opcionais** mantêm a versão; mudança incompatível → `schemaVersion` novo + tópico/tipo novo; consumidor ignora campos desconhecidos.

### 7.3 Kafka

| Item | Valor |
|---|---|
| Tópico | `people.employee-events.v1` (3 partições, `retention.ms=604800000`; declarado pela API na subida, `NewTopic`) |
| DLT | `people.employee-events.v1.dlt` — destino **declarado explicitamente** (o padrão do Spring Kafka 4.x é `-dlt`, achado do spike); nome fixado em teste (`KafkaMessagingPropertiesTest`); mesma partição da mensagem original; retenção 30 dias (proposta) |
| Chave | `employeeId` (ordem por colaborador) |
| Headers | `event-id`, `event-type`, `schema-version` e `correlation-id` (este só quando o evento nasceu de uma requisição HTTP; ADR-0019, o envelope **não** o carrega); no DLT, também `kafka_dlt-*` (origem e exceção) |
| Producer | `acks=all`, `enable.idempotence=true` (verificado no spike); `max.block.ms=5s`, `request.timeout.ms=5s`, `delivery.timeout.ms=10s`; o relay espera o *ack* até 15 s |
| Consumer | grupo `people-history`, *manual ack* imediato após `RecordEmployeeHistory`, `DefaultErrorHandler` com *backoff* exponencial bloqueante (4 retries, 1 s × 2, teto 15 s), erros não recuperáveis direto ao DLT, `commitRecovered` ([ADR-0018](adr/0018-kafka-retry-dlt-and-broker-unavailability.md)) |
| Perfil | `kafka` (ativado pelo grupo do perfil `docker` e nos testes de correção); o adaptador em processo só existe para o perfil `local` (grupo `local` ⇒ `inprocess`) |

### 7.4 Perfis de mensageria

| Perfil | `MessagePublisher` | Consumidor | Uso |
|---|---|---|---|
| `kafka` | `KafkaMessagePublisher` | `@KafkaListener` | Padrão (`docker`), testes de correção |
| `inprocess` | `InProcessMessagePublisher` → `ApplicationEventPublisher` | `@Async @EventListener` | **Somente `local`** (demonstração sem Docker, instância única) |

Ambos usam o **mesmo** outbox e o **mesmo** caso de uso de consumo — só o transporte muda. **Regra (ajuste D-02)**: o adaptador em processo **não substitui** testes reais de Kafka, Outbox, falhas ou idempotência; ele tem testes próprios, que não contam como evidência desses requisitos.

### 7.5 Modos de falha

Todos os testes abaixo executam contra **PostgreSQL e Kafka reais** (Testcontainers).

| Falha | Comportamento esperado | Teste |
|---|---|---|
| Rollback do caso de uso | Nenhuma linha em `outbox_events` | IT de atomicidade |
| Broker fora do ar | Eventos `PENDING`, **sem consumir tentativas**; o relay tenta de novo quando o broker volta | `OutboxToKafkaFlowIT`, `KafkaMessagePublisherIT`, `OutboxRelayIT` |
| Crash após publicar, antes de marcar `PUBLISHED` | Reenvio → consumidor ignora duplicata | `OutboxToKafkaFlowIT` (idempotência), `EmployeeEventsConsumerIT` |
| Mensagem inválida | DLT; não bloqueia partição | `EmployeeEventsConsumerIT` |
| Duas instâncias do relay | `SKIP LOCKED` evita processamento duplo simultâneo (**provado em PostgreSQL; H2 diverge**, [spike §3.1](engineering/spikes/boot-4.2-spike.md)) | IT concorrência |
| Falha de mensagem (não broker) num agregado com mais de uma linha pendente no lote | As linhas seguintes do **mesmo** agregado ficam para o próximo ciclo; outros agregados seguem normalmente (Fase 5.2, gap M1 — [ADR-0020](adr/0020-phase-5-quality-hardening-fixes.md)) | `OutboxRelayIT` |

Limitação documentada: com mais de uma instância, a ordem global não é garantida; a ordem por `employeeId` é garantida pela chave de partição **desde que** o relay publique em ordem de `seq` (single-flight por lote) **e** não ultrapasse, no mesmo lote, uma linha do mesmo agregado que já falhou. **Com mais de uma instância do relay a ordem por `employeeId` também não é garantida** (um evento posterior pode ser publicado enquanto o anterior está em voo em outra instância; provado por `OutboxRelayOrderingIT`, alternativas em [outbox-kafka-review §6.1](evidence/phase-5-6/outbox-kafka-review.md)).

### 7.6 Retenção de dados

| Dado | Política | Configuração | Por quê |
|---|---|---|---|
| `outbox_events` com `status = PUBLISHED` | **Removidos após 7 dias** da publicação, por job agendado (`@Scheduled`, a cada hora) em **lotes** (padrão 500) até esgotar | `people.outbox.retention.published-days=7`, `…batch-size=500`, `…cron` | A tabela é transitória; o histórico durável é `employee_events` e o replay vem do Kafka, não do outbox |
| `outbox_events` com `PENDING` | **Nunca** removidos automaticamente | — | Ainda não entregues |
| `outbox_events` com `FAILED` | **Nunca** removidos automaticamente; métrica `outbox.failed` > 0 exige ação humana | — | Perda silenciosa seria pior que acúmulo |
| `employee_events` | **Sem expurgo automático**; apenas identificadores e dados de transição (RN-11) | — | Histórico/auditoria; qualquer prazo é decisão de negócio/jurídica, fora do escopo — extensão via ADR (arquivamento/particionamento) |
| Tópico Kafka `people.employee-events.v1` | Retenção **7 dias** (explícita na criação do tópico) | `retention.ms=604800000` | Janela de reprocessamento e de recuperação de consumidor |

**Implementado** em `OutboxRetentionJob` (Fase 5.6; a subconsulta acrescenta `FOR UPDATE SKIP LOCKED` e usa `limit`, equivalente ao `fetch first`; `people.outbox.retention.enabled` liga o job, desligado por padrão e ligado no perfil `docker`). SQL do job (idempotente e seguro com várias instâncias; **validado em PostgreSQL 17** no spike, `RetentionSqlTest`: lotes de 3 removem 3, 2 e 0 e preservam `PENDING`, `FAILED` e `PUBLISHED` recentes):

```sql
delete from outbox_events where id in (
  select id from outbox_events
  where status = 'PUBLISHED' and published_at < :cutoff
  order by published_at fetch first :batch rows only)
```

Índice de apoio `outbox_events(status, published_at)`. A remoção de `PUBLISHED` **não** afeta a idempotência: ela é garantida por `employee_events.event_id UNIQUE` (ADR-0008).

## 8. API REST

### 8.1 Endpoints (v1)

| Método | Caminho | Sucesso | Erros |
|---|---|---|---|
| `POST` | `/departments` | 201 `DepartmentResponse` | 400, 409, 415 |
| `POST` | `/positions` | 201 `PositionResponse` | 400, 409, 415 |
| `POST` | `/employees` | 201 `EmployeeResponse` | 400, 409 (e-mail), 415, 422 (departamento/cargo inexistente) |
| `GET` | `/employees?status=&page=&size=` | 200 `PageResponse<EmployeeResponse>` | 400 |
| `GET` | `/employees/search?department=RH&page=&size=` | 200 `PageResponse<EmployeeResponse>` (vazia se o departamento não existe) | 400 (`department` ausente/em branco) |
| `DELETE` | `/employees/{id}` | 204 — inativação lógica; idempotente se já inativo | 400 (UUID inválido), **404 (colaborador inexistente)** |
| *(C)* `GET` | `/departments`, `/positions` | 200 página | — |

Paginação: `page` (0-based, padrão 0), `size` (padrão 20, máx. 100); ordenação estável por `createdAt, id`.

Exemplo:

```http
POST /employees
Content-Type: application/json

{ "name": "Ana Souza (sintético)", "email": "ana.souza@example.test",
  "departmentId": "…", "positionId": "…" }
```

### 8.2 Versionamento

Versionamento **nativo do Spring Framework 7 por cabeçalho `API-Version`**, versão padrão `1`, **mantendo os caminhos literais do desafio** (`/employees`, `/departments`, `/positions`). Formato aceito: **somente o inteiro maior** (`1`, `2`, …) — política em [ADR-0019](adr/0019-api-governance-and-operational-observability.md):

| Requisição | Resultado |
|---|---|
| Sem `API-Version` | v1 (padrão) |
| `API-Version: 1` | v1 |
| `API-Version: 2` (formato válido, não suportada) | **400** `UNSUPPORTED_API_VERSION` |
| `v1`, `01`, `-1`, `1.0`, vazio, texto | **400** `UNSUPPORTED_API_VERSION` (o parser padrão do Spring os aceitaria como v1) |

O corpo do 400 traz `supportedVersions` (lista vinda da configuração) e nunca ecoa o valor enviado.

Configuração: `spring.mvc.apiversion.use.header=API-Version`, `.default=1`, `.supported=1` (única fonte das versões suportadas); parser estrito `MajorApiVersionParser`; mapeamentos `@XxxMapping(path=…, version=ApiVersions.V1)`. **Não** habilitar `spring.mvc.problemdetails.enabled`. springdoc 3.2.1 gera os caminhos literais. **Introduzir a v2** (procedimento completo na ADR-0019): acrescentar `2` a `supported`; passar para `"1+"` os mapeamentos que não mudam; mapear com `version="2"` os que mudam; manter os testes de compatibilidade da v1.

### 8.3 Erros (RFC 9457)

```json
{ "type": "https://people-management.example/problems/employee-email-already-registered",
  "title": "E-mail já cadastrado", "status": 409,
  "detail": "Já existe colaborador com este e-mail.",
  "instance": "/employees",
  "code": "EMPLOYEE_EMAIL_ALREADY_REGISTERED",
  "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c" }
```

**Formato de `type`** ([ADR-0009](adr/0009-rest-api-contract-and-versioning.md)): `<people.api.problem-type-base-uri>/<slug>`, base padrão `https://people-management.example/problems/` (não resolvível por desenho), `slug` = `code` em minúsculas com hífens; o slug é contrato e imutável; `title` fixo por tipo; `instance` = caminho; nenhuma resposta de erro produzida pelo advice sai com `about:blank`. Documentação de cada tipo: `docs/api/problems.md` (Fase 4; **ainda não criado**). **`correlationId`** (fatia 4.6) está em **toda** resposta de erro e é igual ao cabeçalho `X-Correlation-ID` da resposta (§10).

O `detail` **nunca** ecoa o e-mail enviado (RN-11). Erros de validação listam `errors[{field, message}]`.

**Regra de status** (ADR-0009): `404` = o recurso do *caminho* não existe · `422` = uma *referência dentro do corpo* não existe · `409` = conflito de unicidade · `400` = requisição inválida (corpo, parâmetro ou versão).

**Catálogo de erros** (fonte única; `code` é estável e faz parte do contrato):

| HTTP | `code` | Quando |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Corpo viola regra (nome em branco/fora de 2–120, e-mail inválido, `costCenterCode` fora do padrão, `level` inválido, campo obrigatório ausente); inclui `errors[]` |
| 400 | `MALFORMED_REQUEST` | JSON malformado ou tipo incompatível |
| 400 | `INVALID_PARAMETER` | `id` não-UUID; `page`/`size` fora do intervalo; `status` desconhecido; `department` ausente ou em branco em `/employees/search` |
| 400 | `UNSUPPORTED_API_VERSION` | `API-Version` não suportada; corpo inclui `supportedVersions`; `detail` não ecoa o valor enviado (validado no spike) |
| 404 | `EMPLOYEE_NOT_FOUND` | `DELETE /employees/{id}` com colaborador inexistente |
| 404 | `RESOURCE_NOT_FOUND` | Rota inexistente |
| 405 | `METHOD_NOT_ALLOWED` | Método não suportado na rota |
| 409 | `EMPLOYEE_EMAIL_ALREADY_REGISTERED` | E-mail já usado (RN-01), inclusive por colaborador inativo |
| 409 | `DEPARTMENT_NAME_ALREADY_REGISTERED` | Nome de departamento duplicado (RN-06) |
| 409 | `DEPARTMENT_COST_CENTER_ALREADY_REGISTERED` | `costCenterCode` duplicado (RN-06) |
| 409 | `POSITION_ALREADY_REGISTERED` | Par (`title`, `level`) duplicado (RN-07) |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | `Content-Type` diferente de `application/json` |
| 406 | `NOT_ACCEPTABLE` | `Accept` sem nenhum tipo de mídia que a API produza (Fase 5.2, gap B1) |
| 413 | `PAYLOAD_TOO_LARGE` | Corpo da requisição acima de 1 MiB (Fase 5.2, gap B2) |
| 422 | `DEPARTMENT_NOT_FOUND` | `departmentId` do corpo não existe (RN-03) |
| 422 | `POSITION_NOT_FOUND` | `positionId` do corpo não existe (RN-03) |
| 500 | `INTERNAL_ERROR` | Falha inesperada; sem *stack trace* nem PII, com `correlationId` |

Casos sem erro: `DELETE` de colaborador **já inativo** → `204` sem novo evento (RN-05); busca por departamento inexistente → `200` com página vazia (RN-10). Concorrência: violação de UNIQUE no banco é traduzida para o mesmo `409` correspondente; duas inativações simultâneas do mesmo colaborador também terminam as duas em `204` (Fase 5.2, gap A2, decisão D1 — [ADR-0020](adr/0020-phase-5-quality-hardening-fixes.md)).

### 8.4 OpenAPI

springdoc gera `/v3/api-docs` e Swagger UI em `/swagger-ui.html`. Cada endpoint é documentado por anotações nos controllers e DTOs de `interfaces` (tags `Departments`, `Positions`, `Employees`; parâmetros; respostas com `application/problem+json` e exemplos); os cabeçalhos `API-Version` (documentado pelo próprio springdoc; `OpenApiConfiguration` acrescenta a descrição da política) e `X-Correlation-ID` (requisição e resposta) e a resposta 500 são garantidos em toda operação por `OpenApiConfiguration`. O esquema de erro documentado é `ProblemResponse`.

**Teste de contrato (fatia 4.6)**: `OpenApiContractIT` verifica a **estrutura** do documento gerado (somente os endpoints existentes, códigos de resposta, cabeçalhos, esquemas comparados por reflexão com os `record`s reais, exemplos de erro válidos) e `ApiErrorContractIT` verifica que os erros reais emitidos cabem no esquema documentado. O snapshot `docs/api/openapi.json` versionado (ADR-0009, item 6) foi **gerado em 2026-12-10** (procedimento e resultado: [observability §7](architecture/observability.md#7-gerando-o-snapshot-docsapiopenapijson)); o teste que o compara por *diff* a cada execução **ainda não existe**.

## 9. Configuração e perfis

| Perfil | Banco | Mensageria | Uso |
|---|---|---|---|
| *(default)* / `docker` | PostgreSQL | Kafka | Padrão; `docker compose`; produção-like |
| `local` | H2 em memória (modo PostgreSQL) | in-process | **Somente demonstração/desenvolvimento simplificado, instância única, sem Docker** |
| testes de integração e de correção | PostgreSQL + Kafka (Testcontainers) | Kafka real | Provas de persistência, outbox, falhas, idempotência |

H2 e mensageria em processo **nunca** são usados como evidência de correção (ADR-0005/0007/0016).

**Perfis e arquivos**: `application.yml` (padrão, PostgreSQL por `DB_URL`/`DB_USER`/`DB_PASSWORD`), `application-local.yml` (H2, seed) e `application-docker.yml` (seed, logs JSON ECS). O seed é `db/seed/R__*.sql` (repetível, idempotente, sintético), incluído por `spring.flyway.locations` apenas em `local` e `docker` (RF-12). `GET /actuator/info` expõe `people.mode`; o perfil `local` registra um `WARN` na subida informando o que **não** prova.

### 9.1 Execução local (critérios EXE-01…EXE-12, [PRD §7A](prd.md#7a-critérios-de-aceite-de-execução-local-bloqueantes))

| Modo | Comando | O que sobe |
|---|---|---|
| A. Local | `make local` | API (Java 21) com H2 em memória, seed, Swagger |
| B. Completo | `make up` (`docker compose up -d --build --wait`) | API + PostgreSQL + Kafka (KRaft), com healthchecks e `depends_on: service_healthy`; tópicos declarados pela API na subida (fatia 4.5) |

Swagger: `/swagger-ui.html` e `/v3/api-docs`. Smoke: `scripts/smoke.sh`. Clone novo: `scripts/verify-clean-start.sh` ([ADR-0016](adr/0016-execution-modes-local-and-compose.md)).

Configuração por variáveis de ambiente (`SPRING_DATASOURCE_URL`, …); **nenhuma credencial real** versionada (valores de exemplo do compose são sintéticos).

## 10. Observabilidade

Decisões e justificativas: [ADR-0014](adr/0014-observability.md) e [ADR-0019](adr/0019-api-governance-and-operational-observability.md); guia operacional: [observability](architecture/observability.md).

- **Actuator** (expõe só `health` e `info`): `/actuator/health/liveness` (só `livenessState`), `/actuator/health/readiness` (`readinessState` + `db`; 503 sem banco) e `/actuator/health` (agregado, com `db` e, no perfil `kafka`, `kafka`; componentes visíveis, detalhes ocultos). O Kafka **não** entra na liveness nem na readiness: com o Outbox a API segue gravando sem o broker. `metrics` e `prometheus` **não** foram implementados na 4.6.
- **Correlação**: `X-Correlation-ID` (válido: `[A-Za-z0-9._:-]{1,64}`, reaproveitado; ausente ou inválido: UUID gerado) → MDC `correlationId` → resposta (cabeçalho e `correlationId` do erro) → `outbox_events.correlation_id` → header Kafka `correlation-id` → MDC do consumidor. Não é o `eventId`. O envelope do evento não muda.
- **Logs**: JSON ECS no perfil `docker` (`@timestamp`, `log.level`, `log.logger`, `service.name`, `service.environment`, `correlationId`, `message`); texto com `[correlationId]` nos demais. Eventos: `usecase.completed`/`usecase.rejected` (fronteira dos casos de uso), `outbox.relay.published`, `event.recorded`, `event.duplicate_ignored`, `event.consume_failed`, `event.dead_lettered`, `event.dead_letter_failed` (ERROR, quando a publicação no DLT falha; fixado por `EmployeeEventsRetryLoggerTest`, GT-2). Só identificadores, nunca PII (RN-11).
- **Planejado, fora da 4.6** (planejamento registrado em [execution-plan §Fase 7 (backlog)](engineering/execution-plan.md#fase-7-backlog--métricas-micrometer-e-tracing-distribuído), nada implementado): métricas Micrometer de **API** (`http.server.requests` por rota/versão, contador de versão rejeitada), **Kafka** (publicação/consumo por resultado, lag do consumidor) e **Outbox** (`outbox.pending` gauge, `outbox.published`/`outbox.failed` counters, `outbox.purged` da retenção §7.6, `history.duplicate_ignored`); `eventId`/`eventType`/`employeeId` no MDC e tracing distribuído.

## 11. Estratégia de testes

| Nível | O quê | Ferramentas | Camada |
|---|---|---|---|
| Unitário de domínio | Invariantes, VOs, eventos, serviço de domínio | JUnit, AssertJ | `domain` |
| Unitário de aplicação | Casos de uso com **fakes em memória** (não mocks de tudo) | JUnit, AssertJ | `application` |
| Arquitetura | Camadas, ciclos, proibições, regras de caso de uso (ADR-0015) | ArchUnit | `app` |
| Integração de persistência | Mapeamento, constraints, migrations em banco vazio | Testcontainers PostgreSQL | `infrastructure` |
| Integração de eventos (**real**) | Atomicidade, relay, Kafka, falhas, idempotência, DLT, concorrência | Testcontainers PostgreSQL + Kafka | `infrastructure`/`app` |
| Adaptador em processo | Entrega e consumo no perfil `local` (não conta como evidência de MSG-03/06/08) | JUnit | `infrastructure` |
| Contrato HTTP | Status, corpo, códigos de erro (§8.3), versionamento, OpenAPI | MockMvc/`RestTestClient` | `interfaces`/`app` |
| Mutação (domínio) | Qualidade dos testes, não só cobertura; limiar **bloqueante** de 90% (`mutationThreshold`) no job `mutation` do CI desde a Fase 5.4 (era "não bloqueante até a Fase 5") | PIT | `domain` |
| Smoke | `docker compose up` + fluxo ponta a ponta; smoke do perfil `local` (H2) | script | `app` |

Cobertura (JaCoCo), com escopo e gates separados ([ADR-0010](adr/0010-testing-strategy-and-coverage.md)): **G1** `domain` ≥90% linhas/≥80% ramos e **G2** `application` ≥90%/≥80%, medidos só por testes unitários do próprio módulo; **G3** agregado ≥80% linhas (requisito do desafio). Exclusões em lista fechada na ADR; nenhuma em `domain`/`application`. Fase 2 mede; gates bloqueiam a partir do fim da Fase 3.

## 12. Salvaguardas

Resumo em [engineering/safeguards-strategy.md](engineering/safeguards-strategy.md); decisão em [ADR-0012](adr/0012-automated-safeguards.md).

## 13. Build, Docker, CI

- Comandos canônicos: `make test` (= `./mvnw verify`), `make test-fast`, `make local`, `make up`/`make down`, `make smoke` (wrappers dos comandos reais listados no README).
- `Dockerfile` multi-stage (JDK 21 → JRE 21, usuário não-root, camadas do Spring Boot).
- `docker-compose.yml`: `postgres` e `app` com *healthchecks* e `depends_on: service_healthy` (✅ Fase 2b); `kafka` (KRaft, 1 nó, healthcheck, tópico criado) entra na fatia 4.5.
- GitHub Actions (estado real em `.github/workflows/`, 2026-12-10): `ci.yml` com `build-test` (verify + JaCoCo G1–G3), `quality` (Spotless, migration-immutability, ShellCheck, kit-lint), `mutation` (PIT só no `domain`, `mutationThreshold=90`, **bloqueante**), `clean-start` (`scripts/verify-clean-start.sh`, modo local + Compose, EXE-09) e `security` (Gitleaks, Trivy FS e imagem); `dependency-review.yml` (só em PR). *(Texto de v0.2, histórico: previa job `docker` e Gitleaks em `quality`; não existem assim — o build da imagem e o smoke ocorrem em `security` e `clean-start`.)* **Checks obrigatórios para merge *(atualizado em 2026-12-11)*:** o ruleset `main-protect` exige `build-test`, `quality`, `clean-start`, `mutation` e `security` (`dependency-review` não); bloqueio efetivo **não demonstrado** — [ci-blocking-evidence §6](evidence/phase-5-6/ci-blocking-evidence.md). *(Texto de 2026-12-10, histórico: "NÃO configurados; a `main` não tem branch protection nem ruleset".)*

## 14. Rastreabilidade

Matriz completa em [engineering/requirements-matrix.md](engineering/requirements-matrix.md). Ao final do projeto ela é convertida em matriz *Requisito → Artefato → Evidência → Status*.

## 15. Questões em aberto

Decisões D-01…D-13 **aprovadas** (com os ajustes incorporados) em [engineering/phase-0-report.md](engineering/phase-0-report.md) §5. Os três pontos que estavam abertos foram **resolvidos** (2026-12-08):

| Ponto | Resolução | Onde |
|---|---|---|
| Status/formato de `UNSUPPORTED_API_VERSION` | HTTP **400**, `code` `UNSUPPORTED_API_VERSION`, `supportedVersions`, sem eco do valor; validado no spike | §8.3, [ADR-0009](adr/0009-rest-api-contract-and-versioning.md) |
| Formato do campo `type` | URI absoluta `<base>/<slug>`, base configurável (padrão não resolvível), slug = `code` em kebab-case, imutável | §8.3, ADR-0009 |
| Retenção das tabelas | `outbox_events`: remover `PUBLISHED` com mais de **7 dias**, em lotes; `PENDING`/`FAILED` nunca removidos automaticamente. `employee_events`: **sem expurgo automático** (histórico auditável, sem PII). Tópico Kafka: 7 dias | §7.6, [ADR-0006](adr/0006-transactional-outbox.md), [ADR-0008](adr/0008-idempotent-consumers-and-history.md) |

Remanescente (não bloqueia a Fase 2): nenhuma.
