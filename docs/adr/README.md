# Architecture Decision Records

Formato: MADR enxuto (Contexto → Decisão → Alternativas → Consequências → Proteção/Kit).
Status possíveis: `Proposta` → `Aceita` → (`Substituída por ADR-XXXX` | `Obsoleta`).

> **Versão consolidada v0.2 (Fase 1, 2026-12-08).** As decisões D-01…D-13 foram aprovadas pelo autor com ajustes, incorporados nas ADRs; o spike de Java 21 + Boot 4.2.0 foi executado ([evidência](../engineering/spikes/boot-4.2-spike.md)). **Atualização (pré-Fase 2)**: a ADR-0015 foi detalhada a pedido do autor (mecanismo, política de transação, limitações, evidências) e as ADRs 0006, 0008 e 0009 receberam as decisões de retenção, `type` e `UNSUPPORTED_API_VERSION`. As ADRs permanecem `Proposta` até a **revisão final da ADR-0015 pelo autor**, que então marca as decisões como `Aceita`; a promoção **não** foi feita pelo agente.
> **Fase 3 (2026-12-08):** o autor decidiu **não** marcar as ADRs 0001–0017 como definitivamente aceitas; ele revisará pessoalmente 0015, 0016 e 0017 antes da aprovação final. Todas seguem `Proposta`; o histórico das decisões anteriores é preservado ([phase-3-plan §8.1](../engineering/phase-3-plan.md)).
> Regra do projeto: ADR aceita **não é editada** (apenas o status); mudança de decisão = nova ADR que a substitui.

| # | Título | Status |
|---|---|---|
| [0001](0001-record-architecture-decisions.md) | Registrar decisões de arquitetura | Proposta |
| [0002](0002-hexagonal-ddd-modular-monolith.md) | Hexagonal + DDD em modular monolith | Proposta |
| [0003](0003-enforce-boundaries-maven-modules-archunit.md) | Impor fronteiras com módulos Maven + ArchUnit | Proposta |
| [0004](0004-java-21-and-spring-boot-4.md) | Java 21 e Spring Boot 4.2 (validada por spike) | Proposta |
| [0005](0005-database-and-migrations.md) | PostgreSQL por padrão, H2 local e Flyway | Proposta |
| [0006](0006-transactional-outbox.md) | Transactional Outbox com relay por polling | Proposta |
| [0007](0007-kafka-and-message-ports.md) | Kafka, portas de mensageria e contrato de eventos | Proposta |
| [0008](0008-idempotent-consumers-and-history.md) | Consumidores idempotentes e histórico `employee_events` | Proposta |
| [0009](0009-rest-api-contract-and-versioning.md) | Contrato REST, erros e versionamento (header `API-Version`) | Proposta |
| [0010](0010-testing-strategy-and-coverage.md) | Estratégia de testes, cobertura (gates G1–G3) e PIT | Proposta |
| [0011](0011-agent-engineering-kit.md) | Agent Engineering Kit: formato, local e granularidade | Proposta |
| [0012](0012-automated-safeguards.md) | Salvaguardas automáticas | Proposta |
| [0013](0013-data-handling-and-agent-permissions.md) | Tratamento de dados e permissões do agente | Proposta |
| [0014](0014-observability.md) | Observabilidade | Proposta |
| [0015](0015-transaction-boundary-without-spring-in-application.md) | Fronteira transacional sem Spring em `application` (revisa D-06) | Proposta |
| [0016](0016-execution-modes-local-and-compose.md) | Modos de execução: local (H2) e completo (Docker Compose) | Proposta |
| [0017](0017-error-translation-by-layer.md) | Responsabilidade por camada na tradução de erros (Domain → Application → Interfaces) | Proposta |
| [0018](0018-kafka-retry-dlt-and-broker-unavailability.md) | Kafka: retry, DLT, classificação de falhas e indisponibilidade do broker (fatia 4.5; **nova, proposta pelo agente, não revisada pelo autor**) | Proposta |
| [0019](0019-api-governance-and-operational-observability.md) | API governance e observabilidade operacional: política de `API-Version`, correlação ponta a ponta, liveness/readiness, logs estruturados e OpenAPI (fatia 4.6; **revisada e aprovada pelo autor em 2026-12-10**) | Aceita |
| [0020](0020-phase-5-quality-hardening-fixes.md) | Fase 5.2: concorrência na desativação (gap A2), ordenação do outbox por agregado após falha (gap M1), PII em log do driver/Hibernate e do `ApiExceptionHandler` (gap B4), contrato HTTP 406 (gap B1) e limite de corpo (gap B2) | Proposta |

## Template

```markdown
# ADR-NNNN — Título
- Status: Proposta | Aceita | Substituída por ADR-XXXX
- Data: AAAA-MM-DD
- Requisitos: RF-…, RNF-…
## Contexto
## Decisão
## Alternativas consideradas
## Consequências (positivas e negativas)
## Como é protegida (salvaguarda) e skills relacionadas
```
