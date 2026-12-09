# Spike — Java 21 + Spring Boot 4.2.0 (validação das dependências críticas)

> Data: 2026-12-08 · Ferramenta: GitHub Copilot CLI · Status: **concluído**; código **descartável**, executado fora do repositório (`/tmp/spike`), gerado em start.spring.io. Este documento é a evidência; o código do spike não é versionado, mas os trechos relevantes estão abaixo.
> Objetivo (ajuste D-10): validar, antes de fixar a versão, as dependências críticas do projeto e as decisões D-03 e D-06.

## 1. Ambiente

| Item | Valor |
|---|---|
| JDK | Temurin **21.0.13.1+2** (instalado via SDKMAN; o padrão da máquina continua 17) |
| Maven | 3.9.9 (wrapper gerado: `./mvnw`) |
| Boot | **4.2.0** (parent) |
| Docker | Desktop 29.8.2, daemon ativo (imagens `postgres:17-alpine`, `apache/kafka:4.0.0`) |
| Dependências do BOM | Spring Framework 7.1.0, Hibernate 7.4.15, Flyway 12.11.0, Spring Kafka 4.2.0, Kafka 4.4.0, Testcontainers 2.0.5, Jackson 3.1.8 (`tools.jackson`), JUnit 6.1.3 |
| Fora do BOM | springdoc **3.2.1** (já fixada pelo start.spring.io para o Boot 4.2), ArchUnit **1.5.1**, JaCoCo **0.8.16**, PIT **1.30.2** + `pitest-junit5-plugin` **1.2.3**, Spotless **3.12.0**, maven-enforcer **3.7.0** |

## 2. O que foi validado

Suíte do spike: **18 testes**, `./mvnw verify` → `BUILD SUCCESS` (segunda execução; a primeira teve 2 falhas, descritas em §3).

| # | Dependência / decisão | Como foi verificado | Resultado |
|---|---|---|---|
| 1 | Compilar e executar em Java 21 | `./mvnw verify`; `java -jar` | ✅ App sobe (≈19 s com H2), health `UP` |
| 2 | Enforcer exige Java `[21,22)` | `./mvnw validate` com JDK 17 | ✅ Falha com mensagem clara; passa no 21 |
| 3 | **Versionamento nativo por cabeçalho** (D-03) | Propriedades `spring.mvc.apiversion.use.header=API-Version`, `.default=1`, `.supported=1` + `@GetMapping(path="/employees", version="1")` | ✅ Sem cabeçalho → 200; `API-Version: 1` → 200; `API-Version: 2` → 400. Caminhos literais mantidos |
| 4 | Erro de versão como RFC 9457 | `spring.mvc.problemdetails.enabled=true` | ✅ `application/problem+json` (sem a propriedade, o corpo era o formato genérico do Boot) |
| 5 | springdoc 3.2.1 com Boot 4.2 + versionamento | `/v3/api-docs`, `/swagger-ui/index.html` | ✅ Paths `/employees` e `/employees/{id}` presentes; Swagger UI 200 |
| 6 | **Fronteira transacional sem Spring em `application`** (D-06) | Casos de uso em Java puro + advisors na infraestrutura (§4) | ✅ Rollback atômico de agregado **e** outbox; commit atômico; proxy CGLIB confirmado |
| 7 | Flyway 12 + PostgreSQL 17 (Testcontainers 2.0.5) | `@ServiceConnection`, migration `V1` | ✅ Aplicada; `flyway_schema_history` com 1 sucesso |
| 8 | Hibernate 7.4 `ddl-auto=validate` contra o schema do Flyway | Entidade com `seq` identity (`insertable=false`) | ✅ Contexto sobe em H2 e PostgreSQL |
| 9 | `FOR UPDATE SKIP LOCKED` do relay (Outbox) | Duas transações concorrentes reivindicando lotes | ✅ PostgreSQL: lotes **disjuntos de 3 linhas**. ⚠️ H2: ver §3.1 |
| 10 | Spring Kafka 4.2 + Testcontainers Kafka (KRaft) | Round-trip com chave, header e envelope JSON (Jackson 3) | ✅ Chave e header preservados; `schemaVersion` lido |
| 11 | Produtor confiável | Verificação de `acks=all` e `enable.idempotence=true` na `ProducerFactory` | ✅ |
| 12 | DLT após retries | `DefaultErrorHandler` + `DeadLetterPublishingRecoverer` | ✅ após corrigir o nome do tópico (§3.2) |
| 13 | ArchUnit 1.5.1 com JUnit 6 | `domain` e `application` sem `org.springframework`/`jakarta` | ✅ 2/2 regras |
| 14 | JaCoCo 0.8.16 | Relatório CSV por classe | ✅ Funciona em Java 21 com classes do Boot 4.2 |
| 15 | PIT 1.30.2 + `pitest-junit5-plugin` 1.2.3 (JUnit 6) | `mutationCoverage` no pacote `domain` | ✅ Funciona; **achou um mutante sobrevivente real** (limite `length() > 100` sem teste de fronteira) |
| 16 | Spotless 3.12.0 (google-java-format) | `spotless:check` | ✅ Detecta violações de formato |
| 17 | Logs estruturados nativos | `--logging.structured.format.console=ecs` | ✅ JSON ECS por linha (`@timestamp`, `log.level`, `service.name`, …) |
| 18 | Actuator + Prometheus | `/actuator/health`, `/actuator/prometheus` | ✅ health `UP`; 57 métricas `jvm_*` |
| 19 | 404 em `DELETE` de recurso inexistente | `@RestControllerAdvice` → `ProblemDetail` com `code` | ✅ 404 + `code` |

## 3. Achados que alteraram a documentação

### 3.1 H2 e `SKIP LOCKED` divergem do PostgreSQL
Com `... ORDER BY seq FETCH FIRST 3 ROWS ONLY FOR UPDATE SKIP LOCKED`:
- **PostgreSQL 17**: a 2ª transação recebe outras 3 linhas (nenhuma sobreposição).
- **H2 2.5**: a 2ª transação recebe **0 linhas** — o H2 bloqueia todas as candidatas antes de aplicar o limite. Segurança preservada (sem linha duplicada), mas a **concorrência não se prova no H2**.

Consequência: o perfil `local` (H2) é **instância única**; todos os testes de concorrência, falha e idempotência do outbox rodam **somente em PostgreSQL + Kafka reais** (ajuste D-02). → ADR-0005, ADR-0006, ADR-0007.

### 3.2 Spring Kafka 4.x mudou o sufixo padrão do DLT
O padrão do `DeadLetterPublishingRecoverer` passou a ser **`-dlt`** (o spike inicial esperava `.DLT` e o teste expirou aguardando a mensagem). Decisão: o projeto declara **explicitamente** o destino (`<tópico>.dlt`) com um *destination resolver*, e um teste fixa o nome. → ADR-0007.

### 3.3 Outros fatos úteis
- Starters do Boot 4 são **modulares** (`spring-boot-starter-webmvc`, `-flyway`, `-kafka`, `-*-test`, `spring-boot-h2console`); `AutoConfigureMockMvc` está em `org.springframework.boot.webmvc.test.autoconfigure`.
- Testcontainers 2.x: `org.testcontainers.postgresql.PostgreSQLContainer` e `org.testcontainers.kafka.KafkaContainer` (módulos `testcontainers-postgresql` / `testcontainers-kafka`).
- Jackson 3: `tools.jackson.databind.json.JsonMapper`; exceções não verificadas.
- Versão não suportada é normalizada para semver (`'2'` → `'2.0.0'` na mensagem).

## 4. Desenho validado: transação sem Spring em `application` (D-06)

`application` define apenas marcadores sem métodos e casos de uso em Java puro:

```java
public interface CommandUseCase {}   // transação de escrita
public interface QueryUseCase {}     // transação somente leitura

public class CreateThing implements CommandUseCase { /* sem anotações Spring */ }
```

A `infrastructure` registra os casos de uso como `@Bean` e aplica a transação por *advisor* com filtro de classe:

```java
@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement(proxyTargetClass = true)
class TransactionalUseCaseConfig {
  @Bean @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  static Advisor commandTransactionAdvisor(PlatformTransactionManager tm) {
    return advisor(tm, CommandUseCase.class, false);
  }
  // ... queryTransactionAdvisor idem, readOnly = true
  private static Advisor advisor(PlatformTransactionManager tm, Class<?> marker, boolean readOnly) {
    DefaultTransactionAttribute attr = new DefaultTransactionAttribute();
    attr.setReadOnly(readOnly);
    MatchAlwaysTransactionAttributeSource source = new MatchAlwaysTransactionAttributeSource();
    source.setTransactionAttribute(attr);
    return new DefaultPointcutAdvisor(
        new ComposablePointcut((ClassFilter) marker::isAssignableFrom),
        new TransactionInterceptor(tm, source));
  }
}
```

Evidência (`TransactionBoundaryTest`, 3/3): proxy CGLIB; falha **depois** de gravar agregado + outbox → **0 linhas** em ambas as tabelas; sucesso → ambas persistidas. ArchUnit confirma que `application` não importa `org.springframework`/`jakarta`.

Limitações conhecidas (tratadas na ADR-0015): chamada de um caso de uso por outro não passa pelo proxy (proibida por ArchUnit); isolamento/propagação não são configuráveis por caso de uso (YAGNI; extensão via ADR).

## 5. Limites desta validação (honestidade)

- É um spike com um domínio mínimo; **não** substitui os ITs do projeto real.
- Não foram testados: broker Kafka **parado durante** a publicação, crash entre publicar e marcar `PUBLISHED` e DLT por mensagem malformada de schema — são testes da Fase 4 (ADR-0006/0007).
- O desempenho (ex.: 19 s de *startup*, testes de 10–60 s) não é indicativo para o projeto real.
- PIT foi executado só sobre uma classe trivial; o limiar de mutação será definido com dados reais na Fase 5.
- O JSON do OpenAPI gerado não foi comparado com um contrato de referência (será na Fase 4).

## 6. Como reproduzir

Gerar em start.spring.io (`bootVersion=4.2.0`, Java 21; dependências: `web, data-jpa, flyway, h2, postgresql, kafka, validation, actuator, prometheus, testcontainers, springdoc-openapi`), adicionar ArchUnit/JaCoCo/PIT/Spotless/enforcer nas versões da §1 e `./mvnw verify` com Docker ativo.
