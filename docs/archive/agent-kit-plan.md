# Plano do Agent Engineering Kit — proposta de skills

> **Documento arquivado em 2026-12-11 (histórico, não atualizado).** Plano do Agent Engineering Kit anterior à criação das skills. Preservado como registro e para rastreabilidade; **não** descreve o estado atual. Estado vigente: [docs/agent-kit/README.md](../agent-kit/README.md).


> Status: **Consolidada v0.2 (Fase 1), corrigida em 2026-12-09 (08:24+)**; D-11 aprovada (9 skills; fusão de `domain-modeling` + `application-use-cases` a reavaliar **somente após a Fase 4, com evidência de uso conjunto**). As skills 1–7 foram **mergeadas na 3.4** (PR #12, `d846a53`); a 9ª (`agent-kit-maintenance`) foi **criada e aplicada uma vez na 3.5** (ver atualização abaixo e [docs/agent-kit/README.md](../agent-kit/README.md)). `event-driven-outbox` segue para a Fase 4. Este documento define o que será criado, *quando* e *por quê*; ao ser implementado, evolui para `docs/agent-kit/README.md`. Decisão de formato/local: [ADR-0011](../adr/0011-agent-engineering-kit.md). Dados/permissões: [ADR-0013](../adr/0013-data-handling-and-agent-permissions.md).

> **Atualização (2026-12-09, ~14:33; Fase 3.5 revisada pelo autor):** commit `e5dc7e3`, PR [#13](https://github.com/silvars/itau-people-management-service/pull/13) aberto (sem merge). Implementação **tecnicamente aprovada na revisão**; CI real (run [48362360685](https://github.com/silvars/itau-people-management-service/actions/runs/48362360685)) com `build-test`, `quality` e `SonarCloud Code Analysis` **verdes**. Carregamento real das 8 skills em Claude Code/Copilot CLI segue **PENDENTE**.
> **Atualização (2026-12-09, ~13:55; histórico — superada pela atualização acima quanto a commit/push/PR/CI):** `agent-kit-maintenance` (skill 9) criada em `.claude/skills/agent-kit-maintenance/SKILL.md` + `docs/agent-kit/agent-kit-maintenance.md`, com `scripts/kit-lint.py` e `scripts/test-kit-lint.sh` como as verificações do §5 desta tabela. Working tree, sem commit/push/PR nesta sessão. Detalhe: [nota da sessão](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md).

> **Atualização (2026-12-09, 08:24+; decisão do autor sobre o gate de fundamentação):** o autor aprovou o gate ([foundations §7](../agent-kit/foundations.md#7-decisão-do-autor-2026-12-09-0824)) e pediu a correção deste plano: (i) §2.1 passa a citar as classes ArchUnit reais e o comando executável `./mvnw -pl app -am test` (a v0.2 citava `-Dtest=ArchitectureTest`, que **não existe**); (ii) a **receita de feature vertical** sai da v1 de `architecture-boundaries` e vira **hipótese H-1 a validar na Fase 4**; (iii) §2.5 `api-contract` fica reduzido ao contrato existente, com **OpenAPI/`docs/api/openapi.json`/teste de contrato registrados como futuro** (Fase 4, S11). A **ADR-0015 não foi alterada nesta rodada** (sob revisão pessoal do autor; *atualização 2026-12-09, 10:50: numa rodada posterior o autor pediu expressamente a correção dos **nomes de teste** obsoletos e ela foi feita, sem tocar na decisão*; o rascunho já registrava que ela cita `ArchitectureTest.applicationHasNoSpring`, regra que existe como `FrameworkIsolationRulesTest.applicationIsFrameworkFree`).


> **Atualização (2026-12-08, 23:50; histórico, superada pela de 23:58 no que toca à 3.3):** a fatia 3.3 criou, **na branch do PR #11 (aberto, não revisado, não mergeado)**, `AGENTS.md`, `CLAUDE.md` (`@AGENTS.md`), `.claude/settings.json` e [docs/agent-kit/data-and-permissions.md](../agent-kit/data-and-permissions.md) (ver §7). **Nenhuma skill existe**: `docs/agent-kit/foundations.md` (gate de fundamentação), `docs/agent-kit/README.md`, as sete skills (3.4), `agent-kit-maintenance` e `kit-lint` (3.5) e as *golden tasks* continuam **futuros**. O efeito das permissões no Claude Code **não foi verificado**.

> **Atualização (2026-12-09, 00:45; histórico, superada pela de 08:24+ no que toca à correção do plano):** a 3.3 foi **mergeada com ressalva** (PR #11, `9da76e6`). A 3.4 foi **iniciada**: existe o rascunho [foundations.md](../agent-kit/foundations.md) (gate §0.5–0.6), **sem aprovação do autor**; **nenhuma skill existe**. O rascunho registra divergências deste plano com o repositório: §2.1 cita `ArchitectureTest` (não existe; as regras estão em 4 classes) e §2.5 cita `docs/api/openapi.json` (não existe). **Este plano não foi corrigido** (decisão do autor).

> **Atualização (2026-12-09, 00:25; histórico):** as regras de `.claude/settings.json` da 3.3 foram ajustadas por decisão do autor (JAVA_HOME exata, guardas de edição, `*.env`; remoção R0 mantido). A 3.3 segue **submetida à revisão**; validação em execução real no Claude Code **PENDENTE**. Skills (3.4) e `kit-lint` (3.5) **não** iniciados. Registro: [nota da 3.3](../ai-sessions/2026-12-08-phase-3-3-agent-config.md).

> **Atualização (2026-12-08, 23:58; histórico):** a 3.3 está **implementada e submetida à revisão** (PR #11 aberto; revisão do autor em andamento, com pendências; não aprovada, não mergeada). Validada **por schema** e **por CI de build**; **validação em execução real no Claude Code pendente** (sem acesso nesta sessão). Skills (3.4) e `kit-lint` (3.5) **não** foram iniciados. Registro: [nota da 3.3](../ai-sessions/2026-12-08-phase-3-3-agent-config.md).

## 1. Princípios

1. **Skill por preocupação com gatilho claro**, não por camada: uma feature atravessa todas as camadas; preocupações como outbox ou PII cruzam camadas.
2. **Skill não é a defesa**: o que pode ser imposto por compilador/ArchUnit/CI **é** imposto lá (ADR-0012); a skill explica *onde* e *como fazer certo* e aponta o teste que vai falhar.
3. **Nasce de evidência**: v1 vem de falhas observadas num *baseline* sem skill (ou, quando não há como observar, derivada de ADR e marcada como tal). Cada mudança tem entrada de CHANGELOG com o motivo.
4. **Concisa** (corpo do `SKILL.md` carrega no contexto e custa tokens): alvo ≤ ~150 linhas; detalhes em arquivos auxiliares da própria skill (`reference/`, `templates/`).
5. **Aponta, não copia**: referencia ADRs, `pom.xml`, código-exemplo *real* do repositório. Cópias envelhecem.
6. **Verificável**: toda afirmação operacional da skill tem um comando ou teste que a verifica.

## 2. Skills propostas (9)

Legenda: **B** = nasce de baseline observado · **P** = derivada de política/ADR, evolui com uso real.

| # | Skill | Origem | Quando criar |
|---|---|---|---|
| 1 | `architecture-boundaries` | B | Fase 3 (a partir do baseline Department) |
| 2 | `domain-modeling` | B | Fase 3 |
| 3 | `application-use-cases` | B | Fase 3 |
| 4 | `persistence-and-migrations` | B | Fase 3 |
| 5 | `api-contract` | B | Fase 3 |
| 6 | `testing-and-verification` | B | Fase 3 |
| 7 | `secure-data-handling` | P (ADR-0013) | Fase 3 |
| 8 | `event-driven-outbox` | B (baseline controlado no início da Fase 4) | Fase 4, antes de implementar eventos |
| 9 | `agent-kit-maintenance` | P | Fim da Fase 3 (depois da 1ª revisão real de uma skill) |

### 2.1 `architecture-boundaries` — ponto de entrada e mapa de "onde fica o quê"
- **Problema**: agentes colocam código na camada/módulo errado; importam o que não podem; criam abstrações sem necessidade.
- **Por que existe**: o erro de ArchUnit diz *o que* quebrou, não *onde deveria estar* nem *qual a ordem de trabalho* de uma feature.
- **Recorte (v1, ajustado pelo autor em 2026-12-09)**: contém (a) mapa de módulos e dependências e (c) catálogo das regras ArchUnit e como corrigir cada violação. Não contém regras de modelagem nem de SQL (pertencem às skills irmãs). A **receita de feature vertical** (domínio → aplicação → persistência → eventos → API → testes), prevista na v0.2 deste plano como item (b), **não faz parte da v1**: não tem evidência de uso e está registrada como **hipótese H-1 a validar na Fase 4** ([foundations §7](../agent-kit/foundations.md#7-decisão-do-autor-2026-12-09-0824)).
- **Por que não dividir**: mapa + catálogo de violações são consultados juntos ao iniciar qualquer tarefa; separar exigiria carregar 2 skills sempre.
- **Entradas**: descrição da tarefa; `docs/spec.md §2`. **Produz**: decisão de em quais camadas/módulos tocar (a **ordem** de trabalho entre camadas é a hipótese H-1, fora da v1); não produz código sozinha.
- **Proibido**: criar módulo/camada/dependência nova sem ADR; contornar ArchUnit com exceções.
- **Verificação**: `./mvnw -pl app -am test` (executa as 4 classes de regras ArchUnit em `app/src/test/java/br/com/itau/people/architecture/`: `LayerRulesTest`, `FrameworkIsolationRulesTest`, `DesignConventionsRulesTest`, `ModuleIsolationRulesTest`; `-am` é obrigatório, ver [AGENTS.md](../../AGENTS.md)). Para uma classe só: `./mvnw -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false`. *(Corrigido em 2026-12-09: a v0.2 citava `-Dtest=ArchitectureTest`, classe que não existe.)*
- **Conecta**: todas (é o roteador). **ADRs**: 0002, 0003.
- **Evolução**: cada nova regra ArchUnit adiciona linha ao catálogo; troca de estrutura de módulos exige nova ADR e revisão desta skill.

### 2.2 `domain-modeling`
- **Problema**: modelos anêmicos, setters públicos, validação espalhada em services/controllers, domínio com `java.util.UUID.randomUUID()`/`Instant.now()`, anotações de framework.
- **Por que existe**: o desafio exige DDD "real"; é onde agentes mais tendem a gerar *DTOs com getters*.
- **Recorte**: agregados, VOs, invariantes, eventos de domínio, serviço de domínio (quando justificável), erros de domínio, estilo de teste de domínio. Não cobre casos de uso/transação (skill 3) nem persistência (skill 4).
- **Por que não juntar com `application-use-cases`**: regras de pureza e testes diferentes (domínio puro sem fakes vs. aplicação com fakes de portas) e consumidores diferentes (quem só altera uma invariante não precisa de transação/portas). *Gatilho de fusão*: se após a Fase 4 elas forem sempre carregadas juntas sem uso isolado, fundir (registrado como decisão a reavaliar).
- **Produz**: classes em `domain/`, testes unitários, eventos. **Proibido**: import de framework, setters, `static` com relógio/UUID, lógica em construtor além de invariantes.
- **Verificação**: `./mvnw -pl domain verify` (testes + gate G1; PIT como relatório); compilação já barra frameworks. **Conecta**: `application-use-cases`, `event-driven-outbox` (eventos). **ADRs**: 0002, 0010.
- **Evolução**: novos padrões (ex.: especificações, novos VOs compartilhados) entram após 2º uso real.

### 2.3 `application-use-cases`
- **Problema**: lógica de negócio em controllers; transações mal delimitadas ou declaradas com anotações de Spring; casos de uso que conhecem JPA/HTTP; mocks excessivos nos testes.
- **Por que existe**: define a fronteira transacional **sem Spring** (marcadores `CommandUseCase`/`QueryUseCase`, [ADR-0015](../adr/0015-transaction-boundary-without-spring-in-application.md)), onde eventos são registrados (via `DomainEventPublisher`) e como mapear erros.
- **Recorte**: caso de uso Java puro (1 classe/1 `execute`, não-`final`), comandos/views, `PageQuery`/`PageResult`, portas de aplicação, publicação de eventos pelo outbox, testes com fakes. **Não** cobre SQL nem DTO HTTP.
- **Proibido**: importar Spring/JPA/web/Kafka; `@Transactional`; chamar outro caso de uso; retornar tipos de `domain` para `interfaces`; publicar direto no broker.
- **Verificação**: ArchUnit + `./mvnw -pl application verify` (G2). **Conecta**: `domain-modeling`, `event-driven-outbox`, `api-contract`. **ADRs**: 0002, 0006, 0015.
- **Evolução**: se surgir leitura complexa, avaliar read-model (nova ADR).

### 2.4 `persistence-and-migrations`
- **Problema**: entidade JPA vazando para o domínio; migration editada após merge; SQL não portável quebrando H2; `ddl-auto=update`; N+1.
- **Por que existe**: mudar schema é a ação mais difícil de reverter; precisa de processo.
- **Recorte**: entidades JPA + mapeadores, repositórios (adaptadores), queries, **regras de migration** (imutável, forward-only, subconjunto portável, naming `V<n>__…`), testes de integração com Testcontainers. **Não** cobre outbox (skill 8), embora use a mesma tecnologia.
- **Por que não juntar com outbox**: o outbox tem semântica de entrega própria e um conjunto de testes de falha; persistência de agregados não. Fronteira: "tabela de domínio" vs "tabela de infraestrutura de mensageria".
- **Verificação**: IT de migrations em PG vazio + `validate`; `scripts/check-migrations-immutable.sh`. **ADRs**: 0005.
- **Evolução**: ao surgir dado novo que exija recurso específico do PG (ex.: `jsonb`), exige ADR que revise o subconjunto portável.

### 2.5 `api-contract`
- **Problema**: DTO = entidade; erros ad hoc; quebra silenciosa de contrato; PII em respostas de erro; versionamento improvisado.
- **Recorte (v1, ajustado pelo autor em 2026-12-09)**: o contrato que **existe hoje** — `POST /departments`, versionamento por cabeçalho `API-Version`, erros RFC 9457 (`ProblemCode`, único `@RestControllerAdvice`), DTOs sem Bean Validation, códigos HTTP. **Fora da v1 (futuro, Fase 4, salvaguarda S11)**: paginação, OpenAPI versionado em `docs/api/openapi.json` e teste de contrato com diff — **nada disso existe hoje** e a skill não os referencia como existentes. Não decide regra de negócio.
- **Verificação (v1)**: `DepartmentApiIT`, `UnexpectedErrorIT`, `ProblemCodeTest` (`./mvnw -B verify`, exige Docker). *(Corrigido em 2026-12-09: a v0.2 citava teste de contrato e diff do `docs/api/openapi.json`, que não existem.)* **Conecta**: `application-use-cases`, `secure-data-handling`. **ADRs**: 0009.
- **Evolução**: nova versão de API ⇒ ADR + atualização do exemplo/receita.

### 2.6 `event-driven-outbox`
- **Problema**: dupla escrita (DB + broker), evento perdido, consumidor não idempotente, evento expondo PII, contrato acoplado à classe de domínio.
- **Por que existe**: é o ponto de maior risco e valor técnico (diferencial); erros são sutis (só aparecem sob falha).
- **Recorte**: catálogo de eventos e versionamento do envelope, escrita no outbox, relay, `MessagePublisher`, consumidores idempotentes, DLT, métricas, **testes de falha**. É a única skill com receita para "novo evento" e "novo consumidor".
- **Por que não dividir em `outbox` e `consumers`**: contrato do evento, escrita, relay e consumo evoluem juntos; separar quebraria a visão de ponta a ponta usada ao adicionar qualquer evento.
- **Verificação**: ITs de atomicidade, broker fora do ar, crash pós-publish, concorrência, duplicata; teste de contrato do envelope. **ADRs**: 0006, 0007, 0008, 0014.
- **Evolução**: novo broker/adaptador, CDC ou mudança de tópico ⇒ ADR e revisão.
- **Implementada na 4.3** (`.claude/skills/event-driven-outbox/SKILL.md` + [doc](../agent-kit/event-driven-outbox.md)): fundamentada por um **baseline experimental descartável** (branch `experiment/phase-4-3-outbox-baseline`, não mergeada), revisado por inspeção estática, não por execução — diferente das demais skills (fundamentadas em código já mergeado). **Sem prova de uso em produção**; a 1ª aplicação real fica para a fatia 4.4. Ver [nota da sessão](../ai-sessions/2026-12-09-phase-4-3-outbox-baseline.md).

### 2.7 `testing-and-verification`
- **Problema**: testes que espelham a implementação; mocks demais; cobertura "inflada"; agente declara "pronto" sem rodar nada.
- **Recorte**: qual tipo de teste para qual camada, *builders* sintéticos, fakes, Testcontainers, JaCoCo (G1–G3)/PIT, a regra **"correção de mensageria só se prova em Kafka + PostgreSQL reais"** (H2/in-process não valem), **definição de pronto** (comandos que devem passar antes de abrir PR) e como relatar evidência. É a skill do "Domina o que foi entregue" — força o agente a mostrar saída real dos comandos.
- **Por que não juntar com as demais**: transversal; cada skill de camada aponta para ela em vez de repetir.
- **Verificação**: `./mvnw verify` (gates G1–G3), relatório JaCoCo e relatório PIT (não bloqueante até a Fase 5). **ADRs**: 0010, 0012.
- **Evolução**: limiares (cobertura/mutação) sobem por ADR; novos tipos de teste entram aqui.

### 2.8 `secure-data-handling`
- **Problema**: PII em logs/eventos/erros/fixtures; segredos em arquivos; dados reais em prompts; permissões amplas do agente.
- **Recorte**: classificação de dados do projeto, **o que nunca vai ao modelo**, geração de dados sintéticos, mascaramento em logs, minimização em eventos, política de segredos, permissões do agente. Cobre dados **e** conduta do agente (um recorte só: ambos protegem a mesma fronteira — o que sai do repositório/entra no contexto).
- **Verificação**: gitleaks, teste de ausência de PII em eventos/logs, `.claude/settings.json` com `deny` verificado (`kit-lint`). **ADRs**: 0013.
- **Evolução**: novo campo pessoal no modelo ⇒ revisar classificação; nova integração ⇒ rever fluxos de dados.

### 2.9 `agent-kit-maintenance`
- **Problema**: skills envelhecem, divergem do código, crescem sem controle; ninguém sabe como mudar uma sem quebrar outra.
- **Recorte**: como criar/alterar/aposentar uma skill (template dos 14 itens, checklist, CHANGELOG, `kit-lint`, golden tasks, como registrar a evidência em `docs/ai-sessions/`). Meta-skill: só ela trata do kit.
- **Verificação**: `scripts/kit-lint`, golden tasks. **ADRs**: 0011, 0012.
- **Evolução**: regras de higiene entram quando uma skill real quebrar por falta delas.
- **Implementada na 3.5** (`.claude/skills/agent-kit-maintenance/SKILL.md` + [doc](../agent-kit/agent-kit-maintenance.md)): checklist de 11 passos; `kit-lint` cobre a parte determinística acima ("golden tasks" ficam para a Fase 5, fora do escopo da 3.5). Aplicada uma vez ao kit existente nesta mesma fatia — ver [nota da sessão](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md).

## 3. Skills consideradas e **não** criadas

| Candidata | Decisão | Motivo |
|---|---|---|
| `java-spring-best-practices` (genérica) | Não criar | Conhecimento genérico já está no modelo; AGENT_EXECUTION §6 exige skills específicas do projeto. |
| `git-workflow-and-commits` | Não criar | Cabe em 10 linhas de `AGENTS.md` + PR template + hook; skill seria custo de contexto sem ganho. |
| `docker-and-compose` | Não criar (por ora) | Mudança rara; coberto por README + smoke test. *Gatilho*: 2º erro real de agente em Docker/compose ⇒ criar. |
| `ci-and-pipelines` | Não criar | CI é a defesa, não o procedimento; a skill duplicaria o YAML. Documentado em `safeguards-strategy.md`. |
| `observability` | Fundida | Logs/métricas de mensageria entram em `event-driven-outbox`; PII em logs em `secure-data-handling`. |
| `adr-writing` | Não criar | Template + checklist de PR bastam; revisitar se ADRs saírem inconsistentes. |
| `one skill per layer` (4) | Rejeitada | Feature atravessa todas as camadas; ver princípio 1. |
| `code-review` (agente revisor) | Adiada | Possível *subagent* de revisão na Fase 5 se houver evidência de ganho sobre ArchUnit + revisão humana. |
| Skills por módulo de negócio (`employee`, `organization`) | Rejeitada | Seriam conhecimento de domínio que vive em PRD/spec e no código; envelhecem rápido. |

## 4. Como outra pessoa usa o kit (rascunho; vira `docs/agent-kit/README.md`)

1. Ler `AGENTS.md` (1 min) e `docs/spec.md §2`.
2. Abrir o agente (Claude Code ou Copilot) na raiz; as skills carregam por descrição ou via `/skill`.
3. Descrever a tarefa referenciando **requisito/ADR**, não implementação ("adicionar `RF-xx`").
4. O agente começa por `architecture-boundaries` → segue a receita de feature.
5. Antes do PR: `./mvnw verify` e `scripts/check-all.sh`; o PR template exige listar skills usadas e evidência.
6. Se o agente errou de forma que a skill deveria ter evitado: **primeiro** criar teste/regra automática; **depois** ajustar a skill (`agent-kit-maintenance`) e registrar no CHANGELOG.
7. Exemplo guiado (golden task GT-1, abaixo) serve também como tutorial.

## 5. Verificação contínua do kit (diferencial "skills continuam corretas")

| Camada | O que verifica | Determinístico? | Quando roda |
|---|---|---|---|
| `kit-lint` | Frontmatter válido e portável; `name` = pasta; `description` presente e limitada; links/ADRs/caminhos citados existem; comandos citados existem no `pom`/`scripts`; tamanho máximo; `settings.json` com `deny` obrigatórios; skills listadas no índice | Sim | Todo PR (CI) e pre-commit |
| **Golden tasks** (`kit-evals/`) | O agente, com o kit, executa tarefas-padrão em *worktree* limpa; **checagens automáticas** decidem aprovado/reprovado: build verde, ArchUnit verde, arquivos esperados tocados e *somente* eles, evento novo tem teste de contrato, sem PII, cobertura mantida | Parcial (agente é não-determinístico) | Manual/`workflow_dispatch` e em PRs que alterem uma skill; ≥3 execuções, reporta *pass@k* |
| Evidência | Resultado datado em `docs/ai-sessions/evals/` | — | A cada execução |

Golden tasks **originalmente planejadas** (todas **sintéticas**, sobre o próprio sistema) — **SUPERADAS pela Fase 5.6** (2026-12-10, decisão do autor; histórico preservado, **não** são requisito da Fase 5.6 e **não** devem ser executadas a menos que haja outra exigência independente documentada):
- ~~**GT-1 — Reativar colaborador**~~ *(superada)* (cenário de extensão): novo caso de uso + `PATCH`/endpoint + `EmployeeStatusChangedEvent` com transição inversa + histórico. Exercita 1, 2, 3, 5, 6, 7. *Observação: reativação via API é **não-objetivo** do PRD.*
- ~~**GT-2 — Novo campo opcional no colaborador**~~ *(superada)* (ex.: `registrationNumber`): migration + JPA + DTO + OpenAPI diff intencional. Exercita 4, 5.
- ~~**GT-3 — Novo consumidor interno**~~ *(superada)* (ex.: notificação de auditoria idempotente): Exercita 6, 8.

**Definição vigente (fonte normativa: especificação da Fase 5.6, §5)** — preservada integralmente; detalhes, prompts, critérios e resultados em [docs/evidence/phase-5-6/golden-tasks](../evidence/phase-5-6/README.md) quando forem criados:
- **GT-1 — Evolução de domínio**: entidades/VOs, invariantes, regras, limites de dependência e testes unitários; mudança pequena e isolada, sem infraestrutura no domínio.
- **GT-2 — Integração e Outbox/Kafka**: Outbox transacional, relay, Kafka, consumidor, idempotência, falhas, retry, DLT e observabilidade; sem afirmar *exactly-once*.
- **GT-3 — Qualidade e arquitetura**: identificar e corrigir uma lacuna pequena (arquitetura, skills, testes, ArchUnit/gates, documentação), sem mudanças fora do escopo.

A tabela de camadas acima (`kit-lint`, golden tasks, evidência) continua valendo; o local da evidência segue a convenção da Fase 5.6 (`docs/evidence/phase-5-6/`) em vez de `docs/ai-sessions/evals/`.

Limite honesto: golden tasks medem aderência aos padrões automatizáveis, não a "qualidade" subjetiva do design (isso é revisão humana).

## 6. Estrutura por skill (artefatos)

```
.claude/skills/<nome>/
  SKILL.md            # frontmatter portável + procedimento conciso
  reference/…         # opcional: catálogos, exemplos apontando para código real
docs/agent-kit/<nome>.md   # 14 itens do AGENT_EXECUTION §6 + CHANGELOG da skill
```

Frontmatter portável (só campos do padrão *Agent Skills*):

```yaml
---
name: event-driven-outbox
description: <caso de uso principal primeiro; gatilhos explícitos>
metadata:
  version: "1"
  owner: engineering
---
```

Checklist de criação/evolução (mantido por `agent-kit-maintenance`): evidência de falha/necessidade → regra automática possível? → escopo e *não-escopo* → links a ADRs/código real → comando de verificação → entrada de CHANGELOG com motivo → `kit-lint` verde → golden task relevante reexecutada → atualização do `AI_USAGE.md §5`.

## 7. Dados que nunca chegam ao modelo e permissões do agente

Resumo; fonte única em [ADR-0013](../adr/0013-data-handling-and-agent-permissions.md): dados reais/PII/segredos/dumps **nunca**; somente sintéticos; permissões de menor privilégio em `.claude/settings.json` (leitura/edição no repo, build/testes locais; `push`/PR sob confirmação; sem `.env`, sem rede externa por shell, sem merge/deploy). Mapeamento, interpretações e limites: [data-and-permissions](../agent-kit/data-and-permissions.md) (3.3, em revisão).
