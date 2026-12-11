# Quality gates (fatia 3.2)

> Implementa, no build e no CI, as salvaguardas S5 (cobertura), S12 (formatação), S8 (migrations imutáveis) e S18 (pre-commit) de [safeguards-strategy](safeguards-strategy.md). Os mesmos comandos rodam localmente e no CI; **o CI é a verdade** (o hook local pode ser pulado com `--no-verify`).
> Regras arquiteturais (ArchUnit, fatia 3.1) **não** foram alteradas por esta fatia.

## 1. O que bloqueia e onde

| Gate | Critério | Comando | Roda em |
|---|---|---|---|
| **Spotless** (google-java-format 2.0.0, estilo GOOGLE, remove imports não usados) | qualquer arquivo Java fora do padrão | `./mvnw spotless:check` (corrige: `./mvnw spotless:apply` / `make format`) | `./mvnw verify`; CI jobs `build-test` e `quality`; pre-commit |
| **JaCoCo G1** (`domain`) | linhas ≥ 90% **e** ramos ≥ 80%, só testes unitários do módulo | `./mvnw verify` | `build-test` |
| **JaCoCo G2** (`application`) | idem G1 | `./mvnw verify` | `build-test` |
| **JaCoCo G3** (agregado, unit + IT) | linhas ≥ 80% | `./mvnw verify` (módulo `app`) | `build-test` |
| **Migrations imutáveis** | `V*.sql` já existente na base alterada, removida ou renomeada, em commit **ou** staged (compara o índice) | `scripts/check-migrations-immutable.sh [base]` (`make check-migrations`); testes: `scripts/test-check-migrations-immutable.sh` | `quality`; pre-commit (quando há `V*.sql` no commit) |
| **ShellCheck** | achado de nível *warning* ou pior em `scripts/*.sh` e `.githooks/pre-commit` | `shellcheck --severity=warning scripts/*.sh .githooks/pre-commit` | `quality` |

Valores e exclusões de cobertura vêm da [ADR-0010](../adr/0010-testing-strategy-and-coverage.md): **nenhuma exclusão**; `infrastructure` e `interfaces` não têm gate próprio e contam em G3. Os limites ficam em propriedades do `pom.xml` (`coverage.module.line.min`, `coverage.module.branch.min`, `coverage.aggregate.line.min`). Se a cobertura cair, corrigem-se os **testes**, não os limites.

**Como o G3 é verificado:** o JaCoCo tem `check` por módulo, mas não para o relatório agregado. O módulo `app` executa, na fase `verify` (depois de `report-aggregate`), [scripts/CheckAggregateCoverage.java](../../scripts/CheckAggregateCoverage.java) (`java` do próprio build, via `exec-maven-plugin`), que lê `app/target/site/jacoco-aggregate/jacoco.xml` e **falha se o relatório não existir ou não tiver o contador LINE**.

**Por que `append=false` no agente JaCoCo:** por padrão o `jacoco.exec` acumula execuções anteriores. Na validação desta fatia um teste removido **não** derrubou o gate porque os dados da execução anterior ainda estavam no arquivo; com `append=false` cada execução parte de dados novos.

## 2. Pipeline ([.github/workflows/ci.yml](../../.github/workflows/ci.yml))

Dispara em `pull_request` para `main` e em `push` na `main`. Temurin 21, `./mvnw -B`.

| Job (nome do check) | Conteúdo | Bloqueia |
|---|---|---|
| `build-test` | `./mvnw -B verify`: unitários, ArchUnit, ITs (Testcontainers), Spotless, G1/G2/G3; publica os relatórios JaCoCo como artefato | Sim |
| `quality` | `spotless:check` (feedback sem Docker), testes do script de migrations, migrations imutáveis (base = base do PR, ou `before` do push), ShellCheck, testes de `scripts/smoke.sh --mode` (L23), `kit-lint` e seus testes | Sim |
| `mutation` *(Fase 5.4)* | `./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false`, `mutationThreshold=90`; publica `domain/target/pit-reports/` como artefato | Sim — **validado na CI** ([run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851/job/149633972014), PR #24, 41s): `mutations.xml` real inspecionado, 97,67% (126/129 `KILLED`, 3 `SURVIVED` — os 3 equivalentes de `hashCode` já previstos na Fase 5.3; nenhuma lacuna nova) |
| `clean-start` *(Fase 5.4)* | `scripts/verify-clean-start.sh "$(pwd)"`: modo local (H2, sem Docker) + Compose, sem `--with-tests`; isola o projeto Compose por execução (nome único, sem `down -v` genérico, sem `docker system prune`) | Sim — **validado na CI** ([run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851/job/149633970286), PR #24) |
| `security` *(Fase 5.5)* | Gitleaks (`ghcr.io/gitleaks/gitleaks:v8.30.1`; PR = commits do PR, `main` = histórico completo), Trivy FS (vulnerabilidades HIGH/CRITICAL com correção, `--ignore-unfixed`; secret/misconfig sempre; relatório informativo separado para vulnerabilidades sem correção) e Trivy imagem; publica os três relatórios como artefato | Sim — **validado na CI** ([run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851/job/149633969904), PR #24, 2m30s): artefatos baixados e inspecionados — `gitleaks-report.json` 0 achados, `trivy-fs-vuln.json` 0 vulnerabilidades HIGH/CRITICAL com correção, `trivy-image.json` 0 vulnerabilidades HIGH/CRITICAL com correção (após o fix de `lz4-java`/`snappy-java` no `pom.xml` e o workaround temporário da glibc no `Dockerfile`) |
| `dependency-review` *(workflow [dependency-review.yml](../../.github/workflows/dependency-review.yml), Fase 5.5)* | `dependency-review-action@v5.0.1`, `fail-on-severity: high`, só em `pull_request` (precisa do contexto base↔head) | Sim — **validado na CI** ([run 48681702897](https://github.com/silvars/itau-people-management-service/actions/runs/48681702897/job/149633970305), PR #24, 6s): 0 pacotes vulneráveis, 0 licenças incompatíveis; 1 licença "não detectada" (`actions/checkout@7.*.*`, referenciado no próprio `dependency-review.yml`) investigada na origem — MIT, confirmado via `api.github.com/repos/actions/checkout/license`; falso negativo do scanner para range de versão de Action, não exceção |

Os nomes `build-test` e `quality` são os que devem ser marcados como obrigatórios na proteção da `main` (feita pelo autor na UI; o agente não altera a proteção). **Estado em 2026-12-11:** o ruleset `main-protect` exige `build-test`, `quality`, `clean-start`, `mutation` e `security`; `dependency-review` **não** está na lista; o efeito de bloqueio ainda **não foi demonstrado** ([ci-blocking-evidence §6](../evidence/phase-5-6/ci-blocking-evidence.md)). *(Texto anterior, histórico: "Sem isso, um check vermelho não impede o merge … falta só a decisão do autor de marcá-los como obrigatórios.")*

## 3. Pre-commit local (opcional)

```bash
make hooks                       # = scripts/install-hooks.sh  (core.hooksPath=.githooks)
scripts/install-hooks.sh --remove
```

O hook [.githooks/pre-commit](../../.githooks/pre-commit) roda o Spotless se houver `.java` no commit e a checagem de migrations se houver `V*.sql`. Se `java` não existir ou a base `origin/main` não puder ser resolvida, **avisa e segue** (o CI executa). Não inclui testes, JaCoCo, gitleaks nem ShellCheck: seriam lentos ou dependem de ferramentas ausentes localmente.

## 4. Fluxo do desenvolvedor

```bash
make format        # antes de commitar (ou deixe o hook acusar)
make test-fast     # ciclo rápido, sem Docker (não roda os gates)
make test          # = ./mvnw verify: tudo, inclusive gates (exige Docker)
```

## 5. Limitações (o que isto não garante)

- **`-DskipTests` desliga os gates de cobertura por módulo:** sem `jacoco.exec` o `check` do JaCoCo é pulado ("Skipping JaCoCo execution due to missing execution data file", verificado). O CI não usa skip.
- Cobertura mede execução, não qualidade dos asserts (o PIT do `domain` cobre isso: limiar bloqueante 90% no job `mutation` desde a Fase 5.4).
- Spotless cobre **apenas Java**; SQL, YAML e Markdown não são formatados.
- O estilo adotado reformatou 25 arquivos num commit `style:` isolado. Se o PR for integrado por *squash*, esse commit deixa de existir no histórico da `main` (o isolamento só se preserva com *merge commit* ou *rebase*). Não foi criado `.git-blame-ignore-revs` (o hash não é estável sob squash).
- O check de migrations compara o **índice** (commitado + staged) com o ancestral comum da base. Alterações só no disco, sem `git add`, não são avaliadas (não entram no commit). Migrations já em `main` são imutáveis, mas uma migration nova ruim só é pega na revisão.
- As actions usam tags de versão principal (`@v7`, `@v6`), não SHA fixado.

## 6. Validação executada (local, violações **não commitadas** e revertidas)

Java 21.0.13.1, Maven 3.9.9. Baseline antes: `./mvnw -pl app -am test` verde (24 + 11 + 3 + 46 testes). Depois da formatação: mesmo resultado. `./mvnw clean verify`: BUILD SUCCESS, G3 = 99,53% (211/212 linhas); `domain` 100% linhas / 95,8% ramos (53/53; 23/24); `application` 100% / 100%.

| Gate | Violação controlada | Resultado observado |
|---|---|---|
| G1 | mantido só `DepartmentNameTest` (3 arquivos de teste do `domain` removidos) | `BUILD FAILURE`: linhas 0,28 < 0,90; ramos 0,33 < 0,80 |
| G2 | `CreateDepartmentTest` removido | `BUILD FAILURE`: linhas 0,40 < 0,90; ramos 0,75 < 0,80 |
| G1 sem `clean` (com `append=false`) | idem G1 | `BUILD FAILURE` (mesmos valores) |
| G3 | `-Dcoverage.aggregate.line.min=0.999` | `[G3] FALHOU: 99.53% (211/212), mínimo 99.90%`; `people-app` FAILURE |
| G3 (relatório ausente) | `java scripts/CheckAggregateCoverage.java /tmp/nao-existe.xml 0.8` | exit 1 (falha fechada) |
| Spotless | classe mal formatada acrescentada ao `domain` | `format violations`, `BUILD FAILURE` |
| Migrations (script) | `scripts/test-check-migrations-immutable.sh`: 15 casos em repositório Git temporário (edição, remoção e renomeação staged; staged com o arquivo restaurado no disco; remoção só do índice; migration nova staged e em commit; edição e remoção em commit; edição só no disco; base inexistente; base zero) | 15 passaram, 0 falharam |
| Pre-commit | commit com Java mal formatado; commit com `V1` editada; `V1` editada e staged com o arquivo restaurado no disco; `V1` renomeada para um nome que não é migration | os quatro bloqueados (exit 1); `HEAD` inalterado |

Uma primeira tentativa de G1/G2 (remover **um** teste) **passou**: não derrubou os limites (e, sem `clean`, os dados antigos do `jacoco.exec` mascaravam a queda); por isso não foi tomada como prova. A prova válida é a das linhas acima.

Os testes do script reproduziram duas falhas da primeira versão, que comparava a **árvore de trabalho** com a base: (a) uma edição staged passava se o arquivo fosse restaurado no disco; (b) uma edição só no disco, sem `git add`, bloqueava. A versão atual compara o **índice** (commitado + staged), que é o conteúdo do commit.

### 6.1 Execução real do CI (PR #10)

Registro **separado** da validação local acima: é a primeira execução dos workflows no GitHub Actions, evento `pull_request`, commit `2172814` (cabeça do PR naquele momento), [run 48212263171](https://github.com/silvars/itau-people-management-service/actions/runs/48212263171).

| Check | Resultado |
|---|---|
| `build-test` | ✅ passou: `./mvnw -B verify` com 24 + 11 + 3 + 46 testes, G1/G2 atendidos, G3 = 99,53% (211/212), relatórios JaCoCo publicados como artefato |
| `quality` | ✅ passou: Spotless, migrations imutáveis (base = base do PR) e ShellCheck |
| SonarCloud Code Analysis (informativo) | ✅ passou |

O resultado acima vale **apenas** para o commit `2172814`. Execuções posteriores (registradas em 2026-12-08, ~23:50; todas **CI real**, não teste local):

| Run | Evento | Commit | Resultado |
|---|---|---|---|
| [48212263171](https://github.com/silvars/itau-people-management-service/actions/runs/48212263171) | `pull_request` (#10) | `2172814` | `build-test` e `quality` *success* (detalhe acima) |
| [48213446917](https://github.com/silvars/itau-people-management-service/actions/runs/48213446917) | `pull_request` (#10) | `42aec52` | *success*; o log do `quality` mostra "15 passaram, 0 falharam" (testes do script de migrations) e a checagem de migrations OK |
| [48213961178](https://github.com/silvars/itau-people-management-service/actions/runs/48213961178) | `push` na `main` | `5246c19` (merge do #10) | workflow *success* (os jobs não foram reinspecionados um a um) |
| [48214556039](https://github.com/silvars/itau-people-management-service/actions/runs/48214556039) | `pull_request` (#11) | `2637ad5` | workflow *success*; `build-test`, `quality` e SonarCloud *success* (fatia 3.3; esta execução **não** valida permissões de agente) |
| [48221973378](https://github.com/silvars/itau-people-management-service/actions/runs/48221973378) | `push` na `main` | `9da76e6` (merge da PR #11) | `build-test` e `quality` *success* |

O PR #10 foi mergeado em 2026-12-08 às 23:32:46 (merge commit `5246c19`).

## 7. Fora desta fatia (pendente)

Segurança no CI, `clean-start` no CI, job de PIT e Dependabot **foram implementados nas Fases 5.4/5.5** (ver §2). **Ainda pendentes:** PR template e `CODEOWNERS`. **Proteção da `main` *(atualizado em 2026-12-11)*:** o ruleset `main-protect` (ativo, sem *bypass*) exige `build-test`, `quality`, `clean-start`, `mutation` e `security` (*strict*), além de PR e bloqueio de deleção/force-push (`gh api …/rulesets/29246477`, somente leitura; `updated_at` 2026-12-10T23:28:05-03:00). **Não** exige `dependency-review` e o **bloqueio efetivo do merge não foi demonstrado** por PR descartável com check vermelho (B-02 **parcial**; ver [ci-blocking-evidence §6](../evidence/phase-5-6/ci-blocking-evidence.md)). *(Texto anterior, histórico: em 2026-12-10 `branches/main/protection` → 404 e `rulesets` → `[]`, isto é, nenhum check exigido.)*
