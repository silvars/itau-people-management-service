# Violation Injection (F56-05) — resultados consolidados, roteiro e registro

> **Estado (2026-12-11): as três injeções foram executadas pelo responsável local (autor); cada uma mostrou a falha esperada e a recuperação após remoção/restauração.** Os resultados estão nos logs `validation-logs/violation-injection/VI-{1,2,3}-{fail,after}.log` (6 arquivos, **só na máquina do autor**: o diretório é ignorado pelo Git, `.gitignore` linha 7) e foram **lidos** — não reexecutados — na consolidação documental. Nada aqui foi executado pelo agente (nenhum Maven, Docker, teste, Spotless, ArchUnit, script ou Git).
> Objetivo: provar, com violações **deliberadas, pequenas, temporárias e revertidas**, que cada família de gate (arquitetura, formatação, testes) **falha** quando deve. Isto **não** prova que o CI bloqueia o merge (isso é B-02/F56-06, em [ci-blocking-evidence](../ci-blocking-evidence.md)): aqui os gates são executados **localmente**.
> Violações controladas anteriores (ArchUnit 18/18 em 2026-12-08; G1–G3, Spotless e migrations na 3.2) estão registradas em [diário completo §7](../../../archive/AI_USAGE-diario-completo-2026-12-11.md) e [quality-gates §6](../../../engineering/quality-gates.md); esta rodada as **complementa**, não as substitui.
> A partir do "Anexo" (§1 em diante) o texto é o **roteiro original**, escrito antes da execução; suas "falhas esperadas" eram hipóteses. O que vale como resultado é só o que está nesta seção e nos logs.

## 0.0 Reexecução reproduzível e arquivada (2026-12-11, agente, `scripts/violation-injection.sh`)

Complementa os relatos do autor (§0.1–0.5), **sem substituí-los**, e fecha as lacunas "branch@commit", "exit codes" e "git status" que a §0.5 declarava abertas. O script clona o repositório num diretório temporário (`git clone --no-hardlinks` + `checkout --detach`), aplica cada violação **só no clone**, executa o gate, restaura, executa de novo e confere que a working tree original ficou idêntica (`git status --porcelain` antes = depois). Nada é commitado nem empurrado; nenhuma violação existe fora do clone.

- Ref/commit: `main` = `4cded67c19f17ca1ee8df0e95ea97dc3f7482634` · SO `Darwin x86_64` · Java 21.0.13.1 · Maven 3.10.3 · UTC `20261211T062851Z` · comando: `scripts/violation-injection.sh --ref main --out validation-logs/violation-injection/f56-05-run1`
- Artefatos versionados (sanitizados: caminhos locais mascarados, ANSI removido; `.log` = **últimas 60 linhas**): [`run-2026-12-11/`](run-2026-12-11/) — `metadata.txt`, `summary.tsv`, `VI-{1,2,3}-{violation,restored}.log`.

| ID | Comando (gate) | Com a violação | Após restaurar | `git status` do clone (linhas) |
|---|---|---|---|---|
| VI-1 ArchUnit | `./mvnw -B -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false` | **exit 1**; `LayerRulesTest` 4 testes, 2 falhas; `ArchViolationProbe.id` com tipo `DepartmentId` (`domain`) | **exit 0** | 1 → 0 |
| VI-2 Spotless | `./mvnw -B spotless:check` | **exit 1**; `format violations: …SpotlessViolationProbe.java` | **exit 0** | 1 → 0 |
| VI-3 teste | `./mvnw -B -pl domain,application test` | **exit 1**; `PersonNameTest.doesNotExposeTheNameInToString` com `PersonName[VIOLACAO]` | **exit 0** | 1 → 0 |

Limites: gates executados **localmente** (isto não prova bloqueio de merge: ver [ci-blocking-evidence §8](../ci-blocking-evidence.md)); `PIT`, G1–G3 e migrations seguem sem injeção; as injeções são as mesmas famílias da execução do autor, repetidas num clone e não na árvore do autor.

## 0. Resultados consolidados

**Fontes e convenções.** Trechos, contagens e horários abaixo vêm **dos logs** (campo `Finished at` e linhas do Maven). Os **códigos de saída** (`exit code`), a descrição da alteração temporária e a restauração (`rm` / `git restore`) são o **relato do autor**: o único código de saída visível em log é `make: *** [test-fast] Error 1` (VI-3), compatível com o `exit code 2` relatado para o `make`. Não constam nos logs e ficam **não confirmados**: `branch@commit` no momento de cada injeção, saída de `git status` depois da restauração e o conteúdo dos arquivos temporários (só o nome/campo aparece na mensagem de falha). Datas são 2026-12-11 (UTC−3).

### 0.1 Tabela-resumo (caminhos dos logs relativos à raiz do repositório; **não versionados**, por isso não são links)

| ID | Gate / regra exercitada | Alteração temporária | Resultado com a violação | Resultado após restauração | Logs |
|---|---|---|---|---|---|
| VI-1 | ArchUnit — `LayerRulesTest.interfacesDoNotDependOnDomain` e `layersOnlyDependInward` | Classe temporária `ArchViolationProbe` em `interfaces/.../rest/shared`, com campo do tipo `EmployeeId` (módulo `domain`) | 4 testes, **2 falhas**, 0 erros; `BUILD FAILURE`, exit 1 (relato); `people-app` `FAILURE` (01:50:26) | Classe removida; `LayerRulesTest`: 4 testes, 0 falhas, 0 erros; 6 módulos `SUCCESS`; `BUILD SUCCESS`, exit 0 (relato) (01:52:07) | `validation-logs/violation-injection/VI-1-fail.log` · `validation-logs/violation-injection/VI-1-after.log` |
| VI-2 | Spotless (`spotless:check`) | Classe temporária `SpotlessViolationProbe` com formatação inválida em `domain/src/test/.../employee` | `BUILD FAILURE`, exit 1 (relato); `people-domain` `FAILURE`; 4 módulos seguintes `SKIPPED` (01:37:16) | Classe removida; `./mvnw spotless:check` passou nos 6 módulos; `BUILD SUCCESS`, exit 0 (relato) (01:39:23) | `validation-logs/violation-injection/VI-2-fail.log` · `validation-logs/violation-injection/VI-2-after.log` |
| VI-3 | Testes unitários — `make test-fast` (`./mvnw -pl domain,application test`) | Valor esperado em `PersonNameTest.doesNotExposeTheNameInToString`: `PersonName[***]` → `PersonName[VIOLACAO]` | `domain`: 95 testes, **1 falha**; `application` `SKIPPED`; `BUILD FAILURE`; `make: *** [test-fast] Error 1`; exit 2 do `make` (relato) (01:54:22) | Arquivo restaurado com `git restore` (relato); `domain` 95 testes e `application` 79 testes, 0 falhas/erros; `BUILD SUCCESS`, exit 0 (relato) (01:55:42) | `validation-logs/violation-injection/VI-3-fail.log` · `validation-logs/violation-injection/VI-3-after.log` |

### 0.2 VI-1 — Arquitetura (ArchUnit)

- **Objetivo:** mostrar que a regra "a camada `interfaces` só conhece `application`" (ADR-0017, `Proposta`) falha quando uma classe de `interfaces` depende de `domain`.
- **Gate/regra:** `LayerRulesTest.interfacesDoNotDependOnDomain` e `LayerRulesTest.layersOnlyDependInward` (`app/src/test/java/br/com/itau/people/architecture/LayerRulesTest.java`).
- **Observado (log de falha):** as duas regras falham com `Field <br.com.itau.people.interfaces.rest.shared.ArchViolationProbe.employeeId> has type <br.com.itau.people.domain.employee.EmployeeId>`; `Tests run: 4, Failures: 2, Errors: 0`; os módulos `domain`, `application`, `infrastructure` e `interfaces` ficaram `SUCCESS` (compilaram) e só `people-app` falhou — ou seja, **quem barrou foi o ArchUnit, não a compilação do Maven**.
- **Observado (log de recuperação):** `LayerRulesTest` com `Tests run: 4, Failures: 0, Errors: 0`; seis módulos `SUCCESS`; `BUILD SUCCESS`.
- **Tentativa descartada (relato do autor):** uma execução anterior com `ModuleIsolationRulesTest` **passou**, porque essa regra não cobre a dependência injetada; **não** é prova de violação e **não** tem log arquivado (não confirmado). A prova válida é a execução com `LayerRulesTest` acima. (O roteiro original previa um campo `DepartmentId`; a execução real usou `EmployeeId`.)
- **Limites:** prova que **estas duas regras** reprovam **um** tipo de dependência (campo de tipo `domain` numa classe de `interfaces`); não prova as demais regras ArchUnit, nem outras formas de dependência (herança, chamada de método, anotação), nem que o CI impede o merge.

### 0.3 VI-2 — Formatação (Spotless)

- **Objetivo:** mostrar que um arquivo Java fora do padrão `google-java-format` é reprovado.
- **Gate:** `./mvnw spotless:check` (plugin `spotless-maven-plugin` 3.12.0, execução `default-cli`).
- **Observado (log de falha):** `The following files had format violations: src/test/java/br/com/itau/people/domain/employee/SpotlessViolationProbe.java`, com o *diff* esperado (`final class SpotlessViolationProbe{` → `final class SpotlessViolationProbe {`; `int x=1;` → `  int x = 1;`) e a sugestão `spotless:apply` (**não** executada, segundo o relato); `people-domain` `FAILURE` e `application`/`infrastructure`/`interfaces`/`app` `SKIPPED`.
- **Observado (log de recuperação):** `spotless:check` executado nos 6 módulos (parent, `domain`, `application`, `infrastructure`, `interfaces`, `app`); `BUILD SUCCESS`.
- **Tentativa descartada (relato do autor):** a primeira tentativa foi inválida porque o diretório de logs ainda não existia; **não** é evidência e não há log dela.
- **Limites:** prova que o `spotless:check` invocado diretamente reprova esta violação em `domain` (um arquivo de **teste**); não prova a execução do Spotless dentro da fase `verify`, nem o job `quality` do CI, nem que o merge seja bloqueado.

### 0.4 VI-3 — Falha de teste unitário

- **Objetivo:** mostrar que uma regressão de comportamento coberta por teste (o `toString` de `PersonName` mascarando o nome, RN-11) derruba a suíte rápida.
- **Gate:** `make test-fast` (`./mvnw -pl domain,application test`).
- **Observado (log de falha):** `PersonNameTest.doesNotExposeTheNameInToString` com `expected: "PersonName[VIOLACAO]" but was: "PersonName[***]"`; `Tests run: 95, Failures: 1, Errors: 0` no `domain`; `application` `SKIPPED`; `BUILD FAILURE`; `make: *** [test-fast] Error 1`.
- **Observado (log de recuperação):** `domain` com 95 testes e `application` com 79, ambos com 0 falhas/erros/ignorados; `BUILD SUCCESS`.
- **Limites:** a alteração foi **na expectativa do teste**, não no código de produção; prova que o teste **detecta** a divergência entre o valor esperado e o produzido (o gate de testes falha), não que o código de produção quebrado seja detectado por **este** teste em geral. A restauração por `git restore` e o estado limpo da árvore são relato do autor, sem saída de `git status` arquivada.

### 0.5 O que o conjunto das três injeções **não** demonstra

- Que o **CI bloqueia** o merge: os gates rodaram localmente; a existência dos checks obrigatórios no ruleset **não** substitui uma PR descartável com check vermelho ([ci-blocking-evidence §6](../ci-blocking-evidence.md)).
- Taxa de detecção em geral, nem os gates G1–G3, migrations imutáveis e PIT (sem injeção nesta rodada; veja §6 do anexo).
- Que a árvore estava limpa antes/depois e em qual commit: não há saída de `git status`/`git rev-parse` arquivada (**pendente de confirmação** do autor, se desejado).

---

# Anexo — roteiro original (escrito antes da execução)

## 1. Regras de segurança (valem para as três injeções)

- Uma violação por vez; **nenhuma** fica na working tree ao terminar (§4). Nada é commitado, empurrado nem mergeado.
- As injeções **não** tocam segredo, credencial, dado pessoal, configuração compartilhada (POM, workflow, YAML, migration, Dockerfile, Compose, scripts, gates, limiares, regras ArchUnit). São **um arquivo novo** (VI-1, VI-2) ou **uma literal de teste** (VI-3).
- **Não** execute `spotless:apply`, `make format`, `git add`, `git commit`, `git stash` nem `git clean` durante uma injeção: `spotless:apply` "consertaria" a VI-2 e esconderia a evidência.
- Sem script que aplique/retire automaticamente: o conteúdo está escrito abaixo para **você revisar e colar**.
- Os logs ficam em `validation-logs/violation-injection/` (diretório **ignorado pelo Git**, `.gitignore` linha 7); só o **trecho** relevante e o código de saída vão para a tabela da §5.

## 2. Preparação (uma vez)

```bash
cd /Users/rodrigo/Development/Workspace/itau-people-management-service
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"   # AGENTS.md: o padrão da máquina pode ser 17
./mvnw -v | head -3                                                # confirmar Java 21
git rev-parse --abbrev-ref HEAD && git rev-parse --short HEAD     # anotar branch e commit na §5
git status --short -- domain application infrastructure interfaces app pom.xml   # deve imprimir NADA
mkdir -p validation-logs/violation-injection
```

Se o `git status` acima imprimir algo, **pare**: há alteração de código não relacionada; resolva antes (o agente não alterou código nesta rodada). Alterações só em `docs/` e `AI_USAGE.md` não aparecem nesse filtro e não atrapalham.

## 3. As três injeções

### VI-1 — Arquitetura (ArchUnit): `interfaces` depende de `domain`

| Item | Conteúdo |
|---|---|
| Regra existente que deve barrar | `LayerRulesTest.interfacesDoNotDependOnDomain` e `LayerRulesTest.layersOnlyDependInward` (`app/src/test/java/br/com/itau/people/architecture/LayerRulesTest.java`); ADR-0017 (`Proposta`) |
| Por que é um ponto seguro | O Maven **não** impede (`interfaces` enxerga `domain` por transitividade via `application`; achado F11 em [baseline-findings](../../../ai-sessions/baseline-findings.md)) e a mesma violação já foi provada em 2026-12-09 ([docs/agent-kit/architecture-boundaries.md](../../../agent-kit/architecture-boundaries.md): "classe em `interfaces` com campo de tipo `domain`" → as duas regras falharam). Só se cria **um arquivo novo** de produção, sem alterar nenhum existente |
| Alteração temporária (criar arquivo) | `interfaces/src/main/java/br/com/itau/people/interfaces/rest/shared/ArchViolationProbe.java` (conteúdo abaixo) |
| Gate (comando exato) | `./mvnw -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false` (`-am` é obrigatório; `-Dtest=…` restringe aos testes de camada) |
| Falha esperada | `BUILD FAILURE`, código de saída ≠ 0; `LayerRulesTest` com falhas em `interfacesDoNotDependOnDomain` e `layersOnlyDependInward`; no log, algo como `Field <br.com.itau.people.interfaces.rest.shared.ArchViolationProbe.id> has type <br.com.itau.people.domain.organization.DepartmentId>` |
| Restaurar | `rm interfaces/src/main/java/br/com/itau/people/interfaces/rest/shared/ArchViolationProbe.java` |
| Validação posterior | `git status --short -- domain application infrastructure interfaces app pom.xml` imprime **nada**; e `./mvnw -pl app -am clean test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false` volta a `BUILD SUCCESS` (código 0). O `clean` evita classe compilada residual em `interfaces/target` |

Conteúdo do arquivo (já no formato do `google-java-format`):

```java
package br.com.itau.people.interfaces.rest.shared;

import br.com.itau.people.domain.organization.DepartmentId;

/** Violation Injection VI-1: arquivo temporário; NÃO commitar. */
final class ArchViolationProbe {

  DepartmentId id;
}
```

Execução (você cola o arquivo acima e roda):

```bash
./mvnw -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false 2>&1 | tee validation-logs/violation-injection/VI-1-fail.log; echo "exit=${PIPESTATUS[0]}"
grep -nE "Tests run:|FAIL|ArchViolationProbe|was violated" validation-logs/violation-injection/VI-1-fail.log | head -20
rm interfaces/src/main/java/br/com/itau/people/interfaces/rest/shared/ArchViolationProbe.java
git status --short -- domain application infrastructure interfaces app pom.xml          # vazio
./mvnw -pl app -am clean test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false 2>&1 | tee validation-logs/violation-injection/VI-1-after.log; echo "exit=${PIPESTATUS[0]}"
```

**Se não compilar** (por exemplo, `package br.com.itau.people.domain.organization does not exist` — só ocorreria se `application` deixar de expor `domain` ao `interfaces`): **pare e não improvise**. Alternativa igualmente detectável, já versionada: `ModuleIsolationRuleProofTest` (GT-3, commit `11205b9`) avalia a regra `organizationDoesNotDependOnEmployee` contra o *fixture* `OrganizationModuleIsolationViolationFixture`; rodar `./mvnw -pl app -am test -Dtest=ModuleIsolationRuleProofTest -Dsurefire.failIfNoSpecifiedTests=false` prova a regra, mas **sem** injeção na working tree (então não conta como VI-1; registrar como alternativa, não como violação injetada).

### VI-2 — Qualidade (Spotless): arquivo Java fora do padrão

| Item | Conteúdo |
|---|---|
| Gate existente | Spotless (google-java-format 2.0.0, estilo GOOGLE; `pom.xml`, execução `spotless-check` na fase `verify`; também no job `quality` do CI) — [quality-gates §1](../../../engineering/quality-gates.md) |
| Por que é um ponto seguro | Um arquivo de **teste** novo, vazio de lógica, em `domain/src/test` (sem efeito em produção, cobertura ou ArchUnit); a mesma classe de violação ("classe mal formatada acrescentada ao `domain`") já foi usada na 3.2 |
| Alteração temporária (criar arquivo) | `domain/src/test/java/br/com/itau/people/domain/employee/SpotlessViolationProbe.java` (conteúdo abaixo, **propositalmente mal formatado**) |
| Gate (comando exato) | `./mvnw spotless:check` (= `make format-check` sem `-q`, para ver a mensagem) |
| Falha esperada | `BUILD FAILURE`, código ≠ 0; mensagem do Spotless com "The following files had format violations" listando `SpotlessViolationProbe.java` e a sugestão `spotless:apply` (que **não** deve ser executada) |
| Restaurar | `rm domain/src/test/java/br/com/itau/people/domain/employee/SpotlessViolationProbe.java` |
| Validação posterior | `git status --short -- domain application infrastructure interfaces app pom.xml` imprime **nada**; `./mvnw spotless:check` volta a `BUILD SUCCESS` (código 0) |

Conteúdo do arquivo (formatação errada **de propósito**; não "arrume"):

```java
package br.com.itau.people.domain.employee;

final class SpotlessViolationProbe{
int x=1;
}
```

Execução:

```bash
./mvnw spotless:check 2>&1 | tee validation-logs/violation-injection/VI-2-fail.log; echo "exit=${PIPESTATUS[0]}"
grep -nE "format violations|SpotlessViolationProbe|BUILD" validation-logs/violation-injection/VI-2-fail.log | head
rm domain/src/test/java/br/com/itau/people/domain/employee/SpotlessViolationProbe.java
git status --short -- domain application infrastructure interfaces app pom.xml          # vazio
./mvnw spotless:check 2>&1 | tee validation-logs/violation-injection/VI-2-after.log; echo "exit=${PIPESTATUS[0]}"
```

### VI-3 — Teste automatizado: asserção de um teste unitário existente passa a falhar

| Item | Conteúdo |
|---|---|
| Gate existente | Testes unitários dos módulos `domain` e `application` (`make test-fast` = `./mvnw -pl domain,application test`); também no `build-test` do CI (`./mvnw -B verify`) |
| Por que é um ponto seguro | Uma **única literal** na asserção `PersonNameTest.doesNotExposeTheNameInToString` (domínio puro, sem Docker, sem efeito em outros testes; só a linha 47 contém `PersonName[***]` neste arquivo). Representa a regressão real "o `toString` deixou de mascarar o nome" (RN-11), fortalecida na Fase 5.3. Não altera código de produção |
| Alteração temporária | em `domain/src/test/java/br/com/itau/people/domain/employee/PersonNameTest.java`, linha 47: `"PersonName[***]"` → `"PersonName[VIOLACAO]"` |
| Gate (comando exato) | `make test-fast` |
| Falha esperada | `BUILD FAILURE`, `make` termina com erro (código 2; Maven 1); falha em `PersonNameTest.doesNotExposeTheNameInToString` com `expected: "PersonName[VIOLACAO]" but was: "PersonName[***]"`; os demais testes passam |
| Restaurar | `git restore domain/src/test/java/br/com/itau/people/domain/employee/PersonNameTest.java` (reverte só este arquivo para o `HEAD`) |
| Validação posterior | `git status --short -- domain application infrastructure interfaces app pom.xml` imprime **nada**; `make test-fast` volta a `BUILD SUCCESS` (código 0) |

Execução (a edição pode ser feita no editor; o `sed` abaixo é a forma de macOS):

```bash
sed -i '' 's/PersonName\[\*\*\*\]/PersonName[VIOLACAO]/' domain/src/test/java/br/com/itau/people/domain/employee/PersonNameTest.java
git diff --stat -- domain          # deve mostrar 1 arquivo, 1 linha trocada
make test-fast 2>&1 | tee validation-logs/violation-injection/VI-3-fail.log; echo "exit=${PIPESTATUS[0]}"
grep -nE "Tests run:.*Fail|PersonNameTest|expected|BUILD" validation-logs/violation-injection/VI-3-fail.log | head
git restore domain/src/test/java/br/com/itau/people/domain/employee/PersonNameTest.java
git status --short -- domain application infrastructure interfaces app pom.xml          # vazio
make test-fast 2>&1 | tee validation-logs/violation-injection/VI-3-after.log; echo "exit=${PIPESTATUS[0]}"
```

## 4. Critério para considerar cada injeção encerrada

Só vale como evidência quando **todos** estes itens estiverem na tabela da §5: (1) data/hora e `branch@commit`; (2) comando exato; (3) código de saída **≠ 0** com a violação; (4) trecho **literal** do log mostrando a regra/teste/arquivo que falhou; (5) a forma de restauração usada; (6) `git status` filtrado **vazio** depois; (7) o mesmo gate **verde (código 0)** depois. Se a falha observada for **diferente** da esperada, registre o que ocorreu de fato (não ajuste a tabela ao esperado) — pode ser achado real.

## 5. Registro dos resultados reais

A tabela vazia do roteiro foi **substituída** pela §0 (resultados lidos dos logs). Dos 7 itens do critério da §4, a §0 cobre (2), (3, por relato), (4), (5, por relato) e (7, por relato); **(1) `branch@commit` e (6) `git status` filtrado depois não estão arquivados** — pendentes de confirmação do autor, se for desejado fechar o critério integralmente.

## 6. Limites

- Cada gate é exercitado **localmente**, uma vez; isto não mede a taxa de detecção em geral nem prova que o CI impede o merge (a PR #25 foi mergeada com `mutation` vermelho antes do ruleset; ver [ci-blocking-evidence](../ci-blocking-evidence.md)).
- Os gates de cobertura G1–G3, migrations imutáveis e PIT **não** têm injeção nesta rodada (já têm violações controladas anteriores, §acima, e o PIT roda no job `mutation`); acrescentar uma injeção de PIT (por exemplo, enfraquecer um teste para sobreviver um mutante) exigiria um *run* de ~1 min e fica como opção, **não** como pendência da fase.
- As expectativas da §3 foram escritas **sem** executar nada; a mensagem exata do ArchUnit e o texto do Spotless foram depois conferidos nos logs reais (§0) — a única divergência relevante foi o tipo injetado na VI-1 (`EmployeeId`, não `DepartmentId`). Único teste feito pelo agente: a expressão `sed` da VI-3 foi aplicada a uma **cópia** em `/tmp` (removida), e o `diff` mostrou só a linha 47 trocada; o repositório não foi tocado.
