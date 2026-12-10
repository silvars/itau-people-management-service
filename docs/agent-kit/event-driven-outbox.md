# Skill `event-driven-outbox` — documentação de projeto

> Skill: [`.claude/skills/event-driven-outbox/SKILL.md`](../../.claude/skills/event-driven-outbox/SKILL.md) · versão **2** · estado: **implementada e mergeada em `main`, código real (fatias 4.4–4.6)**. Índice: [README](README.md).
>
> **Atualização (2026-12-10, ciclo `agent-kit-maintenance`, fatia 4.6):** o baseline descartável citado abaixo (`experiment/phase-4-3-outbox-baseline`) foi **substituído** por uma implementação real, mergeada em `main`, nas fatias 4.4 (outbox, relay, Kafka/in-process), 4.5 (Kafka real, DLT, idempotência) e 4.6 (`correlationId` ponta a ponta). As citações de código (`OutboxDomainEventPublisher`, `DomainEventEnvelopeMapper`, `OutboxEventJpaEntity`, `OutboxRelay`, `KafkaMessagePublisher`, `EmployeeEventsKafkaListener`, `EmployeeEventConsumer`, `CorrelationScope`) **resolvem hoje** em `infrastructure/src/main/java/br/com/itau/people/infrastructure/{outbox,messaging,logging}/`; o "Limite conhecido" original abaixo e a "Revisão do baseline experimental" (§ mais adiante) ficam como **registro histórico** de como a skill nasceu, não como estado atual — ver `SKILL.md` para o que vale hoje e o CHANGELOG para a evolução.

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência | O que prova | O que **não** prova |
|---|---|---|---|
| **R** | [ADR-0006](../adr/0006-transactional-outbox.md) (`Proposta`): Outbox na mesma transação, relay por polling, estados PENDING/PUBLISHED/FAILED | Regra de atomicidade agregado+outbox e de estado da linha | Relay, Kafka e DLT reais ainda não existem (4.4/4.5) |
| **R** | [ADR-0007](../adr/0007-kafka-and-message-ports.md) (`Proposta`): porta `MessagePublisher`, contrato de envelope desacoplado do domínio, payload minimizado (RN-11) | Separação contrato externo × classe de domínio; por que não serializar o *record* direto | O adaptador Kafka em si (4.5) |
| **R** | [ADR-0015](../adr/0015-transaction-boundary-without-spring-in-application.md) (revisão pessoal do autor, `Proposta`): transação pelo marcador do caso de uso; L7 ("código fora de caso de uso usa `TransactionTemplate` próprio, é o relay, não o write-path") | Por que o adaptador de escrita do outbox não precisa (nem deve) de `@Transactional` próprio | A ADR não cobre o write-path explicitamente; a leitura de L7 para esta skill é desta fatia, não da ADR original |
| **P** | Achado do baseline experimental 4.3: `infrastructure/pom.xml` não declara Jackson nem `junit-jupiter`/`assertj-core` (lido diretamente do arquivo) | O módulo `infrastructure` precisa de novas dependências explícitas antes do outbox real (4.4); testes puros de infraestrutura não têm onde compilar hoje | Não prova que a dependência certa é Jackson (é a opção óbvia, dado o resto do ecossistema Spring do projeto) |
| **P** | Achado do baseline: `AggregateRoot.pullDomainEvents()` é um dreno de uso único (`events.clear()`); segunda chamada no mesmo agregado devolve lista vazia sem erro | Risco real de perda silenciosa de evento por uso incorreto do método já existente (não um defeito do método, um risco de uso) | Não foi observado em produção; é uma propriedade do código, verificada por leitura, não por um incidente real |
| **N** | Ninguém usou esta skill para construir o outbox real ainda (ela nasce da fatia 4.3, antes da 4.4) | A skill tem fundamentação, mas **zero prova de uso** em código de produção | — |

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** `event-driven-outbox`: captura de eventos de domínio, escrita no Outbox na mesma transação, contrato do envelope, relay, `MessagePublisher`, consumidores idempotentes, DLT, observabilidade.
2. **Problema.** Dupla escrita banco+broker perde ou duplica evento; publicação fora da transação do agregado; contrato externo acoplado à classe de domínio; `pullDomainEvents()` usado incorretamente perde evento em silêncio; serialização manual sem escaping; PII no payload.
3. **Por que existe.** É o ponto de maior risco técnico do projeto (RF-07/RF-08/RNF-04): erros só aparecem sob falha (rollback, broker fora do ar, crash pós-publish), não em teste feliz.
4. **Por que este recorte.** Contrato do evento, escrita, relay e consumo evoluem juntos (mudar o envelope afeta produção e consumo ao mesmo tempo); separar em skills por etapa quebraria a visão de ponta a ponta ao adicionar um evento novo.
5. **Por que não combinada/dividida.** Não é `persistence-and-migrations` porque a tabela de outbox tem semântica de entrega e testes de falha próprios (estado, tentativas, relay), não é só "mais uma tabela". Não inclui regra de negócio (`domain-modeling`) nem contrato HTTP (`api-contract`).
6. **Entradas.** Agregado com eventos pendentes (`pullDomainEvents()`), porta `DomainEventPublisher` (`application.shared`), migration da tabela de outbox, `origin/main` atualizado.
7. **Procedimento.** No caso de uso: salvar o agregado, então percorrer `pullDomainEvents()` uma única vez chamando a porta, tudo dentro do mesmo `execute()`. No adaptador: mapear para o envelope (um ramo por tipo de evento) e gravar `PENDING` — sem `@Transactional` próprio.
8. **Restrições.** Sem publicar o *record* de domínio direto; sem `@Transactional`/`REQUIRES_NEW` no write-path do outbox; sem `try/catch` ao redor da publicação que absorva a falha; sem nome/e-mail no payload (RN-11); sem Kafka/relay/consumidor/DLT nesta v1 (4.4/4.5).
9. **Artefatos.** Porta `DomainEventPublisher` (`application.shared`); `*JpaEntity`, `SpringData*Repository`, mapeador de envelope e adaptador de publicação (`infrastructure.outbox`); migration `outbox_events`.
10. **Critérios de qualidade.** Evento publicado só se o agregado também persistiu (mesma transação); envelope sem nome/e-mail; `pullDomainEvents()` chamado uma única vez por agregado; IT de atomicidade contra PostgreSQL real.
11. **Como verificar.** "Como validar" do `SKILL.md`; nenhum comando foi executado na fatia 4.3 (baseline só inspecionado estaticamente).
12. **Relação com outras skills.** `domain-modeling` (o evento nasce no agregado), `application-use-cases` (o caso de uso chama a porta), `persistence-and-migrations` (schema da tabela), `testing-and-verification` (mensageria só se prova em Kafka+PostgreSQL reais), `secure-data-handling` (RN-11).
13. **ADRs e padrões.** ADR-0006, ADR-0007, ADR-0015 (L7), ADR-0013 (RN-11). Padrão: porta genérica (`DomainEventPublisher`) + mapeador explícito por tipo de evento, sem registro/visitor enquanto houver só 2 tipos.
14. **Evolução.** 3º/4º tipo de evento real ⇒ reavaliar o mapeador (item 3 do `SKILL.md`); relay/Kafka/DLT/consumidor entram como extensão nas fatias 4.4/4.5, com IT real, não reescrevendo este v1.

## Cobertura do §0.6
(1) abertura do `SKILL.md`; (2) "Quando aplicar"; (3) "Relação com outras skills"; (4) "Padrões" (achados reais do baseline, não de código de produção — ver nota no topo); (5) "Como validar"; (6) "Evoluir e manter".

## Revisão do baseline experimental (fatia 4.3 — NÃO é "Validação da v1" por execução)
Diferente das demais skills (fundamentadas em código **já mergeado**), esta nasce de um baseline **descartável e nunca mergeado**, revisado só por leitura estática. Nenhum comando Maven/Docker foi executado nesta fatia.

| Achado | Classificação | Evidência (arquivo) |
|---|---|---|
| Captura funciona sem alteração (`pullDomainEvents()` reutilizado de 4.2) | Observação positiva | `domain/shared/AggregateRoot.java` (já existente, não alterado) |
| `pullDomainEvents()` é dreno de uso único; segunda chamada perde evento sem erro | Risco arquitetural fundamentado em leitura do código existente | `AggregateRoot.pullDomainEvents()` |
| Porta `DomainEventPublisher` sem `@Transactional` participa da transação do caso de uso por propagação padrão | Hipótese que depende de execução (IT de atomicidade escrito, não executado) | `OutboxAtomicityExperimentIT` (branch experimental) |
| Serialização manual (sem Jackson) é frágil para texto livre futuro, hoje segura (só UUID/enum) | Risco arquitetural fundamentado, confirmado por leitura do `infrastructure/pom.xml` | `DomainEventEnvelopeMapper`, `infrastructure/pom.xml` |
| `infrastructure` sem dependências de teste (`junit-jupiter`/`assertj-core`) | Problema real identificado (não hipótese — confirmado lendo o pom) | `infrastructure/pom.xml` |
| Coluna `seq` (identity, não PK) não mapeada; decisão adiada para a 4.4 | Limitação registrada, não resolvida | `OutboxEventJpaEntity` (sem campo `seq`) |
| Nenhuma PII no payload | Observação positiva, por construção (eventos de domínio já não carregam nome/e-mail desde a 4.2) | `DomainEventEnvelopeMapperTest` (branch experimental) |
| Concorrência e duplicidade (`SKIP LOCKED`, idempotência do consumidor) | **Não explorado** nesta baseline (fora do escopo desta fatia) | — |

**Limites da análise estática**: nada acima foi confirmado contra PostgreSQL ou Kafka reais; a hipótese de atomicidade (linha 3 da tabela) é a mais importante **não confirmada** desta fundamentação.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação: skill fundamentada por baseline experimental descartável (fatia 4.3), não por código de produção já mergeado — diferença registrada explicitamente nesta skill e no topo deste documento | R: ADR-0006, ADR-0007, ADR-0015 (L7); P: achados do baseline (dependências ausentes em `infrastructure/pom.xml`, risco de `pullDomainEvents()` de uso único); N: ausência de prova de uso em produção. Sem versão anterior |
| 2 | 2026-12-10 | Reescrita pelo ciclo `agent-kit-maintenance`, substituindo o baseline descartável pelo código real mergeado em `main` (fatias 4.4 outbox/relay/Kafka/in-process; 4.5 Kafka real/DLT/idempotência; 4.6 `correlationId` ponta a ponta). Adicionados: relay (`SELECT ... FOR UPDATE SKIP LOCKED`, `BrokerUnavailableException` não consome tentativa), `KafkaMessagePublisher` (`acks=all`, headers, `isTransient`), consumidor idempotente + DLT (`DefaultErrorHandler`/`ExponentialBackOffWithMaxRetries`), propagação de `correlationId` via `CorrelationScope`/migration `V6`, achado de que o Jackson deste projeto é 3.x (pacote `tools.jackson`, não `com.fasterxml.jackson`). Relações simétricas corrigidas: `domain-modeling`, `application-use-cases`, `persistence-and-migrations` e `secure-data-handling` passaram a citar `event-driven-outbox` de volta | Decisão do autor (fatia 4.6, item "Próximos passos" nº 3), aplicada após validação manual confirmada de `./mvnw verify`/smoke da fatia 4.6 em 2026-12-10. Achados: código real em `infrastructure/src/main/java/br/com/itau/people/infrastructure/{outbox,messaging,logging}/`, `infrastructure/pom.xml` (comentário sobre `tools.jackson`), `docs/engineering/clean-code-lessons.md` L19 (`ON CONFLICT` portável) |
