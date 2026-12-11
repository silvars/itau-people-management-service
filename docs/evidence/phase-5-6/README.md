# Fase 5.6 — Final Quality, Compliance & Engineering Proof: índice de evidências

> **Estado vigente (2026-12-11, PR #30):** a branch `chore/phase-5-6-closure-evidence` (PR [#30](https://github.com/silvars/itau-people-management-service/pull/30), base `main@4cded67`, merge da PR #29) é a **rodada de fechamento técnico** da Fase 5.6: testes e job de Outbox (retenção, ordem com 2 relays, reprocessamento de `FAILED`), IT da falha real do DLT, scripts reproduzíveis de Violation Injection e de prova de bloqueio de merge, 3 execuções `PASS` do Validation Kit e a classificação F56-01..16. **A fase continua NÃO declarada concluída:** restam aceites e decisões do autor. **Fonte principal do status de F56-01 a F56-16: [final-closure-report §0](final-closure-report.md).** Todo o conteúdo abaixo desta nota é **histórico preservado** (PR #28, rodadas 1 e 2) e só vale onde não contradiz o relatório de fechamento.
>
> **[Histórico — estado após a PR #28] Estado atual (2026-12-11): Fase 5.6 integrada à `main`, mas NÃO declarada concluída** (itens pendentes e aceites humanos abaixo; relatório de fechamento: [final-closure-report](final-closure-report.md)). **PR #28** (`feat/phase-5-6-golden-tasks` → `main`) foi **mergeada pelo autor** em 2026-12-11T05:23:20Z, merge commit **`d8e78034323d6790aeeca57e37dbabe015e31809`** (consulta `gh pr view 28`); o CI pós-merge nesse SHA terminou `success` nos 5 jobs ([run 48720300161](https://github.com/silvars/itau-people-management-service/actions/runs/48720300161), `gh run view`). O `headRefOid` da PR era `854fba9`: depois de `3dc6603` o autor acrescentou `2a8c9c5` (CI passa a rodar `scripts/test-validate-report.sh`), `695bbf7` (classificação do Kit falha fechada para status desconhecido) e `854fba9` (teste correspondente) — **não** revisados em profundidade aqui. Histórico dos commits documentais: `ac05aa0` e `3dc6603` (este último: consolidação das Violation Injections). O `HEAD` `6922f6e` citado em registros anteriores é o `HEAD` informado pelo autor para o `./mvnw -pl app -am verify` (o instante exato **não está comprovado**, [validation-runs §2.3](validation-runs/README.md)) e permanece como referência **histórica** nesses pontos. A tabela vigente do backlog está em [§2](#2-status-do-backlog--estado-atual-2026-12-11) e o mapa de artefatos em [§3](#3-índice-de-artefatos); as seções 1 e 2.1 são o **registro histórico da rodada 1** (2026-12-10) e **não** refletem o estado atual onde dizem o contrário (marcado no texto).
> **Atualização final (2026-12-11, rodada de execução):** a classificação vigente de F56-01..16 está em [final-closure-report §0](final-closure-report.md#0-atualização-final-2026-12-11-rodada-de-execução--leia-esta-seção-primeiro); a tabela do §2 abaixo é o **registro anterior** e fica desatualizada onde diverge (ex.: F56-07/09 agora têm 3 execuções `PASS` do Kit).
> Branch da rodada 1: `feat/phase-5-6-final-quality-compliance-proof` (base `main@3e164a7`). Especificação: `fase-5-6-final-quality-compliance-engineering-proof.md` (entregue pelo autor fora do repositório).
> Regra deste índice: só aponta para evidência **real e rastreável**. "Documentado" ≠ "executado"; "workflow configurado" ≠ "check exigido para merge" ≠ "merge bloqueado de fato". Item sem evidência fica **PENDENTE**.

## 1. Diagnóstico (2026-12-10, antes de qualquer entrega)

Feito só por leitura (arquivos, `git`, `gh` somente leitura). O agente **não** executou Maven, Docker, testes nem scripts do projeto (spec §2).

### 1.1 Pré-requisitos (spec §3)

| Pré-requisito | Estado | Evidência |
|---|---|---|
| Fases 1–5.5 concluídas | Registradas como concluídas em [execution-plan](../../archive/execution-plan.md); Fase 5.4/5.5 mergeada pela PR #24 (`3e164a7`) | `git log origin/main`; PR #24 `MERGED` 2026-12-11T00:53:05Z |
| CI 5.4/5.5 verde no GitHub | **Comprovado** para a `main@3e164a7` e para a PR #24 | `gh api …/commits/3e164a7/check-runs`: `build-test`, `quality`, `mutation`, `clean-start`, `security` e SonarCloud — todos `success`. Run da `main`: [48685472492](https://github.com/silvars/itau-people-management-service/actions/runs/48685472492) |
| Dependency Review executado em PR | **Comprovado** | PR #24: `d9e58af` [48681702897](https://github.com/silvars/itau-people-management-service/actions/runs/48681702897) e `bbb1a38` [48685236166](https://github.com/silvars/itau-people-management-service/actions/runs/48685236166) — `success` |
| Resultados Mutation / Clean Start / Security | Disponíveis no CI (acima) e descritos em [execution-plan, Fase 5.4/5.5](../../archive/execution-plan.md); execução local completa do autor em `validation-logs/20261210-185935-91813-full/` (**ignorada pelo Git**, só na máquina do autor) | §1.3 |
| Working tree | Limpa ao criar a branch; só ignorados (`target/`, `validation-logs/`, `docker-validation.log`, `.github/modernize/`) | `git status --ignored -s` |
| Docs e skills atualizadas até a 5.5 | **Parcial** — há divergências (§1.2) | — |

### 1.2 Achados do diagnóstico (a tratar no gate indicado)

| # | Achado | Gate / backlog |
|---|---|---|
| D1 | **`main` não tem branch protection nem ruleset** (`gh api …/branches/main/protection` → 404 "Branch not protected"; `…/rulesets` → `[]`). Hoje os checks do CI **rodam e passam, mas nenhum é exigido para merge**. Só o autor configura (UI). | B-02 / F56-06 |
| D2 | `AI_USAGE.md` §6 diz "Sem registros ainda de prompts"; a spec exige 2 prompts bem-sucedidos + 1 malsucedido **do histórico real**. O histórico existe (sessões locais do Copilot); escolher e validar os casos depende do autor. | A-01 / F56-01 |
| D3 | As golden tasks **planejadas** em [agent-kit-plan](../../archive/agent-kit-plan.md) (GT-1 reativar colaborador, GT-2 campo opcional, GT-3 consumidor) **divergem** das desta spec (GT-1 domínio, GT-2 Outbox/Kafka, GT-3 qualidade/arquitetura). Não existe `kit-evals/` nem registro de execução (`docs/ai-sessions/README.md`, seção "Execuções de golden tasks"). | A-02 / F56-02..04 |
| D4 | [docs/agent-kit/README.md](../../agent-kit/README.md) (linhas 34 e 68) ainda diz que `kit-lint` e golden tasks "não existem"; `kit-lint` existe e roda no CI. | A-03, B-09 |
| D5 | [execution-plan](../../archive/execution-plan.md) tem "Fase 6 — Validação final"; a spec diz que o **roadmap termina na 5.6**. Reconciliar sem inventar fase. | B-09 |
| D6 | PRD e SPEC estão "Consolidada v0.2 — aguardando revisão final"; ADRs 0001–0020 estão `Proposta` (correto até o autor aprovar). | B-08, B-09 |
| D7 | ADR-0020 está `Proposta` (status correto) e cobre só a Fase 5.2; falta seção explícita de critérios de aceitação (B-08). | B-08 / F56-11 |
| D8 | O `validate.sh --full` local (2026-12-10 18:59) teve `local-mode-smoke` **FAIL** (etapa não obrigatória); a causa raiz foi corrigida em `scripts/smoke.sh` (execution-plan, 5.4/5.5), **sem reexecução registrada** do kit completo depois da correção. `shellcheck`, `gitleaks` e `trivy` ficaram `NOTRUN` localmente (rodaram no CI). | B-03, B-05 |
| D9 | Dependabot: a PR #25 foi **mergeada** (`3f84798`, 2026-12-11T01:17Z) **com o check `mutation` em `FAILURE`** (`wget: Failed to fetch …apache-maven-3.10.3-bin.zip`, download do Maven Wrapper — falha de infraestrutura); a #26 segue aberta. Isso é **prova empírica** de D1. A `main` avançou depois da criação desta branch (que está em `3e164a7`). | B-02, B-04 |

**Resolução na rodada 1:** D3 (golden tasks antigas marcadas *superadas*; GT-1/2/3 da spec preservadas), D4 (índice do kit) e D5 (Fase 6 absorvida pela 5.6) **corrigidos em documentação**; D7 **tratado** (riscos e critérios de aceitação na ADR-0020, status `Proposta` mantido); D6 **mantido** (PRD/SPEC v0.2 e ADRs `Proposta` aguardam aprovação do autor). **Abertos:** D1 (branch protection — proposta em [ci-blocking-evidence](ci-blocking-evidence.md), aguarda autorização), D2 (casos do `AI_USAGE` — candidatos em [ai-usage/candidates.md](../../archive/phase-5-6/ai-usage-candidates.md)), D8 e D9.

**Atualização de 2026-12-11 dos achados abertos:** D1 — o ruleset `main-protect` agora **exige** 5 checks (ver [ci-blocking-evidence §6](ci-blocking-evidence.md)); bloqueio não demonstrado, `dependency-review` fora da lista. D2 — casos registrados em [AI_USAGE §6.1](../../../AI_USAGE.md) (revisão do autor pendente). D3 — GT-1/2/3 executadas (§2). D8 — o `local-mode-smoke` passou na 2ª execução do Kit (`20261210-231916-14556-full`), mas as etapas `shellcheck`/`gitleaks`/`trivy` seguem `NOTRUN` localmente ([validation-runs](validation-runs/README.md)). D9 — inalterado (histórico).

### 1.3 Execuções reais já existentes (candidatas a B-03; *rodada 1 — consolidadas em [validation-runs](validation-runs/README.md) na rodada 2*)

| Execução | Onde | Observação |
|---|---|---|
| CI da PR #24 (`d9e58af`), 7 checks verdes | [run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851) | Rodadas anteriores falharam por achados reais do Trivy ([48677624093](https://github.com/silvars/itau-people-management-service/actions/runs/48677624093) em `7dbb5f7`, [48680979159](https://github.com/silvars/itau-people-management-service/actions/runs/48680979159) em `b14b064`): evidência de que o gate **detecta** (não de que bloqueia o merge, ver D1) |
| CI da `main@3e164a7` pós-merge | [run 48685472492](https://github.com/silvars/itau-people-management-service/actions/runs/48685472492) | Candidata a B-04 |
| CI da `main@3f84798` (merge da PR #25, **depois** da criação da branch) | [run 48688854209](https://github.com/silvars/itau-people-management-service/actions/runs/48688854209) | `success` em 2026-12-11; a PR #25 foi mergeada com `mutation` vermelho no head (ver [ci-blocking-evidence](ci-blocking-evidence.md) §2) |
| Validation Kit `--full` local | `validation-logs/20261210-185935-91813-full/` (não versionado) | 1 etapa não obrigatória falhou (D8) |

## 2. Status do backlog — estado atual (2026-12-11)

> **[Histórico — estado após a PR #28; superado pela classificação de [final-closure-report §0](final-closure-report.md) (PR #30).]** A tabela abaixo não foi reescrita: F56-06, F56-07, F56-09, F56-13 e F56-14 (entre outros) mudaram na PR #30. O título "estado atual" é preservado só para manter os links existentes.

Legenda: **PENDENTE** · **PARCIAL** · **PRONTO (doc)** = documento escrito e revisável, **sem** aprovação final do autor · **CONCLUÍDO** = evidência rastreável anexada e validada. **Nenhum item abaixo é CONCLUÍDO.** "Relato do autor" = resultado de comando executado pelo autor e informado ao agente, **sem log bruto versionado**.

| ID | Entrega | Status | O que existe | O que falta / depende |
|---|---|---|---|---|
| F56-01 | `AI_USAGE.md`: 2 sucessos, 1 falha, intervenções, decisões não delegadas | **PRONTO (doc)** | [AI_USAGE §6.1](../../../AI_USAGE.md): casos S2 (H2/`ON CONFLICT`), S3 (PIT) e F1 (correções da 5.2 sem executar), com prompts literais do histórico local e divisão agente × autor; candidatos em [ai-usage/candidates.md](../../archive/phase-5-6/ai-usage-candidates.md) | **Revisão/confirmação do autor** da seleção; saídas brutas do Maven das sessões não estão arquivadas |
| F56-02..04 | Golden Tasks GT-1/2/3 | **PARCIAL** | [GT-1](golden-tasks/GT-1/README.md) (diagnóstico negativo: sem gap de domínio que justificasse alteração de código; **nenhum teste/código** adicionado), [GT-2](golden-tasks/GT-2/README.md) (`EmployeeEventsRetryLoggerTest`, `d15e7d9`: contrato de logging do retry/DLT), [GT-3](golden-tasks/GT-3/README.md) (`ModuleIsolationRuleProofTest`, `11205b9`: prova automática, contra *fixture*, de que a regra `organizationDoesNotDependOnEmployee` reprova a violação); resumo em [docs/ai-sessions/README.md](../../ai-sessions/README.md) | Validação de GT-2/GT-3 = **relato do autor**, sem log bruto; o `verify` posterior inclui o teste da GT-3 (1 teste, sem falha, em artefato local — [validation-runs §2.3](validation-runs/README.md)); independência **parcial**; limites do GT-2: não prova falha real de publicação no DLT com callback invocado pelo Spring, e a ausência de PII é limitada ao e-mail sintético do teste; `InProcessEmployeeEventsListener` (`event.in_process_consume_failed`) fora do escopo |
| F56-05 | Violation Injection (≥3) | **PARCIAL** | **3 injeções executadas pelo autor**, cada uma com falha esperada e recuperação: VI-1 ArchUnit, VI-2 Spotless, VI-3 teste unitário — [resultados consolidados](violation-injection/README.md) e 6 logs em `validation-logs/violation-injection/` (`VI-1-fail.log`, `VI-1-after.log`, `VI-2-fail.log`, `VI-2-after.log`, `VI-3-fail.log`, `VI-3-after.log`) | Logs **só na máquina do autor** (não versionados); `branch@commit` e `git status` pós-restauração **não arquivados**; exit codes são relato (exceto `make … Error 1` visível); **não** prova bloqueio de merge pelo CI |
| F56-06 | CI bloqueante + Dependency Review | **PARCIAL** | Ruleset `main-protect` com `required_status_checks` (5 checks, *strict*) e PR obrigatória, sem *bypass* — [ci-blocking-evidence §6](ci-blocking-evidence.md); Dependency Review executado em PR #24 | **Bloqueio não demonstrado** (PR descartável com check vermelho); `dependency-review` e SonarCloud fora da lista; 0 aprovações exigidas |
| F56-07 | ≥3 execuções reais | **PARCIAL** | [validation-runs](validation-runs/README.md): 2× Validation Kit `--full` + 1× `./mvnw -pl app -am verify` (`BUILD SUCCESS`, 6 módulos `SUCCESS`, cobertura agregada 98,20%, 1202/1224) | As 2 do Kit são **INCOMPLETE** (ShellCheck/Gitleaks/Trivy FS/Trivy image `NOTRUN` localmente); o `verify` é **evidência separada** e **não** converte o Kit em `PASS`; logs só na máquina do autor (ignorados pelo Git); `BUILD SUCCESS` da 3ª é relato (cobertura corroborada por artefato local) |
| F56-08 | `main` 100% verde no commit verificado | **PARCIAL** (evidência real obtida; aceite do autor pendente) | `main@d8e7803` (merge da PR #28): [run 48720300161](https://github.com/silvars/itau-people-management-service/actions/runs/48720300161), `push`, 5 jobs `success` (`gh run view`, 2026-12-11); também verdes: `main@2558026` ([run 48697013134](https://github.com/silvars/itau-people-management-service/actions/runs/48697013134)) e anteriores em [ci-blocking-evidence §5](ci-blocking-evidence.md) | Os commits de **fechamento** posteriores (esta rodada, branch `chore/phase-5-6-final-closure`) ainda não passaram pelo CI; "100% verde" vale só para `d8e7803`; SonarCloud e `dependency-review` ficaram verdes na PR, mas não são do run `push` |
| F56-09 | Validação final reproduzível | **PENDENTE** | Comando e evidências parciais acima. O CI da `main@d8e7803` executou **verificações individuais**, cada uma como passo de job, todas com `success`: testes, Spotless, G1–G3, PIT, Clean Start, ShellCheck, `kit-lint`, Gitleaks e Trivy ([run 48720300161](https://github.com/silvars/itau-people-management-service/actions/runs/48720300161)). **O CI não executou `scripts/validate.sh --full` como uma execução única** e não gerou manifest do Kit | **Não existe `PASS` completo do Validation Kit.** As duas execuções locais do Kit permanecem **`INCOMPLETE`** (ShellCheck, Gitleaks, Trivy FS e Trivy image `NOTRUN`); nenhuma execução do Kit após `6922f6e` com `overall_status`; os scanners só rodaram no CI, como passos individuais |
| F56-10 | Revisão de skills/instruções | **PRONTO (doc)** | [skills-review](skills-review.md) (rodada 1 + §5 das GT); `architecture-boundaries` v3 (2026-12-11); `kit-lint` OK e `test-kit-lint.sh` 14/14 reportados pelo autor para a rodada 1 | **Reexecutar localmente** (opcional; no CI passou em `main@d8e7803`, passos `kit-lint`/`Testes do kit-lint`, run 48720300161) `python3 scripts/kit-lint.py && /bin/bash scripts/test-kit-lint.sh` após a v3; efeito no Claude Code segue **não validado** |
| F56-11 | ADR-0020 | **PRONTO (doc)** | [ADR-0020](../../adr/0020-phase-5-quality-hardening-fixes.md) segue **`Proposta`** (riscos e critérios de aceite na própria ADR) | Aprovação formal do autor (nenhuma foi dada) |
| F56-12 | Sincronização documental | **PARCIAL** | Rodada 1 ([report-round-1](../../archive/phase-5-6/report-round-1.md)) + rodada 2: README, defesa, execution-plan, quality-gates, safeguards, spec (log `event.dead_letter_failed`, checks obrigatórios), agent-kit/ai-sessions README | PRD/SPEC seguem "v0.2, aguardando revisão final"; revisão do autor |
| F56-13 | Revisão de segurança | **PRONTO (doc)** | [security-review](security-review.md), revalidada em 2026-12-11 (itens 12–13 novos) | Revisão do autor; nenhum scanner executado pelo agente |
| F56-14 | Revisão Outbox/Kafka | **PRONTO (doc)** | [outbox-kafka-review](outbox-kafka-review.md), revalidada; §5 com a evidência de execução local | 3 inferências **[I]** sem teste (ordem com ≥2 relays, limpeza do Outbox, reprocessamento de `FAILED`) |
| F56-15 | Diagramas | **PRONTO (doc)** | [sequence-flow.mmd](../../architecture/diagrams/sequence-flow.mmd), [module-dependencies.mmd](../../architecture/diagrams/module-dependencies.mmd), [README](../../architecture/diagrams/README.md); nomes de classe conferidos contra o código em 2026-12-11 | Conferência visual no GitHub (não feita) |
| F56-16 | README executivo e roteiro de defesa | **PRONTO (doc)** | [README](../../../README.md) (visão executiva), [defense-notes](../../engineering/defense-notes.md) (5 cenários) | Revisão do autor; a fala é do autor |

## 3. Índice de artefatos

| Tema | Artefato |
|---|---|
| Golden Tasks | [GT-1](golden-tasks/GT-1/README.md) (diagnóstico negativo) · [GT-2](golden-tasks/GT-2/README.md) (contrato de logs retry/DLT) · [GT-3](golden-tasks/GT-3/README.md) (prova da regra de isolamento de módulos) |
| Uso de IA | [AI_USAGE.md](../../../AI_USAGE.md) (§6.1) · [candidatos](../../archive/phase-5-6/ai-usage-candidates.md) |
| Violation Injection | [resultados consolidados e roteiro](violation-injection/README.md) · logs locais (não versionados): `validation-logs/violation-injection/VI-1-fail.log`, `VI-1-after.log`, `VI-2-fail.log`, `VI-2-after.log`, `VI-3-fail.log`, `VI-3-after.log` |
| Execuções reais | [validation-runs](validation-runs/README.md) — Validation Kit (2 execuções `INCOMPLETE`; logs locais em `validation-logs/20261210-185935-91813-full/` e `validation-logs/20261210-231916-14556-full/`) e validação integrada `./mvnw -pl app -am verify` (execução separada; log do console **não arquivado**) |
| CI / proteção da `main` | [ci-blocking-evidence](ci-blocking-evidence.md) |
| Revisões técnicas | [segurança](security-review.md) · [Outbox/Kafka](outbox-kafka-review.md) · [skills](skills-review.md) |
| Decisão | [ADR-0020](../../adr/0020-phase-5-quality-hardening-fixes.md) (`Proposta`) |
| Diagramas | [sequência](../../architecture/diagrams/sequence-flow.mmd) · [módulos](../../architecture/diagrams/module-dependencies.mmd) · [notas](../../architecture/diagrams/README.md) |
| Executivo e defesa | [README do projeto](../../../README.md) · [roteiro de defesa](../../engineering/defense-notes.md) |
| Histórico da rodada 1 | [report-round-1](../../archive/phase-5-6/report-round-1.md) |
| Fechamento (PR #30, **vigente**) | [final-closure-report §0](final-closure-report.md) — classificação F56-01..16 e decisões pendentes (as demais seções do relatório são o histórico pós-PR #28) |
| Execuções do Kit (PR #30) | [validation-runs/kit-2026-12-11](validation-runs/kit-2026-12-11/) — 3 execuções `PASS` em `5f746ff` |
| Violation Injection reproduzível | [violation-injection/run-2026-12-11](violation-injection/run-2026-12-11/) (metadata + `summary.tsv`; logs completos locais) · `scripts/violation-injection.sh` |
| Prova de bloqueio de merge | [ci-blocking-proof/proof-run1.md](ci-blocking-proof/proof-run1.md) · [ci-blocking-evidence §8](ci-blocking-evidence.md) · `scripts/ci-blocking-proof.sh` |
| Outbox | [outbox-kafka-review §6](outbox-kafka-review.md) · [runbook de `FAILED`](../../runbooks/outbox-failed-reprocessing.md) |

### 3.1 Lacunas conhecidas (não há artefato; **não** criar referência fictícia)

| Lacuna | Situação |
|---|---|
| Logs brutos (Validation Kit, Violation Injection, `verify`) | Só na máquina do autor; `validation-logs/` e `target/` são ignorados pelo Git. Os links acima para esses logs são **caminhos locais**, não links navegáveis no GitHub |
| Log do console do `./mvnw -pl app -am verify` | **Não arquivado**; `BUILD SUCCESS` e seis módulos `SUCCESS` são relato do autor; 98,20% (1202/1224) corroborado por `jacoco.xml` local |
| `branch@commit` e `git status` por injeção da VI | Não arquivados |
| Saídas brutas de GT-2/GT-3 | Relato do autor, sem log |
| `kit-lint` após a v3 de `architecture-boundaries` | **[superado, PR #30: executado localmente pelo agente — OK e 14/14; ver [skills-review §6](skills-review.md)]** Texto histórico: **Não executado localmente.** Evidência de **CI**: no [run 48720300161](https://github.com/silvars/itau-people-management-service/actions/runs/48720300161) (`main@d8e7803`, que contém a v3) os passos `kit-lint` e `Testes do kit-lint` do job `quality` terminaram `success` (`gh run view`, 2026-12-11). Execução local, se desejada: `python3 scripts/kit-lint.py && /bin/bash scripts/test-kit-lint.sh` ([skills-review](skills-review.md) P6) |
| Histórico de sessões que sustenta [AI_USAGE §6.1](../../../AI_USAGE.md) | Fora do repositório; **não reverificado** na consolidação documental; revisão do autor pendente |
| Prova de bloqueio de merge pelo CI | **[superado, PR #30]** demonstrada **em repositório descartável** com o mesmo ruleset ([ci-blocking-evidence §8](ci-blocking-evidence.md)); **não** por PR na `main` real |
| `main` verde pós-merge da Fase 5.6 | **Evidência existe** para `d8e7803` (run 48720300161); o commit "final" depende de o autor declarar a fase encerrada e de integrar os commits de fechamento |
| `PASS` completo do Validation Kit | **[superado, PR #30]** 3 execuções `PASS` em [kit-2026-12-11](validation-runs/kit-2026-12-11/) (`dependency-review` `NOTRUN` por desenho). Eram inexistentes na rodada anterior (ferramentas ausentes) |

## 2.1 Status do backlog — rodada 1 (2026-12-10; **histórico, superado pelo §2**)

Legenda: **PENDENTE** · **PARCIAL** · **PRONTO (doc)** = documento escrito e revisável, **sem** execução/aprovação humana ainda · **CONCLUÍDO** = evidência rastreável anexada e validada.
*"PRONTO (doc)" não significa validado: `kit-lint`, `./mvnw verify` e a revisão do autor ainda não ocorreram sobre estas alterações.*

| ID | Entrega | Status (rodada 1) | Artefato | Depende de |
|---|---|---|---|---|
| F56-01 | `AI_USAGE.md`: 2 sucessos, 1 falha, intervenções, decisões não delegadas | **PENDENTE** — candidatos levantados, `AI_USAGE.md` **não alterado** | [ai-usage/candidates.md](../../archive/phase-5-6/ai-usage-candidates.md) | Sua escolha e confirmação |
| F56-02..04 | Golden Tasks GT-1/2/3 | **PENDENTE**; reconciliação com o `agent-kit-plan` **feita** (antigas marcadas superadas) | [agent-kit-plan](../../archive/agent-kit-plan.md) | Execução por agente independente |
| F56-05 | Violation Injection (≥3) | **PENDENTE** | — | Você executa os comandos |
| F56-06 | CI bloqueante + Dependency Review | **PARCIAL (atualizado 2026-12-10 ~22:46)**: ruleset `main-protect` **criado** (`enforcement: active`, sem bypass) bloqueando deleção e force-push e exigindo PR para a `main` — mas **sem regra `required_status_checks`**: nenhum job do CI é exigido para aprovar o merge. Proposta de checks obrigatórios ainda **não aplicada** | [ci-blocking-evidence.md](ci-blocking-evidence.md) §6 | Sua decisão: adicionar `required_status_checks` ao ruleset |
| F56-07 | ≥3 execuções reais | **PENDENTE** (candidatas em §1.3) | — | Você |
| F56-08 | `main` 100% verde no commit verificado | **PARCIAL**: `main@3e164a7`, `main@3f84798` e `main@df02036` (PR #26, mais recente) verdes; commit final da fase pendente | [ci-blocking-evidence §5](ci-blocking-evidence.md) | Merge autorizado |
| F56-09 | Validação final reproduzível | **PENDENTE** | — | Você executa |
| F56-10 | Revisão de skills/instruções | **PRONTO (doc) — `kit-lint` executado pelo autor, OK**: `python3 scripts/kit-lint.py` sem violações bloqueantes; `scripts/test-kit-lint.sh` 14/14 | [skills-review.md](skills-review.md) | Sua revisão de conteúdo (ver §3 do relatório da rodada 2) |
| F56-11 | ADR-0020 | **PRONTO (doc)**: segue `Proposta`; riscos e critérios de aceitação adicionados | [ADR-0020](../../adr/0020-phase-5-quality-hardening-fixes.md) | Aprovação formal do autor |
| F56-12 | Sincronização documental | **PARCIAL**: divergências D3–D5 e outras corrigidas (lista no relatório); PRD/SPEC v0.2 seguem "aguardando revisão final" | [report-round-1.md](../../archive/phase-5-6/report-round-1.md) | Sua revisão |
| F56-13 | Revisão de segurança | **PRONTO (doc)** | [security-review.md](security-review.md) | Revisão do autor |
| F56-14 | Revisão Outbox/Kafka | **PRONTO (doc)**; 3 inferências **[I]** pendentes de teste | [outbox-kafka-review.md](outbox-kafka-review.md) | Revisão do autor; testes futuros |
| F56-15 | Diagramas | **PRONTO (doc)**; sintaxe Mermaid validada, render no GitHub não conferido | [diagrams/](../../architecture/diagrams/README.md) | Conferência visual |
| F56-16 | README executivo e roteiro de defesa | **PRONTO (doc)** (afirmações com fonte; itens pendentes declarados como pendentes) | [README](../../../README.md), [defense-notes](../../engineering/defense-notes.md) | Revisão do autor |
