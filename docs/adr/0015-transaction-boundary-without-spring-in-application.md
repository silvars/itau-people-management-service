# ADR-0015 — Fronteira transacional sem Spring na camada `application`

- Status: Proposta (**revisada em 2026-12-08**; evidências da Fase 2 incorporadas; aguarda revisão final do autor para ser marcada `Aceita`)
- Data: 2026-12-08
- Requisitos: RNF-02, RN-08, MSG-06
- Substitui a exceção `@Transactional` da [ADR-0002](0002-hexagonal-ddd-modular-monolith.md) (ajuste D-06)
- Evidência: [spike §4](../engineering/spikes/boot-4.2-spike.md) e código em [`../engineering/spikes/boot-4.2-src/`](../engineering/spikes/boot-4.2-src/README.md)

## 1. Contexto

O caso de uso é a fronteira transacional: agregado e linha do outbox precisam ser gravados na **mesma** transação (RN-08). A proposta original permitia `@Transactional` em `application`. O autor pediu para evitar dependência de Spring espalhada nessa camada e a alternativa **mais simples** que preserve a arquitetura **sem abstrações artificiais**.

## 2. Decisão

1. `application` **não depende de Spring nem de Jakarta** (nem `spring-tx`). Só `domain` e JDK. O módulo Maven `application` não declara essas dependências (ADR-0003).
2. Todo caso de uso é uma classe Java pura, **não-`final`**, que implementa **exatamente um** marcador (interface sem métodos), definido em `application`:
   - `CommandUseCase` → transação de **escrita**;
   - `QueryUseCase` → transação **somente leitura**.
3. A **`infrastructure`** liga esses marcadores à transação (§3). Nenhuma anotação de Spring em `application`.
4. Consumidores de eventos que alteram estado (ex.: `RecordEmployeeHistory`) também são `CommandUseCase` e passam pelo mesmo mecanismo.
5. Paginação: `application` define `PageQuery`/`PageResult` próprios (sem Spring Data).
6. **Exceções de domínio e de aplicação são não verificadas** (`RuntimeException`): é o que garante o *rollback* (§4).

## 3. Como funciona (mecanismo)

Código real validado: [`TransactionalUseCaseConfig.java.txt`](../engineering/spikes/boot-4.2-src/TransactionalUseCaseConfig.java.txt).

### 3.1 Identificação dos casos de uso (o *advisor*)

Há **dois advisors** de infraestrutura, um por marcador. Cada um é um `DefaultPointcutAdvisor` formado por:

| Peça | Função |
|---|---|
| **`ClassFilter`** `marker::isAssignableFrom` | O *pointcut* casa **por tipo**: a classe-alvo é atribuível a `CommandUseCase` (ou `QueryUseCase`). Não depende de anotação, nome de pacote ou nome de classe. |
| **`MethodMatcher`** "não é método de `Object`" (`ReflectionUtils.isObjectMethod`) | Todo método público do caso de uso é transacional, **exceto** `toString/equals/hashCode`. *Achado do spike*: sem esse filtro, um `toString()` chamado (ex.: por log) abria transação. |
| **`TransactionInterceptor`** + `MatchAlwaysTransactionAttributeSource` | O *advice*: abre/commita/faz rollback usando o `PlatformTransactionManager` do contexto, com **o mesmo atributo transacional** para todo método casado (§4). Como não há anotação a ler, o `AttributeSource` "casa sempre". |

Os advisors são declarados como `@Bean static` com `@Role(ROLE_INFRASTRUCTURE)`: `static` evita instanciar a classe de configuração cedo demais (o que desativaria *post-processors* nela); `ROLE_INFRASTRUCTURE` os marca como infraestrutura de AOP, que é o que o *auto-proxy creator* de infraestrutura considera.

**O `PlatformTransactionManager` é injetado com `@Lazy`** (implementação do projeto, [`TransactionalUseCaseConfig`](../../infrastructure/src/main/java/br/com/itau/people/infrastructure/transaction/TransactionalUseCaseConfig.java)). *Achado da Fase 2*: a versão do spike injetava o gerenciador diretamente; como o *auto-proxy creator* busca os advisors cedo, isso antecipava DataSource/Flyway e o Spring registrava na subida avisos `BeanPostProcessorChecker` ("not eligible for getting processed by all BeanPostProcessors"). O spike não o revelou (os logs de subida do spike não foram inspecionados e não reverifiquei se o aviso também ocorria lá); o *smoke test* do app do projeto o revelou. Com `@Lazy`, a subida tem **0 avisos** e o comportamento transacional não mudou (mesmos testes verdes). O código em `boot-4.2-src/` é, portanto, a versão **do spike**, sem esse ajuste.

### 3.2 Como os proxies são criados

1. `@EnableTransactionManagement(proxyTargetClass = true)` registra o *auto-proxy creator* de infraestrutura do Spring (um `BeanPostProcessor`) forçando **proxy de classe (CGLIB)**. (O Spring Boot também ativa proxy de classe por padrão; ambos coincidem.)
2. Os casos de uso são registrados como `@Bean` na composição (`app`) — nenhum `@Component` em `application`.
3. Ao criar cada bean, o *creator* consulta os advisors: se o `ClassFilter` casa **e** ao menos um método casa, substitui o bean por um **proxy CGLIB** (subclasse gerada em tempo de execução, instanciada via Objenesis, sem chamar o construtor). Cada chamada passa pela cadeia de advice, que delega ao alvo dentro da transação.
4. Quem injeta o caso de uso (controller, consumidor) recebe o proxy, **tipado pela própria classe** (por isso proxy de classe e não de interface).

Evidência: `AopUtils.isCglibProxy(createThing)` é verdadeiro (`TransactionBoundaryTest`).

## 4. Política de transação

| Item | Command | Query |
|---|---|---|
| Propagação | `REQUIRED` (participa da transação em curso ou abre nova) | `REQUIRED` |
| Isolamento | `DEFAULT` do banco (PostgreSQL: *read committed*) | `DEFAULT` |
| `readOnly` | `false` | **`true`** (PostgreSQL **rejeita** escrita: *"cannot execute INSERT in a read-only transaction"*) |
| Timeout | nenhum (usa o do banco/pool) | nenhum |
| **Rollback** | `RuntimeException` e `Error` | idem |
| Commit mesmo com exceção | **exceção verificada** (`Exception`) — comportamento padrão do Spring | idem |
| Gerenciador | o único `PlatformTransactionManager` do contexto (JPA) | idem |

Consequência da linha de rollback: **nenhum caso de uso, nem exceção de domínio/aplicação, pode ser verificada** — senão a transação **comita** e deixa estado parcial (comprovado em `checkedExceptionCommitsByDefault`). Regra ArchUnit abaixo.

## 5. Limitações conhecidas (todas verificadas no spike, salvo quando indicado)

| # | Limitação | Evidência / tratamento |
|---|---|---|
| L1 | **Transação implícita pelo tipo** — quem lê um caso de uso não vê `@Transactional`. | Documentado na skill `application-use-cases`; ITs de atomicidade abaixo. |
| L2 | **Exceção verificada comita.** | `TxLimitsTest.checkedExceptionCommitsByDefault`. ArchUnit: `execute` não declara exceções verificadas; exceções do projeto estendem `RuntimeException`. |
| L3 | **Aninhamento de casos de uso é perigoso** (um bean de caso de uso que injeta outro): o interno **participa** da transação do externo (`REQUIRED`). `Query → Command` falha (o comando herda `readOnly=true`); `Command → Query` enxerga as escritas não commitadas. *(Esta ADR, na 1ª versão, atribuía a proibição a "chamada interna não passa pelo proxy" — **estava incorreta**; o motivo real é este.)* | `queryCalledFromCommandJoins…` e `commandCalledFromQuery…`. ArchUnit proíbe dependência entre casos de uso; composição se faz via serviços de domínio/portas. |
| L4 | **Proxy CGLIB exige classe não-`final`** e métodos públicos não-`final`; classe `final` falha com `AopConfigException`. | `finalUseCaseCannotBeProxiedByCglib`. ArchUnit: casos de uso não-`final`. |
| L5 | **Só métodos públicos chamados *através do proxy*** são transacionais; auto-invocação (`this.metodo()`) não passa pelo proxy. Convenção: **um único `execute`**. | Convenção + revisão (comportamento padrão do Spring AOP; não testado separadamente porque o `execute` único o evita). |
| L6 | **Falhas só detectadas no *commit*** (ex.: violação de UNIQUE no *flush*) aparecem **depois** de `execute` retornar, lançadas pelo proxy, fora do alcance do `try/catch` do caso de uso. Adaptadores de repositório usam `saveAndFlush` quando precisam traduzir a violação em erro de aplicação. | ✅ Verificado no projeto real (Fase 2, `DepartmentPersistenceIT`: nome e centro de custo). |
| L7 | **Código fora de casos de uso não é coberto** (ex.: *relay* do outbox, que precisa de transação para o `SKIP LOCKED`): a infraestrutura usa seu próprio `TransactionTemplate` — permitido porque `infrastructure` pode usar Spring. | ADR-0006. |
| L8 | **Isolamento, propagação e timeout não são configuráveis por caso de uso.** YAGNI; se necessário, novo marcador ou parâmetro via ADR. | — |
| L9 | `readOnly` foi validado **somente em PostgreSQL** (o H2 do perfil `local` pode não impor); não é usado como evidência de correção. | ADR-0005. |
| L10 | Mais de um `PlatformTransactionManager` exigirá qualificação explícita. Hoje há um. | — |

## 6. Evidência explícita da decisão (rollback e atomicidade)

### 6.1 Spike (executado, 25/25 verdes em 2026-12-08, PostgreSQL 17 real)

| Prova | Teste | O que demonstra |
|---|---|---|
| **Rollback atômico agregado + outbox** | `TransactionBoundaryTest.failureAfterWritesRollsBackAggregateAndOutboxTogether` | `CreateThing` grava o agregado e a linha de outbox e **lança depois**; as duas contagens ficam **inalteradas** |
| **Commit atômico agregado + outbox** | `TransactionBoundaryTest.successCommitsAggregateAndOutboxTogether` | Sucesso persiste os dois |
| `application` é proxiado sem Spring | `TransactionBoundaryTest.useCaseIsProxiedWithoutAnySpringAnnotationInApplication` | proxy CGLIB; ArchUnit `FrameworkIsolationRulesTest.applicationIsFrameworkFree` verde |
| `application` sem Spring/Jakarta | `FrameworkIsolationRulesTest.applicationIsFrameworkFree` (módulo `app`) | import proibido detectado (violação controlada na fatia 3.1; ver [3.1–3.3](../ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md)) |
| Limites L2, L3, L4 e Object-methods | `TxLimitsTest` (6 testes) | §5 |

Código: [`boot-4.2-src/`](../engineering/spikes/boot-4.2-src/README.md). **O spike usa `JdbcClient`**; os testes do projeto real usarão JPA, então são **reexecutados** abaixo (o spike prova o mecanismo, não o projeto).

### 6.2 No projeto real

| Fase | Teste (módulo `app`) | Critério | Resultado |
|---|---|---|---|
| 2 | `TransactionBoundaryIT` (5 testes) | (a) caso de uso é classe sem anotações e **proxy CGLIB**; (b) caso de uso de teste que grava `Department` e lança `RuntimeException` ⇒ **0 linhas** (rollback via JPA); (c) comando bem-sucedido comita; (d) exceção verificada **comita** (L2 documentada); (e) `QueryUseCase` que tenta escrever é rejeitado pelo PostgreSQL (*read-only transaction*) | ✅ **5/5** em PostgreSQL 17 real (2026-12-08) |
| 2 | **Verificação de eficácia** (mutação manual) | Trocar o marcador do advisor de comandos por outro tipo e rodar `TransactionBoundaryIT` | ✅ **falha 2/5** (proxy e rollback) — o teste detecta a quebra da decisão; código restaurado em seguida |
| 2 | `DepartmentPersistenceIT` | violação de UNIQUE traduzida via `saveAndFlush` (L6), por nome e por centro de custo | ✅ 5/5 |
| **4.4** | `OutboxAtomicityIT` | **`CreateEmployee` grava `Employee` + `outbox_events` e falha depois ⇒ nenhuma linha em ambas; sucesso ⇒ ambas**, contra PostgreSQL real | ⏳ **pendente** (o outbox ainda não existe; só o spike prova agregado + outbox, §6.1) |
| 3 | `LayerRulesTest`, `FrameworkIsolationRulesTest`, `DesignConventionsRulesTest`, `ModuleIsolationRulesTest` (módulo `app`, `app/src/test/java/br/com/itau/people/architecture/`) | regras §7 | ✅ implementadas na fatia 3.1 (PR #9) e verdes em `./mvnw -pl app -am test` (18 testes de arquitetura, 4 + 5 + 7 + 2) |

> Honestidade: a prova de **atomicidade agregado + outbox no projeto real** só existirá na Fase 4.4. Até lá, a evidência dessa combinação é o spike (§6.1) e a de rollback JPA é a `TransactionBoundaryIT`.

## 7. Regras ArchUnit (implementadas na fatia 3.1; antes, impostas por Maven e revisão)

(a) `application` não depende de `org.springframework..`/`jakarta..`; (b) toda classe em `..application..usecase..` implementa **exatamente um** marcador e é não-`final`; (c) caso de uso não depende de outro caso de uso; (d) `execute` não declara exceção verificada e exceções em `domain`/`application` estendem `RuntimeException`; (e) `@Transactional` só em `infrastructure`.

Implementação (atualizado em 2026-12-09 por pedido do autor; **só os nomes de teste**, o texto da decisão não foi alterado): (a) `FrameworkIsolationRulesTest.applicationIsFrameworkFree`; (b) `DesignConventionsRulesTest.useCasesImplementExactlyOneMarker` e `useCasesAreConcreteAndNotFinal`; (c) `DesignConventionsRulesTest.useCasesDoNotDependOnEachOther`; (d) `DesignConventionsRulesTest.executeDoesNotDeclareCheckedExceptions`, `domainThrowablesAreUnchecked` e `applicationThrowablesAreUnchecked`; (e) `FrameworkIsolationRulesTest.transactionalClassesOnlyInInfrastructure` e `transactionalMethodsOnlyInInfrastructure`. Além disso, `bannedDependencies` do Maven em `application` (ADR-0003).

## 8. Alternativas consideradas

| Alternativa | Por que não |
|---|---|
| `@Transactional` em `application` (proposta original) | Dependência de Spring espalhada em todos os casos de uso (rejeitada na revisão). |
| Porta `TransactionRunner.run(() -> …)` | Pureza total, mas todo corpo vira lambda e lembrar de usá-la é manual em cada caso de uso: abstração artificial e fácil de esquecer. |
| `TransactionTemplate` em controllers/consumidores | Vaza a transação para cada adaptador de entrada. |
| Anotação própria em `application` + advisor | Equivalente ao marcador, por método e sem checagem de tipo; o marcador é mais simples e verificável. |
| Proxy por interface (JDK) | Exigiria uma interface por caso de uso (abstração artificial). |

## 9. Consequências

- (+) `application` 100% independente de framework, com a mesma garantia do `domain` (build + ArchUnit).
- (+) Decisão de transação em **um único lugar**; novos adaptadores de entrada herdam o comportamento.
- (+) Atomicidade agregado + outbox comprovada no spike e com testes obrigatórios no projeto.
- (−) L1–L10 acima. As mais relevantes na prática: **L2** (exceções não verificadas), **L3** (sem aninhamento), **L6** (violação de constraint no commit).

## 10. Como é protegida e skills relacionadas

ArchUnit (§7) + `bannedDependencies` do Maven em `application`; ITs de §6.2; skill `application-use-cases` (inclui a tabela de limitações), `testing-and-verification`.
