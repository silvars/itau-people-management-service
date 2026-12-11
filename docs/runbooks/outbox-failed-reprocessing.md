# Runbook — reprocessamento de eventos `FAILED` do Outbox

> **Status: procedimento manual, proposto** (F56-14.C). Não há endpoint, job nem ferramenta de reprocessamento: a interface de *tooling* (alternativas e riscos no fim) **depende de decisão do autor**. O `UPDATE` da §3 (entre `REQUEUE-SQL-BEGIN/END`) é **extraído deste arquivo e executado** por `OutboxFailedRequeueIT` contra PostgreSQL real, com uma única troca: a variável do `psql` `:'event_id'::uuid` vira parâmetro nomado do JDBC. O teste **não** executa `psql`, `\set`, `begin`/`commit` nem a conferência manual de `UPDATE 1`, e **não** prova registro de quem/quando.
> Escopo: tabela `outbox_events` (ADR-0006). O replay do **DLT do consumidor** é outro procedimento ([event-flow §4](../architecture/event-flow.md), ADR-0018).

## 1. Quando usar

O relay marca uma linha `FAILED` ao esgotar `people.outbox.relay.max-attempts` (padrão 5) por **recusa da própria mensagem** (indisponibilidade do broker não consome tentativa e nunca leva a `FAILED`). Linhas `FAILED` **nunca** são selecionadas pelo relay nem removidas pela retenção (spec §7.6): ficam paradas até uma pessoa agir. Não existe alerta automático (métricas adiadas, ADR-0019): a detecção é a consulta da §2.

## 2. Inspecionar (somente leitura)

```sql
select id, aggregate_id, event_type, attempts, last_error, seq
from outbox_events
where status = 'FAILED'
order by seq;
```

`last_error` traz a mensagem (até 500 caracteres) da **última** recusa. **Não reprocesse antes de entender e corrigir a causa**: reenviar sem corrigir apenas consome mais 5 tentativas e volta a `FAILED`. Não copie `payload` para tickets: ele contém identificadores de colaborador.

## 3. Reprocessar um evento (reset controlado)

Execute em `psql` com um usuário individual (não o da aplicação), **uma linha por vez** (`event_id` explícito; nunca um `UPDATE` por status sem `id`):

```sql
\set event_id '<UUID do evento, copiado da consulta da §2>'

begin;
-- REQUEUE-SQL-BEGIN
update outbox_events set status = 'PENDING', attempts = 0
where id = :'event_id'::uuid and status = 'FAILED';
-- REQUEUE-SQL-END
-- O psql deve responder "UPDATE 1". Com "UPDATE 0" o evento não existe ou não está FAILED: rollback.
commit;
```

Garantias do comando:

- **Só `FAILED`**: uma linha `PENDING` (em curso) ou `PUBLISHED` (já entregue) não muda — o reset acidental de um evento entregue geraria duplicata e é barrado pela cláusula `status = 'FAILED'`.
- **Um evento por execução**: o `id` é obrigatório; não há operação em massa.
- `last_error` **é preservado** como evidência da falha original; o relay só o sobrescreve se houver nova falha. `published_at` segue nulo até a publicação.
- O relay publica na sequência normal (`ORDER BY seq`) no próximo ciclo (500 ms); confirme `status = 'PUBLISHED'` e o log `outbox.relay.published eventId=…`.

### Efeito sobre a ordem

Eventos posteriores do **mesmo agregado** já podem ter sido publicados (uma linha `FAILED` não bloqueia os ciclos seguintes). Reprocessar o evento N depois de N+1 o entrega **fora de ordem** para esse agregado. O consumidor atual (histórico por `event_id`) tolera isso; um consumidor sensível à ordem deve considerar `occurredAt`/`seq`. Veja a limitação adicional de ordem com mais de um relay em [outbox-kafka-review §3](../evidence/phase-5-6/outbox-kafka-review.md).

## 4. Auditoria — o que existe e o que **não** existe

| Requisito | Situação |
|---|---|
| Quem executou e quando | **Não é registrado pela aplicação.** Registre no ticket/incidente: operador, UTC, `event_id`, causa corrigida, saída do `psql`. O log do PostgreSQL só traz o comando se `log_statement` incluir `mod` (configuração de ambiente, fora do repositório) |
| Causa original | Preservada em `last_error` |
| Prevenção de reprocessamento acidental | Cláusula `status = 'FAILED'` + `id` explícito + transação com conferência de `UPDATE 1` |
| Limite de tentativas | O reset zera `attempts`; cada reprocessamento permite até `max-attempts` novas tentativas. Quem reprocessa repetidamente o mesmo evento sem corrigir a causa só vê `FAILED` de novo |

## 5. Alternativas de *tooling* (decisão pendente do autor)

| Opção | Auditoria | Risco | Custo |
|---|---|---|---|
| **A. Este runbook** (atual) | Manual (ticket) | Erro humano no `psql`; sem trilha no banco | Nenhum |
| **B. Tabela `outbox_requeue_audit` + função SQL** (migration `V7`) que faz *reset* e grava `operator`, `at`, `reason` na mesma transação | No banco, consultável | Nova migration (imutável depois de aplicada); exige papel de banco nominal para `operator` ser confiável | Baixo-médio |
| **C. Endpoint administrativo** | No banco/aplicação | **Rejeitado por padrão**: superfície de ataque nova, exige autenticação/autorização que o projeto não tem (fora do escopo da spec) | Alto |
| **D. Comando `make`/script que envolve o `psql`** | Parcial (arquivo de log local) | Depende da máquina do operador | Baixo |

Recomendação (não decisão): manter **A** até haver operação real; se o autor quiser trilha no banco, **B**. Nenhuma foi implementada além do runbook.
