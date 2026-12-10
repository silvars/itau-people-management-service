# Plano de execução por fases

> **Consolidada v0.2 — aguardando revisão final.** Segue AGENT_EXECUTION §12/§14. D-04 (aprovada): as salvaguardas essenciais entram no **fim da Fase 3** (antes da implementação guiada) e a Fase 5 as endurece e **prova** com *violation injection*. Motivo: implementar a Fase 4 inteira sem ArchUnit/CI contraria a própria tese do projeto.

## Regras transversais

- **Um PR por fatia/fase**, branch `phase-N/<tema>`, merge **somente pelo humano**; histórico preservado (D-13).
- Commits convencionais (`feat:`, `docs:`, `test:`, `chore:`) com trailers `Agent:`, `Skills:`, `Session:` quando houver agente.
- **Gate humano** ao fim de cada fase (decisão arquitetural, de segurança ou de escopo ⇒ aguardar revisão).
- `AI_USAGE.md` e `docs/ai-sessions/README.md` atualizados **no fim de cada fase**, só com fatos.
- Projeto compilável e verificável ao fim de cada fase (a partir da 2).

## Critério transversal de aceite: execução local (EXE-01…EXE-12)

Vale para **toda** fase e todo PR a partir da 2b ([PRD §7A](../prd.md#7a-critérios-de-aceite-de-execução-local-bloqueantes), [ADR-0016](../adr/0016-execution-modes-local-and-compose.md)): `make local` (sem Docker) e `make up` (completo) devem continuar subindo e passando `make smoke`; README e troubleshooting atualizados na mesma mudança. **Gates por fase**: 2b ✅ (EXE-01…08, 10); 3 → job `clean-start` no CI (EXE-09 automático); **4.5 → Kafka no Compose com healthcheck, tópico e fluxo de evento no smoke (EXE-11) — ✅ confirmado por execução real** (`make up` + `make smoke` 15/15, branch `feat/phase-4-5-kafka-consumers`); 6 → clean start no repositório real e tempos finais (EXE-09, EXE-12).

## Visão geral

| Fase | Tema | Skills | Entregável principal |
|---|---|---|---|
| 0 | Inspeção e planejamento | — | Relatório, matriz, decisões ([phase-0-report](phase-0-report.md)) ✅ aprovada |
| 1 | Especificação | — | PRD, SPEC, ADRs, planos, spike ✅ consolidada v0.2 — **aguarda revisão final** |
| 2 | Baseline **sem skills** | nenhuma (deliberado) | Esqueleto + fatia `Department` ponta a ponta — ✅ **encerrada e aprovada pelo autor** (revisão aplicada) |
| 2b | **Execução local** (H2 + Compose), README, smoke e clean start | nenhuma | ✅ **encerrada e aprovada pelo autor** (Kafka no Compose pendente, obrigatório) — [sessão](../ai-sessions/2026-12-08-phase-2b-local-run.md) |
| 3 | Criação do kit + guardrails essenciais | 1–7, 9 (v1) | Skills v1, `AGENTS.md`, permissões, ArchUnit/Spotless/JaCoCo/CI/gitleaks |
| 4 | Implementação guiada pelo kit | todas | `Position`, `Employee`, outbox, Kafka, consumidores, API completa |
| 5 | Endurecimento e prova | `agent-kit-maintenance` | PIT, supply chain, kit-lint/golden tasks, *violation injection* |
| 6 | Validação final | — | Docker/compose, Swagger, README, diagramas, matriz final |

## Fase 2 — Baseline sem skills

> **Status (2026-12-08, atualizado ~22:05): Fase 2 (e 2b) tecnicamente encerradas e APROVADAS pelo autor** — revisão do baseline aplicada (PR #5), commits e PRs mergeados, clean start OK no GitHub. Texto original do status abaixo, preservado: **"executada, aguardando revisão do autor."** Evidências: [sessão](../ai-sessions/2026-12-08-phase-2-baseline.md) e [achados](../ai-sessions/baseline-findings.md). Critérios de aceite abaixo: build verde ✅, `POST /departments` contra PostgreSQL real ✅, domínio e aplicação sem framework ✅ (`bannedDependencies`), IT de rollback ✅, cobertura medida ✅, sessão registrada ✅, **lista de achados humanos ⏳ pendente**, commit com `Skills: none` ⏳ **pendente de autorização** *(estes dois itens, no texto original, foram cumpridos depois: revisão registrada em `baseline-findings` §B e commits autorizados — ver `AI_USAGE.md` §3.1)*. Nada da Fase 3 foi iniciado.

- **Objetivo**: ter código real e inspecionável feito por agente *sem* skills, para observar falhas reais; criar o esqueleto mínimo.
- **Pré-requisitos**: revisão final do autor da Fase 1 consolidada. ✅ já atendidos: Java 21 instalado (SDKMAN; padrão da máquina segue 17 — usar `sdk use java 21.0.13.1+2-tem` ou `.sdkmanrc`), Docker daemon ativo, **spike do Boot 4.2.0 concluído** ([evidência](spikes/boot-4.2-spike.md)).
- **Arquivos**: `pom.xml` (parent), 5 módulos, `mvnw`, `.sdkmanrc`, `.gitignore`, `.editorconfig`; `domain/organization/{Department,DepartmentName,CostCenterCode,DepartmentRepository}`; use case `CreateDepartment`; adaptador JPA + `V1__create_organization.sql`; `DepartmentController`; testes unitários + IT com Testcontainers; `docker-compose.yml` mínimo (só PG).
- **Skills**: nenhuma — e isso é registrado como decisão.
- **Critérios de aceite**:
  - `./mvnw verify` verde em Java 21; `POST /departments` funciona contra PostgreSQL real (IT).
  - Domínio **e aplicação** sem dependência de framework (compilam só com JDK); casos de uso com transação via marcadores (ADR-0015), com IT de rollback.
  - Cobertura **medida e reportada** (G1–G3 sem bloqueio nesta fase).
  - Sessão registrada (nota em `docs/ai-sessions/`) com ferramenta/modelo reais; commit(s) com trailer `Skills: none`.
  - **Revisão humana do código** produz uma lista de **achados reais** (pode ser curta; não fabricar) em `docs/ai-sessions/…-baseline-findings.md`.
- **Não faz**: ArchUnit, CI, skills, eventos.

## Fase 3 — Criação do kit + guardrails essenciais

> **Plano detalhado: [phase-3-plan.md](phase-3-plan.md) — APROVADO COM AJUSTES pelo autor (2026-12-08, ~22:13); execução por fatia, cada operação Git/GitHub com instrução explícita.** *(Texto original: "proposta, aguardando liberação explícita do autor. Nada da Fase 3 foi iniciado.")* Estado atual *(2026-12-09, ~13:55)*: `main` em `d846a53` (PR #12 mergeado: **3.4 — 7 skills v1 concluída**). **3.5**: `scripts/kit-lint.py`, `scripts/test-kit-lint.sh` e a skill 9 `agent-kit-maintenance` **criados e validados localmente** (working tree, sem commit/push/PR); `agent-kit-maintenance` **aplicada uma vez** ao kit (achado real corrigido); CI e pre-commit integrados. Carregamento real das skills em Claude Code/Copilot CLI segue **PENDENTE**. Detalhe: [phase-3-plan §3.5](phase-3-plan.md) e [nota da sessão](ai-sessions/2026-12-09-phase-3-5-kit-lint.md). Estado de 10:10 *(histórico)*: `main` em `9da76e6`; **3.3 mergeada com ressalva**; **3.4**: gate aprovado pelo autor com ajustes (08:24) e **7 skills v1 commitadas e publicadas em `cea473b`** (branch `feat/phase-3-4-agent-skills`, sem PR; revisão final do autor pendente; sem prova de uso); 3.5 não iniciada. Estado de 08:45 *(histórico)*: **3.4**: gate aprovado e **7 skills v1 implementadas no working tree da branch** (sem commit/PR; não revisadas; sem prova de uso). Estado de 00:45 *(histórico)*: **3.4 iniciada** só com o rascunho de fundamentação, bloqueada pela revisão do autor, sem PR. Estado de 00:25 *(histórico)*: igual ao de 23:58, e as regras de permissão da 3.3 foram ajustadas por decisão do autor (00:15); validação em execução real no Claude Code **PENDENTE**; 3.3 não aprovada nem mergeada. Estado de 23:58 *(histórico)*: igual ao de 23:50, exceto a fatia 3.3, **implementada e submetida à revisão** do autor (PR #11 aberto; revisão em andamento, com pendências; não aprovada, não mergeada; validada por schema e CI de build; **validação no Claude Code pendente**). Estado de 23:50 *(histórico)*: **`main` em `5246c19`; fatias 3.1 (ArchUnit, PR #9) e 3.2 (Spotless, JaCoCo G1–G3, CI `build-test`/`quality`, hooks; PR #10, escopo menor que o do plano) mergeadas; fatia 3.3 (`AGENTS.md`, `CLAUDE.md`, `.claude/settings.json`) implementada e validada só na branch (PR #11 aberto, não revisado, não mergeado); 3.4 e 3.5 não iniciadas; segurança no CI, `clean-start` no CI, Dependabot, PR template e `CODEOWNERS` pendentes.** Detalhe por fatia: [phase-3-plan](phase-3-plan.md). Estado de 22:53 *(histórico)*: **`main` em `28b8aa3` (merge do PR #8); fatia 3.1 não iniciada.** Estado de 22:38 *(histórico)*: **Etapa A mergeada na `main` (PR #7, merge `a4d1ddc`); fatia 3.1 não iniciada (proposta em revisão, sem código).** Estado de 22:25 *(histórico)*: **Etapa A commitada (`14196c1`) e publicada em `docs/phase-3-plan-approval`, PR não criado; revisão aprovada em conteúdo com ajustes ainda sem commit; fatia 3.1 não iniciada.** *(Texto de ~22:13, histórico: "Etapa A em revisão".)* A seção 0 do plano prevalece sobre o texto abaixo.

- **Objetivo**: transformar achados reais (e ADRs) em skills v1 e travas automáticas.
- **Arquivos**: `.claude/skills/{architecture-boundaries,domain-modeling,application-use-cases,persistence-and-migrations,api-contract,testing-and-verification,secure-data-handling}/SKILL.md`; `docs/agent-kit/{README,<skill>}.md`; `AGENTS.md`, `CLAUDE.md`; `.claude/settings.json`; `.github/{workflows/ci.yml,PULL_REQUEST_TEMPLATE.md}`; `.githooks/pre-commit`; ArchUnit; Spotless; JaCoCo; enforcer; gitleaks; `scripts/{check-migrations-immutable,kit-lint}`; `agent-kit-maintenance` ao final.
- **Skills usadas para construir**: nenhuma das criadas, até existirem; `agent-kit-maintenance` é aplicada na 1ª revisão de uma skill (fim da fase).
- **Critérios de aceite**:
  - Cada skill tem `SKILL.md` + doc dos 14 itens + CHANGELOG com a **falha real** que a motivou (ou marcada "derivada de política").
  - ArchUnit passa no código do baseline; se não passar, as correções são feitas e **registradas**.
  - `kit-lint` verde; CI verde em PR; pre-commit instalado via `scripts/install-hooks.sh`.
  - `.claude/settings.json` com `deny` verificado pelo `kit-lint`.
  - Skills carregam em Claude Code **e** Copilot (verificação manual registrada: listar skills em cada ferramenta).

## Fase 4 — Implementação guiada pelo kit

Fatias (um PR cada), sempre começando por `architecture-boundaries`:

| Fatia | Conteúdo | Skills |
|---|---|---|
| 4.1 | `Position` (comparação direta com o baseline `Department`) | 1–6 |
| 4.2 | `Employee` (agregado, VOs, `EmployeeHiringService`), `POST/GET/DELETE`, search, migrations V2 | 1–7 |
| 4.3 | **Baseline controlado do outbox** (branch descartável arquivada) → skill 8 v1 — ✅ concluída: baseline em `experiment/phase-4-3-outbox-baseline` (descartável, não mergeada), skill `event-driven-outbox` criada em `feat/phase-4-3-event-driven-outbox-skill`; detalhe na [nota da sessão](../ai-sessions/2026-12-09-phase-4-3-outbox-baseline.md) | — → 8 |
| 4.4 | Outbox + relay + `EmployeeCreatedEvent`/`EmployeeStatusChangedEvent` — ⚠️ **escopo reduzido por instrução explícita do autor e já entregue**: outbox real + relay (polling, lote, `SKIP LOCKED`, tentativas, estados) + integração real em `CreateEmployee`/`DeactivateEmployee`; `MessagePublisher` só com um adaptador placeholder (log). **Divergência documental corrigida na 4.5:** a versão anterior desta linha atribuía à 4.4 também o `MessagePublisher` Kafka/in-process, os consumidores (log + `employee_events`) e os ITs de idempotência/concorrência contra Kafka real; isso **nunca foi entregue na 4.4** e pertence à 4.5 (linha abaixo). Detalhe: [nota da sessão](../ai-sessions/2026-12-09-phase-4-4-transactional-outbox.md) | 1,3,4,8,7 |
| 4.5 | **Kafka, consumidores, idempotência e DLT**: `MessagePublisher` com adaptadores `KafkaMessagePublisher` (perfil `kafka`) e `InProcessMessagePublisher` (perfil `inprocess`, só `local`); consumidores de `EmployeeCreatedEvent`/`EmployeeStatusChangedEvent` → caso de uso `RecordEmployeeHistory` → `employee_events` (migration `V5`, idempotência por `event_id UNIQUE`); retry com *backoff*, classificação de erros e **DLT**; relay que distingue broker indisponível (não consome tentativa) de mensagem recusada; **Kafka no `docker-compose.yml` (healthcheck, tópico com retenção de 7 dias, `depends_on`) e fluxo de evento no `smoke.sh` (EXE-11)**; ITs com **PostgreSQL + Kafka reais** (Testcontainers): publicação, consumo, reentrega, falha temporária, DLT, broker indisponível/recuperado, isolamento e fluxo Outbox → Relay → Kafka → Consumidor. ✅ **Implementada e validada por execução real** (rodada pelo autor, 2026-12-09): `./mvnw verify` `BUILD SUCCESS`, 305 testes aprovados (0 falhas/erros/ignorados), JaCoCo G1 100%/97,58%, G2 100%/100%, G3 agregado 97,82%; `make up` + `make smoke` 15/15 (PostgreSQL/Kafka/app saudáveis, `outbox_events` com 4 linhas `PUBLISHED`, `employee_events` com os dois tipos de evento, idempotência íntegra). Decisões novas: [ADR-0018](../adr/0018-kafka-retry-dlt-and-broker-unavailability.md) (itens específicos aguardam revisão humana — ver a ADR); desenho e fluxos: [event-flow](../architecture/event-flow.md); nota: [sessão 4.5](../ai-sessions/2026-12-09-phase-4-5-kafka-consumers.md) | 8,7 |
| 4.6 | Versionamento, OpenAPI + teste de contrato, Actuator, logs estruturados, correlação — ✅ **implementada e validada pelo autor** (`./mvnw verify` e smoke confirmados em 2026-12-10, após 3 rodadas de correção de `StructuredLoggingIT` — ver [nota da correção](../ai-sessions/2026-12-09-phase-4-6-structured-logging-fix.md); branch `feat/phase-4-6-api-observability`). Auditoria do `API-Version` existente → parser estrito e rotas todas versionadas; OpenAPI documentado por operação com exemplos, **teste de contrato estrutural** e **snapshot `docs/api/openapi.json` gerado em 2026-12-10** (teste por *diff* contra o snapshot ainda não existe); erros com `correlationId`; liveness/readiness separados e health do Kafka (fora da readiness); logs JSON no perfil `docker`; correlação HTTP → outbox (`V6`) → header Kafka → consumidor; healthchecks do compose/Dockerfile ajustados; skills `api-contract` (v2) e `event-driven-outbox` (v2) atualizadas pelo ciclo `agent-kit-maintenance` em 2026-12-10. Decisões: [ADR-0019](../adr/0019-api-governance-and-operational-observability.md) (aceita, revisada pelo autor em 2026-12-10); guia: [observability](../architecture/observability.md); nota: [sessão 4.6](../ai-sessions/2026-12-09-phase-4-6-api-governance-observability.md). **Fora desta fatia (não implementado)**: métricas Micrometer/`prometheus`, tracing distribuído — planejamento registrado em [Fase 7 (backlog)](#fase-7-backlog--métricas-micrometer-e-tracing-distribuído) | 5,8,7 |

- **Critérios de aceite (por fatia)**: `./mvnw verify` verde; PR com skills usadas, evidência e "como eu explicaria"; ITs de falha do outbox na 4.4/4.5; skills ajustadas quando erradas, com CHANGELOG e `AI_USAGE.md` atualizado; **≥ 1 intervenção real registrada por problema real** (sem cota).
- **Fim da fase**: todos os RF/RN do PRD com teste; **G1/G2 ≥ 90%** (por módulo, testes unitários) e **G3 ≥ 80%** agregado, conforme [ADR-0010](../adr/0010-testing-strategy-and-coverage.md); PIT do `domain` executado como relatório não bloqueante.

## Fase 5 — Endurecimento e prova

- PIT **somente no `domain`**: com o *mutation score* real medido, definir o limiar bloqueante (alvo inicial 70%, ajustável); mutation de `application`/`infrastructure`/aplicação inteira fora do escopo (nova ADR). Trivy, dependency-review, Dependabot, `kit-evals` (GT-1…GT-3) com ≥3 execuções registradas, *violation injection* (tabela em [safeguards-strategy §4](safeguards-strategy.md)), revisão de skills pela `agent-kit-maintenance`.
- **Aceite**: cada violação injetada **derruba** o CI (links de execução como evidência); resultado das golden tasks registrado, inclusive falhas; skills ajustadas com motivo.
- **Etapa 5.1 (2026-12-10, aprovada pelo autor)**: testes de prova (sem mudança de produção) contra PostgreSQL/Kafka reais confirmaram 6 gaps reais — desativação concorrente de colaborador terminando em 500 (A2); ordem do outbox por agregado quebrada após falha não transitória (M1); HTTP 406 sem o contrato de erro padrão (B1); corpo de requisição sem limite de tamanho (B2); PII em log do driver/Hibernate e do `ApiExceptionHandler` (B4, dois pontos). Dois gaps hipotetizados foram **descartados** por evidência real: unicidade de e-mail sob corrida (já correta) e duas instâncias do relay (`SKIP LOCKED` funciona). Execução real reportada pelo autor: 20 testes, 6 falhas (as evidências acima), 0 erros.
- **Etapa 5.2 (2026-12-10, aprovada pelo autor)**: os 6 gaps confirmados foram corrigidos — ver [ADR-0020](../adr/0020-phase-5-quality-hardening-fixes.md) para as decisões de implementação. Testes da 5.1 preservados sem alteração de asserção; 1 teste unitário novo (`DeactivateEmployeeTest`) para o caminho "perdeu a corrida". **Correções não validadas por execução real nesta etapa** (restrição operacional: o autor valida localmente com `./mvnw verify`, `make up`/`make smoke`, gitleaks/Trivy e PIT — comandos no relato da sessão).

## Fase 6 — Validação final

- Build limpo (`./mvnw clean verify`), cobertura, migrations em banco vazio, `docker compose up` com fluxo ponta a ponta (criar departamento/cargo → colaborador → evento → histórico → inativar → evento), perfil `local` sem Docker, Swagger, outbox sob Kafka parado, README, diagramas (`docs/architecture/`), `defense-notes.md`, `AI_USAGE.md` completo, matriz de rastreabilidade final.
- **Aceite**: AGENT_EXECUTION §13 integralmente, com **cada linha da matriz com evidência verificável**; varredura de segredos/PII limpa; repositório público com histórico e PRs.

## Fase 7 (backlog) — Métricas Micrometer e tracing distribuído

**Planejamento registrado na fatia 4.6, por instrução do autor; nada aqui está implementado.** Entra como fatia própria de uma fase futura (após a Fase 6), com ADR dedicada antes do código — não decidir o desenho de métrica em um PR de implementação.

- **API** (`management.endpoints.web.exposure.include` ganhando `metrics,prometheus`, hoje só `health,info` — ADR-0019): `http.server.requests` (padrão do Micrometer/Spring MVC) com as tags já disponíveis (`uri`, `method`, `status`, `outcome`); contador dedicado para respostas `UNSUPPORTED_API_VERSION` (`api.version.rejected`, com a tag `version` do valor recebido antes de ser rejeitado — cuidado para não estourar cardinalidade com valores arbitrários do cliente).
- **Kafka** (`KafkaMessagePublisher`, `EmployeeEventsKafkaListener`): contadores de publicação por resultado (`kafka.publish.acked`/`kafka.publish.broker_unavailable`/`kafka.publish.failed`, tag `eventType`), *timer* de latência de publicação (ack do broker), contador de mensagens consumidas por resultado (`kafka.consume.recorded`/`kafka.consume.duplicate_ignored`/`kafka.consume.dead_lettered`), e lag do consumidor (via o próprio `KafkaAdmin`/métricas nativas do cliente, expostas pelo registro do Micrometer do Spring Kafka).
- **Outbox** (`OutboxRelay`): gauge `outbox.pending` (contagem de linhas `PENDING`), contadores `outbox.published`/`outbox.failed`, contador `outbox.purged` (quando a retenção do spec §7.6 for implementada); contador `history.duplicate_ignored` (consumidor, já logado hoje como `event.duplicate_ignored` — a métrica apenas espelha o mesmo evento, sem introduzir uma nova regra).
- **Tracing distribuído**: `eventId`/`eventType`/`employeeId` no MDC (hoje só `correlationId`); avaliar Micrometer Tracing (Brave ou OpenTelemetry) só depois das métricas acima — decisão de ferramenta cabe à ADR desta fase futura, não a este planejamento.
- **Fora deste planejamento**: alertas, dashboards e limiares (SRE/operação, não desenvolvimento); cardinalidade de tags não listada acima exige revisão antes de implementar (risco conhecido de métricas do Micrometer: tag de alta cardinalidade degrada o backend de métricas).

## Dependências críticas e riscos de cronograma

| Item | Risco | Plano |
|---|---|---|
| Spike Boot 4.2 | ✅ **Concluído** (sem bloqueios); arestas só no projeto real | Boot 4.1.3 como retorno reversível |
| Docker local | ✅ Daemon ativo; pode ser desligado entre sessões | Verificar `docker info` antes de cada fase; CI como fonte da verdade |
| Execução de golden tasks | Custo/tempo | Escopo de 3 tarefas, ≥3 repetições, manual |
| Exportar sessões | Ferramenta pode não exportar | Evidência alternativa (commits/PRs/notas) declarada |
