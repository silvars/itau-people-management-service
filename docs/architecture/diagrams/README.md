# Diagramas (Fase 5.6, C-01 e C-02)

Fontes versionadas em Mermaid (o GitHub renderiza `.mmd`):

| Diagrama | Arquivo | Representa |
|---|---|---|
| Sequência | [sequence-flow.mmd](sequence-flow.mmd) | HTTP → controller → caso de uso → domínio/portas → Outbox (mesma transação) → relay → Kafka → consumidor → `employee_events`, com retry/DLT |
| Arquitetura | [module-dependencies.mmd](module-dependencies.mmd) | Módulos Maven, camadas hexagonais, portas/adaptadores, direção das dependências e regras impostas |

Complementam (não substituem) os diagramas de comportamento detalhado de [event-flow.md](../event-flow.md).

## Fontes no código (para conferir cada seta)

| Elemento | Fonte |
|---|---|
| Módulos e dependências | `pom.xml` (raiz, `<modules>`) e `*/pom.xml`: `domain` sem dependência de módulo; `application` → `domain`; `infrastructure` → `application`, `domain`; `interfaces` → `application` (não depende de `domain`); `app` → todos |
| Regras de dependência | `app/src/test/java/br/com/itau/people/architecture/`: `LayerRulesTest` (`layersOnlyDependInward`, `interfacesDoNotDependOnDomain`, `interfacesDoNotDependOnInfrastructure`, `infrastructureDoesNotDependOnInterfaces`), `FrameworkIsolationRulesTest`, `DesignConventionsRulesTest`, `ModuleIsolationRulesTest` (e `ModuleIsolationRuleProofTest`, que prova a regra de módulos contra um *fixture*, GT-3) |
| Controller → caso de uso | `EmployeeController` (`POST /employees`, `DELETE /employees/{id}`) |
| Transação e Outbox | `CreateEmployee.execute` (`save` → `pullDomainEvents()` → `DomainEventPublisher.publish`), `DeactivateEmployee.execute`, `OutboxDomainEventPublisher`, `TransactionalUseCaseConfig` |
| Relay | `OutboxRelay` (`@Scheduled`, `SELECT … FOR UPDATE SKIP LOCKED`, `attempts`, `PUBLISHED`/`FAILED`, `BrokerUnavailableException`) |
| Kafka e consumidor | `KafkaMessagePublisher`, `EmployeeEventsKafkaListener`, `EmployeeEventConsumer`, `KafkaMessagingConfiguration` (`DefaultErrorHandler`, DLT) |
| Histórico / idempotência | `RecordEmployeeHistory`, `JdbcEmployeeHistoryRepository` (`ON CONFLICT DO NOTHING`, `UNIQUE(event_id)` em `V5__create_employee_events.sql`) |
| Correlação | `CorrelationIdFilter`, `CorrelationScope`, `KafkaRecordHeaders` |

Revisão técnica com testes e limites: [outbox-kafka-review](../../evidence/phase-5-6/outbox-kafka-review.md).

## Simplificações declaradas

- O diagrama de sequência mostra o caminho de **criação** de colaborador; a inativação tem a mesma forma (publica só se `deactivate` e `save` devolvem `true`, ADR-0020).
- Só o perfil `kafka`/`docker` está desenhado. No perfil `local` o relay e o consumidor usam o adaptador **em processo** (`InProcessMessagePublisher`, `InProcessEmployeeEventsListener`), sem retry/DLT, e o banco é H2.
- "Uma transação PostgreSQL" é uma **inferência** do advisor `CommandUseCase` com propagação padrão (o código não declara `@Transactional` em `application`; ver [ADR-0015](../../adr/0015-transaction-boundary-without-spring-in-application.md)), exercitada por `OutboxAtomicityFailureIT`.
- O relay é um polling com transação própria (`TransactionTemplate`); não há transação distribuída entre PostgreSQL e Kafka — por isso a entrega é *at-least-once* e o consumidor é idempotente.
- Consultas (`GET /employees`, `GET /employees/search`) e `POST /departments`/`/positions` não estão desenhadas; usam o mesmo padrão de camadas, sem eventos.
- Não há "read model" separado além de `employee_events` (histórico gravado pelo consumidor).
- O diagrama de arquitetura agrupa classes por pacote; não lista todas. Spring Boot, Actuator, springdoc e Testcontainers (módulo `app`) não são desenhados como componentes.
- O job de retenção (`OutboxRetentionJob`, remove `PUBLISHED` > 7 dias em lotes; ligado só com `people.outbox.retention.enabled=true`, hoje no perfil `docker`) existe desde a Fase 5.6 e **não** está desenhado: é um agendamento isolado que só toca `outbox_events` com `status = 'PUBLISHED'` (`OutboxRetentionIT`).
- O **reprocessamento de `FAILED`** do Outbox não é um fluxo implementado: o relay só seleciona `PENDING`; o reset é um procedimento **manual** ([runbook](../../runbooks/outbox-failed-reprocessing.md)), indicado só por uma nota no diagrama de sequência. Quem/quando não é registrado pela aplicação.
- A **limitação de ordem com 2+ relays** (`OutboxRelayOrderingIT`, [outbox-kafka-review §6](../../evidence/phase-5-6/outbox-kafka-review.md)) está só como nota: o diagrama mostra o comportamento atual, **sem** nenhuma correção (advisory lock, serialização etc.), porque a decisão ainda é do autor e exige ADR.
- **Renderização:** a sintaxe dos dois arquivos foi aceita pelo parser do Mermaid em verificação anterior (diretório temporário, fora do repositório; **não** reexecutada nesta revisão documental). **A renderização visual no GitHub NÃO foi validada** — o parser aceitar a sintaxe não é validação visual — e continua dependendo de conferência humana (aba "Files" da PR #30).
