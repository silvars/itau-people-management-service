# ADR-0014 — Observabilidade

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RNF-06

## Contexto
Diferencial do desafio: Actuator e logs estruturados. Serviço assíncrono precisa ser diagnosticável (outbox parado, DLT, duplicatas).

## Decisão
- **Spring Boot Actuator**: `health` (liveness/readiness, db, kafka), `info`, `metrics`, `prometheus`. Endpoints sensíveis restritos por configuração (`management.endpoints.web.exposure.include` explícito).
- **Logs JSON** via suporte nativo de logging estruturado do Spring Boot (sem biblioteca extra), com `correlationId`, `eventId`, `eventType`, `employeeId` no MDC.
- **Filtro de correlação**: lê/gera `X-Correlation-Id`; propagado ao outbox (`correlation-id` no header Kafka) e ao consumidor.
- **Métricas Micrometer**: `outbox.pending` (gauge), `outbox.published`, `outbox.failed`, `history.duplicate_ignored`, tempo de publicação.
- Nada de PII nos logs/métricas (ADR-0013).

> **Atualização da fatia 4.6** ([ADR-0019](0019-api-governance-and-operational-observability.md)): o header HTTP é `X-Correlation-ID`; a correlação é persistida em `outbox_events.correlation_id` e viaja como header Kafka `correlation-id` (o envelope do evento não muda); liveness/readiness são grupos próprios e o Kafka **não** entra na readiness (só no `/actuator/health` agregado); logs JSON no perfil `docker`. `metrics`/`prometheus` e `eventId`/`eventType`/`employeeId` no MDC **não** foram implementados na 4.6 (continuam planejados).

## Alternativas consideradas
- OpenTelemetry completo (traces): valioso, mas fora do mínimo; extensão futura (nova ADR).
- `logstash-logback-encoder`: desnecessário com suporte nativo.

## Consequências
- (+) Diagnóstico de mensageria sem acesso ao banco; zero dependência extra.
- (−) Sem tracing distribuído nesta entrega.

## Proteção e skills
Teste de readiness/health e de ausência de PII em logs (captura de appender). Skills: `event-driven-outbox`, `secure-data-handling`.
