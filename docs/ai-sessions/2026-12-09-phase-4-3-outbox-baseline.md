# Sessão — Fase 4.3: baseline controlado do Transactional Outbox (sem skill) → skill `event-driven-outbox` v1

> Registro escrito a partir do que foi feito e verificado nesta sessão. **Não há transcrição exportada nem sanitizada.** **Nenhum build, teste, IT, Docker ou comando Maven foi executado** nesta rodada, por instrução explícita do autor — toda a revisão do baseline (Etapa C) é por **leitura estática do código**, não por execução. Relação com a nota anterior: [4.2 — Employee](2026-12-09-phase-4-2-employee.md). Plano: [execution-plan.md §Fase 4](../engineering/execution-plan.md), [agent-kit-plan.md §2.6](../engineering/agent-kit-plan.md), [spec.md §2, 5.4, 6.1, 7, 11](../spec.md), ADR-0006, ADR-0007, ADR-0015, ADR-0013.

## Metadados

| Item | Valor |
|---|---|
| Ferramenta / modelo | Agente assistente usando Copilot SDK no VS Code / modelo não identificado |
| Branch do baseline (descartável) | `experiment/phase-4-3-outbox-baseline`, criada de `main` em `b63e206` |
| Branch da skill | `feat/phase-4-3-event-driven-outbox-skill`, criada de `main` em `b63e206` |
| Hash de referência do baseline | **Pendente** — o baseline foi implementado no working tree e guardado (`git stash -u`) para liberar a branch; commit **não autorizado nesta rodada**. Quando autorizado, o hash deste commit passa a ser a referência de arquivamento |
| Execução | Nenhuma (`Maven`, `Docker`, testes) — só leitura/inspeção estática, por restrição explícita do autor |

## 1. Estado inicial do repositório (Etapa A)

- `main` em `b63e206` (PR #15 da Fase 4.2 mergeada em `f1be965`; commit direto do autor `b63e206` sobre o falso-positivo `plsql:VarcharUsageCheck` no Sonar). Confirmado via `gh pr view 15` (`MERGED`) e `git log --oneline origin/main`.
- Eventos de domínio já existentes (fatia 4.2, não alterados): `EmployeeCreatedEvent`, `EmployeeStatusChangedEvent` (`domain/src/main/java/br/com/itau/people/domain/employee/`).
- Mecanismo de captura já existente (não alterado): `AggregateRoot.pullDomainEvents()` — entrega `List.copyOf(events)` e chama `events.clear()`; um dreno de uso único.
- Fronteira transacional já existente (não alterada): `TransactionalUseCaseConfig` — dois advisors (`CommandUseCase`/`QueryUseCase`), `ClassFilter` por tipo, `MethodMatcher` que exclui métodos de `Object`, transação aberta ao redor de **todo** o método público do caso de uso.
- Portas/adaptadores existentes: `EmployeeRepository`/`DepartmentRepository`/`PositionRepository` (domínio) com adaptadores JPA em `infrastructure.persistence.*`; nenhuma porta de publicação de evento existia antes desta fatia.

## 2. Descrição do experimento e branch criada

Branch `experiment/phase-4-3-outbox-baseline`, a partir de `main` (`b63e206`), **sem consultar nenhuma skill `event-driven-outbox`** (ela não existia). Seguidas as regras obrigatórias do projeto (ADRs 0006/0007/0015/0013, `AGENTS.md`), sem receita pronta de Outbox. **Nenhum arquivo já integrado à `main` foi alterado** (confirmado: todas as mudanças desta branch são arquivos novos, nenhum `M` no `git status`).

## 3. Arquitetura experimental implementada

| Arquivo (novo) | Camada | Papel |
|---|---|---|
| `application/.../shared/DomainEventPublisher.java` | `application` | Porta: `void publish(DomainEvent event)` |
| `application/.../employee/usecase/CreateEmployeeOutboxExperiment.java` | `application` | Cópia experimental de `CreateEmployee` (não altera o original) + chamada à porta após `save()`, dentro do mesmo `execute()` |
| `infrastructure/.../outbox/OutboxStatus.java` | `infrastructure` | Enum `PENDING`/`PUBLISHED`/`FAILED` (ADR-0006) |
| `infrastructure/.../outbox/OutboxEventJpaEntity.java` | `infrastructure` | Entidade JPA de `outbox_events`; **não mapeia `seq`** (identity não-PK, decisão adiada) |
| `infrastructure/.../outbox/SpringDataOutboxEventRepository.java` | `infrastructure` | Repositório Spring Data, sem consultas de relay |
| `infrastructure/.../outbox/DomainEventEnvelopeMapper.java` | `infrastructure` | Converte `DomainEvent` → envelope (spec §7.2), por `instanceof`; JSON manual (sem Jackson) |
| `infrastructure/.../outbox/OutboxDomainEventPublisher.java` | `infrastructure` | Implementa a porta; grava `PENDING`; sem `@Transactional` próprio |
| `infrastructure/src/main/resources/db/migration/V4__create_outbox_events.sql` | `infrastructure` | Migration experimental (schema de `outbox_events`, spec §6.1) |
| `application/.../employee/CreateEmployeeOutboxExperimentTest.java` | teste | Unitário com fakes: 1 evento publicado, uma vez, depois do `save` |
| `app/.../infrastructure/outbox/DomainEventEnvelopeMapperTest.java` | teste | Unitário do mapeador (ver achado sobre dependências de teste, §4) |
| `app/.../integration/OutboxAtomicityExperimentIT.java` | teste (IT) | **Escrito, não executado**: falha depois de salvar+publicar deve zerar `employees` e `outbox_events` |

## 4. Diagrama do fluxo de eventos (baseline experimental)

```mermaid
sequenceDiagram
  autonumber
  participant UC as CreateEmployeeOutboxExperiment (application)
  participant Dom as Employee (domain)
  participant Repo as EmployeeRepository (JPA)
  participant Pub as OutboxDomainEventPublisher (infrastructure)
  participant Map as DomainEventEnvelopeMapper
  participant DB as outbox_events (PostgreSQL)

  UC->>Dom: Employee.hire(...)
  Dom-->>UC: Employee (evento acumulado em memória)
  UC->>Repo: save(employee)
  Note over UC,Repo: mesma transação (advisor do caso de uso, ADR-0015)
  UC->>Dom: pullDomainEvents() — uma única vez
  Dom-->>UC: List<DomainEvent> (drena e limpa)
  loop para cada evento
    UC->>Pub: publish(event)
    Pub->>Map: toEnvelope(event)
    Map-->>Pub: Envelope (sem PII)
    Pub->>DB: INSERT outbox_events (PENDING)
  end
  Note over UC,DB: se qualquer passo falhar, tudo faz rollback junto (não confirmado em execução real)
```

Relay, Kafka, DLT e consumidor **não existem** neste diagrama — são as fatias 4.4/4.5.

## 5. Problemas encontrados (com arquivo e evidência)

| # | Classificação | Achado | Evidência |
|---|---|---|---|
| P1 | Risco arquitetural fundamentado em código existente | `AggregateRoot.pullDomainEvents()` é um dreno de uso único; uma segunda chamada no mesmo agregado (ex.: log/depuração futura) devolve lista vazia **sem erro** — evento perdido em silêncio | `domain/src/main/java/br/com/itau/people/domain/shared/AggregateRoot.java` (`events.clear()` após copiar) — código já existente, lido, não alterado |
| P2 | Problema real identificado | `infrastructure/pom.xml` não declara Jackson; a serialização do envelope nesta baseline é concatenação manual de string, sem escaping genérico — seguro hoje (só UUID/enum), frágil se um evento futuro carregar texto livre | `infrastructure/pom.xml` (lido na íntegra); `DomainEventEnvelopeMapper.json(...)` |
| P3 | Problema real identificado | `infrastructure/pom.xml` também não declara `junit-jupiter`/`assertj-core`; um teste de unidade pura de uma classe de `infrastructure` não compila ali. Contornado colocando o teste em `app/src/test` com o mesmo nome de pacote (funciona por classpath, não é um padrão já estabelecido) | `infrastructure/pom.xml`; `app/src/test/java/br/com/itau/people/infrastructure/outbox/DomainEventEnvelopeMapperTest.java` |
| P4 | Risco arquitetural fundamentado em ADR (YAGNI) | O mapeamento de envelope por tipo de evento é um `instanceof`/`switch` crescente, centralizado num único adaptador; com 2 tipos é trivial, mas não há registro/visitor — decisão correta por ora (AGENTS.md regra "sem abstração especulativa"), mas precisa ser revisitada no 3º/4º tipo | `DomainEventEnvelopeMapper.toEnvelope(...)` |
| P5 | Limitação registrada, não resolvida | A coluna `seq` (`generated by default as identity`, não é a PK) não foi mapeada na entidade JPA; o relay (4.4) precisará decidir como lê-la de volta (refresh, `insertable=false`, ou SQL nativo) | `OutboxEventJpaEntity` (sem campo `seq`); `V4__create_outbox_events.sql` |
| P6 | Observação positiva (não é problema) | Nenhuma dependência de infraestrutura vaza para `application`/`domain`: `DomainEventPublisher` só importa `domain.shared.DomainEvent`; `CreateEmployeeOutboxExperiment` só importa `application.*`/`domain.*` | Leitura direta dos imports de ambos os arquivos |
| P7 | Observação positiva (não é problema) | Nenhuma PII no payload — não por filtro no mapeador, mas porque os eventos de domínio já nasceram sem nome/e-mail na fatia 4.2 (RN-11); o mapeador nunca recebe esses dados | `DomainEventEnvelopeMapperTest.payloadNeverContainsNameOrEmailBecauseTheDomainEventNeverCarriesThem` |
| P8 | Observação positiva (não é problema) | O adaptador de escrita do outbox não declara `@Transactional`; a chamada de `publish()` não está envolta em `try/catch`, então qualquer falha ali propaga e participa do rollback do caso de uso — exatamente o que a ADR-0006 exige, sem mecanismo novo | `OutboxDomainEventPublisher.publish(...)`; `CreateEmployeeOutboxExperiment.execute(...)` |
| P9 | Risco a evitar, documentado na skill | Um `try/catch` ao redor da chamada de `publish()` "para não deixar uma falha de outbox quebrar a criação do colaborador" quebraria a atomicidade exigida pela ADR-0006 — tentação plausível, não cometida nesta baseline, mas fácil de cometer | Comentário em `OutboxDomainEventPublisher` e no `SKILL.md`, item "Proibido" |

## 6. Problemas que dependem de execução para confirmação (hipóteses, não fatos)

| Hipótese | Por que não foi confirmada | Como confirmar (fatia 4.4) |
|---|---|---|
| A escrita do outbox participa de fato da mesma transação do agregado (atomicidade real) | Nenhum Maven/Docker rodou; `OutboxAtomicityExperimentIT` foi **escrito, não executado** | Rodar `OutboxAtomicityExperimentIT` (ou seu sucessor real) contra PostgreSQL via Testcontainers |
| A migration `V4` aplica em banco vazio e casa com `ddl-auto=validate` | Nenhum Flyway real rodou | IT de persistência equivalente a `EmployeePersistenceIT` |
| O envelope manual (sem Jackson) realmente evita qualquer escaping incorreto para os 2 eventos atuais | Não executado; análise só por leitura (todos os valores são UUID/enum, sem caracteres especiais) | Teste de unidade já escrito (`DomainEventEnvelopeMapperTest`), pendente de execução |
| Concorrência e duplicidade (`SKIP LOCKED`, idempotência do consumidor) | **Não explorado nesta baseline**, nem por código nem por teste — fora do escopo desta fatia | Fatias 4.4 (relay) e 4.5 (consumidor) |

## 7. Arquivamento do baseline (Etapa D)

- **Arquivos criados**: ver tabela da seção 3 (10 arquivos novos, nenhum arquivo existente alterado).
- **Decisões tomadas**: porta `DomainEventPublisher` em `application.shared` (igual à spec §5.2); mapeamento de envelope por `instanceof` num único adaptador; sem `@Transactional` próprio no write-path; `seq` não mapeado; serialização manual por falta de dependência Jackson nesta rodada.
- **Problemas identificados**: P1–P9 (seção 5); hipóteses em aberto (seção 6).
- **Limitações da análise estática**: nada foi confirmado contra PostgreSQL/Kafka reais; a hipótese mais importante não confirmada é a atomicidade real (seção 6, linha 1). O próprio baseline se apoiou em ADRs já bastante detalhadas (0006/0007/0015) — um engenheiro realmente partindo do zero, sem esses ADRs, enfrentaria mais decisões do que esta baseline revelou; isso é uma limitação do experimento, não um resultado a esconder.
- **O que não deve ser repetido na implementação definitiva (fatia 4.4)**: serialização manual de JSON (trocar por Jackson, declarado explicitamente em `infrastructure/pom.xml`); gerar um novo `UUID.randomUUID()` para o PK da linha de outbox quando `envelope.eventId()` já serve a esse propósito (achado menor, não listado como P# por ser estilístico, registrado aqui para não se perder); deixar a pergunta do mapeamento de `seq` para depois do relay estar pela metade — resolver antes de escrever a consulta `SELECT ... FOR UPDATE SKIP LOCKED`.
- **Hash de referência**: pendente de autorização de commit (ver tabela de metadados). A branch `experiment/phase-4-3-outbox-baseline` está preservada no working tree local (`git stash -u`), não integrada à `main`, e não será integrada.

## 8. Criação da skill 8 v1 (Etapa E)

`.claude/skills/event-driven-outbox/SKILL.md` (48 linhas, dentro do limite de 150; descrição com 586 caracteres, dentro do limite de 1536) e `docs/agent-kit/event-driven-outbox.md` (14 itens, fundamentação R/P/N, "Cobertura do §0.6", tabela de revisão do baseline no lugar de "Validação da v1" — nenhum comando foi executado, então a seção registra isso explicitamente —, CHANGELOG). Documentada a limitação de que os arquivos citados só existem na branch experimental, não nesta branch nem em `main`.

As skills 1–7 **não foram alteradas** (confirmado: nenhuma mudança em `.claude/skills/{architecture-boundaries,domain-modeling,application-use-cases,persistence-and-migrations,api-contract,testing-and-verification,secure-data-handling}/`).

## 9. Documentação atualizada (Etapa F)

- `docs/agent-kit/README.md` — linha nova na tabela de skills v1, nota sobre ausência de prova de uso em produção.
- `docs/engineering/agent-kit-plan.md` §2.6 — marcado "Implementada na 4.3", com a ressalva do baseline descartável.
- `docs/engineering/execution-plan.md` — linha da fatia 4.3 marcada concluída, sem alterar o texto das fatias 4.4/4.5.
- `AI_USAGE.md` — linha nova na tabela de fatias.
- `docs/ai-sessions/README.md` — linha nova no índice de sessões.
- Esta nota.

## 10. Comparação: baseline sem skill × recomendações da skill

| Tema | Baseline (sem skill) | Recomendação final na skill v1 |
|---|---|---|
| Captura | `pullDomainEvents()` reutilizado sem alteração; risco de dreno único não documentado em nenhum lugar antes desta fatia | Skill item 1: chamar uma única vez, logo antes do laço de publicação |
| Transação do write-path | Decidido por tentativa (sem `@Transactional`), funcionou por raciocínio sobre a ADR-0015, não confirmado em execução | Skill item 2: proibir `@Transactional`/`REQUIRES_NEW` e `try/catch` que absorva a falha, citando o porquê |
| Serialização | Direto, sem pensar — a primeira tentação seria serializar o *record* de domínio; a baseline optou pelo mapeador, mas só porque a ADR-0007 já alertava | Skill item 3: mapeador explícito por tipo de evento, com o limiar explícito de "YAGNI até o 3º/4º tipo" |
| Dependência de serialização | Descoberta tarde (ao tentar serializar) que Jackson não está em `infrastructure` | Skill item 4: declarar isso como passo explícito da 4.4, não contornar com string manual em produção |
| Teste de infraestrutura | Descoberto tarde (ao escrever o teste) que `infrastructure` não tem JUnit/AssertJ | Skill item 7: decisão explícita antes de escrever muitos testes assim |
| PII | Não foi um problema nesta fatia (eventos já vêm limpos da 4.2) | Skill item 5: registra que é "por construção", não para relaxar a atenção em eventos futuros |

## 11. Pendências para a Fase 4.4

1. Commitar (sob autorização) a branch `experiment/phase-4-3-outbox-baseline` para fixar o hash de referência, **sem mergeá-la**.
2. Implementar o outbox real: declarar Jackson em `infrastructure/pom.xml`; resolver o mapeamento de `seq`; decidir entre aceitar o padrão de teste "em `app/src/test`" ou dar a `infrastructure` suas próprias dependências de teste.
3. `OutboxAtomicityExperimentIT` (ou um IT equivalente, escrito do zero contra o outbox real) precisa rodar contra PostgreSQL real para confirmar a hipótese de atomicidade (seção 6).
4. Relay (`@Scheduled`, `SELECT ... FOR UPDATE SKIP LOCKED`), `MessagePublisher` (Kafka + in-process), consumidor idempotente e DLT — nada disso foi tocado nesta fatia, por restrição explícita.
5. Revisão humana desta skill e do baseline arquivado.

## 12. Execução

**Nenhum build, teste, IT, ArchUnit, Docker, Compose ou smoke foi executado nesta rodada.** Toda a Etapa C (revisão crítica) é leitura estática. A validação técnica real (compilação, testes, ArchUnit, migrations) fica para o autor.
