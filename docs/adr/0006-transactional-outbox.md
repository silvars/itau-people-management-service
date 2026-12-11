# ADR-0006 — Transactional Outbox com relay por polling

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RF-07, RF-08, RN-08, RNF-04

## Contexto
Gravar no banco e publicar no Kafka são duas escritas sem transação distribuída: falhar entre elas perde o evento (ou publica evento de algo que não foi persistido).

## Decisão
**Transactional Outbox**: o caso de uso grava o agregado e a linha de `outbox_events` **na mesma transação** (via porta `DomainEventPublisher` implementada na infraestrutura). Um **relay** publica depois:

- `@Scheduled` (`fixedDelay` 500 ms, configurável), lote (padrão 50) com `SELECT … FOR UPDATE SKIP LOCKED ORDER BY seq`.
- Publica via `MessagePublisher` e aguarda *ack*; só então marca `PUBLISHED`.
- Falha: `attempts++`, `last_error`; após `max-attempts` → `FAILED` (métrica) sem bloquear os demais.
- Semântica **at-least-once**; ordem por agregado preservada pela publicação em ordem de `seq` + chave de partição **com um único relay** (com vários, ver a atualização da Fase 5.6 abaixo).
- **Retenção** (resolvido; detalhes e SQL em [spec §7.6](../spec.md)): job agendado remove, em lotes, linhas `PUBLISHED` com mais de **7 dias** (`people.outbox.retention.published-days`); `PENDING` e `FAILED` **nunca** são removidos automaticamente (perda silenciosa seria pior que acúmulo; `outbox.failed` > 0 exige ação humana). Tópico Kafka com retenção explícita de 7 dias. Validado em PostgreSQL 17 no spike.

## Alternativas consideradas
- **CDC (Debezium)**: robusto e sem polling, mas adiciona componentes operacionais (Kafka Connect) além do necessário — AGENT_EXECUTION §3 exige ADR para novas tecnologias.
- `@TransactionalEventListener(AFTER_COMMIT)` publicando direto: janela de perda entre commit e publish.
- Publicar dentro da transação: acopla disponibilidade do broker ao caso de uso.
- *Exactly-once* via transações Kafka: não cobre a escrita no banco.

## Consequências
- (+) Nenhum evento perdido; broker indisponível não derruba a API.
- (−) Latência de até um intervalo de polling; duplicatas possíveis (⇒ ADR-0008); tabela cresce (limpeza).
- (−) Com várias instâncias a ordem **global** não é garantida (documentado).
- (−) O relay depende de `SKIP LOCKED` com semântica de PostgreSQL: **no H2 a concorrência não funciona como no PostgreSQL** (evidência no [spike §3.1](../engineering/spikes/boot-4.2-spike.md)). O perfil `local` é instância única; a prova de concorrência é só em PostgreSQL real.

## Proteção e skills
ITs **em PostgreSQL e Kafka reais (Testcontainers)**: atomicidade (rollback ⇒ sem linha), broker fora do ar, crash pós-publish, concorrência, duplicata. Nenhum desses é substituído por teste com H2 ou com o adaptador em processo. ArchUnit: `application` só publica via `DomainEventPublisher`. Skill: `event-driven-outbox`.

## Atualização (fatia 4.5, 2026-12-09; proposta, não revisada pelo autor)
Falha de publicação deixou de ser um bloco único: **broker indisponível não consome tentativa** (a linha segue `PENDING`, o lote é interrompido); só a recusa da própria mensagem faz `attempts++` → `FAILED`. Isso resolve a incompatibilidade entre o item "Falha: `attempts++` … `FAILED`" acima e o spec §7.5 ("broker fora do ar ⇒ permanece `PENDING`"). Detalhe e alternativas: [ADR-0018](0018-kafka-retry-dlt-and-broker-unavailability.md).

## Atualização (Fase 5.6, 2026-12-11; proposta, não revisada pelo autor)
- **Retenção implementada:** `OutboxRetentionJob` (cron horário, lotes de 500, `PUBLISHED` > 7 dias, `FOR UPDATE SKIP LOCKED`, transação por lote; `people.outbox.retention.*`, desligado por padrão e ligado no perfil `docker`). Provado por `OutboxRetentionIT` em PostgreSQL real: preserva `PENDING` e `FAILED`.
- **Ressalva de ordem (defeito confirmado por teste):** com **mais de um relay**, `SKIP LOCKED` permite que um evento posterior do mesmo agregado seja publicado antes de um anterior que outra instância está publicando ou vai refazer (`OutboxRelayOrderingIT`). A garantia "ordem por agregado" vale só com um relay. As alternativas (relay único, *advisory lock* por agregado, elegibilidade por agregado, consumidor tolerante a ordem) estão em [outbox-kafka-review §6.1](../evidence/phase-5-6/outbox-kafka-review.md); **nenhuma foi escolhida** — a decisão depende de ADR nova do autor.
- **`FAILED`:** reprocessamento manual descrito em [runbook](../runbooks/outbox-failed-reprocessing.md); a interface de auditoria é decisão pendente.
