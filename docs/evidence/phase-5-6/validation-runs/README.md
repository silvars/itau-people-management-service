# Execuções reais de validação (F56-07)

> **Atualização (2026-12-11, rodada de execução):** existem agora **3 execuções distintas do Validation Kit `--full` com `overall_status: PASS`**, em `5f746ff` e árvore limpa, com manifest, passos, resumo e ambiente versionados em [kit-2026-12-11](kit-2026-12-11/) (`dependency-review` `NOTRUN` por desenho). O texto abaixo é o **registro anterior** (2026-12-10/11, execuções `INCOMPLETE` por ferramentas ausentes) e permanece como histórico; o resumo vigente está em [final-closure-report §0](../final-closure-report.md).

> Registro de **três execuções reais**, todas **executadas pelo autor** na sua máquina; o agente só **leu** os artefatos resultantes (nenhum comando de build/teste/scanner foi executado por ele). Cada campo abaixo vem de `00-manifest.json`, `00-steps.tsv`, `00-summary.md`, `env/*.txt`, `build/verify.log`, `mutation/mutation-summary.txt`, `integration/*.log` ou de artefato de build local, conforme indicado; o que é **relato do autor** está marcado como tal. Onde um campo não está nos artefatos, está escrito "não comprovado".
> **Nenhuma destas execuções é um `PASS` completo do Validation Kit** (§3). O resultado correto de cada uma está na coluna "Resultado".

## 1. Resumo

| # | Execução | Comando | Quando / contexto | Resultado |
|---|---|---|---|---|
| 1 | Validation Kit `--full` | `scripts/validate.sh --full` (modo e pasta no manifest: `20261210-185935-91813-full`) | 2026-12-10 18:59:35 (UTC−3), branch `feat/phase-5-3-mutation-testing-domain` @ `ee93a56`, **working tree com 9 arquivos modificados e 2 não rastreados** | **INCOMPLETA** (regra de §3): 0 etapa obrigatória em `FAIL`, **4 obrigatórias `NOTRUN`**; 1 etapa **não obrigatória** em `FAIL` (`local-mode-smoke`) |
| 2 | Validation Kit `--full` | `scripts/validate.sh --full` (`20261210-231916-14556-full`) | 2026-12-10 23:19:16 (UTC−3), branch `main` @ `2558026` (merge da PR #27), working tree limpa | **INCOMPLETA** (mesmos 4 `NOTRUN` obrigatórios); todas as demais etapas `OK`, inclusive `local-mode-smoke` |
| 3 | Build integrado | `./mvnw -pl app -am verify` | 2026-12-11 (hora local), branch `feat/phase-5-6-golden-tasks` @ `6922f6e` (`HEAD` informado à época; commit documental posterior informado: `ac05aa0`, não confirmado por Git), segundo o autor | **`BUILD SUCCESS` e 6 módulos `SUCCESS` (relato do autor)**; cobertura agregada **98,20% (1202/1224)** — confirmada em artefato local (§2.3) |

Não contam como execuções distintas: os dois `.zip` em `validation-logs/` (cada um é **cópia empacotada** da pasta de mesmo nome; 807 entradas, mesmos carimbos) e `docker-validation.log` (log de um `docker compose up --build`, 2026-12-10 17:46, anterior às execuções e **não** é uma execução do Kit).

## 2. Detalhe por execução

### 2.1 Execução 1 — `20261210-185935-91813-full`

| Campo | Valor (fonte) |
|---|---|
| Ambiente | Java Temurin 21.0.13.1, Maven 3.9.9, Docker 29.10.1, Compose v5.8.1, macOS x86_64 (`env/versions.txt`) |
| Git | `feat/phase-5-3-mutation-testing-domain`, `ee93a569d8192c2505398b68280334207d65ef7f`; árvore **suja**: ` M .gitignore`, docs, `domain/pom.xml`, `EmailTest`, `PersonNameTest`, **`scripts/validate.sh`** e `?? scripts/validate-report.py` — ou seja, **o próprio Kit ainda não estava commitado** (`env/git.txt`) |
| `overall_exit_code` | `0` ("sem falha obrigatória"); o manifest **não tem** `overall_status` (campo criado depois, commit `6922f6e`) |
| Obrigatórias `OK` | `migrations-imutaveis`; `maven-verify` (277 s: 95 + 79 + 32 + 23 + 198 = **427 testes, 0 falhas/erros/ignorados**; 5 módulos + pai `SUCCESS`; G1/G2 "All coverage checks have been met"); `pit-domain` (72 s); `docker-compose-up` (188 s); `smoke` (36 s) |
| Cobertura agregada G3 | **97,47% (1193/1224)**, mínimo 80% (`build/verify.log`) |
| Mutation (PIT, `domain`) | 129 mutantes, 126 `KILLED`, 3 `SURVIVED` → **97,67% (126/129)**; os 3 sobreviventes são os `hashCode` de `Employee`, `Position` e `Department` (`mutation/mutation-summary.txt`; classificados como equivalentes na [nota da 5.3](../../../ai-sessions/2026-12-10-phase-5-3-mutation-testing-diagnosis.md)) |
| Smoke (Compose) | 19 verificações `ok`, `SMOKE OK`; inclui tópico `people.employee-events.v1` (3 partições, retenção 7 dias) e DLT `people.employee-events.v1.dlt` declarado (`integration/smoke.log`) |
| Evidência Outbox/Kafka | `outbox_events`: 10 linhas `PUBLISHED`, `max_tentativas` 0; `employee_events`: 5 `EmployeeCreatedEvent` + 5 `EmployeeStatusChangedEvent`, `event_id` distintos; DLT com offset 0 nas 3 partições (`integration/kafka-outbox-evidence.log`) |
| Etapa **não obrigatória** em `FAIL` | `local-mode-smoke` (130 s, exit 1): `FAIL eventos: 2 registros em employee_events (criado + inativado) via Kafka: esperado 2, obtido 0` (`integration/local-mode/smoke.log`). Segundo o diagnóstico D8 do [índice](../README.md) e o [execution-plan](../../../engineering/execution-plan.md), a causa era do próprio `scripts/smoke.sh` e foi corrigida **depois**; na execução 2 o mesmo passo passou |
| `NOTRUN` **obrigatórias** | `shellcheck`, `gitleaks`, `trivy-fs`, `trivy-imagem` — ferramentas "não instaladas neste ambiente" (`00-manifest.json`); `dependency-review` `NOTRUN` (não obrigatória, só roda no GitHub Actions) |
| `00-summary.md` | foi gerado **antes** da regra `INCOMPLETE`: diz "Código de saída final: 0 (sem falha obrigatória)", sem avisar dos 4 `NOTRUN` |

### 2.2 Execução 2 — `20261210-231916-14556-full`

| Campo | Valor (fonte) |
|---|---|
| Ambiente | Java Temurin 21.0.13.1, **Maven 3.10.3** (o Wrapper passou de 3.9.9 a 3.10.3 no commit `f3c51c7`, Dependabot, PR #25), Docker 29.10.1, Compose v5.8.1 (`env/versions.txt`; `.mvn/wrapper/maven-wrapper.properties`) |
| Git | `main`, `2558026847fb0b054c6a4c9f465f9529e71df759` (merge da PR #27, confirmado por `gh pr view 27`); **working tree limpa** (`env/git.txt`) |
| `overall_exit_code` | `0`; sem `overall_status` no manifest (anterior a `6922f6e`) |
| Obrigatórias `OK` | `migrations-imutaveis`; `maven-verify` (217 s; **427 testes, 0 falhas/erros/ignorados**, G1/G2 atendidos); `pit-domain` (67 s); `docker-compose-up` (109 s); `smoke` (30 s) |
| Cobertura agregada G3 | **97,48% (1201/1232)**, mínimo 80% |
| Mutation | 97,67% (126/129), os mesmos 3 `hashCode` sobreviventes |
| Smoke (Compose) | 19 verificações `ok`, `SMOKE OK`; tópico e DLT conferidos |
| Evidência Outbox/Kafka | `outbox_events`: 12 `PUBLISHED`, `max_tentativas` 0; `employee_events`: 6 + 6 com `event_id` distintos; DLT offset 0 nas 3 partições |
| Modo local | `local-mode-smoke` **OK** (3 s): os passos de histórico/tópicos foram `skip` ("só são verificados no modo Compose; o modo local é coberto por `LocalModeSmokeTest`") — **o `skip` não é evidência de que o histórico funcione no modo local** |
| `NOTRUN` **obrigatórias** | as mesmas 4: `shellcheck`, `gitleaks`, `trivy-fs`, `trivy-imagem` |
| CI do mesmo commit | `gh run view 48697013134` (consulta somente leitura, 2026-12-11): `push` em `main`, `headSha` `2558026…`, `conclusion: success`, jobs `build-test`, `quality`, `mutation`, `clean-start`, `security` todos `success` ([run](https://github.com/silvars/itau-people-management-service/actions/runs/48697013134)). Isso cobre os jobs que **contêm** ShellCheck, Gitleaks e Trivy no CI, mas **não** equivale a execução local desses scanners, e os passos/artefatos desses jobs **não** foram inspecionados aqui |

### 2.3 Execução 3 — `./mvnw -pl app -am verify`

| Campo | Valor (fonte) |
|---|---|
| Comando | `./mvnw -pl app -am verify` (`-am` obrigatório, [AGENTS.md](../../../../AGENTS.md)) |
| Contexto | Branch `feat/phase-5-6-golden-tasks`; `HEAD` informado à época `6922f6e` (2026-12-11 01:02:23, `fix(validation): distinguish incomplete validation runs`), que inclui GT-1 (`79bdf09`), GT-2 (`d15e7d9`), GT-3 (`11205b9`). Depois dele o autor informou o commit documental `ac05aa0` (`docs(phase-5.6): registra casos de IA, …`), **não confirmado** por Git aqui e **sem** novo `verify` registrado |
| Resultado (**relato do autor**) | `BUILD SUCCESS`; seis módulos do reator `SUCCESS` (pai + `domain`, `application`, `infrastructure`, `interfaces`, `app`); cobertura agregada 98,20% (1202/1224). O **log do console não está arquivado**: `BUILD SUCCESS` e a lista de módulos permanecem como relato |
| Corroboração por artefatos locais (lidos pelo agente, não versionados) | `app/target/site/jacoco-aggregate/jacoco.xml` (modificado 2026-12-11 01:05:52): contador `LINE missed="22" covered="1202"` → 1202/1224 = **98,20%**, igual ao relato. Relatórios Surefire (`*/target/surefire-reports`, modificados 01:04:05–01:05:50): `domain` 95, `application` 79, `infrastructure` 36, `interfaces` 23, `app` 199 = **432 testes, 0 falhas, 0 erros, 0 ignorados**; `ModuleIsolationRuleProofTest` (GT-3) presente com 1 teste, sem falha |
| O que **não** está comprovado | Que a árvore estava limpa e em `6922f6e` no instante da execução (só se sabe que o commit é anterior aos artefatos e que a árvore está limpa **agora**); a saída dos gates G1–G3 individualmente; Spotless/migrations nesta execução (parte do `verify` quanto ao Spotless, mas sem saída arquivada) |

## 3. Como ler "INCOMPLETA" (e por que o `verify` não é um `PASS` do Kit)

O commit `6922f6e` ensinou o Kit a distinguir `PASS` (todas as obrigatórias executadas e `OK`), `INCOMPLETE` (nenhuma obrigatória falhou, mas há obrigatória `NOT RUN`) e `FAIL` (`scripts/validate-report.py`, `_compute_overall_status`; testes em `scripts/test-validate-report.sh`). Os manifests das execuções 1 e 2 **não têm** esse campo; a classificação "INCOMPLETA" acima foi **derivada por mim** aplicando essa regra aos `00-steps.tsv` (4 obrigatórias `NOTRUN`, nenhuma `FAIL`), não lida de um `overall_status`. Consequência: **o Kit nunca produziu um `PASS` completo localmente**, porque shellcheck, gitleaks e Trivy (FS e imagem) não estão instalados na máquina; no CI essas verificações rodam (§2.2).

A execução 3 (`./mvnw -pl app -am verify`) é **outra evidência**: cobre testes e ITs do Maven (e, por definição do `verify`, Spotless e os gates G1–G3, **sem saída individual arquivada**), mas **não** executa ShellCheck, Gitleaks nem Trivy. Seu `BUILD SUCCESS` **não** converte o resultado do Kit em `PASS`, e o `INCOMPLETE` do Kit **não** invalida o `verify`. Os dois resultados são reportados separadamente. As **violações injetadas** (VI-1..VI-3) não fazem parte do Kit; ver [violation-injection](../violation-injection/README.md).

## 4. Limitações e pendências

- **Evidência só na máquina do autor:** `validation-logs/` e `target/` são ignorados pelo Git (`.gitignore`); os `.zip` existem localmente. Este documento é o único registro versionado — nenhum log bruto foi commitado (e logs podem conter caminhos e nomes locais; revisar antes de qualquer publicação).
- **Sem execução do Kit depois de `6922f6e`:** nenhum manifest com `overall_status` existe. Para obtê-lo (ação do autor): `scripts/validate.sh --full`; sem as 3 ferramentas, o resultado correto continuará `INCOMPLETE`.
- **Divergência de Maven entre as execuções:** a 1 usou 3.9.9 e a 2, 3.10.3 (o Wrapper mudou em `f3c51c7`, entre as duas); não afeta o resultado, mas as duas não são "o mesmo ambiente".
- **Execução 1 em árvore suja** (inclusive com o script do Kit não commitado): vale como evidência de funcionamento do Kit naquele estado, não de um commit publicado.
- **F56-08 (`main` verde pós-merge):** o CI pós-merge da PR #28 está verde (run 48720300161, `main@d8e7803`, 5 jobs `success`, `gh run view` em 2026-12-11), além do da PR #27 (run 48697013134, `2558026`). Esses runs **não** são execuções do Validation Kit nem do `verify` local; o job `quality` do CI passou a rodar `scripts/test-validate-report.sh` (commit `2a8c9c5`). Ver [ci-blocking-evidence](../ci-blocking-evidence.md).

## 5. Execuções de CI (complementares, não contadas entre as três)

| Run | Evento / commit | Resultado | Fonte |
|---|---|---|---|
| [48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851) | `pull_request`, PR #24, `d9e58af` | `success` nos 5 jobs (`gh run view`, 2026-12-11) | consulta somente leitura |
| [48685472492](https://github.com/silvars/itau-people-management-service/actions/runs/48685472492) | `push` `main@3e164a7` | `success` | [ci-blocking-evidence](../ci-blocking-evidence.md) |
| [48697013134](https://github.com/silvars/itau-people-management-service/actions/runs/48697013134) | `push` `main@2558026` (PR #27) | `success` nos 5 jobs (`gh run view`, 2026-12-11) | consulta somente leitura |
| [48719442675](https://github.com/silvars/itau-people-management-service/actions/runs/48719442675) | `pull_request`, PR #28, `854fba9` (head final) | `success` nos 5 jobs; `dependency-review` ([48719442599](https://github.com/silvars/itau-people-management-service/actions/runs/48719442599)) e SonarCloud também `pass` (`gh pr checks 28`); as execuções de CI dos heads `2a8c9c5` e `695bbf7` foram `cancelled` (substituídas por novo push) | consulta somente leitura |
| [48720300161](https://github.com/silvars/itau-people-management-service/actions/runs/48720300161) | `push` `main@d8e7803` (merge da PR #28) | `success` nos 5 jobs. Nível de passo (`gh run view --json jobs`): `quality` — Spotless, testes do script de migrations, **testes do Validation Kit (classificação PASS/INCOMPLETE/FAIL)**, migrations imutáveis, **ShellCheck**, testes do smoke, **`kit-lint`** e **testes do `kit-lint`** `success`; `security` — **Gitleaks** (push na `main`), **Trivy FS** (3 passos) e **Trivy image** `success` (o passo Gitleaks de PR ficou `skipped`, como esperado em `push`); `build-test` (Verify: testes + Spotless + JaCoCo G1–G3), `mutation` e `clean-start` `success` | consulta somente leitura; **conclusões de passo, sem leitura dos logs** |

> **Como isto se relaciona com o Kit local:** o CI executou ShellCheck, Gitleaks e Trivy (FS e imagem), que ficaram `NOTRUN` nas duas execuções **locais** do Validation Kit. Isso é evidência **de CI**, em outro ambiente e por outro caminho (`ci.yml`), **não** uma execução do Kit e **não** transforma os `INCOMPLETE` locais em `PASS`; se o autor aceita o CI como a "validação final reproduzível" (F56-09) é decisão dele.
