# Matriz de rastreabilidade de requisitos

> **Consolidada v0.2 (Fase 1).** Liga cada requisito a PRD → SPEC → ADR → artefato → verificação → fase → status. Ao final do projeto vira a matriz `Requisito | Artefato | Evidência | Status` (AGENT_EXECUTION §13).
> **Vocabulário de status** (honesto): `Especificado` = PRD/SPEC/ADR definem o requisito e a verificação · `Validado (spike)` = parte tecnicamente comprovada no [spike](spikes/boot-4.2-spike.md) · `Implementado (baseline F2)` = existe código **e** testes executados, com evidência linkada (a revisão do baseline ocorreu em 2026-12-08: ver §N) · `Concluído` = **ainda não usado** (só com evidência verificável e revisão).
> Fonte: **D** desafio · **A** AGENT_EXECUTION · **P** proposta aprovada (D-xx). Verificação "real" = PostgreSQL e Kafka reais (Testcontainers), nunca H2/in-process.

## A. Entidades e API

| ID | Fonte | Requisito | PRD | SPEC | ADR | Artefato planejado | Verificação planejada | Fase | Status |
|---|---|---|---|---|---|---|---|---|---|
| ENT-01 | D | `Employee` (id, name, email, departmentId, positionId, createdAt, status) | RF-01, RN-01…04 | §4.2 | 0002 | `domain.employee.Employee` + VOs | Unitários + G1 + PIT (relatório) | 4 | **Implementado (fatia 4.2) — testes escritos, NÃO executados; revisão humana pendente.** `Employee`, `EmployeeId`, `PersonName`, `Email`, `EmployeeStatus`, `EmployeeCreatedEvent`, `EmployeeStatusChangedEvent`, `EmployeeHiringService`, `EmployeeRepository`; testes `EmployeeTest`, `EmailTest`, `PersonNameTest`, `EmployeeHiringServiceTest` ([sessão 4.2](../ai-sessions/2026-12-09-phase-4-2-employee.md)). G1, PIT e build **não** foram rodados nesta rodada |
| ENT-02 | D | `Department` (id, name, costCenterCode) | RF-05, RN-06 | §4.2 | 0002 | `domain.organization.Department` | Unitários + G1 | 2 | **Implementado (baseline F2, revisão humana pendente)** — `DepartmentTest`, `DepartmentNameTest`, `CostCenterCodeTest` (20 testes), domínio 100% linhas / 95% ramos; PIT 21/22 ([sessão F2](../ai-sessions/2026-12-08-phase-2-baseline.md)) · **Revisão posterior (§N)**: unicidade movida para serviço de domínio (ADR-0017) |
| ENT-03 | D | `Position` (id, title, level) | RF-06, RN-07 | §4.2 | 0002 | `domain.organization.Position` | Unitários + G1 | 4 | **Implementado (fatia 4.1, revisão humana pendente)** — `PositionTest`, `PositionTitleTest`, `SeniorityLevelTest`, `PositionRegistrationServiceTest` (17 testes), `./mvnw -pl domain verify` BUILD SUCCESS, G1 OK ([sessão 4.1](../ai-sessions/2026-12-09-phase-4-1-position.md)) · **Revisão humana: pendente** |
| API-01 | D | `GET /employees` | RF-02 | §8.1 | 0009 | `EmployeeController` | Contrato HTTP + IT PG | 4 | **Implementado (fatia 4.2) — testes escritos (`EmployeeApiIT`, `EmployeePersistenceIT`), NÃO executados; revisão humana pendente.** Paginação (`page` 0-based, `size` 1–100, padrão 20), filtro opcional `status`, ordem `createdAt, id`; formato de `PageResponse` **definido nesta fatia** (a spec só cita o nome) |
| API-02 | D | `POST /employees` | RF-01, RN-01…04 | §5.1, §8.1 | 0009, 0015 | + `CreateEmployee` | Contrato HTTP + IT PG + evento real | 4 | **Implementado (fatia 4.2) — testes escritos, NÃO executados; revisão humana pendente.** 201, 400, 409 (`EMPLOYEE_EMAIL_ALREADY_REGISTERED`), 422 (`DEPARTMENT_NOT_FOUND`/`POSITION_NOT_FOUND`); constraint `uk_employees_email` traduzida. **Sem evento publicado**: o agregado registra `EmployeeCreatedEvent`, mas outbox/Kafka são das fatias 4.3–4.5 (verificação "evento real" segue pendente) |
| API-03 | D | `DELETE /employees/{id}` (inativação lógica; 404 se inexistente) | RF-03, RN-05 | §4.2, §8.1, §8.3 | 0009 | + `DeactivateEmployee` | Contrato HTTP + IT PG + evento real | 4 | **Implementado (fatia 4.2) — testes escritos, NÃO executados; revisão humana pendente.** 204 (ativo e já inativo, sem nova gravação), 404 `EMPLOYEE_NOT_FOUND`, 400 `INVALID_PARAMETER` (UUID inválido). Evento de status **não publicado** (4.4) |
| API-04 | D | `GET /employees/search?department=RH` | RF-04, RN-10 | §8.1 | 0009 | `SearchEmployeesByDepartment` | Contrato HTTP + IT PG | 4 | **Implementado (fatia 4.2) — testes escritos, NÃO executados; revisão humana pendente.** Comparação por nome **exato** normalizado (sem caixa/acentos), não por prefixo; departamento inexistente → página vazia; ausente/em branco → 400 `INVALID_PARAMETER` |
| API-05 | D | `POST /departments` | RF-05, RN-06 | §8.1 | 0009 | `DepartmentController` | Contrato HTTP + IT PG | 2 | **Implementado (baseline F2, revisão humana pendente)** — `DepartmentApiIT` (11 testes, PostgreSQL real) + smoke com `curl` ([sessão F2](../ai-sessions/2026-12-08-phase-2-baseline.md)) · **Revisão posterior (§N)**: 409 via Domain → Application → Interfaces (ADR-0017); 28 ITs em `app` |
| API-06 | D | `POST /positions` | RF-06, RN-07 | §8.1 | 0009 | `PositionController` | Contrato HTTP + IT PG | 4 | **Implementado (fatia 4.1, revisão humana pendente)** — `PositionApiIT` (5 testes, PostgreSQL real via Testcontainers) + `PositionPersistenceIT` (5 testes) + smoke manual com `curl` (201 criação, 409 duplicata, 400 nível inválido, 201 mesmo título/nível diferente); `./mvnw -pl app -am test` BUILD SUCCESS (57 testes) ([sessão 4.1](../ai-sessions/2026-12-09-phase-4-1-position.md)) · **Revisão humana: pendente** |
| API-07 | P (D-07) | `GET /departments`, `GET /positions` (*Could*) | RF-11 | §8.1 | 0009 | Controllers | Contrato HTTP | 4 | Especificado |
| API-08 | D | Swagger / OpenAPI | RNF-10 | §8.4 | 0009 | springdoc + `docs/api/openapi.json` | Teste de contrato OpenAPI | 2b/4 | **Swagger acessível (2b)**, verificado; teste de contrato do `openapi.json` na Fase 4 |
| API-09 | D/P | Versionamento por header `API-Version`, caminhos literais (D-03) | RNF-10 | §8.2 | 0009 | `spring.mvc.apiversion.*` + `version="1"` | Teste: sem header / v1 / v2 → 400 | 4 | **Validado (spike) e verificado em `POST /departments`** (`DepartmentApiIT`: sem header, `API-Version: 1` e `2` → 400); demais endpoints na Fase 4 |
| API-10 | P (D-08) | Catálogo de erros RFC 9457 com `code` | RN-12 | §8.3 | 0009 | `ApiExceptionHandler` | Teste por código | 4 | **Parcial (F2)**: catálogo implementado para `POST /departments` e erros genéricos (400, 404, 405, 409, 415, 500, versão) com `type`, `code`, `instance`; demais códigos na Fase 4 · **Fatia 4.2 (testes não executados)**: acrescentados `INVALID_PARAMETER` (400), `EMPLOYEE_NOT_FOUND` (404), `EMPLOYEE_EMAIL_ALREADY_REGISTERED` (409), `DEPARTMENT_NOT_FOUND` e `POSITION_NOT_FOUND` (422), com asserção em `EmployeeApiIT` e `ProblemCodeTest` |
| RN-* | A | Validação de regras de negócio; histórico de alterações | §5 (RN-01…RN-12) | §4, §5 | 0002 | Domínio + casos de uso | Unitários (domínio/aplicação) | 2–4 | Especificado |

## B. Mensageria e Outbox

| ID | Fonte | Requisito | PRD | SPEC | ADR | Artefato planejado | Verificação planejada (real) | Fase | Status |
|---|---|---|---|---|---|---|---|---|---|
| MSG-01 | D | `EmployeeCreatedEvent` ao criar | RF-07 | §4.4, §7.2 | 0007 | Evento + envelope v1 | IT publicação + consumo (Kafka real) | 4 | **Validado (IT real, PostgreSQL+Kafka via Testcontainers, 2026-12-09)** — `OutboxToKafkaFlowIT`, `EmployeeEventsConsumerIT` |
| MSG-02 | D | `EmployeeStatusChangedEvent` ao inativar | RF-08, RN-05 | §4.4, §7.2 | 0007 | idem | IT (Kafka real) | 4 | **Validado (IT real, 2026-12-09)** — idem |
| MSG-03 | D | Mecanismo assíncrono (Kafka preferido) | RNF-04 | §7.3 | 0007 | `KafkaMessagePublisher` | IT Testcontainers Kafka | 4 | **Validado** (spike: round-trip, chave, header, `acks=all`, idempotência; **+ IT real `KafkaMessagePublisherIT`, 2026-12-09**) |
| MSG-04 | D | Consumidor: **log customizado** | RF-09 | §7.1, §10 | 0008, 0014 | `RecordEmployeeHistory` (log JSON) | IT com captura de log | 4 | **Validado** (logs ECS no spike; **+ IT real `EmployeeEventsConsumerIT` e log `event.recorded` confirmado em `make smoke`, 2026-12-09**) |
| MSG-05 | D | Consumidor atualiza `employee_events` | RF-10 | §6.1, §7.1 | 0008 | tabela + repositório | IT PG | 4 | **Validado (IT real, PostgreSQL, 2026-12-09)** — `EmployeeEventsConsumerIT`, `OutboxToKafkaFlowIT` |
| MSG-06 | A/D | **Transactional Outbox** | RN-08 | §2.3, §7.1 | 0006, 0015 | `outbox_events` + relay | IT atomicidade, broker fora, crash, concorrência (PG+Kafka reais) | 4 | **Validado em parte**: rollback atômico agregado+outbox e `SKIP LOCKED` em PG (spike); **+ IT real de atomicidade, broker indisponível/recuperado e redelivery (`OutboxAtomicityFailureIT`, `OutboxRelayIT`, `OutboxToKafkaFlowIT`, 2026-12-09)**. Concorrência entre **múltiplas instâncias** do relay segue validada só no spike, não retestada nesta fatia |
| MSG-07 | D | Mensageria desacoplada por interfaces | RNF-04 | §5.2, §7.4 | 0007 | Porta `MessagePublisher` | ArchUnit + testes do adaptador | 4 | **Validado (ArchUnit + IT real, 2026-12-09)** |
| MSG-08 | P | Consumidor idempotente por `eventId` | RN-09 | §7.1, §7.5 | 0008 | UNIQUE `event_id` | IT reentrega (real) | 4 | **Validado (IT real de reentrega e concorrência, H2 e PostgreSQL, 2026-12-09)** — `JdbcEmployeeHistoryRepositoryH2Test`, `EmployeeEventsConsumerIT` |
| MSG-09 | P (D-02) | Mensageria em processo **só** no perfil `local`; não substitui testes reais | RNF-04 | §7.4, §9, §11 | 0005, 0007 | `InProcessMessagePublisher` | Testes próprios; **não** contam como evidência de MSG-03/06/08 | 4 | **Validado (smoke do modo local, H2, 2026-12-09)**: entrega sem broker confirmada; segue sem contar como evidência de MSG-03/06/08, por desenho |
| MSG-10 | P | DLT explícito `people.employee-events.v1.dlt` | — | §7.3 | 0007 | Error handler + resolver | IT DLT (Kafka real) | 4 | **Validado**: padrão do Spring Kafka 4 é `-dlt` → explícito (spike); **+ IT real de DLT por erro não recuperável, esgotamento de retries e reprocessamento (`EmployeeEventsConsumerIT`, 2026-12-09)** |
| MSG-11 | P (D-09) | Eventos sem nome/e-mail | RN-11 | §4.4, §7.2 | 0007, 0013 | Envelope | Teste de ausência de PII | 4 | **Validado (IT real `OutboxToKafkaFlowIT`, 2026-12-09)**: envelope publicado no Kafka não contém nome/e-mail |

## C. Arquitetura

| ID | Fonte | Requisito | PRD | SPEC | ADR | Artefato planejado | Verificação planejada | Fase | Status |
|---|---|---|---|---|---|---|---|---|---|
| ARQ-01 | D | DDD real (entidades ricas, agregados, VOs, serviços de domínio) | RNF-02 | §4 | 0002 | `domain/` | Revisão + G1 + PIT (relatório) | 2–4 | Especificado |
| ARQ-02 | D | Hexagonal; camadas `domain/application/infrastructure/interfaces` | RNF-02 | §2.1 | 0002, 0003 | Módulos Maven homônimos | Build + ArchUnit | 2–3 | **Parcial (F2)**: 5 módulos Maven homônimos às camadas; ArchUnit na Fase 3; `interfaces → domain` transitivo **não impedido** pelo Maven (achado F11) *[Atualização 23:50: ArchUnit implementado na 3.1 (PR #9, mergeado): `layersOnlyDependInward` e `interfacesDoNotDependOnDomain`; com violação controlada ambos falharam. `interfaces → domain` passou a ser **impedido por teste**; [nota de sessão](../ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md).]* |
| ARQ-03 | D | Domínio sem frameworks | RNF-02 | §2.1 | 0003 | `domain` sem dependências | Compilação + enforcer + ArchUnit | 2–3 | **Verificado (F2)**: `bannedDependencies` em `domain` falha ao injetar `spring-core` (violação injetada e revertida); ArchUnit na Fase 3 ([sessão F2](../ai-sessions/2026-12-08-phase-2-baseline.md)) *[Atualização 23:50: regra ArchUnit `domainIsFrameworkFree` implementada (PR #9); falhou com violação controlada (7 violações); [nota de sessão](../ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md).]* |
| ARQ-04 | A | Modular monolith; tecnologia nova só com ADR | RNF-02 | §2.2 | 0002 | `organization`/`employee`/`shared` | ArchUnit slices | 3 | Especificado *[Atualização 23:50: **parcial** — R8 (`organization` ↛ `employee`) implementada na 3.1 e **vacuosa** (o módulo `employee` não existe); a prova real fica para a Fase 4.]* *[Atualização (fatia 4.2): o módulo `employee` passou a existir e o teste que registrava a vacuidade foi removido; a regra R8 agora é real, mas a **prova por violação controlada ainda não foi executada** (pendente do autor).]* |
| ARQ-05 | P (D-06) | `application` sem Spring; transação por marcadores | RNF-02, RN-08 | §5.4 | **0015** | `CommandUseCase`/`QueryUseCase` + advisors | ArchUnit + IT de rollback | 2–3 | **Implementado e verificado (F2) para rollback JPA**: `TransactionBoundaryIT` 5/5; eficácia comprovada por mutação manual (2/5 falham com advisor quebrado); `bannedDependencies` em `application`. **Pendente**: atomicidade agregado + outbox (4.4) e ArchUnit (3). [ADR-0015 §6.2](../adr/0015-transaction-boundary-without-spring-in-application.md) *[Atualização 23:50: ArchUnit R5/R7 (marcador único, não `final`, sem dependência entre casos de uso, sem checked exception; `@Transactional`/`@Entity` só em `infrastructure`) implementado na 3.1 (PR #9); falharam com violação controlada.]* |
| ARQ-06 | A | Diagramas e exemplos de fluxo | — | §2 | — | `docs/architecture/` | Revisão | 6 | Rascunho no SPEC §2 |

## D. Persistência

| ID | Fonte | Requisito | PRD | SPEC | ADR | Artefato planejado | Verificação planejada | Fase | Status |
|---|---|---|---|---|---|---|---|---|---|
| PER-01 | D | JPA | RNF-01 | §6 | 0002, 0004 | `infrastructure.persistence` | IT PG | 2 | **Implementado (F2) para `Department`**: JPA + `ddl-auto=validate` verde em PostgreSQL 17 (`DepartmentPersistenceIT`) |
| PER-02 | D | PostgreSQL (padrão) / H2 (local) | RNF-03 | §9 | 0005 | Perfis | IT PG + smoke H2 | 2/6 | Validado em parte; **divergência H2 evidenciada** |
| PER-03 | D | Migrations Flyway em `resources/db/migration` | RNF-01 | §6.1–6.2 | 0005 | `V1…V5` | Migrate em banco vazio + `validate`; imutabilidade (CI) | 2–4 | **Parcial (F2)**: `V1__create_departments.sql` aplicada em banco vazio + `validate`; numeração revista V1…V5 (spec §6.1); imutabilidade em CI na Fase 3 · **Fatia 4.2 (não executada)**: `V3__create_employees.sql` adicionada (FKs, `uk_employees_email`, índice `idx_employees_department_status`, `version`); aplicação em banco vazio + `validate` só será provada quando o autor rodar `EmployeePersistenceIT` |
| PER-04 | A | Histórico de alterações | RF-10 | §6.1 | 0008 | `employee_events` | IT PG | 4 | **Validado (IT real, PostgreSQL, 2026-12-09)** |

## E. Testes e qualidade

| ID | Fonte | Requisito | PRD | SPEC | ADR | Artefato planejado | Verificação planejada | Fase | Status |
|---|---|---|---|---|---|---|---|---|---|
| TST-01 | D | Unitários de alta cobertura (domínio e aplicação) | RNF-05 | §11 | 0010 | Testes `domain`/`application` | **G1/G2 ≥ 90%** linhas / ≥ 80% ramos (unitários do módulo) | 2–4 | **Medido (F2)**: `domain` 100%/95%, `application` 100%/100% (linhas/ramos, unitários); gates G1/G2 só bloqueiam a partir da Fase 3 *[Atualização 23:50: G1/G2 (`domain`, `application`: ≥ 90% linhas / ≥ 80% ramos) e G3 (agregado ≥ 80% linhas) **passaram a bloquear** o build na 3.2 (PR #10); G1/G2/G3 falharam com violação controlada e G3 = 99,53% no baseline; [quality-gates §6](quality-gates.md).]* |
| TST-02 | D | Integração com banco real (Testcontainers) | RNF-05 | §11 | 0010, 0005 | ITs PG | CI | 2–4 | **Executado (F2)**: 22 ITs contra PostgreSQL 17 real (Testcontainers 2.0.5); Kafka na Fase 4 |
| TST-03 | D | Testes de eventos (publicação e consumo) | RNF-04 | §7.5, §11 | 0007, 0010 | ITs Kafka real | CI | 4 | Validado em parte (spike) |
| TST-04 | D | Cobertura mínima 80% | RNF-05 | §11 | 0010 | **G3 ≥ 80%** agregado | `mvn verify` falha abaixo | 3 | **Medido (F2)**: agregado unit + IT **99,5%** (187/188 linhas); gate G3 na Fase 3 |
| TST-05 | A | Outbox/idempotência/migrations testados | RNF-04 | §7.5 | 0006, 0008 | ITs | CI | 4 | Especificado |
| TST-06 | P (D-12) | PIT só no `domain`; não bloqueante até a Fase 5 | RNF-05 | §11 | 0010, 0012 | Plugin PIT | Relatório; limiar na Fase 5 | 2–5 | **Executado (F2)**: PIT no `domain` 21/22 mortos (95,5%), relatório não bloqueante; 1 sobrevivente registrado ([sessão F2](../ai-sessions/2026-12-08-phase-2-baseline.md)) |

## F. Containerização, CI, observabilidade

| ID | Fonte | Requisito | PRD | SPEC | ADR | Artefato planejado | Verificação planejada | Fase | Status |
|---|---|---|---|---|---|---|---|---|---|
| DOC-01 | D | `Dockerfile` funcional | RNF-08 | §13 | 0016 | `Dockerfile` | Build CI + smoke | 6 | **Implementado (2b)**: build multi-stage, usuário não-root, HEALTHCHECK; verificado em compose e clean start |
| DOC-02 | D | `docker-compose.yml` com PostgreSQL (+ Kafka) | RNF-08 | §13 | 0007, 0016 | compose | Smoke ponta a ponta | 2b/4.5 | **Implementado e validado**: PostgreSQL (2b) + Kafka (fatia 4.5, `make up` + `make smoke` 15/15, 2026-12-09) — ver EXE-11 |
| DOC-03 | D | Rodar com ou sem container | RNF-08 | §9 | 0005, 0016 | Perfil `local` | Smoke H2 | 2b | **Implementado e verificado (2b)** |
| DIF-01 | D | Actuator + logs estruturados | RNF-06 | §10 | 0014 | Config + filtro | Teste de health/log | 4–5 | Validado (spike: health, prometheus, logs ECS) |
| DIF-03 | D | CI (GitHub Actions) | RNF-07 | §13 | 0012 | `.github/workflows/` | PR verde | 3 | Especificado |
| DIF-04 | D | Diagrama de arquitetura | — | §2 | — | `docs/architecture/` | Revisão | 6 | Rascunho no SPEC §2 |
| DIF-05 | D | Verificar que skills continuam corretas | KIT-07 | — | 0011, 0012 | `kit-lint` + golden tasks | CI + execução registrada | 5 | Especificado |

## G. Documentação

| ID | Fonte | Requisito | Artefato | Fase | Status |
|---|---|---|---|---|---|
| DOC-04 | D/A | `docs/prd.md`, `docs/spec.md`, `docs/adr/` | PRD v0.2, SPEC v0.2, ADR 0001–0015 | 1 | **Consolidado v0.2 + ajustes pré-Fase 2 (ADR-0015 detalhada, SPEC §15 resolvido); aguarda revisão final da ADR-0015** |
| DOC-05 | D | README completo (arquitetura, build/testes, Docker, exemplos, Swagger, eventos, banco padrão, kit, link `AI_USAGE.md`) | `README.md` | 2b→6 | **Versão inicial (2b)** com seções honestas sobre o que falta (eventos, kit); completo na Fase 6 |
| DOC-06 | A | `docs/architecture/`, `docs/engineering/`, `docs/ai-sessions/` | Pastas | 1–6 | `engineering/` e `ai-sessions/` criadas; `architecture/` vazia |

## H. Agent Engineering Kit e IA

| ID | Fonte | Requisito | PRD | ADR / Plano | Artefato planejado | Verificação planejada | Fase | Status |
|---|---|---|---|---|---|---|---|---|
| KIT-01 | D/A | Skills específicas do projeto | KIT-01 | 0011 · [agent-kit-plan](agent-kit-plan.md) | `.claude/skills/*` (9 skills) | `kit-lint` + uso real | 3–4 | **Implementado na branch da 3.4** (7 das 9 skills; sem PR; **não revisado nem mergeado**; validado por referência e comando; **sem prova de uso**, **não testado no Claude Code**); `event-driven-outbox` (Fase 4) e `agent-kit-maintenance` (3.5) **não existem** |
| KIT-02 | D/A | Por skill: problema, recorte, conexões, evolução (14 itens) | KIT-02 | 0011 | `docs/agent-kit/<skill>.md` | Revisão + `kit-lint` | 3–5 | **Implementado na branch da 3.4** (7 docs; não revisado/mergeado; `kit-lint` é da 3.5 e não existe) |
| KIT-03 | D/A | Skills consideradas e **não** criadas | KIT-03 | agent-kit-plan §3 | `docs/agent-kit/README.md` | Revisão | 3 | **Implementado na branch da 3.4** ([README do kit §3](../agent-kit/README.md); não revisado/mergeado) |
| KIT-04 | D/A | Como o time usa o kit | KIT-08 | agent-kit-plan §4 | `docs/agent-kit/README.md` | Revisão | 3/6 | **Implementado na branch da 3.4** (README do kit §2, sem PR template nem `check-all.sh`; não revisado/mergeado) |
| KIT-05 | D/A | Dados que nunca chegam ao modelo + permissões | KIT-04 | 0013 | `AGENTS.md` + `.claude/settings.json` | Revisão + `deny` verificado por `kit-lint` | 3 | **Implementado e mergeado com ressalva** na 3.3 (PR #11, `9da76e6`, 2026-12-09; revisado pelo autor; [documento](../agent-kit/data-and-permissions.md)); `settings.json` **validado por schema** (0 erros, reexecutado após o ajuste de 2026-12-09) e CI de build; regras ajustadas por decisão do autor (JAVA_HOME exata, guardas de edição, `*.env`; remoção R0 mantido); **validação em execução real no Claude Code PENDENTE** (casos 1–24); `kit-lint` pendente |
| KIT-06 | D/A | Prova de uso (PRs, commits, sessões em `docs/ai-sessions/`) | KIT-05 | [ai-proof-of-use](ai-proof-of-use.md) | Índice verificável | Links existem; revisão humana | 2–6 | Especificado; índice com 1 sessão real |
| KIT-07 | D | Registrar o que deu errado na v1 das skills | KIT-09 | ai-proof-of-use §2 | CHANGELOG por skill + `AI_USAGE.md` §5 | Commits datados | 3–5 | Planejado (sem registros) |
| KIT-08 | D/A | Salvaguardas automáticas e justificativa | KIT-06 | 0012 · [safeguards](safeguards-strategy.md) | CI + *violation injection* | Execuções de CI como evidência | 3/5 | Especificado |
| KIT-09 | D/A | `AI_USAGE.md` (10 seções, fatos reais) | KIT-09 | — | `AI_USAGE.md` | Revisão humana | 1–6 | Esqueleto com fatos reais até o momento |
| KIT-10 | A | Checklist de criação/evolução + exemplos de uso | KIT-08 | agent-kit-plan §5–6 | `agent-kit-maintenance` | Revisão | 3 | Especificado |
| KIT-13 | Autor (2026-12-08) | Skill só existe com ≥ 1 fundamento (problema real / regra arquitetural / necessidade verificável) e 6 pontos documentados | KIT-10 | 0011 · [phase-3-plan §0.5–0.6](phase-3-plan.md) | `docs/agent-kit/foundations.md` + cada skill | Revisão do autor **antes** de criar a skill; `kit-lint` | 3.4 | **Gate aprovado pelo autor com ajustes em 2026-12-09** ([foundations §7](../agent-kit/foundations.md)); 7 skills criadas depois disso; `kit-lint` de conteúdo (3.5) **não existe** |
| KIT-14 | Autor (2026-12-08) | `kit-lint` valida conteúdo, estrutura, referências e consistência; `agent-kit-maintenance`; sem falha fictícia da v1 | KIT-11 | 0011/0012 · [phase-3-plan §0.7–0.8](phase-3-plan.md) | `scripts/kit-lint` + fixtures inválidas | Fixtures ruins **precisam falhar** | 3.5 | Especificado |

## I. Entrega

| ID | Fonte | Requisito | Verificação | Status |
|---|---|---|---|---|
| ENT-ENTREGA-01 | D | Repositório público com histórico de commits e **PRs preservados** | Fluxo branch+PR por fase (D-13), merge humano | Planejado (repositório sem commits) |
| ENT-ENTREGA-02 | D | Sem segredos/dados sensíveis | gitleaks + revisão | Planejado |

## J. Rastreabilidade das decisões (Fase 0 → documentos)

| Decisão | Resultado | Documentos |
|---|---|---|
| D-01 … D-05, D-07, D-09, D-11, D-13 | Aprovadas | ADR-0011, execution-plan, ai-proof-of-use, PRD RF-11, ADR-0007/0013, agent-kit-plan |
| D-02 | Ajustada: H2 só `local`; mensageria em processo não substitui testes reais | ADR-0005/0006/0007, SPEC §7.4/§9/§11, spike §3.1 |
| D-03 | Ajustada: header `API-Version`, caminhos literais | ADR-0009, SPEC §8.2, spike |
| D-06 | Revisada | **ADR-0015**, SPEC §5.4, spike §4 |
| D-08 | Ajustada: `DELETE` inexistente → 404; catálogo de erros | PRD RN-05/RN-12, SPEC §8.3, ADR-0009 |
| D-10 | Ajustada: spike antes de fixar versão | [spike](spikes/boot-4.2-spike.md), ADR-0004 |
| D-12 | Ajustada: gates G1–G3 separados; PIT só `domain`, não bloqueante | ADR-0010/0012, SPEC §11 |


## K. Ambiente, build e decisões de resolução (Fase 1→2)

| ID | Fonte | Requisito | PRD | SPEC / ADR / doc | Artefato | Verificação | Fase | Status |
|---|---|---|---|---|---|---|---|---|
| ENV-01 | P (autor) | Build verifica **Java 21** com Java padrão da máquina = 17 | RNF-01 | ADR-0004 · [development-environment](development-environment.md) | `maven-enforcer` `requireJavaVersion [21,22)` + `maven.compiler.release=21` + `.sdkmanrc` | Teste negativo: build com JDK 17 falha em `validate` com mensagem clara; com JDK 21 passa | 2 | **Implementado e verificado (F2)**; achado F4 (mensagem enganosa) corrigido |
| ENV-02 | P (autor) | Documentar como executar o projeto com Java 21 | RNF-01 | [development-environment](development-environment.md) | Doc (`sdk env`, `sdk use`, `JAVA_HOME`, IDE, armadilhas) | `sdk env` validado em shell limpo; comandos de build/execução executados | 2 | **Implementado (F2)** |
| ERR-01 | P (autor) | Formato do campo `type` dos erros | RN-12 | SPEC §8.3, ADR-0009 | `<base>/<slug>`, base configurável, slug imutável | `DepartmentApiIT` asserta `type` por código | 2 (4 para o restante) | **Resolvido e implementado (F2) para os erros atuais** |
| ERR-02 | P (autor) | Status/formato de `UNSUPPORTED_API_VERSION` | RN-12 | SPEC §8.3, ADR-0009 | HTTP 400, `code`, `supportedVersions`, sem eco do valor | Spike + `DepartmentApiIT` | 2 | **Resolvido e verificado (F2)** |
| RET-01 | P (autor) | Política de retenção das tabelas | RNF-04 | SPEC §7.6, ADR-0006, ADR-0008 | `outbox_events`: remover `PUBLISHED` > 7 dias em lotes; `PENDING`/`FAILED` nunca; `employee_events` sem expurgo; tópico 7 dias | SQL de purga **validado em PostgreSQL 17 no spike** (`RetentionSqlTest`); job só na Fase 4 | 4 | **Decidido; SQL validado (spike); job pendente** |
| KIT-11 | P (autor) | Baseline `Department` **sem skills** como etapa controlada; registrar sessão e resultados antes de criar/aplicar skills | KIT-05 | [ai-proof-of-use](ai-proof-of-use.md), [execution-plan](execution-plan.md) | [sessão F2](../ai-sessions/2026-12-08-phase-2-baseline.md), [achados](../ai-sessions/baseline-findings.md) | Skills ausentes no repositório (verificável); resultados reais registrados | 2 | **Executado**; revisão humana pendente; **Fase 3 bloqueada até a revisão** · **Atualização (2026-12-08): baseline revisado e Fase 2 aprovada pelo autor; Fase 3 só após liberação explícita do plano** |
| KIT-12 | P (autor) | Intervenções reais continuam sendo registradas na implementação; as 2 documentais **não** cumprem o mínimo de 5 | KIT-09 | AI_USAGE §4 | `AI_USAGE.md` | Contagem separada: documentais vs. de implementação | 2–6 | **Em andamento**: 2 documentais; **0 de implementação** |

## M. Execução local (critérios de aceite EXE — [PRD §7A](../prd.md#7a-critérios-de-aceite-de-execução-local-bloqueantes), [ADR-0016](../adr/0016-execution-modes-local-and-compose.md))

> Evidência única: [sessão Fase 2b](../ai-sessions/2026-12-08-phase-2b-local-run.md). Clone "novo" = repositório Git **temporário** em `/tmp` com a árvore a commitar; repetir no repositório real após o 1º commit (o repositório real não tem commits).

| ID | Critério | Artefato | Verificação executada | Status |
|---|---|---|---|---|
| EXE-01 | Modo local sem Docker (Java 21 + H2) | perfil `local`, `make local`, `application-local.yml` | `LocalModeSmokeTest` (4); `verify-clean-start` com `DOCKER_HOST` inválido; `make local` + `make smoke` | **Verificado** |
| EXE-02 | Modo completo com 1 comando (API + PostgreSQL; Kafka na 4.5) | `docker-compose.yml`, `Dockerfile`, `make up` | `up --wait` → ambos healthy; smoke; `make up`/`down` | **Verificado com Kafka** (fatia 4.5, 2026-12-09: `make up --wait` → API+PostgreSQL+Kafka saudáveis; `make smoke` 15/15) — ver EXE-11 · **Decisão do autor (2026-12-08): Compose completo = API + PostgreSQL + Kafka**; H2/local só demonstração |
| EXE-03 | Healthchecks e ordem de subida | `pg_isready`, `/actuator/health`, `depends_on: service_healthy`, `HEALTHCHECK` | `docker compose ps` (healthy); app só inicia após postgres healthy | **Verificado** |
| EXE-04 | Migrations automáticas | Flyway na subida | `flyway_schema_history` conferido (`psql`) em compose; H2 no `LocalModeSmokeTest` | **Verificado** |
| EXE-05 | Seed sintético em `local`/`docker`, ausente no padrão | `db/seed/R__seed_departments.sql` | Smoke "seed carregado" (409); IT `syntheticSeedIsNotLoaded…`; **teste negativo**: clone sem o seed → validador **falha** | **Verificado** |
| EXE-06 | Swagger acessível nos dois modos | springdoc 3.2.1, `/swagger-ui.html` | Smoke (UI 200 e OpenAPI 200) em compose e local; `LocalModeSmokeTest` | **Verificado** |
| EXE-07 | Comandos simples de teste | `make test-fast`, `make test` | `make test-fast` e `mvnw verify` (27 ITs) executados | **Verificado** |
| EXE-08 | README (setup, execução, troubleshooting, limpeza) | [README.md](../../README.md) | Comandos do README executados no clean start; troubleshooting derivado de falhas reais é parcial | **Implementado; revisão humana pendente** |
| EXE-09 | Clean start a partir de clone novo | `scripts/verify-clean-start.sh` | Clone temporário + `--fresh-m2 --with-tests`: **tudo OK em 6 min 29 s**; negativo: falha como esperado. **Atualização:** repositório real verificado depois (ver §N) | **Verificado em clone temporário (original); repo real verificado — §N; CI pendente** · **Atualização (2026-12-08):** clean start também validado **pelo autor** no GitHub (clone limpo, Java 21), relato sem log arquivado |
| EXE-10 | H2/in-process nunca como prova | aviso `WARN`, `/actuator/info`, README, ADR-0016 | `LocalModeSmokeTest` asserta o texto; log verificado no clean start | **Verificado** |
| EXE-11 | Kafka no Compose, healthcheck, tópico, fluxo de evento no smoke | compose + adaptador | — | ✅ **Confirmado** (fatia 4.5, 2026-12-09): Kafka com healthcheck (`kafka-broker-api-versions.sh`) saudável no `docker compose up --wait`; tópico `people.employee-events.v1` (3 partições, retenção 7 dias) e DLT declarados pela própria API; `make smoke` confirmou os 2 registros em `employee_events` via Kafka real. **Obrigatório, confirmado pelo autor (2026-12-08)** |
| EXE-12 | ≤ 10 min do clone até a API responder | script | Compose a frio 3 min 9 s; script completo (2 modos + testes) 6 min 29 s; modo A não cronometrado isolado | **Parcial (medido em parte)** |

## N. Revisão posterior do baseline `Department` (2026-12-08)

> **Preserva** as linhas e os números originais acima (baseline: 47 testes, 99,5%, PIT 21/22; tag `baseline/phase-2-department` → `77edd11`). Evidência: [sessão da revisão](../ai-sessions/2026-12-08-baseline-review.md), [baseline-findings §B](../ai-sessions/baseline-findings.md).

| ID | Item | Artefato | Verificação executada | Status |
|---|---|---|---|---|
| REV-01 | Seção B preenchida, Seção A e resultados originais preservados | `baseline-findings.md` §B, §D.R, errata em §D.4 | Revisão de diff: Seção A e tabela original intactas | **Concluído (documentação)** |
| REV-02 | Revisão das afirmações "não usado" por busca de referências | `baseline-findings.md` §B.2 | `DepartmentView.from` usado em `CreateDepartment.java:60` (errata); `Department.restore` sem uso em produção (mantido; reavaliar na Fase 4) | **Concluído**; decisão sobre `restore` **pendente (Fase 4)** |
| ERR-03 | Responsabilidade por camada na tradução de erros (Domain lança / Application traduz / Interfaces converte / Interfaces sem `domain` / inesperado → 500) | [ADR-0017](../adr/0017-error-translation-by-layer.md), [SPEC §5.3](../spec.md), `DepartmentRegistrationService`, `OrganizationErrors`, `ConflictException`, `ProblemCode` | `DepartmentRegistrationServiceTest`, `OrganizationErrorsTest`, `CreateDepartmentTest`, `DepartmentApiIT` (409), `DepartmentPersistenceIT`, `ProblemCodeTest`, `UnexpectedErrorIT`; busca: nenhum import de `domain` em `interfaces` | **Implementado e verificado**; regra ArchUnit **pendente (Fase 3)** |
| REV-03 | Mutante `Department.hashCode` → `0` | `baseline-findings.md` §B.4 | Contrato de `hashCode` respeitado; teste existente passa com a mutação; PIT pós-revisão: mesmo único sobrevivente (23/24 mortos) | **Aceito como justificativa válida** |
| REV-04 | Números pós-revisão | sessão da revisão | `./mvnw clean verify`: 66 testes, 0 falhas; cobertura 99,5% | **Medido** |
| EXE-09 | Clean start no **repositório real** | `scripts/verify-clean-start.sh` | `main@b33eb28` (Maven vazio, `--with-tests`): **OK 10/10**; commit da revisão `08bad75`: **OK 10/10** | **Verificado** (repetir no CI na Fase 3; tempo não cronometrado) |

## O. Decisões da Fase 3 (autor, 2026-12-08) — [phase-3-plan §0 e §8.1](phase-3-plan.md)

Histórico preservado: a coluna "Recomendação original" está no plano; aqui só o que foi decidido e onde será verificado.

| ID | Decisão do autor | Artefato / verificação | Fatia | Status |
|---|---|---|---|---|
| D3-01 | ADRs 0001–0017 **não** aceitas definitivamente; autor revisa 0015/0016/0017 | [ADR README](../adr/README.md) (todas `Proposta`) | — | Pendente do autor |
| D3-02 | Kafka no Compose e smoke de eventos **na 4.5**; sem antecipar | EXE-11 confirmado (ver linha EXE-11) | 4.5 | **Implementado e confirmado (2026-12-09):** Kafka no Compose, healthcheck, tópico e 2 registros reais via smoke *(antes: Mantido/pendente)* |
| D3-03 | google-java-format; commit isolado sem mudança funcional | `spotless:check` no `verify`; commit `style:` separado | 3.1 | **Implementado e mergeado (PR #10):** `spotless:check` no `verify`; commit `style:` isolado `93feeb5`. O isolamento só se preserva com *merge commit* (usado no #10) *(antes: Especificado)* |
| D3-04 | Proteção da `main` pelo autor na UI; nada via API | Nomes dos checks informados ao autor | 3.2 | **Parcial:** nomes dos checks (`build-test`, `quality`) informados no PR #10; configuração na UI pelo autor **não verificada** *(antes: Especificado)* |
| D3-05 | Sonar informativo; gitleaks/dependency-review/Trivy com critérios bloqueantes | [safeguards §2.1](safeguards-strategy.md), jobs do CI | 3.2 | **Parcial:** jobs `build-test` e `quality` existem; gitleaks, dependency-review e Trivy **não implementados**; Sonar informativo ativo *(antes: Especificado)* |
| D3-06 | Registrar a ferramenta realmente usada; sem validação sem evidência | [ai-sessions](../ai-sessions/README.md), `AI_USAGE.md` | contínuo | Vigente |
| D3-07 | Pre-commit só avisa; gates obrigatórios no CI | hooks + CI | 3.2 | **Implementado (3.2):** pre-commit só avisa se faltar ferramenta; gates obrigatórios no CI *(antes: Especificado)* |
| D3-08 | Cada commit/push/tag/PR/merge só com instrução explícita | [ADR-0013](../adr/0013-data-handling-and-agent-permissions.md); `ask` em `.claude/settings.json`; [AI_USAGE §3.1](../../AI_USAGE.md) | 3.3 | Vigente (regra); `ask` em `.claude/settings.json` implementado na 3.3 e **mergeado com ressalva** (PR #11, `9da76e6`); **`ask` ≠ autorização do autor** ([documento §2.1](../agent-kit/data-and-permissions.md)); efeito no Claude Code **não verificado** |
| D3-09 | PIT informativo até a Fase 5 | CI mutation informativo | 3.2/5 | Mantido (o PIT **não** está no CI) |
| D3-10 | `Department.restore` mantido até a Fase 4 | [baseline-findings](../ai-sessions/baseline-findings.md) | 4 | Mantido |
| A-01 | Revisão da Etapa A (22:25): validação **local** da 3.1 (teste + violação controlada + falha + reversão + baseline verde + resultados reais) distinta da validação **sistemática** da Fase 5 (CI) | [phase-3-plan §0.10](phase-3-plan.md); tabela na nota de sessão da 3.1 | 3.1 / 5 | **3.1: validação local executada** (18 de 18 falharam com violações controladas; baseline voltou a verde; tabela na [nota de sessão](../ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md)); a validação sistemática da Fase 5 **não** foi executada *(antes: Especificado; não executado)* |
| A-02 | Revisão da Etapa A (22:25): gate do Trivy (e gitleaks/dependency-review) verificável por execução real: scanners, escopo, critério aplicado, secrets/misconfig, exceções rastreáveis | [phase-3-plan §0.11](phase-3-plan.md); execução real na 3.2 | 3.2 | Especificado; **não executado, não validado** (confirmado em 23:50: gitleaks, dependency-review e Trivy não existem no CI) |

## L. Resumo (2026-12-08, pós-Fase 2b e revisão do baseline)

**Atualização (Etapa A da Fase 3, 2026-12-08):** plano da Fase 3 aprovado com ajustes; decisões D3-01…D3-10 na seção O; KIT-13 e KIT-14 adicionados. **Nada novo foi implementado** e nada passou a `Concluído`.

**Atualização (encerramento da Fase 2, 2026-12-08):** a Fase 2 está **tecnicamente encerrada e aprovada pelo autor** (clean start validado por ele no GitHub). Os números do baseline original **não** foram alterados. Fase 3 aguarda liberação explícita.

**Atualização (revisão do baseline, §N):** a revisão do autor foi aplicada — tradução de erros por camada implementada (ADR-0017), errata de `DepartmentView.from`, `hashCode` aceito; 66 testes verdes; clean start OK no repositório real. Fase 3 e skills **não** iniciadas.

**Atualização (2026-12-08, 23:50; histórico, superada pela de 23:58 no que toca à 3.3):** fatias 3.1 (ArchUnit, PR #9) e 3.2 (Spotless, JaCoCo G1–G3, CI `build-test`/`quality`, hooks; PR #10) **mergeadas**; fatia 3.3 (`AGENTS.md`, `CLAUDE.md`, `.claude/settings.json`) **só na branch** (PR #11 aberto, não revisado, não mergeado). **Segue nada `Concluído`**: a 3.2 cobre menos que o plano (sem gitleaks/dependency-review/Trivy, `clean-start` no CI, Dependabot, PR template, `CODEOWNERS`), o efeito das permissões no Claude Code não foi verificado e não há skills nem `kit-lint`.

**Atualização (2026-12-09, 11:05; working tree, sem commit/push):** decisões do autor aplicadas (merge = `deny`; `deny` de `git add -f` e `*.env` no `.gitignore`; Actuator sem contribuinte de ambiente, preservando o `people.mode` da EXE-10 via `ExecutionModeInfo`, com `LocalModeSmokeTest` ampliado). Efeito no Claude Code **PENDENTE**. **Nada `Concluído`.**

**Atualização (2026-12-09, 10:55; histórico quanto a esse tema):** a auditoria técnica independente da 3.4 foi tratada (ADR-0015 só nos nomes de teste; YAML inválido de uma skill; `PATH` em 6 skills); KIT-01/02/03/04/13 seguem **implementados na branch, validados por referência/comando/*parse* YAML, revisão final do autor pendente, sem prova de uso, não testados no Claude Code**; decisões de segurança do autor pendentes (merge, `git add`, Actuator). **Nada `Concluído`.**

**Atualização (2026-12-09, 10:10; histórico quanto à auditoria):** as 7 skills v1 foram **commitadas e publicadas** em `cea473b` na branch `feat/phase-3-4-agent-skills` (26 arquivos, +932/−30), **sem PR**; KIT-01/02/03/04/13 seguem **implementado na branch**, validação documental reportada, **revisão final do autor pendente**, **não** mergeado, **sem prova de uso**, **não** testado no Claude Code. **Nada `Concluído`.**

**Atualização (2026-12-09, 08:45; histórico quanto a commit/push):** o autor **aprovou o gate de fundamentação da 3.4 com ajustes** ([foundations §7](../agent-kit/foundations.md#7-decisão-do-autor-2026-12-09-0824)) e as **7 skills v1** foram implementadas na branch `feat/phase-3-4-agent-skills` (sem PR, sem commit nesta etapa). Linhas KIT-01/02/03/04/13 atualizadas: **implementado na branch**, validado por referência e comando; **não** revisado pelo autor, **não** mergeado, **sem prova de uso** (Fase 4), **não** testado no Claude Code. **Nada `Concluído`**: KIT-06/07 (prova de uso, "o que deu errado na v1") seguem sem registros reais; `kit-lint` (3.5) e validação real de permissões **PENDENTES**.

**Atualização (2026-12-09, 00:45; histórico, superada pela de 08:45 no que toca à 3.4):** a 3.3 foi **mergeada com ressalva** (PR #11, `9da76e6`); a 3.4 foi **iniciada** só com o rascunho de [fundamentação](../agent-kit/foundations.md), bloqueada pela revisão do autor; nenhuma skill existe. **Nada `Concluído`**: validação real no Claude Code **PENDENTE**.

**Atualização (2026-12-09, 00:25; histórico):** regras de permissão da 3.3 ajustadas por decisão do autor; níveis inalterados: schema ✔, CI de build ✔, **execução real no Claude Code PENDENTE**, aprovação da fatia: não. Nada `Concluído`.

**Atualização (2026-12-08, 23:58; histórico):** a 3.3 está **implementada e submetida à revisão** (revisão do autor em andamento, com pendências); níveis de validação em [data-and-permissions §5.1](../agent-kit/data-and-permissions.md): schema ✔, CI de build ✔, **execução real no Claude Code pendente**, aprovação do autor: não. Nada passou a `Concluído`.

**Atualização (2026-12-09, Fase 4.1):** `Position` implementado (ENT-03) e `POST /positions` implementado (API-06) — branch `feat/phase-4-1-position`, commit `c7746fa`; `./mvnw -B clean verify` BUILD SUCCESS (G3 99,39%). **Revisão humana pendente** para ambos; PR ainda não aberta/mergeada. Nenhum outro requisito desta matriz foi alterado por esta atualização.

**Atualização (2026-12-09, Fase 4.2):** `Employee` (ENT-01) e os quatro endpoints de colaborador (API-01…API-04) **implementados** na branch `feat/phase-4-2-employee`, com a migration `V3`. **Os testes foram escritos, mas NÃO foram executados** (nem `./mvnw verify`, ITs, ArchUnit, G1–G3, PIT ou smoke): o autor os executará. Nenhuma linha passou a `Concluído`; **revisão humana pendente**. Eventos de domínio são registrados no agregado, mas **não publicados** (outbox/Kafka: 4.3–4.5), então as verificações "evento real" (MSG-01/MSG-02) seguem como estavam. Detalhe e desvios: [sessão 4.2](../ai-sessions/2026-12-09-phase-4-2-employee.md).

**Atualização (2026-12-09, Fase 4.5):** na branch `feat/phase-4-5-kafka-consumers`, **implementado e validado por execução real** (rodada pelo autor, 2026-12-09): `./mvnw verify` → `BUILD SUCCESS`, **305 testes aprovados, 0 falhas/erros/ignorados** (94 domain, 62 application, 19 infrastructure, 4 interfaces, 126 app), JaCoCo G1 100%/97,58%, G2 100%/100%, G3 agregado 97,82%; `make up` + `make smoke` → **15/15**, PostgreSQL/Kafka/app saudáveis, `outbox_events` com 4 linhas `PUBLISHED`, `employee_events` com `EmployeeCreatedEvent` e `EmployeeStatusChangedEvent` (cada um com `event_id` distinto); perfil `local` (H2) validado sem `BadSqlGrammarException`. MSG-01…MSG-11, PER-04, DOC-02, EXE-02 e **EXE-11 confirmados** (ver linhas acima). Decisões específicas da ADR-0018 (retry bloqueante, retenção do DLT de 30 dias, comportamento sob broker indisponível, criação de tópicos pela aplicação) **seguem aguardando revisão humana** — a ADR permanece `Proposta`. Detalhe, arquivos e evidências: [sessão 4.5](../ai-sessions/2026-12-09-phase-4-5-kafka-consumers.md).

Todos os requisitos **M** do desafio têm linha na matriz com PRD/SPEC/ADR e verificação planejada. **Nada está `Concluído`.** Implementados no baseline da Fase 2 (revisão humana pendente): `Department` (ENT-02), `POST /departments` (API-05), esqueleto e verificações de arquitetura básicas, ambiente Java 21. **Fase 2b**: critérios de execução local EXE-01…EXE-10 verificados (EXE-11 pendente, EXE-09 a repetir no repositório real, EXE-12 parcial). Itens `Validado (spike)` provam a *viabilidade técnica* da decisão, não a entrega do requisito. O que **não** foi feito: nenhuma skill, Position/Employee, outbox, Kafka (no app e no Compose), CI, ArchUnit, commits. *(Texto original, histórico: preservado acima; as fatias 3.1–3.5 e 4.1 já aconteceram desde então — ver [AI_USAGE.md](../../AI_USAGE.md) e `docs/ai-sessions/` para o estado real e atualizado de cada uma; esta matriz não foi reconciliada linha a linha com todas elas nesta rodada, só com ENT-03/API-06.)*
