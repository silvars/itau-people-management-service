# Correção pós-validação — Fase 4.6: `StructuredLoggingIT` falhando no `./mvnw verify` real

> Sessão de correção de um defeito real relatado pelo autor após a entrega da fatia 4.6 ([nota original](2026-12-09-phase-4-6-api-governance-observability.md)). O autor executou `./mvnw verify` e colou a saída: `Tests run: 76, Failures: 1` — `StructuredLoggingIT.eachLogIsOneJsonLineWithTheStandardFieldsAndTheCorrelationId:64 sem log JSON do caso de uso na saída` (único teste vermelho; todos os demais, inclusive `UnexpectedErrorIT` e os 4 testes de ArchUnit, passaram). **Nenhum Maven/Docker/teste do projeto foi executado nesta correção** (nem pela restrição original da fatia, nem por necessidade): a investigação e a verificação da correção foram feitas por **leitura de bytecode** (`javap` contra `spring-boot`, `spring-boot-test` e `logback-*` já em `~/.m2`) e por **sondas autônomas** (`java`/`javac` direto contra esses `.jar`, programas descartáveis em `/tmp`, removidos ao final) — mesma técnica já usada nas fatias 4.5/4.6 para investigar biblioteca sem subir o projeto.

## 1. Hipótese inicial (descartada por execução)

A primeira suspeita foi de temporização: `@SpringBootTest(properties = {"logging.structured.format.console=ecs", ...})` só adicionaria essas propriedades ao `Environment` **depois** que o `LoggingApplicationListener` já tivesse lido a configuração de logging (que acontece no evento `ApplicationEnvironmentPreparedEvent`), de modo que o formato ECS nunca chegaria a ser aplicado.

**Refutada por bytecode e por sonda**: `javap` em `SpringBootContextLoader` (`spring-boot-test-4.2.0.jar`) mostra que ele registra um listener interno, `SpringBootContextLoader$PrepareEnvironmentListener`, que implementa `PriorityOrdered` com `getOrder() = Integer.MIN_VALUE` e, ao reagir a `ApplicationEnvironmentPreparedEvent`, **reaplica** `TestPropertySourceUtils.addInlinedPropertiesToEnvironment(...)` sobre o ambiente **real** do `SpringApplication.run()` — depois que o Flyway/config data já processou `application.yml`. `LoggingApplicationListener.DEFAULT_ORDER` é `Integer.MIN_VALUE + 20` (confirmado pela constante no `.class`), ou seja, **maior** (prioridade menor) que o do `PrepareEnvironmentListener`: este roda primeiro e garante que as propriedades inline do teste já estão no ambiente quando o logging é inicializado.

Duas sondas confirmaram isso na prática (programas `main()` descartáveis, sem JUnit, sem Maven):
1. Uma réplica simples (`SpringApplicationBuilder.properties(...)`) já produziu JSON ECS correto.
2. Uma réplica **fiel** ao mecanismo real — ambiente construído como o `SpringBootContextLoader` faz, com um listener `PriorityOrdered`/`Integer.MIN_VALUE` reaplicando as propriedades, **e** o `application.yml` real do projeto no classpath (incluindo `spring.application.name`, `logging.pattern.correlation` e `logging.structured.ecs.service.environment: ${APP_ENVIRONMENT:default}` da base) — também produziu o JSON ECS esperado, com `service.name`, `service.environment` e `correlationId` (do MDC) corretos.

Conclusão: o mecanismo de `@SpringBootTest(properties=...)` + logging estruturado **funciona** como desenhado; a causa do teste vermelho era outra.

## 2. Causa raiz

O teste original dependia de `@ExtendWith(OutputCaptureExtension.class)` + `CapturedOutput` — ou seja, de **ler o `System.out`** durante a chamada HTTP e procurar linhas JSON nele. Isso é frágil neste projeto especificamente porque:

- O `LoggerContext` do Logback é **um só por JVM**; o Spring Test **reaproveita contextos em cache** entre dezenas de classes de IT (`app` tem ~20 classes de `@SpringBootTest`, a maioria com a mesma configuração — um único contexto compartilhado e cacheado).
- `StructuredLoggingIT` é a **única** classe com as propriedades `logging.structured.*`, então o Spring Test obrigatoriamente cria um contexto **novo e exclusivo** para ela (confirmado: `MergedContextConfiguration.equals()` inclui `propertySourceProperties`). Esse contexto novo reconfigura o `ConsoleAppender` do Logback para ECS **no momento em que é criado** — que, no ciclo de vida do JUnit 5, acontece durante a preparação da instância do teste (`postProcessTestInstance`/primeira necessidade do contexto), um ponto do ciclo de vida que **não é garantidamente posterior** à instalação do `System.out` substituto de `OutputCaptureExtension` quando há interação com outros contextos cacheados e reconfiguração global do mesmo `LoggerContext` ao longo da suíte.
- Outros testes que já usam `CapturedOutput` neste projeto (`EmployeeEventsConsumerIT`, `OutboxToKafkaFlowIT`) não têm esse problema porque **não exigem um formato específico de console**: eles procuram um trecho de texto (`"event.recorded eventId=" + id`) que aparece de qualquer forma, em texto puro ou como valor do campo `message` dentro do JSON. `StructuredLoggingIT` é o único teste que precisa que a saída **seja** JSON — e é exatamente por isso que só ele é sensível a esse detalhe de timing/estado global, não reproduzível de forma determinística fora da suíte real.

Não foi possível confirmar o mecanismo exato da falha (qual interação específica fez o `CapturedOutput` não enxergar o JSON) sem rodar a suíte real, o que a correção **não fez**. Em vez disso, o teste foi redesenhado para não depender desse estado global.

## 3. Correção adotada

`StructuredLoggingIT` passou a provar exatamente o mesmo contrato (o Boot configura, para este contexto, um encoder que produz ECS JSON com os campos certos a partir de um evento real, com o MDC do `correlationId`), por um caminho **determinístico**:

1. `LogCapture.of(logger)` (já usado em outros ITs desta fatia) anexa um appender **direto** no logger `UseCaseLoggingInterceptor` e captura o `ILoggingEvent` **real** emitido pela chamada HTTP — independe de `System.out`/formato de console.
2. Depois que o contexto já subiu (garantidamente correto nesse ponto: o método de teste só roda após o `@SpringBootTest` terminar de inicializar), o teste busca o `ConsoleAppender` do logger raiz e pega o `Encoder` **realmente configurado** pelo Boot para este contexto (confirmado por sonda: `org.springframework.boot.logging.logback.StructuredLogEncoder`).
3. Codifica o evento capturado com esse encoder real e verifica o JSON resultante (campos achatados, `correlationId` do MDC).
4. `@DirtiesContext` substitui a dependência implícita em `@ExtendWith(OutputCaptureExtension.class)` — por higiene (o contexto deste teste, único por causa das `properties`, não deveria ficar em cache à toa).

Isso elimina qualquer dependência da ordem entre reinicialização do logging e instalação do `System.out`, ou do estado do `LoggerContext` compartilhado por outras classes.

## 4. Verificação desta correção

- Sintaxe e formatação: `google-java-format` 2.0.0 direto do `~/.m2` (mesma técnica de toda a sessão) — `--dry-run` sem diferenças após `--replace`.
- Mecanismo (buscar `ConsoleAppender`/`Encoder` do logger raiz e codificar um `ILoggingEvent` capturado) **validado por sonda** (`Probe4`, descartada): o encoder encontrado foi `ConsoleAppender` nomeado `CONSOLE` com `StructuredLogEncoder`, e `encoder.encode(evento)` reproduziu exatamente o mesmo JSON (mesmos campos, `correlationId` incluído) que a saída real do console.
- **Não executei `./mvnw verify`** (fora do que a correção deveria fazer sem autorização explícita para isso): a confirmação final de que `StructuredLoggingIT` passa de verdade é do autor.

## 5. Lição registrada

[`docs/engineering/clean-code-lessons.md` L20](../engineering/clean-code-lessons.md): não testar o *formato* de logging estruturado lendo `CapturedOutput` num `@SpringBootTest` com `properties` só daquele teste; usar `LogCapture` + o `Encoder` real do `ConsoleAppender`.

## 6. Segunda rodada — `ClassCastException` em `flatten()`

A correção da seção 3 resolveu o problema original (`sem log JSON do caso de uso na saída`), mas o autor relatou uma **nova** falha na mesma execução real: `ClassCastException: java.lang.String cannot be cast to java.util.Map` dentro do helper `flatten()`, disparada porque o JSON ECS real tem objetos aninhados (`log.logger`, `service.name`) **e** valores escalares em qualquer nível (por exemplo, strings de `error.stack_trace` quando há exceção).

Causa: `flatten()` lia a raiz com `JsonPath.parse(json).read("$", Map.class)` (forçando `Map` na raiz — correto, pois a raiz de um objeto JSON é sempre um mapa) e, ao descer recursivamente, fazia `(Map<String, Object>) nested` em **qualquer** valor de profundidade 2+, sem checar se era de fato um objeto JSON — bastava um valor aninhado ser uma `String` (ou número, booleano) para o cast explodir.

Correção: `flatten()` passou a ler a raiz sem forçar tipo (`.read("$")`, deixando o `JsonPath`/`json-smart` devolver o que o JSON realmente é) e a recursão virou `flattenValue(String prefix, Object value, Map out)`, que só desce quando `value instanceof Map<?, ?>` (pattern matching, sem cast) e, em qualquer outro caso (string, número, booleano, nulo, array), guarda o valor como folha — sem nenhum cast. Também foi adicionado `assertSingleJsonLine()`, verificação explícita (pedida pelo autor) de que a saída é uma única linha JSON válida antes de ser achatada.

Verificação: só `google-java-format --dry-run` (sintaxe/estilo); nenhum Maven executado.

## 7. Terceira rodada — causa raiz real: `LogbackLoggingSystem` não reconfigura um `LoggerContext` já "inicializado"

Com o `ClassCastException` corrigido, o autor rodou de novo e reportou uma falha **diferente**: não mais uma exceção, e sim uma *assertion failure* — a linha capturada e codificada pelo `Encoder` do `ConsoleAppender` era texto puro (`2026-12-10T09:54:53.718-03:00 INFO ... usecase.completed useCase=CreateDepartment durationMs=345`), não JSON. Ou seja: o encoder "realmente configurado" que a correção da seção 3 buscava **não era** o `StructuredLogEncoder` esperado — era um `PatternLayoutEncoder` comum.

**Investigação** (sem Maven/Docker/testes do projeto, só `javap` e sondas isoladas em `/tmp`, contra os `.jar` do `~/.m2`):

- Confirmado por `find`: não existe `logback.xml`/`logback-spring.xml` customizado em nenhum módulo — o formato vem inteiramente de `logging.structured.format.console` (suporte nativo do Boot), como já assumido.
- Desmontado `org.springframework.boot.logging.logback.LogbackLoggingSystem.initialize(...)` por bytecode: a **primeira** instrução é buscar o `LoggerContext` do SLF4J e checar `isAlreadyInitialized(loggerContext)`; se **verdadeiro**, o método dá `return` **imediatamente** — nenhum `loadDefaults`/`loadConfiguration`, nenhum `ConsoleAppender`/encoder novo é criado, a reconfiguração inteira é pulada.
- Desmontados os três métodos auxiliares: `isAlreadyInitialized(ctx)` é `ctx.getObject("org.springframework.boot.logging.LoggingSystem") != null`; `markAsInitialized(ctx)` é `ctx.putObject("org.springframework.boot.logging.LoggingSystem", new Object())`; `markAsUninitialized(ctx)` é `ctx.removeObject("org.springframework.boot.logging.LoggingSystem")`. Todos usam o **object store genérico** do `Context` do Logback (`ch.qos.logback.core.ContextBase.getObject/putObject/removeObject`, API pública, sem reflexão).
- Como o `LoggerContext` do Logback é **um único singleton por JVM** (confirmado nas rodadas anteriores) e o Spring Test **mantém contextos em cache entre classes de IT sem nunca os fechar** (fechar só acontece via `@DirtiesContext`/despejo de cache — e só o fechamento dispara `ContextClosedEvent` → `LoggingApplicationListener.onContextClosedEvent()` → `markAsUninitialized`), a **primeira** classe de `@SpringBootTest` a subir em cada fork do Surefire grava essa marca com o encoder *dela* (texto puro, sem `logging.structured.*`). Qualquer contexto único e posterior — como o de `StructuredLoggingIT`, com `logging.structured.format.console=ecs` — ainda dispara seu próprio `SpringApplication.run()`/`LoggingApplicationListener.initialize()`, mas `LogbackLoggingSystem.initialize()` vê a marca já presente e **não reconfigura nada**: o `ConsoleAppender` do logger raiz permanece com o encoder da primeira classe, nunca vira `StructuredLogEncoder`.
- **Confirmado por sonda isolada** (`Probe7`, descartada, fora do Maven): `ctx1` sem `properties`, **nunca fechado** (simulando o cache real do Spring Test) seguido de `ctx2` com `logging.structured.format.console=ecs` reproduz **exatamente** o sintoma relatado (`PatternLayoutEncoder`); removendo a marca do `LoggerContext` (`removeObject("org.springframework.boot.logging.LoggingSystem")`) antes de `ctx2` subir, o encoder correto (`StructuredLogEncoder`) é configurado.

**Correção** (só em `StructuredLoggingIT`, nenhuma classe de produção alterada — o comportamento de produção já está correto; o problema é um efeito colateral do cache de contexto do Spring Test, específico de suíte com múltiplas classes):

- `@BeforeAll` remove a marca `LoggingSystem.class.getName()` do `LoggerContext` (via `((LoggerContext) LoggerFactory.getILoggerFactory()).removeObject(...)`, API pública de `ContextBase`) **antes** do contexto deste teste subir — forçando `LogbackLoggingSystem.initialize()` a reconfigurar de verdade com as `properties` ECS desta classe.
- `@AfterAll` remove a marca de novo, por higiene — para não deixar o formato ECS "vazado" para o próximo contexto que precisar reconfigurar o logging na mesma JVM (mesmo não sendo estritamente necessário: nenhum outro teste da suíte depende do *formato* do console, só `StructuredLoggingIT`).

Nenhuma assertion foi enfraquecida, nenhum campo foi removido do log de produção, e a verificação de que detalhes internos não vazam na resposta HTTP (`UnexpectedErrorIT`) não foi tocada.

## 8. Verificação da terceira rodada

- Mecanismo completo (marca "já inicializado" bloqueando reconfiguração; remoção da marca restaurando a reconfiguração correta) **confirmado por sonda isolada** (`Probe7`, três `SpringApplication.run()` sequenciais na mesma JVM, descartada ao final): `plain-never-closed → PatternLayoutEncoder`; `structured-WITHOUT-reset (bug reproduzido) → PatternLayoutEncoder`; `structured-WITH-reset (correção) → StructuredLogEncoder`.
- Sintaxe/estilo: `google-java-format` 2.0.0 direto do `~/.m2` — `--dry-run --set-exit-if-changed` sem diferenças após reformatar.
- Tipos/resolução de símbolos: `javac` puro (sem `mvn`) compilando só `StructuredLoggingIT.java` contra os artefatos já compilados do projeto (`*/target/classes`, `*/target/test-classes` — gerados por uma execução anterior do **autor**, não desta sessão) e os `.jar` do `~/.m2` — compila sem erros.
- **Não executei `./mvnw verify`**: a confirmação final de que `StructuredLoggingIT` passa de verdade na suíte completa é do autor.

## 9. Lição registrada (rodada 3)

[`docs/engineering/clean-code-lessons.md` L21](../engineering/clean-code-lessons.md): o `LogbackLoggingSystem` do Spring Boot só reconfigura o `LoggerContext` (console, encoder) na primeira vez em que o vê na JVM; contextos de teste cacheados e nunca fechados deixam a marca "já inicializado" presa, e contextos únicos posteriores com `properties` de logging diferentes têm a reconfiguração pulada. Corrigir no teste removendo a marca (`LoggerContext.removeObject(LoggingSystem.class.getName())`) num `@BeforeAll`/`@AfterAll`.
