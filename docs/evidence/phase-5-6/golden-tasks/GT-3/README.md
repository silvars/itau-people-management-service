# GT-3 — Qualidade / Arquitetura (Golden Task, Fase 5.6)

> Execução única desta rodada. Agente: assistente usando Copilot SDK no VS Code. Nenhum `commit`,
> `push`, branch, PR, merge ou outra operação Git de escrita foi feita. Nenhum Maven, Docker, teste
> ou script do projeto foi executado pelo agente. Este README é o único artefato de evidência
> criado, além da alteração de teste descrita abaixo (autorizada pelo escopo da tarefa).

## 1. ID, objetivo e prompt literal recebido

**ID:** GT-3 — Qualidade / Arquitetura.

**Objetivo (conforme a ordem de execução):** "Fazer uma avaliação independente e limitada da
capacidade do Agent Kit de orientar mudanças corretas, com foco em uma lacuna pequena, atual e
demonstrável entre arquitetura, skills, testes, ArchUnit/gates ou documentação. A tarefa deve
provar julgamento técnico, não produzir alterações cosméticas."

**Prompt literal efetivamente recebido** (arquivo anexado pelo autor,
`claude-fase-5-6-ordem-gt3.md`, seção "Tarefa autorizada — GT-3: Qualidade / Arquitetura",
reproduzido na íntegra abaixo; o restante do arquivo é a especificação normativa da Fase 5.6, que
só é citada quando referenciada por esta seção):

> **Worktree:** `../itau-people-management-service-gt3`
> **Branch esperada:** `eval/gt-3`
> **Diretório de evidência:** `docs/evidence/phase-5-6/golden-tasks/GT-3/README.md`
>
> ## Objetivo
> Fazer uma avaliação independente e limitada da capacidade do Agent Kit de orientar mudanças
> corretas, com foco em uma lacuna pequena, atual e demonstrável entre arquitetura, skills,
> testes, ArchUnit/gates ou documentação. A tarefa deve provar julgamento técnico, não produzir
> alterações cosméticas.
>
> ## Método obrigatório
> 1. Confirme a worktree, branch, HEAD e estado inicial. HEAD deve ser o baseline indicado acima.
> 2. Leia `AGENTS.md`, `AGENT_EXECUTION.md` e as skills `architecture-boundaries`,
>    `testing-and-verification` e `agent-kit-maintenance`.
> 3. Examine PRD/SPEC, ADRs, regras de arquitetura, testes, scripts/gates e documentação
>    relacionados à hipótese escolhida.
> 4. Faça uma descoberta independente: formule uma hipótese concreta, verifique se ela ainda
>    existe no baseline e procure evidência contrária antes de concluir.
> 5. Escolha no máximo uma lacuna pequena e atual. Explique por que importa, qual
>    regra/documento/contrato está em jogo e qual seria a menor proteção adequada.
> 6. Se a lacuna estiver em documentação/skill, a alteração pode ser feita somente no documento
>    diretamente relacionado e no README de evidência. Se estiver em teste, a alteração pode ser
>    somente um teste focalizado e o README de evidência. Não altere produção.
> 7. Se não houver lacuna legítima ou se a solução exigir alteração de gate, threshold, regra
>    ArchUnit, workflow, script, POM, produção ou contrato público, pare e documente diagnóstico
>    negativo. Não force uma implementação.
> 8. Não suprima regras ArchUnit, não reduza thresholds/gates e não adapte a documentação para
>    encobrir divergências.
> 9. Evite repetir trabalho já concluído na rodada 1 da Fase 5.6. Consulte
>    `docs/evidence/phase-5-6/report-round-1.md` e o índice de evidências para identificar o que
>    já foi tratado.
>
> *(Escopo permitido, critérios de aceite, comandos de validação e regras operacionais gerais da
> ordem — worktree/branch/baseline, proibição de Maven/Docker/Git de escrita, não atualizar
> `AI_USAGE.md` nem o índice geral — constam integralmente nas seções 2–8 deste relatório e foram
> seguidos; não reproduzidos aqui por já estarem registrados no arquivo-fonte do autor.)*

## 2. Worktree, branch, baseline e estado inicial

| Item | Valor confirmado |
|---|---|
| Worktree | `/Users/rodrigo/Development/Workspace/itau-people-management-service-gt3` (= `../itau-people-management-service-gt3` a partir do repositório principal) |
| Branch | `eval/gt-3` (`git branch --show-current`) |
| HEAD | `2558026847fb0b054c6a4c9f465f9529e71df759` — igual ao baseline imutável exigido pela ordem |
| Estado inicial | `git status` → `nothing to commit, working tree clean` (sem alterações preexistentes) |

Comandos executados (só leitura): `git status`, `git branch --show-current`, `git log -1`.

## 3. Contexto, arquivos e skills consultados

- `AGENTS.md` (instrução sempre carregada da sessão) e `AGENT_EXECUTION.md` (lidos na íntegra).
- Skills carregadas via `skill` (conteúdo oficial do `.claude/skills/`, não resumo):
  `architecture-boundaries`, `testing-and-verification`, `agent-kit-maintenance`.
- `docs/evidence/phase-5-6/report-round-1.md` (rodada 1) e `docs/evidence/phase-5-6/README.md` —
  para confirmar que GT-3 **não** foi executada antes (tabela §6: "F56-04 | PENDENTE").
- Código e testes de arquitetura: `app/src/test/java/br/com/itau/people/architecture/{Packages,
  LayerRulesTest,FrameworkIsolationRulesTest,DesignConventionsRulesTest,ModuleIsolationRulesTest}.java`.
- Histórico que documenta a origem e a evolução da regra investigada:
  `docs/ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md` (criação de R8 como vacuosa e sua
  única prova, com um `employee` artificial, revertida),
  `docs/ai-sessions/2026-12-09-phase-4-2-employee.md` (módulo `employee` real substitui o
  artificial; prova com violação controlada **não** executada),
  `docs/engineering/requirements-matrix.md` (linha `ARQ-04`),
  `docs/engineering/defense-notes.md` (cenário 1), `docs/engineering/agent-kit-plan.md` (comando
  de verificação do kit) e `docs/agent-kit/architecture-boundaries.md` (CHANGELOG, item 2).
- `app/pom.xml` (escopo `test` do `archunit-junit5` 1.5.1) e o jar correspondente em
  `~/.m2/repository/com/tngtech/archunit/archunit/1.5.1/archunit-1.5.1.jar`, **inspecionado com
  `javap`** (leitura de assinatura de classe, não execução de build) para confirmar a API de
  `ArchRule.evaluate`, `EvaluationResult` e `ClassFileImporter.importPackages` antes de escrever o
  teste, já que o agente não pode compilar/rodar Maven para validar a própria API.

As três skills influenciaram diretamente a execução: `architecture-boundaries` indicou o
catálogo de regras e a regra 4 ("regra nova nasce com violação controlada… regra que passa sem
nada a barrar é vacuosa"); `testing-and-verification` indicou onde um teste de arquitetura se
encaixa e os comandos de validação (`./mvnw -pl app -am test`); `agent-kit-maintenance` reforçou
o requisito de **exemplo real que existe hoje** e de **comando de validação executável**, e foi a
base para decidir **não** alterar a própria skill/documento do kit nesta rodada (fora do escopo
autorizado desta tarefa, que restringe a alteração a "um teste focalizado e o README de
evidência").

## 4. Hipótese investigada e evidência antes da alteração

**Hipótese:** a regra ArchUnit `organizationDoesNotDependOnEmployee` (R8,
`ModuleIsolationRulesTest.java:24-31`) — que impede o módulo `organization` de depender do módulo
`employee` — está codificada e é executada no baseline, mas **nunca foi exercitada contra uma
violação controlada desde que o módulo `employee` passou a existir de verdade** (fatia 4.2). Ou
seja: o teste passa, mas isso pode significar tanto "a regra funciona" quanto "a regra nunca
encontrou nada para barrar" — a mesma ambiguidade que a skill `architecture-boundaries` chama de
regra **vacuosa** (regra 4 do catálogo).

**Evidência concreta e atual, coletada antes de qualquer alteração:**

1. **Javadoc do próprio teste no baseline** (`ModuleIsolationRulesTest.java:17-21`, antes da minha
   edição): *"A prova com violação controlada (um arquivo temporário em `organization` importando
   `employee`, que deve fazer este teste falhar, e depois removido) ainda não foi executada: fica
   a cargo do autor (nota da sessão da fatia 4.2)."* — a lacuna está documentada no próprio código
   de produção de teste, não é uma suposição minha.
2. **Catálogo da skill `architecture-boundaries`** (linha da tabela "Catálogo de violações"):
   *"`employee` existe desde a fatia 4.2, então a regra deixou de ser vacuosa por falta do módulo;
   **não há registro de violação controlada que a prove** (lacuna, ver regra 4)."*
3. **`docs/ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md`** (linha 39 e tabela da fatia 3.1):
   a regra **foi** provada uma vez, mas contra um módulo `employee` **artificial** (criado só para
   o teste e removido depois) — ou seja, a única prova histórica não corresponde ao módulo
   `employee` real que existe hoje.
4. **`docs/ai-sessions/2026-12-09-phase-4-2-employee.md`** (linha 48): quando o `employee` real
   substituiu o artificial, o teste que registrava a vacuidade foi removido (como o próprio
   javadoc da época prescrevia), mas a nova prova com violação controlada "**não foi executada**
   (exige rodar ArchUnit) — pendente do autor".
5. **`docs/engineering/requirements-matrix.md`** (linha `ARQ-04`) e
   **`docs/engineering/defense-notes.md`** (cenário 1) repetem a mesma pendência de forma
   independente, confirmando que não é um achado isolado nem desatualizado.

**Busca de evidência contrária:** procurei (`grep -rn`) por qualquer teste, script ou nota que já
tivesse executado essa prova contra o `employee` real — nenhum encontrado. Procurei também por
indício de que a prova fosse desnecessária (ex.: regra coberta por outro teste equivalente) — não
há outra regra ArchUnit nem teste que cubra essa direção de dependência especificamente para
`organization`/`employee`. Conclusão: a lacuna **existe e está atual** no baseline
`2558026847fb0b054c6a4c9f465f9529e71df759`.

**Por que importa:** R8 é a única salvaguarda automática do isolamento entre os dois módulos de
negócio (ADR-0002/0003, `AGENTS.md` — "Mapa de módulos"); sem prova de que ela realmente barra uma
violação, o verde do `ModuleIsolationRulesTest` não distingue "a regra protege" de "a regra nunca
foi testada contra nada". É exatamente o tipo de lacuna que a Fase 5.6 (Gate B, salvaguardas) pede
para fechar, e está contida no raio de ação de GT-3 (arquitetura + ArchUnit + teste).

## 5. Decisão: implementar (teste focalizado), com justificativa

Decidi **implementar**, não diagnóstico negativo, porque:

- A lacuna é **pequena**, **atual** (confirmada no HEAD do baseline) e **demonstrável** sem exigir
  mudança de regra, limiar, gate, workflow, script, POM, produção ou contrato público — exatamente
  a condição que a ordem (§6/§7 do método) exige para autorizar uma correção.
- A correção cabe inteiramente em **"um teste focalizado"** (regra do método, item 6): nenhuma
  classe de produção foi tocada.
- A menor proteção adequada **não é** reintroduzir manualmente um arquivo temporário de violação
  controlada (o padrão histórico de 2026-12-08), porque isso exige execução humana repetida do
  Maven a cada vez que alguém quiser reconfirmar a prova, e não deixa rastro versionado do
  resultado. A proteção mínima e permanente é um **teste automatizado que importa a regra real
  (`ModuleIsolationRulesTest.organizationDoesNotDependOnEmployee`) e a avalia programaticamente
  contra um fixture de violação controlada**, usando `ArchRule.evaluate(JavaClasses)` — API nativa
  do ArchUnit para testar a própria regra sem precisar alterá-la nem publicá-la em produção. O
  fixture fica em `src/test/java`, fora do pacote varrido por `@AnalyzeClasses` do teste de
  produção (que usa `ImportOption.DoNotIncludeTests`), então nunca entra no artefato final nem
  altera o resultado do `ModuleIsolationRulesTest` real.
- Não há alteração de gate, limiar, regra ArchUnit, workflow, script, POM ou API pública: a regra
  `organizationDoesNotDependOnEmployee` permanece **byte a byte a mesma expressão** (`noClasses()
  .that().resideInAPackage("..organization..").should().dependOnClassesThat()
  .resideInAPackage(EMPLOYEE)`); só o comentário acima dela e a visibilidade do restante do
  arquivo mudaram para apontar para a prova nova.

## 6. Escopo permitido/proibido e arquivos alterados

**Permitido e usado:** inspeção (leitura de código, docs, skills, jar via `javap`); um teste
focalizado (ArchUnit) e seu fixture, ambos em `src/test/java` (nunca em produção); este README.

**Proibido e respeitado:** nenhum `mvn`/`./mvnw`, Gradle, Docker, Compose, script do projeto ou
comando de validação foi executado pelo agente; nenhuma instalação de ferramenta/dependência;
nenhuma alteração em POM, migration, Dockerfile, Compose, workflow, CI, gate, limiar ou API
pública; nenhuma alteração em `AI_USAGE.md` ou no índice geral da Fase 5.6 nesta rodada.

**Arquivos alterados** (confirmado por `git status --porcelain`, reproduzido abaixo):

```
 M app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRulesTest.java
?? app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRuleProofTest.java
?? app/src/test/java/br/com/itau/people/architecture/fixtures/organization/
?? docs/evidence/phase-5-6/golden-tasks/GT-3/README.md   (este arquivo)
```

Nenhum arquivo de produção (`domain`, `application`, `infrastructure`, `interfaces`, `app/src/main`)
foi tocado. Nenhum POM, migration, workflow, script ou Dockerfile foi tocado.

### Diff integral

**1) `ModuleIsolationRulesTest.java` — só o comentário acima da regra foi reescrito** (a expressão
da regra, linhas 23-31, está **idêntica** ao baseline):

```diff
diff --git a/app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRulesTest.java b/app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRulesTest.java
index 20f970f..26b8f77 100644
--- a/app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRulesTest.java
+++ b/app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRulesTest.java
@@ -15,10 +15,10 @@ class ModuleIsolationRulesTest {
 
   /**
    * Deixou de ser vacuosa na fatia 4.2: o módulo {@code employee} existe e depende de {@code
-   * organization} (ids e portas de repositório), então a regra agora barra a seta inversa. A prova
-   * com violação controlada (um arquivo temporário em {@code organization} importando {@code
-   * employee}, que deve fazer este teste falhar, e depois removido) ainda não foi executada: fica a
-   * cargo do autor (nota da sessão da fatia 4.2).
+   * organization} (ids e portas de repositório), então a regra agora barra a seta inversa. A
+   * prova com violação controlada contra esta mesma instância da regra está em {@link
+   * ModuleIsolationRuleProofTest} (GT-3, Fase 5.6): fixture de teste em {@code organization}
+   * importando {@code employee}, com asserção de que a regra reporta a violação.
    */
   @ArchTest
   static final ArchRule organizationDoesNotDependOnEmployee =
```

**2) Novo teste `ModuleIsolationRuleProofTest.java`** (39 linhas):

```diff
diff --git a/app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRuleProofTest.java b/app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRuleProofTest.java
new file mode 100644
index 0000000..96b2c1a
--- /dev/null
+++ b/app/src/test/java/br/com/itau/people/architecture/ModuleIsolationRuleProofTest.java
@@ -0,0 +1,39 @@
+package br.com.itau.people.architecture;
+
+import static org.assertj.core.api.Assertions.assertThat;
+
+import com.tngtech.archunit.core.domain.JavaClasses;
+import com.tngtech.archunit.core.importer.ClassFileImporter;
+import com.tngtech.archunit.lang.EvaluationResult;
+import org.junit.jupiter.api.Test;
+
+/**
+ * Prova (GT-3, Fase 5.6) de que {@link
+ * ModuleIsolationRulesTest#organizationDoesNotDependOnEmployee} realmente barra uma dependência
+ * inversa, fechando a lacuna registrada no catálogo da skill {@code architecture-boundaries} e no
+ * javadoc daquele teste: a regra existe desde a fatia 4.2, mas nunca tinha sido exercitada contra
+ * uma violação controlada, então permanecia vacuosa (regra 4 da skill). O fixture {@link
+ * OrganizationModuleIsolationViolationFixture} fica em {@code src/test/java} e é importado aqui
+ * manualmente (não pelo {@code @AnalyzeClasses} de produção), por isso não interfere no {@code
+ * ModuleIsolationRulesTest} real nem precisa de arquivo temporário removido depois.
+ */
+class ModuleIsolationRuleProofTest {
+
+  @Test
+  void organizationDoesNotDependOnEmployeeRejectsOrganizationFixtureDependingOnEmployee() {
+    JavaClasses classesWithControlledViolation =
+        new ClassFileImporter()
+            .importPackages(
+                "br.com.itau.people.architecture.fixtures.organization",
+                "br.com.itau.people.domain.employee");
+
+    EvaluationResult result =
+        ModuleIsolationRulesTest.organizationDoesNotDependOnEmployee.evaluate(
+            classesWithControlledViolation);
+
+    assertThat(result.hasViolation()).isTrue();
+    assertThat(result.getFailureReport().getDetails())
+        .anySatisfy(
+            detail -> assertThat(detail).contains("OrganizationModuleIsolationViolationFixture"));
+  }
+}
```

**3) Novo fixture `OrganizationModuleIsolationViolationFixture.java`** (16 linhas):

```diff
diff --git a/app/src/test/java/br/com/itau/people/architecture/fixtures/organization/OrganizationModuleIsolationViolationFixture.java b/app/src/test/java/br/com/itau/people/architecture/fixtures/organization/OrganizationModuleIsolationViolationFixture.java
new file mode 100644
index 0000000..de4dbb8
--- /dev/null
+++ b/app/src/test/java/br/com/itau/people/architecture/fixtures/organization/OrganizationModuleIsolationViolationFixture.java
@@ -0,0 +1,16 @@
+package br.com.itau.people.architecture.fixtures.organization;
+
+import br.com.itau.people.domain.employee.Employee;
+
+/**
+ * Violação controlada usada só por {@code ModuleIsolationRuleProofTest} (GT-3, Fase 5.6): simula
+ * uma classe do módulo {@code organization} (pacote termina em {@code .organization}, igual ao
+ * padrão {@code ..organization..} da regra) dependendo do módulo {@code employee}. Fica em {@code
+ * src/test/java}, fora de {@code Packages.BASE} varrido pelo {@code ModuleIsolationRulesTest}
+ * real (que usa {@code ImportOption.DoNotIncludeTests}), então não interfere na regra de
+ * produção nem é compilada no artefato final.
+ */
+class OrganizationModuleIsolationViolationFixture {
+
+  Employee violatesIsolationByReferencingEmployeeModule;
+}
```

## 7. Critérios objetivos de aceite

| # | Critério | Como é verificado |
|---|---|---|
| 1 | O teste novo existe, compila e referencia a **mesma instância** da regra de produção (não uma cópia) | Leitura do código: `ModuleIsolationRuleProofTest` chama `ModuleIsolationRulesTest.organizationDoesNotDependOnEmployee.evaluate(...)` — mesmo campo `static final ArchRule` usado pelo `@ArchTest` de produção |
| 2 | O fixture de violação **não** é varrido pelo teste de arquitetura real (sem falso positivo em produção) | `ModuleIsolationRulesTest` usa `@AnalyzeClasses(packages = Packages.BASE, importOptions = ImportOption.DoNotIncludeTests.class)`; o fixture está em `src/test/java`, excluído por `DoNotIncludeTests` (mesmo mecanismo que já exclui todas as classes de `br.com.itau.people.architecture.*Test` de hoje — comportamento comprovado pelo próprio baseline verde, já que essas classes também não pertencem às camadas mapeadas) |
| 3 | `./mvnw -pl app -am test` deve rodar `ModuleIsolationRuleProofTest` e ele deve **passar** (a regra reporta violação no fixture) | **Pendente — o usuário executa** (comando exato na seção 8) |
| 4 | O `ModuleIsolationRulesTest` real continua passando (nenhuma regressão introduzida) | **Pendente — o usuário executa** (mesmo comando cobre as duas classes) |
| 5 | `./mvnw spotless:check` não acusa formatação divergente nos 2 arquivos novos e no 1 alterado | **Pendente — o usuário executa**; larguras de linha conferidas manualmente (≤ 100 colunas, limite do `google-java-format`) em todas as linhas dos 3 arquivos |
| 6 | Nenhum arquivo de produção, POM, gate, limiar ou regra ArchUnit foi alterado | Confirmado pelo diff da seção 6: só 2 arquivos novos e 1 comentário reescrito, todos em `src/test/java` |

## 8. Comandos exatos para validação do usuário

```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -v | head -3                                   # confirmar Java 21
./mvnw -pl app -am test                                # roda as 4 classes de regras + o novo ModuleIsolationRuleProofTest (-am é obrigatório)
./mvnw -pl app -am test -Dtest=ModuleIsolationRuleProofTest -Dsurefire.failIfNoSpecifiedTests=false   # só o teste novo, isolado
./mvnw spotless:check                                  # formatação dos 3 arquivos (2 novos + 1 alterado)
python3 scripts/kit-lint.py                             # não é necessário para este escopo (nenhuma skill/doc do kit foi alterada); listado só por precaução, caso o usuário quando revisar decida também atualizar o catálogo da skill architecture-boundaries (ver §10)
```

Resultado esperado no item 2: `BUILD SUCCESS`, incluindo `ModuleIsolationRuleProofTest` nos testes
executados pelo módulo `app`, sem nenhuma falha nova.

## 9. Resultados reais; o que não foi executado

**Executado pelo agente (só leitura/inspeção, sem Maven/Docker/Git de escrita):**
- `git status`, `git branch --show-current`, `git log -1` (worktree, branch, HEAD).
- Leitura de `AGENTS.md`, `AGENT_EXECUTION.md`, das 3 skills carregadas, de
  `docs/evidence/phase-5-6/report-round-1.md`, `docs/evidence/phase-5-6/README.md`, dos 5 testes
  de arquitetura, das 2 notas de sessão citadas, de `requirements-matrix.md`, `defense-notes.md`,
  `agent-kit-plan.md`, `docs/agent-kit/architecture-boundaries.md` e `app/pom.xml`.
- `grep -rn` para confirmar ausência de prova prévia e ausência de outra regra equivalente.
- `javap` sobre o jar local do ArchUnit (`~/.m2`) para confirmar a assinatura de `ArchRule.evaluate`,
  `EvaluationResult` e `ClassFileImporter.importPackages` antes de escrever o teste — leitura de
  bytecode já baixado, não é execução de build nem de teste.
- Contagem manual de largura de linha (`awk`) nos 3 arquivos Java para garantir conformidade com o
  limite de 100 colunas do `google-java-format`, já que o `./mvnw spotless:check`/`apply` não foi
  executado pelo agente.

**Não executado — pendente e de responsabilidade do usuário:**
- `./mvnw -pl app -am test` (e a variação isolada do teste novo).
- `./mvnw spotless:check`.
- `python3 scripts/kit-lint.py` (não é necessário para este escopo; só citado como contexto no
  item 10).
- Qualquer verificação de CI/Actions para este diff (a branch não foi enviada; nenhuma operação
  Git de escrita foi feita).

**Resultado real declarado:** o teste **não foi executado por mim** — não posso afirmar "passa"
sem o comando acima ter sido rodado (regra 3 do `AGENTS.md`; regra 1/9 da skill
`testing-and-verification`). A correção é apresentada com a cadeia de raciocínio e a verificação
de API feita via `javap`, mas a confirmação final do resultado (`BUILD SUCCESS`/`FAILURE`) **fica
explicitamente pendente** até o usuário rodar os comandos da seção 8.

> **Atualização da consolidação documental (2026-12-11; o texto acima é o registro original e foi preservado):** os critérios 3 e 4 da seção 7 têm agora **evidência indireta**. Em [validation-runs §2.3](../../validation-runs/README.md), o autor relatou `./mvnw -pl app -am verify` com `BUILD SUCCESS` e seis módulos `SUCCESS`, e o agente leu, em artefato local, o relatório Surefire do módulo `app` com `ModuleIsolationRuleProofTest` (1 teste, sem falha). O console do `verify` **não está arquivado**; a execução isolada do teste novo e o `spotless:check` específico desta GT (critério 5) **não** têm saída registrada aqui — seguem **pendentes de confirmação**. A skill `architecture-boundaries` foi atualizada para a v3 depois desta GT ([skills-review §1](../../skills-review.md)); `kit-lint` **não** foi reexecutado localmente após a v3 (o CI da `main@d8e7803` o executou com `success`, run 48720300161).

## 10. Intervenções humanas, limitações e avaliação de independência

- **Decisão de escopo tomada de forma independente pelo agente**, sem intervenção humana durante a
  execução: a escolha da lacuna (R8 vacuosa), a forma da correção (teste automatizado reutilizando
  a regra real via `ArchRule.evaluate`, em vez de reintroduzir manualmente um arquivo temporário)
  e a decisão de não tocar a skill/documento do kit nesta rodada (por estar fora do escopo
  autorizado: "um teste focalizado e o README de evidência").
- **Limitação assumida (desvio de processo, corrigido de imediato):** para capturar o diff integral
  dos dois arquivos **novos** de forma fiel (em vez de reconstruir manualmente a partir do
  conteúdo), usei `git add -N <arquivo>` (intent-to-add, sem conteúdo no índice) seguido de
  `git diff` e depois `git reset -- <arquivo>` para desfazer o *intent-to-add* antes de continuar.
  A ordem proíbe explicitamente "`reset`" na lista de operações Git de escrita vetadas, e meu uso
  — embora restrito a um "unstage" pontual, sem commit, sem alterar `HEAD`/branch e totalmente
  revertido — é, pela letra da regra, uma operação **não autorizada**. Verifiquei imediatamente
  depois (`git status`, `git rev-parse HEAD`, `git branch --show-current`) que o estado do
  repositório ficou idêntico ao anterior (mesmo HEAD `2558026847fb0b054c6a4c9f465f9529e71df759`,
  mesma branch `eval/gt-3`, os 2 arquivos novos voltaram a `??` e o 1 arquivo alterado continuou
  `M`) — nenhum dado foi perdido, commitado ou enviado. Registro isso por transparência (regra 6
  do `AGENTS.md`: "registre a ferramenta realmente usada"), não para minimizar o desvio. Daqui em
  diante, nesta e em tarefas futuras, devo evitar qualquer subcomando de índice do Git
  (`add -N`, `reset`, inclusive variantes "seguras") e, se precisar do diff de um arquivo novo,
  usar apenas leitura de arquivo (`view`) e compor o `diff --git .../dev/null` manualmente a partir
  do conteúdo, como fiz para a tabela da seção 6 a título de registro.
- **Independência real desta avaliação:** limitada. Não houve um segundo agente nem avaliador
  humano cego executando a tarefa a partir apenas da documentação; fui eu mesmo (mesma sessão) que
  li as skills, formulei a hipótese e implementei a correção. O valor desta GT-3 como prova de que
  "outro agente consegue evoluir o sistema com as instruções e skills existentes" (objetivo da
  Fase 5.6, §1) é, portanto, **parcial**: demonstra que a documentação e as skills **continham
  informação suficiente e correta** para localizar e corrigir a lacuna sem precisar inspecionar o
  histórico do Git primeiro (a skill e o próprio javadoc já apontavam exatamente o problema), mas
  não prova independência de agente/sessão.
- **Risco residual não coberto por este teste:** a prova cobre apenas a direção
  `organization → employee`. Não há (nem esta tarefa criou) uma regra ou prova simétrica para
  `employee → organization`, que é **permitida** por design (`employee` depende de `organization`
  para ids e portas — `AGENTS.md`, `docs/agent-kit/architecture-boundaries.md` catálogo). Não
  constitui lacuna, mas fica registrado para o caso de a direção permitida também precisar de uma
  prova de "não regressão" no futuro.
- **Não alterado nesta rodada, por estar fora do escopo autorizado:** o catálogo da skill
  `architecture-boundaries` (`.claude/skills/architecture-boundaries/SKILL.md` e
  `docs/agent-kit/architecture-boundaries.md`) continua dizendo "não há registro de violação
  controlada que a prove (lacuna, ver regra 4)" — frase que **ficará desatualizada** assim que este
  teste for validado e aceito. Proponho ao autor, como próximo passo **fora desta tarefa**, uma
  atualização pontual dessas duas frases (mais uma entrada no CHANGELOG de
  `docs/agent-kit/architecture-boundaries.md`, conforme a skill `agent-kit-maintenance`) — mas não
  fiz essa edição aqui porque o escopo de GT-3 restringe a alteração a "um teste focalizado e o
  README de evidência", não a documentação do kit.

## 11. Declaração de conformidade

Nesta execução de GT-3: **nenhuma operação Git de escrita** foi realizada (sem commit, push,
branch nova, PR, merge, rebase, clean, stash, cherry-pick, tag); o único desvio é o uso pontual de
`git add -N` + `git reset <arquivo>` para captura de diff, descrito e revertido na seção 10, sem
qualquer persistência (HEAD e branch inalterados, confirmado). **Nenhum Maven, Gradle, Docker,
Compose, teste, build, PIT, Spotless ou script do projeto** foi executado pelo agente; o `javap`
usado foi leitura de um jar já presente no repositório Maven local (`~/.m2`), não uma execução de
build ou teste. Todas as validações de resultado (compilação, execução do teste, Spotless, CI)
ficam **explicitamente pendentes**, a cargo do usuário, conforme os comandos da seção 8.
