# Fase 5.3 — Mutation testing no `domain`: diagnóstico, execução real, análise e correções (2026-12-10)

Agente assistente usando Copilot SDK no VS Code. Modelo não identificado pela ferramenta. Branch `feat/phase-5-3-mutation-testing-domain`, criada a partir da `main` (`ee93a56`, com as Fases 5.1/5.2 já mergeadas).

## Escopo autorizado e restrições

Diagnóstico da configuração do PIT no módulo `domain`, preparação do comando de execução local, análise dos sobreviventes de uma execução real do autor e, após aprovação explícita, 4 correções pontuais de teste + `mutationThreshold=90`. **Nenhum Maven, Docker, teste ou script foi executado pelo agente em nenhuma rodada desta sessão** (a execução real do PIT foi feita pelo autor); nenhum commit, push, tag, PR ou merge foi feito; nenhum código de produção foi alterado; o job `mutation` no CI não foi criado (decisão do autor: tratar junto das Fases 5.4/5.5); o novo *mutation score* pós-correção segue sem validação real.

## O que foi lido (evidência)

- `domain/pom.xml`: plugin `pitest-maven` 1.30.2 + `pitest-junit5-plugin` 1.2.3, sem `<execution>` e sem `mutationThreshold` (não bloqueante); `targetClasses=br.com.itau.people.domain.*`; sem `targetTests`, sem exclusões, sem `<mutators>` explícito (logo, grupo DEFAULTS do PIT).
- `pom.xml` (parent): `jacoco-maven-plugin` com `prepare-agent` (`append=false`) e `report`; nenhuma referência a PIT fora do `domain`.
- `.github/workflows/ci.yml`: jobs `build-test` e `quality`; **nenhum job `mutation`**, apesar de `docs/adr/0010-testing-strategy-and-coverage.md` §4(i) e `docs/engineering/safeguards-strategy.md` §3 descreverem um job `mutation` não bloqueante no CI.
- `domain/src/test/java/...`: 12 classes de teste cobrindo `employee`/`organization`; classes de produção sem teste unitário próprio identificadas: `EmployeeId`, `DepartmentId`, `PositionId`, `EmployeeCreatedEvent`, `EmployeeStatusChangedEvent`, `AggregateRoot`.
- `~/.m2/repository/org/pitest/{pitest,pitest-maven,pitest-junit5-plugin}`: versões 1.30.2/1.30.2/1.2.3 já em cache local (mesmas do spike da ADR-0010), sem indicar execução nova.
- `docs/engineering/development-environment.md`: comando documentado rodava `mutationCoverage` isolado (sem `clean test-compile` nem `-DtimestampedReports=false`), corrigido nesta sessão.

## Correções aplicadas (documentação apenas)

- [development-environment.md](../engineering/development-environment.md): comando agora é `./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false`; caminho do relatório ajustado para `domain/target/pit-reports/index.html` e `mutations.xml`.
- [execution-plan.md](../engineering/execution-plan.md), Fase 5: nova entrada "Etapa 5.3" registrando o diagnóstico, as divergências encontradas e o que ainda depende do relatório real.

## Execução real (autor, 2026-12-10)

Comando: `./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false`. `BUILD SUCCESS`. PIT 1.30.2, Java 21.0.13.1, Maven 3.9.9, 35s.

| Métrica | Valor |
|---|---|
| Mutações geradas | 129 |
| `KILLED` | 122 |
| `SURVIVED` | 7 |
| `NO_COVERAGE` / `TIMED_OUT` / `RUN_ERROR` | 0 / 0 / 0 |
| Mutation score | 94,57% (122/129) |
| Test strength | 94,57% |
| Line coverage | 100% (190/190) |
| Testes examinados / execuções | 41 / 328 |

Relatório lido pelo agente em `domain/target/pit-reports/mutations.xml` (gerado pela execução do autor, presente no working tree local).

## Classificação dos 7 sobreviventes

| # | Classe / método / linha | Mutador | Classificação | Evidência |
|---|---|---|---|---|
| 1 | `Email.isLetterOrDigit`, linha 67 (fronteira `c >= '0'`) | `ConditionalsBoundaryMutator` | **Lacuna real** | `EmailTest` usa o dígito `"1"` (`"1@a-b.example.test"`), nunca `'0'` nem `'9'` nas partes local/label; a mutação (`c > '0'`) rejeitaria o dígito `0`, mas nenhum teste expõe isso. |
| 2 | `Email.isLetterOrDigit`, linha 67 (fronteira `c <= '9'`) | `ConditionalsBoundaryMutator` | **Lacuna real** | Mesmo método, fronteira do dígito `9` (mutação `c < '9'`); mesma ausência de caso de teste nas fronteiras `0`/`9`. |
| 3 | `Email.toString`, linha 73 | `EmptyObjectReturnValsMutator` (retorno `""`) | **Lacuna real** | `doesNotExposeTheAddressInToString` só verifica `doesNotContain("ana")`; a string vazia `""` também não contém `"ana"`, então o teste não prova que o mascaramento RN-11 (`"Email[***]"`) realmente acontece. |
| 4 | `PersonName.toString`, linha 25 | `EmptyObjectReturnValsMutator` (retorno `""`) | **Lacuna real** | Mesmo padrão: `doesNotExposeTheNameInToString` só verifica `doesNotContain("Ana")`, que `""` também satisfaz; não prova o mascaramento `"PersonName[***]"`. |
| 5 | `Employee.hashCode`, linha 125 | `PrimitiveReturnsMutator` (retorno `0`) | **Equivalente / sem relevância comportamental** | `equals`/`hashCode` delegam só a `id`; o contrato `equals`/`hashCode` exige hash igual **apenas** para objetos iguais — uma constante satisfaz isso trivialmente para qualquer par, igual ou não. `equalityIsByIdentity()` testa `hasSameHashCodeAs` entre dois objetos com o mesmo `id` (ambos ficam com hash `0`, teste passa de qualquer forma) e nunca afirma que hashes de `id`s diferentes divergem — o que não é exigido pelo contrato. Busca (`grep`) não encontrou `Employee` usado como chave de `Map`/`Set` em `domain` nem `application`; o único efeito real da mutação seria degradar desempenho de tabela hash, não comportamento. |
| 6 | `Position.hashCode`, linha 55 | `PrimitiveReturnsMutator` (retorno `0`) | **Equivalente / sem relevância comportamental** | Mesma estrutura e mesmo teste (`equalityIsByIdentity()`) de `Employee.hashCode`; mesma conclusão. |
| 7 | `Department.hashCode`, linha 56 | `PrimitiveReturnsMutator` (retorno `0`) | **Equivalente / sem relevância comportamental** | Mesma estrutura e mesmo teste (`equalityIsByIdentity()`); mesma conclusão. |

**Nenhum teste foi criado e nenhum código de produção foi alterado nesta etapa.** As 4 lacunas reais (1–4) são candidatas a correção pontual, mas dependem de aprovação explícita do autor antes de qualquer teste novo. Os 3 sobreviventes equivalentes (5–7) não geram proposta de teste: criar um teste que force `hashCode() != 0` para `id`s diferentes testaria uma garantia de distribuição de hash que o domínio não precisa e que o contrato Java não exige (F12 — não criar teste artificial para matar mutante equivalente).

## Recomendação de limiar (não ativado)

`mutationThreshold=90`, **ainda não escrito em `domain/pom.xml`**, aguardando aprovação do autor. Racional:
- Score medido: 94,57% (122/129).
- Se as 4 lacunas reais forem corrigidas e os 3 equivalentes permanecerem (não há como matá-los sem teste artificial), o score sobe para 126/129 ≈ 97,67%.
- 90% fica abaixo dos dois números acima (dá margem para variação ao adicionar classes/métodos novos no `domain` sem recalibrar o limiar a cada PR), mas alto o suficiente para bloquear regressões do tipo das 4 lacunas reais encontradas aqui (cada uma, isolada, derruba o score abaixo de 90% dado o tamanho atual do conjunto de mutações).
- Não recomendo 100% nem perto disso, porque os 3 sobreviventes equivalentes são estruturais (todo agregado com `hashCode() = id.hashCode()` os reproduz) e não devem virar meta.

## Correções aplicadas (2026-12-10, aprovadas pelo autor)

**Escopo autorizado nesta rodada**: só as 4 correções de teste, `mutationThreshold=90`, e a documentação do que foi feito. Sem Maven/Docker/teste executado pelo agente; sem commit/push/PR/merge; sem alteração de código de produção; sem job `mutation` no CI (fica para 5.4/5.5).

| Arquivo | Alteração | Mutante que deve matar |
|---|---|---|
| `domain/src/test/java/br/com/itau/people/domain/employee/EmailTest.java` | Novo teste `acceptsDigitBoundariesZeroAndNine`: `new Email("0@example.test")` e `new Email("9@example.test")` devem ser aceitos e preservar o valor. | Os 2 `ConditionalsBoundaryMutator` em `Email.isLetterOrDigit:67` (`c >= '0'` → `c > '0'`; `c <= '9'` → `c < '9'`): qualquer um rejeitaria o dígito testado, derrubando a asserção. |
| `domain/src/test/java/br/com/itau/people/domain/employee/EmailTest.java` | `doesNotExposeTheAddressInToString` trocado de `doesNotContain("ana")` para `isEqualTo("Email[***]")`. | `EmptyObjectReturnValsMutator` em `Email.toString:73` (retorno `""`): `""` não é igual a `"Email[***]"`, a asserção falha. |
| `domain/src/test/java/br/com/itau/people/domain/employee/PersonNameTest.java` | `doesNotExposeTheNameInToString` trocado de `doesNotContain("Ana")` para `isEqualTo("PersonName[***]")`. | `EmptyObjectReturnValsMutator` em `PersonName.toString:25` (retorno `""`): mesma lógica. |
| `domain/pom.xml` | `<mutationThreshold>90</mutationThreshold>` adicionado à configuração do `pitest-maven`; comentário do plugin atualizado (comando correto + nota de que o goal não está vinculado a nenhuma fase, logo não roda em `./mvnw verify`). | Não mata mutante nenhum; só faz o goal `mutationCoverage` falhar se o score cair abaixo de 90% **quando invocado explicitamente**. |

Os 3 sobreviventes de `hashCode` (`Employee`/`Position`/`Department`) **não** receberam teste, por decisão do autor e por serem equivalentes/sem relevância comportamental (ver classificação acima).

**Nenhuma validação foi declarada**: o novo *mutation score* e a confirmação de que os 4 testes realmente matam os mutantes dependem da execução real do autor.

## Pendências (dependem do autor)

1. Rodar o comando de validação abaixo e enviar o resultado (novo `mutations.xml` ou o resumo do log).
2. Job `mutation` no CI: decisão adiada para as Fases 5.4/5.5, por instrução explícita do autor.

### Comando exato para validação local

```bash
cd /Users/rodrigo/Development/Workspace/itau-people-management-service
sdk env   # ou: export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -pl domain clean test   # confirma que os 3 novos/alterados testes passam (comportamento real do código, sem mutação)
./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage \
  -DtimestampedReports=false 2>&1 | tee /tmp/pit-domain-5.3-fix.log   # novo score e confirmação de que os 4 mutantes morrem; deve falhar o goal se o score cair abaixo de 90%
```

