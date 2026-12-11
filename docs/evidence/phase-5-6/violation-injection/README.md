# Violation Injection (F56-05) — roteiro e registro

> **Estado: PENDENTE — nenhuma injeção foi executada.** Este arquivo é um **roteiro** para o autor; a tabela da §5 está vazia de propósito. Nada aqui foi executado pelo agente (proibido: Maven, Docker, testes, Spotless, ArchUnit, scripts). As falhas "esperadas" abaixo são **hipóteses fundamentadas em leitura do código**, não resultado observado; só valem depois de o autor colar o trecho real do log e o código de saída.
> Objetivo: provar, com violações **deliberadas, pequenas, temporárias e revertidas**, que cada família de gate (arquitetura, formatação, testes) **falha** quando deve. Isto **não** prova que o CI bloqueia o merge (isso é B-02/F56-06, em [ci-blocking-evidence](../ci-blocking-evidence.md)): aqui os gates são executados **localmente**.
> Violações controladas anteriores (ArchUnit 18/18 em 2026-12-08; G1–G3, Spotless e migrations na 3.2) estão registradas em [AI_USAGE §7](../../../../AI_USAGE.md) e [quality-gates §6](../../../engineering/quality-gates.md); esta rodada as **complementa**, não as substitui.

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

## 5. Registro dos resultados reais (**a preencher pelo autor; vazio = não executado**)

| ID | Data/hora, `branch@commit` | Gate (comando) | Exit com violação | Trecho do log (falha) | Restauração | `git status` filtrado depois | Gate depois (exit) | Status |
|---|---|---|---|---|---|---|---|---|
| VI-1 (arquitetura) | | `./mvnw -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false` | | | | | | PENDENTE |
| VI-2 (Spotless) | | `./mvnw spotless:check` | | | | | | PENDENTE |
| VI-3 (teste) | | `make test-fast` | | | | | | PENDENTE |

## 6. Limites

- Cada gate é exercitado **localmente**, uma vez; isto não mede a taxa de detecção em geral nem prova que o CI impede o merge (a PR #25 foi mergeada com `mutation` vermelho antes do ruleset; ver [ci-blocking-evidence](../ci-blocking-evidence.md)).
- Os gates de cobertura G1–G3, migrations imutáveis e PIT **não** têm injeção nesta rodada (já têm violações controladas anteriores, §acima, e o PIT roda no job `mutation`); acrescentar uma injeção de PIT (por exemplo, enfraquecer um teste para sobreviver um mutante) exigiria um *run* de ~1 min e fica como opção, **não** como pendência da fase.
- As expectativas da §3 foram escritas **sem** executar nada; em particular, a mensagem exata do ArchUnit e o texto do Spotless devem ser conferidos no log real. Único teste feito pelo agente: a expressão `sed` da VI-3 foi aplicada a uma **cópia** em `/tmp` (removida), e o `diff` mostrou só a linha 47 trocada; o repositório não foi tocado.
