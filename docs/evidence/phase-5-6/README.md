# Fase 5.6 — Final Quality, Compliance & Engineering Proof: índice de evidências

> Branch: `feat/phase-5-6-final-quality-compliance-proof` (base `main@3e164a7`). Especificação: `fase-5-6-final-quality-compliance-engineering-proof.md` (entregue pelo autor fora do repositório).
> Regra deste índice: só aponta para evidência **real e rastreável**. "Documentado" ≠ "executado"; "workflow configurado" ≠ "check exigido para merge". Item sem evidência fica **PENDENTE**.

## 1. Diagnóstico (2026-12-10, antes de qualquer entrega)

Feito só por leitura (arquivos, `git`, `gh` somente leitura). O agente **não** executou Maven, Docker, testes nem scripts do projeto (spec §2).

### 1.1 Pré-requisitos (spec §3)

| Pré-requisito | Estado | Evidência |
|---|---|---|
| Fases 1–5.5 concluídas | Registradas como concluídas em [execution-plan](../../engineering/execution-plan.md); Fase 5.4/5.5 mergeada pela PR #24 (`3e164a7`) | `git log origin/main`; PR #24 `MERGED` 2026-12-11T00:53:05Z |
| CI 5.4/5.5 verde no GitHub | **Comprovado** para a `main@3e164a7` e para a PR #24 | `gh api …/commits/3e164a7/check-runs`: `build-test`, `quality`, `mutation`, `clean-start`, `security` e SonarCloud — todos `success`. Run da `main`: [48685472492](https://github.com/silvars/itau-people-management-service/actions/runs/48685472492) |
| Dependency Review executado em PR | **Comprovado** | PR #24: `d9e58af` [48681702897](https://github.com/silvars/itau-people-management-service/actions/runs/48681702897) e `bbb1a38` [48685236166](https://github.com/silvars/itau-people-management-service/actions/runs/48685236166) — `success` |
| Resultados Mutation / Clean Start / Security | Disponíveis no CI (acima) e descritos em [execution-plan, Fase 5.4/5.5](../../engineering/execution-plan.md); execução local completa do autor em `validation-logs/20261210-185935-91813-full/` (**ignorada pelo Git**, só na máquina do autor) | §1.3 |
| Working tree | Limpa ao criar a branch; só ignorados (`target/`, `validation-logs/`, `docker-validation.log`, `.github/modernize/`) | `git status --ignored -s` |
| Docs e skills atualizadas até a 5.5 | **Parcial** — há divergências (§1.2) | — |

### 1.2 Achados do diagnóstico (a tratar no gate indicado)

| # | Achado | Gate / backlog |
|---|---|---|
| D1 | **`main` não tem branch protection nem ruleset** (`gh api …/branches/main/protection` → 404 "Branch not protected"; `…/rulesets` → `[]`). Hoje os checks do CI **rodam e passam, mas nenhum é exigido para merge**. Só o autor configura (UI). | B-02 / F56-06 |
| D2 | `AI_USAGE.md` §6 diz "Sem registros ainda de prompts"; a spec exige 2 prompts bem-sucedidos + 1 malsucedido **do histórico real**. O histórico existe (sessões locais do Copilot); escolher e validar os casos depende do autor. | A-01 / F56-01 |
| D3 | As golden tasks **planejadas** em [agent-kit-plan](../../engineering/agent-kit-plan.md) (GT-1 reativar colaborador, GT-2 campo opcional, GT-3 consumidor) **divergem** das desta spec (GT-1 domínio, GT-2 Outbox/Kafka, GT-3 qualidade/arquitetura). Não existe `kit-evals/` nem registro de execução (`docs/ai-sessions/README.md`, seção "Execuções de golden tasks"). | A-02 / F56-02..04 |
| D4 | [docs/agent-kit/README.md](../../agent-kit/README.md) (linhas 34 e 68) ainda diz que `kit-lint` e golden tasks "não existem"; `kit-lint` existe e roda no CI. | A-03, B-09 |
| D5 | [execution-plan](../../engineering/execution-plan.md) tem "Fase 6 — Validação final"; a spec diz que o **roadmap termina na 5.6**. Reconciliar sem inventar fase. | B-09 |
| D6 | PRD e SPEC estão "Consolidada v0.2 — aguardando revisão final"; ADRs 0001–0020 estão `Proposta` (correto até o autor aprovar). | B-08, B-09 |
| D7 | ADR-0020 está `Proposta` (status correto) e cobre só a Fase 5.2; falta seção explícita de critérios de aceitação (B-08). | B-08 / F56-11 |
| D8 | O `validate.sh --full` local (2026-12-10 18:59) teve `local-mode-smoke` **FAIL** (etapa não obrigatória); a causa raiz foi corrigida em `scripts/smoke.sh` (execution-plan, 5.4/5.5), **sem reexecução registrada** do kit completo depois da correção. `shellcheck`, `gitleaks` e `trivy` ficaram `NOTRUN` localmente (rodaram no CI). | B-03, B-05 |
| D9 | Dependabot: a PR #25 foi **mergeada** (`3f84798`, 2026-12-11T01:17Z) **com o check `mutation` em `FAILURE`** (`wget: Failed to fetch …apache-maven-3.10.3-bin.zip`, download do Maven Wrapper — falha de infraestrutura); a #26 segue aberta. Isso é **prova empírica** de D1. A `main` avançou depois da criação desta branch (que está em `3e164a7`). | B-02, B-04 |

**Resolução na rodada 1:** D3 (golden tasks antigas marcadas *superadas*; GT-1/2/3 da spec preservadas), D4 (índice do kit) e D5 (Fase 6 absorvida pela 5.6) **corrigidos em documentação**; D7 **tratado** (riscos e critérios de aceitação na ADR-0020, status `Proposta` mantido); D6 **mantido** (PRD/SPEC v0.2 e ADRs `Proposta` aguardam aprovação do autor). **Abertos:** D1 (branch protection — proposta em [ci-blocking-evidence](ci-blocking-evidence.md), aguarda autorização), D2 (casos do `AI_USAGE` — candidatos em [ai-usage/candidates.md](ai-usage/candidates.md)), D8 e D9.

### 1.3 Execuções reais já existentes (candidatas a B-03; **ainda não consolidadas**)

| Execução | Onde | Observação |
|---|---|---|
| CI da PR #24 (`d9e58af`), 7 checks verdes | [run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851) | Rodadas anteriores falharam por achados reais do Trivy ([48677624093](https://github.com/silvars/itau-people-management-service/actions/runs/48677624093) em `7dbb5f7`, [48680979159](https://github.com/silvars/itau-people-management-service/actions/runs/48680979159) em `b14b064`): evidência de que o gate **detecta** (não de que bloqueia o merge, ver D1) |
| CI da `main@3e164a7` pós-merge | [run 48685472492](https://github.com/silvars/itau-people-management-service/actions/runs/48685472492) | Candidata a B-04 |
| CI da `main@3f84798` (merge da PR #25, **depois** da criação da branch) | [run 48688854209](https://github.com/silvars/itau-people-management-service/actions/runs/48688854209) | `success` em 2026-12-11; a PR #25 foi mergeada com `mutation` vermelho no head (ver [ci-blocking-evidence](ci-blocking-evidence.md) §2) |
| Validation Kit `--full` local | `validation-logs/20261210-185935-91813-full/` (não versionado) | 1 etapa não obrigatória falhou (D8) |

## 2. Status do backlog

Legenda: **PENDENTE** · **PARCIAL** · **PRONTO (doc)** = documento escrito e revisável, **sem** execução/aprovação humana ainda · **CONCLUÍDO** = evidência rastreável anexada e validada.
*"PRONTO (doc)" não significa validado: `kit-lint`, `./mvnw verify` e a revisão do autor ainda não ocorreram sobre estas alterações.*

| ID | Entrega | Status (rodada 1) | Artefato | Depende de |
|---|---|---|---|---|
| F56-01 | `AI_USAGE.md`: 2 sucessos, 1 falha, intervenções, decisões não delegadas | **PENDENTE** — candidatos levantados, `AI_USAGE.md` **não alterado** | [ai-usage/candidates.md](ai-usage/candidates.md) | Sua escolha e confirmação |
| F56-02..04 | Golden Tasks GT-1/2/3 | **PENDENTE**; reconciliação com o `agent-kit-plan` **feita** (antigas marcadas superadas) | [agent-kit-plan](../../engineering/agent-kit-plan.md) | Execução por agente independente |
| F56-05 | Violation Injection (≥3) | **PENDENTE** | — | Você executa os comandos |
| F56-06 | CI bloqueante + Dependency Review | **PARCIAL (atualizado 2026-12-10 ~22:46)**: ruleset `main-protect` **criado** (`enforcement: active`, sem bypass) bloqueando deleção e force-push e exigindo PR para a `main` — mas **sem regra `required_status_checks`**: nenhum job do CI é exigido para aprovar o merge. Proposta de checks obrigatórios ainda **não aplicada** | [ci-blocking-evidence.md](ci-blocking-evidence.md) §6 | Sua decisão: adicionar `required_status_checks` ao ruleset |
| F56-07 | ≥3 execuções reais | **PENDENTE** (candidatas em §1.3) | — | Você |
| F56-08 | `main` 100% verde no commit verificado | **PARCIAL**: `main@3e164a7`, `main@3f84798` e `main@df02036` (PR #26, mais recente) verdes; commit final da fase pendente | [ci-blocking-evidence §5](ci-blocking-evidence.md) | Merge autorizado |
| F56-09 | Validação final reproduzível | **PENDENTE** | — | Você executa |
| F56-10 | Revisão de skills/instruções | **PRONTO (doc) — `kit-lint` executado pelo autor, OK**: `python3 scripts/kit-lint.py` sem violações bloqueantes; `scripts/test-kit-lint.sh` 14/14 | [skills-review.md](skills-review.md) | Sua revisão de conteúdo (ver §3 do relatório da rodada 2) |
| F56-11 | ADR-0020 | **PRONTO (doc)**: segue `Proposta`; riscos e critérios de aceitação adicionados | [ADR-0020](../../adr/0020-phase-5-quality-hardening-fixes.md) | Aprovação formal do autor |
| F56-12 | Sincronização documental | **PARCIAL**: divergências D3–D5 e outras corrigidas (lista no relatório); PRD/SPEC v0.2 seguem "aguardando revisão final" | [report-round-1.md](report-round-1.md) | Sua revisão |
| F56-13 | Revisão de segurança | **PRONTO (doc)** | [security-review.md](security-review.md) | Revisão do autor |
| F56-14 | Revisão Outbox/Kafka | **PRONTO (doc)**; 3 inferências **[I]** pendentes de teste | [outbox-kafka-review.md](outbox-kafka-review.md) | Revisão do autor; testes futuros |
| F56-15 | Diagramas | **PRONTO (doc)**; sintaxe Mermaid validada, render no GitHub não conferido | [diagrams/](../../architecture/diagrams/README.md) | Conferência visual |
| F56-16 | README executivo e roteiro de defesa | **PRONTO (doc)** (afirmações com fonte; itens pendentes declarados como pendentes) | [README](../../../README.md), [defense-notes](../../engineering/defense-notes.md) | Revisão do autor |
