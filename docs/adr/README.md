# Architecture Decision Records

Formato: MADR enxuto (Contexto → Decisão → Alternativas → Consequências → Proteção/Kit).
Status possíveis: `Proposta` → `Aceita` → (`Substituída por ADR-XXXX` | `Obsoleta`); `Rejeitada` quando a decisão é explicitamente recusada.

> **Versão consolidada v0.2 (Fase 1, 2026-12-08).** As decisões D-01…D-13 foram aprovadas pelo autor com ajustes, incorporados nas ADRs; o spike de Java 21 + Boot 4.2.0 foi executado ([evidência](../engineering/spikes/boot-4.2-spike.md)). **Atualização (pré-Fase 2)**: a ADR-0015 foi detalhada a pedido do autor (mecanismo, política de transação, limitações, evidências) e as ADRs 0006, 0008 e 0009 receberam as decisões de retenção, `type` e `UNSUPPORTED_API_VERSION`. As ADRs permanecem `Proposta` até a **revisão final da ADR-0015 pelo autor**, que então marca as decisões como `Aceita`; a promoção **não** foi feita pelo agente.
> **Fase 3 (2026-12-08):** o autor decidiu **não** marcar as ADRs 0001–0017 como definitivamente aceitas; ele revisará pessoalmente 0015, 0016 e 0017 antes da aprovação final. Todas seguem `Proposta`; o histórico das decisões anteriores é preservado ([phase-3-plan §8.1](../archive/phase-3-plan.md)).
> Regra do projeto: ADR aceita **não é editada** (apenas o status); mudança de decisão = nova ADR que a substitui.

**Estado em 2026-12-11 (revisão de governança).** Status oficiais: `Proposta` (Proposed), `Aceita` (Accepted), `Rejeitada` (Rejected), `Substituída por ADR-XXXX` (Superseded) e `Obsoleta`. **Aceita: 1** (ADR-0019). **Proposta: 19.** **Rejeitada: 0. Substituída: 0** — a ADR-0015 revisa um item da ADR-0002 (D-06), mas as duas seguem `Proposta`, então não há substituição formal.

**Por que 0001–0018 e 0020 seguem `Proposta`:** o autor decidiu em 2026-12-08 **não** marcá-las como aceitas até revisar pessoalmente as ADRs 0015, 0016 e 0017 ("Não marque as ADRs 0001–0017 como definitivamente aceitas ainda"; [diário completo](../archive/AI_USAGE-diario-completo-2026-12-11.md), decisão #24) e, depois, mandou **repetidamente** manter a ADR-0020 como `Proposta` (Fase 5.6). **Não há registro de aceite posterior** (a ADR-0019 é a única), e uma recomendação do agente não é aprovação. A coluna "Estado da decisão" separa **decisão de conteúdo já tomada pelo autor** (com a referência no diário) de **aceite formal**: para promover uma ADR basta o autor dizer "aceito" e a linha `Status` (e esta tabela) ser trocada para `Aceita` com a data.

**Decisões ainda em aberto que dependem do autor:** (1) ordem por agregado com ≥2 relays (ADR-0006; exige nova ADR — opções em [outbox-kafka-review §6.1](../evidence/phase-5-6/outbox-kafka-review.md)); (2) interface de reprocessamento de eventos `FAILED` do Outbox ([runbook](../runbooks/outbox-failed-reprocessing.md)); (3) aprovação das ADRs 0015, 0016, 0017, 0018 e 0020 e das demais; (4) se `dependency-review` e SonarCloud entram nos checks obrigatórios ([ci-blocking-evidence](../evidence/phase-5-6/ci-blocking-evidence.md)).

| # | Título | Status | Estado da decisão (evidência) |
|---|---|---|---|
| [0001](0001-record-architecture-decisions.md) | Registrar decisões de arquitetura | Proposta | Fase 1 aprovada em 2026-12-08 (decisão #10 do [diário completo](../archive/AI_USAGE-diario-completo-2026-12-11.md)); aceite formal **não registrado** |
| [0002](0002-hexagonal-ddd-modular-monolith.md) | Hexagonal + DDD em modular monolith | Proposta | Fase 1 aprovada; o item `@Transactional` foi revisto pela ADR-0015 (D-06). Aceite formal **não registrado** |
| [0003](0003-enforce-boundaries-maven-modules-archunit.md) | Impor fronteiras com módulos Maven + ArchUnit | Proposta | Decisão do autor registrada (#1: multi-módulo); aceite formal **não registrado** |
| [0004](0004-java-21-and-spring-boot-4.md) | Java 21 e Spring Boot 4.2 (validada por spike) | Proposta | Java 21 fixado pelo autor; Boot 4.2.0 aprovado **condicionado a spike** e o spike passou (#3); aceite formal **não registrado** |
| [0005](0005-database-and-migrations.md) | PostgreSQL por padrão, H2 local e Flyway | Proposta | Decisão do autor: H2 só no perfil `local` (#4); aceite formal **não registrado** |
| [0006](0006-transactional-outbox.md) | Transactional Outbox com relay por polling | Proposta | Outbox, relay e **retenção de 7 dias** decididos (#2; job implementado na Fase 5.6). **Em aberto:** ordem por agregado com ≥2 relays (defeito confirmado por `OutboxRelayOrderingIT`; correção exige **nova ADR** e decisão do autor). Aceite formal **não registrado** |
| [0007](0007-kafka-and-message-ports.md) | Kafka, portas de mensageria e contrato de eventos | Proposta | Decisão do autor (#2, #4); a "Atualização (fatia 4.5)" é proposta do agente, **não revisada**. Aceite formal **não registrado** |
| [0008](0008-idempotent-consumers-and-history.md) | Consumidores idempotentes e histórico `employee_events` | Proposta | Fase 1 aprovada; aceite formal **não registrado** |
| [0009](0009-rest-api-contract-and-versioning.md) | Contrato REST, erros e versionamento (header `API-Version`) | Proposta | Decisões do autor registradas (#6 sem fallback; #7 404/422); aceite formal **não registrado** |
| [0010](0010-testing-strategy-and-coverage.md) | Estratégia de testes, cobertura (gates G1–G3) e PIT | Proposta | Decisão do autor (#8: 90% com escopo e gates separados; PIT só no `domain`); aceite formal **não registrado** |
| [0011](0011-agent-engineering-kit.md) | Agent Engineering Kit: formato, local e granularidade | Proposta | Condições e gate de fundamentação aprovados pelo autor (#33, #54); aceite formal **não registrado**. Validação real no Claude Code **pendente** |
| [0012](0012-automated-safeguards.md) | Salvaguardas automáticas | Proposta | Escopo decidido pelo autor nas decisões D3 (#26–#32, #35–#38); aceite formal **não registrado** |
| [0013](0013-data-handling-and-agent-permissions.md) | Tratamento de dados e permissões do agente | Proposta | Decisões do autor registradas (#63 o agente **não** faz merge; #64 `git add -f`; #66); aceite formal **não registrado**. Efeito das permissões no Claude Code **não validado** |
| [0014](0014-observability.md) | Observabilidade | Proposta | Fase 1 aprovada; complementada (sem alteração) pela ADR-0019. Aceite formal **não registrado** |
| [0015](0015-transaction-boundary-without-spring-in-application.md) | Fronteira transacional sem Spring em `application` (revisa D-06) | Proposta | Proposta do agente após pedido do autor (#5); **revisão final do autor pendente** (condição para aceitar 0001–0017) |
| [0016](0016-execution-modes-local-and-compose.md) | Modos de execução: local (H2) e completo (Docker Compose) | Proposta | Decisões do autor (#15, #22, #25: Compose = PostgreSQL + Kafka); o autor revisaria pessoalmente esta ADR (#24); aceite formal **não registrado** |
| [0017](0017-error-translation-by-layer.md) | Responsabilidade por camada na tradução de erros (Domain → Application → Interfaces) | Proposta | Decisão do autor (#18, 2026-12-08); a própria ADR registra "aguarda aceite formal"; revisão pessoal do autor pendente (#24) |
| [0018](0018-kafka-retry-dlt-and-broker-unavailability.md) | Kafka: retry, DLT, classificação de falhas e indisponibilidade do broker (fatia 4.5) | Proposta | **Proposta do agente, não revisada pelo autor** |
| [0019](0019-api-governance-and-operational-observability.md) | API governance e observabilidade operacional (fatia 4.6) | Aceita | **Aprovada pelo autor em 2026-12-10**, após a validação manual de `./mvnw verify` e do smoke (registrado na própria ADR) |
| [0020](0020-phase-5-quality-hardening-fixes.md) | Fase 5.2: concorrência na desativação (A2), ordenação do outbox após falha (M1), PII em log (B4), HTTP 406 (B1) e limite de corpo (B2) | Proposta | **Proposta do agente; o autor instruiu manter `Proposta` até aprovação formal** (Fase 5.6, 2026-12-11). Critérios de aceite e riscos estão na própria ADR |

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
