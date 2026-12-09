# Código do spike (evidência)

Arquivos **não compiláveis aqui** (extensão `.txt` de propósito): são cópias do spike descartável de 2026-12-08 (Java 21 + Spring Boot 4.2.0), mantidas como evidência das [ADR-0015](../../../adr/0015-transaction-boundary-without-spring-in-application.md) (transação), [ADR-0006](../../../adr/0006-transactional-outbox.md) (retenção) e [ADR-0009](../../../adr/0009-rest-api-contract-and-versioning.md) (versão não suportada). Resultado: **25 testes, 0 falhas** (`./mvnw verify`, PostgreSQL 17 e Kafka reais via Testcontainers 2.0.5).

| Arquivo | Para quê |
|---|---|
| `CommandUseCase`, `QueryUseCase` | Marcadores em `application` (sem Spring) |
| `CreateThing` | Caso de uso puro que grava agregado + linha de outbox |
| `TransactionalUseCaseConfig` | Advisors transacionais (ClassFilter por marcador + exclusão de métodos de `Object`) |
| `TransactionBoundaryTest` | Rollback e commit atômicos de agregado + outbox; proxy CGLIB |
| `TxLimitsTest` | Limitações: exceção verificada comita, `readOnly` no PostgreSQL, aninhamento, classe `final`, métodos de `Object` |
| `RetentionSqlTest` | `DELETE` em lotes só de eventos `PUBLISHED` antigos (PostgreSQL) |
| `ApiExceptionHandler`, `ApiVersioningTest`, `application.properties` | `UNSUPPORTED_API_VERSION` com `type`/`code`/`supportedVersions`; sem `spring.mvc.problemdetails.enabled` |

O spike usa `JdbcClient` e uma única classe de domínio fictícia (`Thing`); o projeto real usa JPA e é reverificado pelos testes listados na ADR-0015 §6.2.
