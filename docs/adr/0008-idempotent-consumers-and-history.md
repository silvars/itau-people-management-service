# ADR-0008 — Consumidores idempotentes e histórico `employee_events`

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RF-09, RF-10, RN-09

## Contexto
Com *at-least-once* (ADR-0006), o consumidor receberá duplicatas. O desafio exige consumidores internos que gerem log e atualizem `employee_events`.

## Decisão
- `RecordEmployeeHistory` insere em `employee_events` com `event_id` **UNIQUE**; violação = duplicata ⇒ ignorada com log `event.duplicate_ignored` e métrica (não é erro).
- O caso de uso grava e gera o log estruturado na mesma unidade (campos: `eventId`, `eventType`, `employeeId`, `occurredAt`, `correlationId`; **sem** nome/e-mail).
- A idempotência é garantida pelo **banco**, não por cache em memória (sobrevive a reinício e a múltiplas instâncias).
- Ordem de chegada não é pressuposto: histórico guarda `occurred_at`; consultas ordenam por ele.
- **Retenção** (resolvido): `employee_events` **não tem expurgo automático** — é o histórico/auditoria exigido (RF-10), contém só identificadores e dados de transição (RN-11). Definir prazo é decisão de negócio/jurídica fora do escopo; extensão futura (arquivamento/particionamento) via ADR. A limpeza do `outbox_events` não afeta a idempotência, que depende apenas de `employee_events.event_id UNIQUE`.

## Alternativas consideradas
- Tabela `processed_events` separada: duplica o que a UNIQUE em `employee_events` já garante.
- Deduplicação em memória/Redis: perde garantia ao reiniciar; nova dependência.
- Exatamente-uma-vez transacional Kafka→DB: complexo e desnecessário com a UNIQUE.

## Consequências
- (+) Simples, robusto e testável (publicar o mesmo evento 2× ⇒ 1 linha).
- (−) Tabela de histórico cresce; política de retenção fica como extensão (documentada).

## Proteção e skills
IT de idempotência (mesmo evento duas vezes; crash/retry). Skill: `event-driven-outbox`, `testing-and-verification`.
