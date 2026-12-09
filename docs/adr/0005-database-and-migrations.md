# ADR-0005 — PostgreSQL por padrão, H2 no perfil `local`, Flyway

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RNF-03, RNF-08, RF-12

## Contexto
O desafio aceita PostgreSQL (preferencial) ou H2, exige JPA, migrations versionadas em `resources/db/migration` e "rodar localmente **com ou sem** container". AGENT_EXECUTION fixa PostgreSQL. Kafka e PostgreSQL via Docker tornam "sem container" inviável se forem obrigatórios.

## Decisão
1. **PostgreSQL é o banco padrão** (perfil default e `docker`). O README declara isso explicitamente.
2. **Perfil `local`** (somente para avaliação/desenvolvimento simplificados, **instância única**): H2 em memória (modo PostgreSQL) + mensageria em processo ⇒ `./mvnw -pl app spring-boot:run -Dspring-boot.run.profiles=local` sem Docker. **Não é caminho de teste de correção**: nada que prove Kafka, Outbox, falhas ou idempotência roda em `local` (ver item 6 e ADR-0007).
3. **Flyway** (não Liquibase), scripts em `resources/db/migration`, imutáveis e *forward-only*; SQL em **subconjunto portável** PG/H2 (sem `jsonb`/`serial`/extensões; `payload` = `text`).
4. `spring.jpa.hibernate.ddl-auto=validate` sempre; schema nasce só via Flyway.
5. Seeds sintéticos em `db/seed`, ativados só em `local`/`docker`.
6. Testes de integração usam **PostgreSQL real** (Testcontainers). **Concorrência, falhas e idempotência do outbox são provadas somente em PostgreSQL (e Kafka reais)**. H2 só em *smoke test* do perfil `local` (sobe, migra, atende os endpoints).

**Evidência do spike**: `ORDER BY seq FETCH FIRST n ROWS ONLY FOR UPDATE SKIP LOCKED` retorna lotes disjuntos no PostgreSQL 17; no H2 2.5 a 2ª transação recebe **0 linhas** (bloqueia todas as candidatas antes do limite). Por isso o `local` é instância única e H2 nunca valida concorrência ([spike §3.1](../engineering/spikes/boot-4.2-spike.md)).

## Alternativas consideradas
- Só PostgreSQL: mais simples, mas "sem container" exigiria PG instalado.
- Só H2: contraria o baseline e esconde problemas de produção (`SKIP LOCKED`, tipos, constraints).
- Liquibase: sem vantagem aqui; Flyway com SQL puro é mais legível para revisão.
- `jsonb` para payloads: melhor consulta no PG, mas quebra a portabilidade; `text` basta (payload não é consultado por campo).

## Consequências
- (+) Experiência de avaliação sem Docker; produção-like com Docker.
- (−) Dois dialetos a manter compatíveis; custo mitigado por SQL simples, ITs em PostgreSQL e smoke em H2.
- (−) O `local` tem semântica de concorrência diferente (comprovado) → documentado no README como "somente demonstração".
- Se o subconjunto portável se tornar um freio real, descontinuar `local` (nova ADR).

## Proteção e skills
Teste que aplica todas as migrations em PG vazio + `ddl-auto=validate`; verificação de imutabilidade de migrations no CI; *smoke test* H2. Skill: `persistence-and-migrations`.

## Atualização (fatia 4.5, correção pós-validação, 2026-12-09)

O item 6 ("H2 só em *smoke test*… sobe, migra, atende os endpoints") ficou incompleto: desde a 4.5, o perfil `local` também liga o relay do Outbox e o consumidor em processo (ADR-0007/0018) — H2 agora executa mais do que subida/migração/endpoints, embora siga **instância única** e sem Kafka real (a ressalva do item 6 permanece válida: nada disso prova concorrência, falha ou idempotência contra um broker real).

Essa mudança expôs um caso real do "freio" citado na Consequência acima: `JdbcEmployeeHistoryRepository` usava `INSERT … ON CONFLICT (event_id) DO NOTHING`, que compila e passa nos ITs com PostgreSQL real mas falha no H2 com `BadSqlGrammarException` — o H2 (`MODE=PostgreSQL`) só reconhece `ON CONFLICT DO NOTHING` **sem** lista de colunas no alvo (confirmado lendo o bytecode do parser do H2 2.5.252 e com um `INSERT` isolado contra o motor). **Decisão: não descontinuar `local`** — o freio não era do subconjunto portável em si, mas de uma forma de `ON CONFLICT` fora dele; a correção (remover o alvo explícito) é portável, provada por teste dedicado (`JdbcEmployeeHistoryRepositoryH2Test`, concorrência real incluída) e não exige Docker nem dependência nova. Avaliada e descartada a alternativa de padronizar `local` em PostgreSQL real (exigiria Docker, contrariando EXE-01) ou embarcado (dependência nova, fora do escopo). Detalhe: [ADR-0018 item 12](0018-kafka-retry-dlt-and-broker-unavailability.md), [lição L19](../engineering/clean-code-lessons.md), [nota da correção](../ai-sessions/2026-12-09-phase-4-5-h2-postgresql-fix.md).
