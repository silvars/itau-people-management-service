# A-03 — Revisão de skills e instruções

> Revisão por leitura (rodada 1 da Fase 5.6). **`kit-lint` e `test-kit-lint.sh` não foram executados por mim** (spec: o agente não roda scripts do projeto): as alterações abaixo **precisam** de `python3 scripts/kit-lint.py` verde, executado pelo autor, antes de serem aceitas. Metodologia: ciclo de [agent-kit-maintenance](../../../.claude/skills/agent-kit-maintenance/SKILL.md) (evidência de origem, exemplos reais, CHANGELOG, sem skill redundante).

## 1. O que foi revisado

| Arquivo | Resultado |
|---|---|
| `AGENTS.md` | **2 defasagens corrigidas** (ver §2) |
| `CLAUDE.md` | Só `@AGENTS.md`; sem alteração |
| `.claude/settings.json` | Contagem conferida (allow 20 / ask 40 / deny 51); sem alteração. Efeito real no Claude Code segue **PENDENTE** (`docs/agent-kit/data-and-permissions.md` §5.3) |
| `architecture-boundaries` | v1 → **v2** |
| `domain-modeling` | v1 → **v2** |
| `application-use-cases` | v1 → **v2** |
| `persistence-and-migrations` | v1 → **v2** |
| `api-contract` | v2 → **v3** |
| `testing-and-verification` | v1 → **v2** |
| `secure-data-handling` | v1 → **v2** |
| `event-driven-outbox` | Revisada (v3); **sem alteração** — já cobre o adiamento por agregado, `BrokerUnavailableException`, `correlationId`, `initialDelayString` |
| `agent-kit-maintenance` | Revisada (v1); **sem alteração** |
| `docs/agent-kit/README.md` | 2 defasagens corrigidas (kit-lint "não existe"; checklist item 9) |

Nenhuma skill nova foi criada.

## 2. Problemas encontrados e alterações

| # | Onde | Problema (fato) | Evidência | Correção |
|---|---|---|---|---|
| 1 | `AGENTS.md` §Projeto | "Único módulo de negócio hoje: `organization` (`POST /departments`)" | Existem `Employee`, `Position`, Outbox e Kafka (módulos `domain/employee`, PRs #14–#21) | Texto atualizado: `organization` + `employee`, eventos via Outbox → Kafka |
| 2 | `AGENTS.md` regra 7 | "ADRs 0001–0017 estão `Proposta`" | `docs/adr/` vai até 0020, todas `Proposta` | "0001–0020" |
| 3 | `domain-modeling` | "Hoje só existe o módulo `organization`" | `domain/.../domain/employee/` (`Employee`, `EmployeeHiringService`, `Email`, `PersonName`, eventos) | Escopo atualizado |
| 4 | `domain-modeling` | Comando do PIT sem `clean test-compile` e "só relatório" | `domain/pom.xml` tem `mutationThreshold=90`; job `mutation` no CI; divergência já corrigida em `development-environment.md` (5.3) e **não** nesta skill | Comando e descrição alinhados |
| 5 | `persistence-and-migrations` | "Hoje há **uma** migration (V1) e **um** agregado" | `db/migration/V1…V6`; `Department`, `Position`, `Employee` | Estado atualizado; regra 4 sem "só `departments`" |
| 6 | `persistence-and-migrations` | Não registra as decisões de persistência da 5.2 (UPDATE condicional sem `@Version`; `logServerErrorDetail`) | ADR-0020 §1 e §3; `JpaEmployeeRepository` (`status <> :status`); `application.yml` (`!local`) | Regras 11 e 12 (citam a ADR como `Proposta`) |
| 7 | `testing-and-verification` | "Mensageria … hoje não existe"; "PIT é informativo, sob demanda"; "Não existe `kit-lint`"; "na Fase 5, PIT passa a ter limiar" | `OutboxRelayIT`, `OutboxToKafkaFlowIT`, `EmployeeEventsConsumerIT`; `mutationThreshold=90`; `scripts/kit-lint.py` no CI | 4 trechos corrigidos; menção aos jobs `mutation`, `clean-start`, `security` |
| 8 | `architecture-boundaries` | `organizationDoesNotDependOnEmployee` "vacuosa hoje (`employee` não existe)"; catálogo sem as regras Kafka e `useCasesDoNotDependOnEachOther` | `FrameworkIsolationRulesTest` (`domainAndApplicationDoNotKnowKafka`, `kafkaOnlyInMessagingPackage`), `DesignConventionsRulesTest`; `employee` existe | Catálogo completo; a regra de módulo agora registra a **lacuna** (sem violação controlada documentada) em vez de "vacuosa" |
| 9 | `secure-data-handling` | "(futuro) `gitleaks`"; "`gitleaks`, teste de ausência de PII e `kit-lint` **não existem** hoje" | Job `security` (Gitleaks, Trivy) e `dependency-review.yml`; `SensitiveDataInLogsIT`; `kit-lint` | Corrigido, sem prometer ausência universal de PII |
| 10 | `application-use-cases` | "publicar direto em broker (evento é Fase 4)" | `CreateEmployee` usa `DomainEventPublisher` → Outbox | Regra vigente descrita |
| 11 | `api-contract` | Não cobre 406/413 da 5.2 | ADR-0020 §5–6; `ProblemCode.NOT_ACCEPTABLE/PAYLOAD_TOO_LARGE`; `MvcErrorMappingIT`, `RequestBodyLimitIT` | Regra 11 + comando de validação |
| 12 | `docs/agent-kit/README.md` | "Ainda não existem: … `kit-lint`, golden tasks"; checklist 9 "(3.5, não existe)" | `scripts/kit-lint.py` roda no CI | Corrigido; golden tasks "definidas, sem execução registrada" |

Cada alteração de skill tem linha de CHANGELOG em `docs/agent-kit/<skill>.md` com a evidência de origem. A "falha da v1" registrada é **defasagem** em relação ao código — nenhuma regra estava errada por desenho.

## 3. Problemas observados e **não** corrigidos (pendentes / fora do escopo)

| # | Observação | Por que não alterei |
|---|---|---|
| P1 | `domain-modeling`: "`Department.restore` … manutenção em aberto para a Fase 4" — hoje só `DepartmentTest`/`PositionTest` usam `restore` de `Department`/`Position`; `Employee.restore` é usado pelo adaptador JPA | Requer decisão do autor (baseline-findings D.R); fora da revisão de defasagem |
| P2 | `domain-modeling`/`application-use-cases`: "reavaliar a fusão somente após a Fase 4" | A Fase 4 terminou, mas a decisão de fusão é do autor (D-11) e exige evidência de uso conjunto (GT) |
| P3 | Nenhuma skill cobre CI/segurança de pipeline (Gitleaks, Trivy, mutation) — a skill `testing-and-verification` só aponta | `docs/agent-kit/README.md` §3 decidiu **não** criar `ci-and-pipelines` (CI "é a defesa"); mantido |
| P4 | Carregamento real das skills e efeito de `.claude/settings.json` **no Claude Code** nunca foram validados | Depende de execução real pelo autor (S1–S8, casos 25–32); nada simulado |
| P5 | Sem **prova de uso** das skills por agente independente | É o objeto das Golden Tasks (próxima etapa, depende de execução) |
| P6 | `kit-lint` não foi reexecutado após as edições | Spec proíbe o agente de rodar scripts; **comando para o autor:** `python3 scripts/kit-lint.py && /bin/bash scripts/test-kit-lint.sh` |

## 4. Alinhamento com GT-1/GT-2/GT-3

| GT | Skills que o agente independente deve usar | Prontidão após esta revisão |
|---|---|---|
| GT-1 (domínio) | `architecture-boundaries` → `domain-modeling` → `testing-and-verification` | Pronta: escopo cobre `employee`; comando do PIT correto |
| GT-2 (Outbox/Kafka) | `event-driven-outbox` + `persistence-and-migrations` + `testing-and-verification` | Pronta; lacuna conhecida: ordem com ≥2 instâncias do relay não coberta por teste ([outbox-kafka-review](outbox-kafka-review.md) cenário 3) |
| GT-3 (qualidade/arquitetura) | `architecture-boundaries` + `testing-and-verification` + `agent-kit-maintenance` | Pronta; candidata natural: a **lacuna P-ArchUnit** (`organizationDoesNotDependOnEmployee` sem violação controlada registrada) |
