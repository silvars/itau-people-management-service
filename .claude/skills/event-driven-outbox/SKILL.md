---
name: event-driven-outbox
description: Implementa o fluxo ponta a ponta de eventos de domínio do People Management Service — captura via pullDomainEvents(), escrita no Outbox na mesma transação do caso de uso, contrato externo do envelope (desacoplado das classes de domínio), relay, MessagePublisher (Kafka e in-process), consumidores idempotentes e DLT. Use ao adicionar ou publicar um evento de domínio, ao criar o relay ou um consumidor, ou ao decidir onde um evento é serializado/mapeado. Fundamentada num baseline experimental (fatia 4.3, sem esta skill): cite os achados, não trate como receita genérica de mensageria.
metadata:
  version: "1"
  owner: engineering
---

# event-driven-outbox — captura, Outbox, relay e consumo, sem perder nem vazar evento

Problema: dupla escrita (banco + broker) perde ou duplica evento; evento publicado fora da transação do agregado; contrato externo acoplado à classe de domínio; `pullDomainEvents()` chamado duas vezes e um evento desaparece em silêncio; serialização manual sem escaping. Decisões: ADR-0006 (Outbox), ADR-0007 (Kafka/portas), ADR-0008 (idempotência — citada, ainda não implementada), ADR-0015 (fronteira transacional) e ADR-0013 (RN-11, sem PII), todas `Proposta` — cite, não trate como aceitas. Fundamentação: baseline experimental da fatia 4.3, **sem usar esta skill** (branch `experiment/phase-4-3-outbox-baseline`, descartável, não mergeada); ver `docs/ai-sessions/2026-12-09-phase-4-3-outbox-baseline.md`.

## Quando aplicar
- Novo evento de domínio a capturar e publicar; novo consumidor; relay; adaptador de mensageria.
- Decidir onde mapear o envelope externo, ou se um outbox write precisa de `@Transactional` próprio.

**Não aplique** para: regra de negócio que gera o evento (`domain-modeling`); caso de uso que não publica evento (`application-use-cases`); schema de tabela que não é `outbox_events`/`employee_events` (`persistence-and-migrations`); contrato HTTP (`api-contract`).

## Escopo desta v1 (o que existe vs. o que é futuro)
**Hoje não existe nenhum outbox real no repositório** — nem na `main`, nem nas fatias 4.1/4.2. Tudo abaixo vem do baseline experimental (4.3) ou das ADRs. Marque explicitamente o que é da **4.4** (outbox real + relay + `MessagePublisher` em processo/Kafka), **4.5** (Kafka real no compose, DLT) e **4.6** (observabilidade) — não as apresente como implementadas.

## Padrões (achados reais do baseline experimental, fatia 4.3)
1. **Captura**: `employees.save(employee)` primeiro, depois `for (DomainEvent e : employee.pullDomainEvents()) publisher.publish(e)`, as duas chamadas dentro do mesmo `execute()` — nenhum mecanismo novo de transação, só o advisor do caso de uso já existente (ADR-0015). **Risco real confirmado por leitura de `AggregateRoot.pullDomainEvents()`**: é um dreno de uso único (`events.clear()`); uma segunda chamada em qualquer lugar do mesmo `execute()` (ex.: log/depuração) devolve lista vazia **sem erro** — o evento não é publicado e nada acusa. Chame `pullDomainEvents()` uma única vez por aggregate, logo antes do laço de publicação.
2. **Outbox write sem `@Transactional` próprio**: o adaptador que grava `outbox_events` (ex.: `OutboxDomainEventPublisher`) **não** declara `@Transactional`: a propagação `REQUIRED` padrão já o insere na transação aberta pelo advisor do caso de uso. **Não envolva a chamada de publicação em `try/catch` que absorva a falha** — isso quebraria a atomicidade que a ADR-0006 exige (se o outbox falhar, o agregado tem que fazer rollback também). O caso de uso não precisa (e não deve) tratar esse `catch` especialmente: deixe propagar.
3. **Contrato externo desacoplado por mapeador explícito** (ADR-0007, item 4): nunca serialize o *record* de evento de domínio direto. Converta para um envelope próprio (`eventId`, `eventType`, `schemaVersion`, `occurredAt`, `aggregateType`, `aggregateId`, `payload`) num mapeador de `infrastructure` (ex.: `DomainEventEnvelopeMapper`), com um ramo por tipo de evento. **Achado real**: com 2 tipos de evento o `switch`/`instanceof` é trivial; decida registro/visitor **só na 3ª ou 4ª ocorrência real** (AGENTS.md, regra "sem abstração especulativa") — não construa isso agora.
4. **Dependência de serialização ainda não existe**: `infrastructure/pom.xml` **não declara Jackson** hoje (confirmado por leitura; só chega transitivamente via `spring-boot-starter-webmvc`, dependência de `interfaces`, não de `infrastructure`). A fatia que implementar o outbox real **precisa** adicionar `jackson-databind` (ou equivalente) a `infrastructure/pom.xml` como decisão explícita — não contorne com concatenação manual de string em produção (o baseline fez isso só porque "não instalar dependências" era restrição **daquela rodada**, não é recomendação).
5. **Sem PII por construção, não por filtro**: os eventos de domínio (`EmployeeCreatedEvent`, `EmployeeStatusChangedEvent`) já nasceram sem nome/e-mail desde a fatia 4.2 (RN-11) — o mapeador de envelope nunca *filtra* PII, porque nunca a recebe. Se um evento novo precisar carregar um campo potencialmente pessoal, a decisão (incluir ou não) é do agregado/evento de domínio, não do mapeador.
6. **Coluna de ordenação do relay (`seq`) não foi mapeada** no baseline: é `generated by default as identity`, não é a chave primária, e a fatia 4.4 (relay com `SELECT ... FOR UPDATE SKIP LOCKED ORDER BY seq`) precisa decidir como lê-la de volta via JPA (`insertable=false, updatable=false` + refresh, ou SQL nativo) — não suponha que o mapeamento óbvio (`@GeneratedValue` na PK) serve aqui, porque a PK (`id`) já é um UUID gerado pela aplicação, não pelo banco.
7. **Teste de unidade do mapeador não cabe hoje em `infrastructure`**: `infrastructure/pom.xml` não tem `junit-jupiter`/`assertj-core` (achado real, por leitura do pom; só `domain` e `application` os declaram). Um teste puro (sem Spring/banco) de uma classe de `infrastructure` só compila hoje se for colocado em `app/src/test` com o mesmo nome de pacote (acessa o pacote-privado via classpath, não é um padrão estabelecido) — **decida** se `infrastructure` ganha dependências de teste próprias antes de escrever muitos testes assim.

## Proibido
Publicar objeto de domínio serializado direto (acopla o contrato externo à evolução interna, ADR-0007); `@Transactional`/`REQUIRES_NEW` no adaptador de escrita do outbox (quebraria a atomicidade com o agregado); `try/catch` ao redor da chamada de publicação que ignore a exceção; chamar `pullDomainEvents()` mais de uma vez por agregado dentro do mesmo caso de uso; nome/e-mail (ou qualquer dado pessoal) no payload do envelope (RN-11); Kafka, relay `@Scheduled`, consumidor ou DLT nesta v1 — são da 4.4/4.5.

## Como validar
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
# A implementação real (4.4) deve rodar, no mínimo:
./mvnw -pl application -am verify            # DomainEventPublisher é framework-free
./mvnw -pl app -am test                      # ArchUnit: domainIsFrameworkFree/applicationIsFrameworkFree
./mvnw -B verify                             # IT de atomicidade (outbox + agregado) contra PostgreSQL real
```
Nada disso foi executado na fatia 4.3 (baseline só de leitura e inspeção estática). Os comandos acima descrevem o que a fatia 4.4 precisa rodar, não uma validação já feita.

## Relação com outras skills
`domain-modeling` (o evento nasce no agregado, sem PII); `application-use-cases` (o caso de uso chama `pullDomainEvents()` + a porta, dentro do mesmo `execute()`); `persistence-and-migrations` (a tabela `outbox_events`, FKs e índices seguem as mesmas regras de migration imutável); `testing-and-verification` (mensageria só se prova em Kafka + PostgreSQL reais, nunca H2/in-process); `secure-data-handling` (RN-11, sem PII no payload).

## Evoluir e manter
Um 3º ou 4º tipo de evento real ⇒ reavaliar o `switch` do mapeador (item 3). Relay, Kafka, DLT e consumidor entram como **extensão** desta skill na fatia 4.4/4.5, com evidência real (IT contra Kafka + PostgreSQL), não reescrevendo este v1. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/event-driven-outbox.md`.
