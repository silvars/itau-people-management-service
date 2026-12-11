# A-03 — Revisão de skills e instruções

> **Atualização de 2026-12-11:** a rodada 1 (abaixo) foi mantida; acrescentei a edição **v3** de `architecture-boundaries` (§1), o estado de `kit-lint` (P6) e a §5 com o que as Golden Tasks mostraram. Nenhuma skill nova foi criada. `kit-lint` **não** foi executado por mim **naquela atualização** **[superado pela §6]**.

> **Estado vigente (atualização de 2026-12-11, PR #30; detalhe na §6):** `python3 scripts/kit-lint.py` → OK e `scripts/test-kit-lint.sh` → 14/14 **foram executados** (pelo agente, na máquina do autor — não é relato do autor), e os checks `quality` e demais da PR #30 passaram no CI. O **carregamento real das skills pelo Claude Code continua sem nenhuma evidência** (F56-10 = `PENDING_EXTERNAL`). O texto abaixo é o registro histórico da rodada 1.

> Revisão por leitura (rodada 1 da Fase 5.6, **histórico**). **`kit-lint` e `test-kit-lint.sh` não foram executados por mim** (naquela rodada) (spec: o agente não roda scripts do projeto): as alterações abaixo **precisam** de `python3 scripts/kit-lint.py` verde, executado pelo autor, antes de serem aceitas. Metodologia: ciclo de [agent-kit-maintenance](../../../.claude/skills/agent-kit-maintenance/SKILL.md) (evidência de origem, exemplos reais, CHANGELOG, sem skill redundante).

## 1. O que foi revisado

| Arquivo | Resultado |
|---|---|
| `AGENTS.md` | **2 defasagens corrigidas** (ver §2) |
| `CLAUDE.md` | Só `@AGENTS.md`; sem alteração |
| `.claude/settings.json` | Contagem conferida (allow 20 / ask 40 / deny 51); sem alteração. Efeito real no Claude Code segue **PENDENTE** (`docs/agent-kit/data-and-permissions.md` §5.3) |
| `architecture-boundaries` | v1 → v2 → **v3 (2026-12-11)**: catálogo e regra 4 deixam de apontar a "lacuna" de `organizationDoesNotDependOnEmployee` (provada por `ModuleIsolationRuleProofTest`, GT-3) |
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
| P5 | Sem **prova de uso** das skills por agente **independente** | *(2026-12-11)* Parcialmente tratado: GT-1/2/3 foram executadas e registradas (§5), mas o agente é o mesmo modelo/ferramenta do projeto e as validações são relato do autor; **não** é independência estrita |
| P6 | `kit-lint` não foi reexecutado após as edições | Spec proíbe o agente de rodar scripts. *(2026-12-11)* O autor reportou `kit-lint` OK e `test-kit-lint.sh` 14/14 para as edições da rodada 1 (índice, F56-10); a edição **v3** de `architecture-boundaries` (§1) é posterior e **não** foi reexecutada **localmente**; *(2026-12-11, rodada de fechamento)* o CI da `main@d8e7803` (que contém a v3) executou `kit-lint` e `Testes do kit-lint` no job `quality` com `success` ([run 48720300161](https://github.com/silvars/itau-people-management-service/actions/runs/48720300161), `gh run view`) — evidência de CI, não execução local; comando local opcional para o autor: `python3 scripts/kit-lint.py && /bin/bash scripts/test-kit-lint.sh` |

## 4. Alinhamento com GT-1/GT-2/GT-3 (previsão da rodada 1; resultado real em §5)

| GT | Skills que o agente independente deve usar | Prontidão após esta revisão |
|---|---|---|
| GT-1 (domínio) | `architecture-boundaries` → `domain-modeling` → `testing-and-verification` | Pronta: escopo cobre `employee`; comando do PIT correto |
| GT-2 (Outbox/Kafka) | `event-driven-outbox` + `persistence-and-migrations` + `testing-and-verification` | Pronta; lacuna conhecida: ordem com ≥2 instâncias do relay não coberta por teste ([outbox-kafka-review](outbox-kafka-review.md) cenário 3) |
| GT-3 (qualidade/arquitetura) | `architecture-boundaries` + `testing-and-verification` + `agent-kit-maintenance` | Pronta; candidata natural: a **lacuna P-ArchUnit** (`organizationDoesNotDependOnEmployee` sem violação controlada registrada) |

## 5. O que as Golden Tasks mostraram sobre as skills (2026-12-11)

Fonte: os READMEs de [GT-1](golden-tasks/GT-1/README.md), [GT-2](golden-tasks/GT-2/README.md) e [GT-3](golden-tasks/GT-3/README.md); nada reexecutado por mim.

| GT | Skills efetivamente consultadas (segundo a GT) | Resultado | O que revelou sobre o kit |
|---|---|---|---|
| GT-1 | `domain-modeling`, `architecture-boundaries`, `testing-and-verification` | Diagnóstico negativo (sem alteração) | As regras "não force teste só para matar mutante equivalente" e "não crie abstração sem uso real" bastaram para **não** inventar mudança; a skill citou corretamente `Employee.restore` em uso (diferente de `Department.restore`, **P1** acima segue válido) |
| GT-2 | `event-driven-outbox`, `testing-and-verification`, `persistence-and-migrations` (+ `AGENTS.md`, `event-flow.md`, ADRs) | Teste unitário do contrato de logs `event.*`; lacuna real: `event.dead_letter_failed` sem cobertura | As skills indicaram o fluxo e o limite do que um teste unitário prova; a lacuna veio da leitura do código, não da skill (a skill `event-driven-outbox` **não** cita os logs `event.*` — sem edição nesta rodada, ver abaixo) |
| GT-3 | `architecture-boundaries`, `testing-and-verification`, `agent-kit-maintenance` | `ModuleIsolationRuleProofTest` + *fixture* | A regra 4 da própria skill apontava a lacuna (a skill funcionou como diagnóstico) e a GT a fechou; **efeito colateral:** a skill ficou desatualizada — corrigida aqui (v3, §1) |

**Limites (valem para as três):** execuções relatadas pelo autor sem log bruto; o agente é da mesma família do que escreveu as skills; GT-3 registra um desvio de processo (Git de escrita pontual, revertido) e GT-2 outro (`python3` por heredoc) — ambos nos próprios READMEs. **Não** provam que um agente *externo* decida melhor com as skills, nem que o Claude Code as carregue (**P4**, pendente).

**Problemas novos observados e não corrigidos:** (i) `event-driven-outbox` não menciona o contrato `event.*` de retry/DLT (`EmployeeEventsRetryLogger`, `EmployeeEventsRetryLoggerTest`); sugestão de CHANGELOG v4, **decisão do autor** (a skill já é extensa); (ii) o doc [docs/agent-kit/architecture-boundaries.md](../../agent-kit/architecture-boundaries.md) ainda abre com "versão **1** · estado: implementada na branch `feat/phase-3-4-agent-skills`" (rótulo histórico, não corrigido por ser cabeçalho de 3.4 já superado pelo CHANGELOG).

## 6. Rodada de fechamento (2026-12-11): o que foi executado e o que **não** pode ser afirmado

**Resumo vigente (2026-12-11), cada item com a sua origem:**

| Verificação | Resultado | Origem |
|---|---|---|
| `python3 scripts/kit-lint.py` | `OK: kit-lint sem violações bloqueantes` | **Execução local pelo agente** (máquina do autor), HEAD `a505c2c`; saída vista na sessão, **sem log versionado** |
| `/bin/bash scripts/test-kit-lint.sh` | 14 passaram, 0 falharam | idem |
| `kit-lint` e `Testes do kit-lint` no CI | job `quality` da PR #30 = `pass` ([run 48785473961](https://github.com/silvars/itau-people-management-service/actions/runs/48785473961), `gh pr checks 30`) | **CI**; não detalhei os passos individuais do job nesta revisão |
| Carregamento real das skills e efeito de `.claude/settings.json` no **Claude Code** | **sem evidência** | `PENDING_EXTERNAL`; `kit-lint` valida a estrutura dos arquivos, **não** prova que o Claude Code os carregou ou obedeceu |

Detalhe da execução local:

**Executado localmente pelo agente** (Python 3, máquina do autor): `python3 scripts/kit-lint.py` → `OK: kit-lint sem violações bloqueantes`; `/bin/bash scripts/test-kit-lint.sh` → **14 passaram, 0 falharam** (fixtures positivas e negativas do `kit-lint`). Isto cobre o item "kit-lint após a v3 de `architecture-boundaries`" que a rodada anterior deixara sem execução local. ShellCheck sobre os scripts do kit: ver [security-review §5](security-review.md).

**Prova de que as regras que a skill `architecture-boundaries` descreve realmente reprovam** (independente de qualquer agente carregar a skill): `ModuleIsolationRuleProofTest` (GT-3, fixture violadora detectada; agora também prova que a fixture **não** está nas classes de produção) e a Violation Injection **VI-1** reexecutada e arquivada ([violation-injection](violation-injection/README.md) §0.0): `LayerRulesTest` reprova `interfaces → domain` e volta a passar após a restauração.

**Não executado / não comprovável aqui (`PENDING_EXTERNAL`):** o carregamento real das skills pelo **Claude Code** e a aplicação efetiva de `.claude/settings.json` (permissões, negações de `merge`/`push`). Este ambiente é o GitHub Copilot (Copilot SDK no VS Code), não o Claude Code; **nenhuma skill foi "carregada" nem "aplicada" por mim como prova**. Roteiro para o autor, no Claude Code: abrir uma sessão no repositório, pedir uma tarefa que exija mover uma classe entre módulos e registrar (a) se a skill `architecture-boundaries` aparece como carregada, (b) se uma instrução `git push`/`merge` é bloqueada por `.claude/settings.json`; arquivar a transcrição em `docs/ai-sessions/`.

**Pendência técnica menor (não alterada para não contornar `agent-kit-maintenance`):** a skill `event-driven-outbox` (v3) afirma "chave de partição é o `aggregateId` (ordem por colaborador)" sem a ressalva de que, com ≥2 relays, a ordem pode inverter ([outbox-kafka-review §6](outbox-kafka-review.md)), e não cita o `OutboxRetentionJob`. Atualizar (versão + CHANGELOG + `kit-lint`) **depois** da decisão do autor sobre a ordem, para não editar duas vezes.
