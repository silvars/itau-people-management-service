# PRD — People Management Service

> Status: **Consolidada v0.2 — aguardando revisão final** · Fase 1
> Fontes: [desafio original](https://gist.github.com/soamazyng/077201ba7c10a549f37419d308dbb0a2) (prevalece) e [AGENT_EXECUTION.md](../AGENT_EXECUTION.md) (mantido na raiz).
> Relação com os demais documentos: este PRD define **o quê e por quê**; o [spec.md](spec.md) define **como**; as decisões estão em [adr/](adr/README.md). Cada requisito tem um ID (`RF-`, `RN-`, `RNF-`, `KIT-`) rastreado em [engineering/requirements-matrix.md](engineering/requirements-matrix.md).

## 1. Contexto e problema

O time de **Gente & Gestão (G&G)** do banco precisa de um serviço backend para gerenciar colaboradores e a estrutura organizacional (departamentos e cargos). Outros sistemas do banco precisam **reagir** a mudanças de pessoas (ex.: novo colaborador cadastrado) sem acoplamento direto e sem perder eventos.

Hoje não existe um ponto único e confiável para (a) cadastrar/inativar colaboradores com regras de negócio validadas, (b) saber *o que mudou e quando*, (c) propagar essas mudanças de forma assíncrona e resiliente.

Este serviço é o **ponto de partida de um sistema que vai crescer**: novos módulos, regras e integrações assíncronas. Por isso o projeto também entrega um **Agent Engineering Kit** (skills, salvaguardas e evidências de uso) para que pessoas e agentes de IA evoluam o sistema com consistência.

## 2. Objetivos

| ID | Objetivo | Como saberemos |
|---|---|---|
| O-1 | Gerenciar colaboradores, departamentos e cargos via API REST. | Endpoints obrigatórios operando, com testes de integração. |
| O-2 | Propagar eventos de domínio de forma confiável (sem perda, sem dupla escrita). | Outbox transacional + testes de atomicidade, publicação e consumo idempotente. |
| O-3 | Manter o domínio puro e as camadas protegidas contra erosão arquitetural. | Módulo `domain` sem dependência de framework; ArchUnit e build falham em violações. |
| O-4 | Permitir que outra pessoa/agente evolua o sistema sem o autor. | Kit de skills usado de fato, com evidências e eval reproduzível. |
| O-5 | Ser operável: subir com 1 comando, observável, documentado. | `docker compose up` funcional, Actuator, logs estruturados, README completo. |

### Não-objetivos (explícitos)

- Autenticação/autorização de usuários da API (registrado como risco e extensão; ver [ADR-0009](adr/0009-rest-api-contract-and-versioning.md)).
- Folha de pagamento, benefícios, avaliação de desempenho, hierarquia gerencial.
- Reativação de colaborador via API (o modelo de status a comporta; é o **cenário de extensão** usado para demonstrar o kit — ver [engineering/agent-kit-plan.md](engineering/agent-kit-plan.md)).
- Microserviços, CQRS com read-model separado, Event Sourcing.
- Qualquer dado real de colaboradores/clientes: **somente dados sintéticos**.

## 3. Personas

| Persona | Necessidade |
|---|---|
| **Analista de G&G** | Cadastrar e inativar colaboradores, cadastrar departamentos/cargos, buscar colaboradores por departamento. |
| **Sistema consumidor (outro time do banco)** | Receber eventos `EmployeeCreatedEvent`/`EmployeeStatusChangedEvent` com contrato estável e versionado. |
| **Engenheiro(a) / agente de IA que evolui o sistema** | Saber onde colocar código, quais padrões seguir e ser barrado automaticamente ao violá-los. |
| **Avaliador(a) técnico(a)** | Entender e verificar rapidamente arquitetura, qualidade e uso real do kit. |

## 4. Requisitos funcionais

Prioridade MoSCoW: **M**ust (obrigatório do desafio), **S**hould, **C**ould.

| ID | Requisito | Prio | Origem |
|---|---|---|---|
| RF-01 | Cadastrar colaborador (`POST /employees`). | M | Desafio |
| RF-02 | Listar colaboradores (`GET /employees`), paginado, filtro opcional por status. | M | Desafio |
| RF-03 | Inativar colaborador (`DELETE /employees/{id}` = inativação lógica, não remoção física). | M | Desafio + AGENT_EXECUTION |
| RF-04 | Buscar colaboradores por departamento (`GET /employees/search?department=RH`). | M | Desafio |
| RF-05 | Cadastrar departamento (`POST /departments`). | M | Desafio |
| RF-06 | Cadastrar cargo (`POST /positions`). | M | Desafio |
| RF-07 | Ao criar colaborador, emitir `EmployeeCreatedEvent`. | M | Desafio |
| RF-08 | Ao inativar colaborador, emitir `EmployeeStatusChangedEvent`. | M | Desafio |
| RF-09 | Consumidor interno gera log customizado (estruturado) por evento. | M | Desafio |
| RF-10 | Consumidor interno grava histórico na tabela `employee_events`. | M | Desafio |
| RF-11 | Listagem de departamentos e cargos (`GET /departments`, `GET /positions`) para descobrir IDs. | C | Proposta — aprovado como *Could* (D-07) |
| RF-12 | Dados sintéticos de exemplo carregáveis apenas em perfis `local`/`docker`. | S | Proposta |

## 5. Regras de negócio

| ID | Regra |
|---|---|
| RN-01 | `email` é obrigatório, válido, normalizado (minúsculas, sem espaços) e **único** entre todos os colaboradores, inclusive inativos. |
| RN-02 | `name` é obrigatório, 2–120 caracteres após `trim`. |
| RN-03 | `departmentId` e `positionId` devem referenciar registros existentes no cadastro do colaborador. |
| RN-04 | Colaborador nasce `ACTIVE`; `createdAt` é definido pelo servidor (UTC), nunca pelo cliente. |
| RN-05 | Inativação é **lógica** (`DELETE /employees/{id}`). Inativar colaborador já inativo é idempotente: `204`, sem novo evento e sem novo histórico. Colaborador **inexistente → 404** (`EMPLOYEE_NOT_FOUND`). |
| RN-06 | Departamento: `name` único (case-insensitive) e `costCenterCode` único, no formato `^[A-Z0-9]{4,12}$` (normalizado para maiúsculas). |
| RN-07 | Cargo: par (`title`, `level`) único; `level` ∈ {`JUNIOR`, `PLENO`, `SENIOR`}. |
| RN-08 | Mudança de estado e registro do evento ocorrem **na mesma transação** (Outbox). |
| RN-09 | Consumo de evento é **idempotente** por `eventId`: reprocessar não duplica histórico. |
| RN-10 | A busca por departamento compara o **nome** do departamento, sem diferenciar maiúsculas/minúsculas; departamento inexistente retorna página vazia; parâmetro ausente/em branco → 400 (`INVALID_PARAMETER`). |
| RN-11 | Eventos **não carregam nome nem e-mail** (minimização de dados pessoais); carregam identificadores e dados de transição. Logs nunca exibem e-mail em claro. |
| RN-12 | Os erros da API seguem RFC 9457 com `code` estável; o catálogo de códigos/status está em [spec §8.3](spec.md). Referência inexistente **no corpo** (departamento/cargo) → 422; recurso inexistente **no caminho** → 404. Quem lança, traduz e converte cada erro: [ADR-0017](adr/0017-error-translation-by-layer.md); erro inesperado → 500 genérico. |

## 6. Requisitos não funcionais

| ID | Requisito |
|---|---|
| RNF-01 | Java 21, Spring Boot 4.2.x, Maven, JPA, Flyway ([ADR-0004](adr/0004-java-21-and-spring-boot-4.md)). |
| RNF-02 | Arquitetura hexagonal + DDD; camadas `domain`, `application`, `infrastructure`, `interfaces`; `domain` **e `application`** sem framework ([ADR-0002](adr/0002-hexagonal-ddd-modular-monolith.md), [ADR-0015](adr/0015-transaction-boundary-without-spring-in-application.md)). |
| RNF-03 | PostgreSQL por padrão; H2 apenas no perfil `local` (demonstração, instância única) ([ADR-0005](adr/0005-database-and-migrations.md)). |
| RNF-04 | Entrega **at-least-once** com consumidor idempotente ([ADR-0006](adr/0006-transactional-outbox.md), [ADR-0008](adr/0008-idempotent-consumers-and-history.md)). **Kafka, Outbox, falhas e idempotência são provados contra Kafka e PostgreSQL reais**; mensageria em processo e H2 não substituem esses testes ([ADR-0007](adr/0007-kafka-and-message-ports.md)). |
| RNF-05 | Cobertura: **G3 ≥ 80%** agregada (desafio); **G1/G2 ≥ 90%** em `domain`/`application` medidos por testes unitários do próprio módulo; escopo, exclusões e gates definidos separadamente; mutation testing (PIT) **só no `domain`** e não bloqueante até a Fase 5 ([ADR-0010](adr/0010-testing-strategy-and-coverage.md)). |
| RNF-06 | Observabilidade: Actuator (health/metrics), logs JSON estruturados, correlation id ([ADR-0014](adr/0014-observability.md)). |
| RNF-07 | Build e testes reproduzíveis localmente e no CI (GitHub Actions) com os mesmos comandos. |
| RNF-08 | Subir com `docker compose up` (app + PostgreSQL + Kafka) e também localmente sem Docker (perfil `local`). **Critérios de aceite em §7A (EXE-01…EXE-12).** |
| RNF-09 | Nenhum segredo/dado sensível no repositório; dados apenas sintéticos ([ADR-0013](adr/0013-data-handling-and-agent-permissions.md)). |
| RNF-10 | Contrato de API versionado por cabeçalho `API-Version` (v1 padrão, caminhos literais do desafio) e verificado contra regressão acidental ([ADR-0009](adr/0009-rest-api-contract-and-versioning.md)). |

## 7. Requisitos do Agent Engineering Kit (entregável central)

O kit **não é documentação final**; é um entregável com o mesmo peso do software e é construído desde a Fase 2.

| ID | Requisito |
|---|---|
| KIT-01 | Skills específicas do projeto em `.claude/skills/<nome>/SKILL.md`, lidas por Claude Code e Copilot ([ADR-0011](adr/0011-agent-engineering-kit.md)). |
| KIT-02 | Por skill: problema, motivo do recorte, conexões, evolução (14 itens do AGENT_EXECUTION §6) em `docs/agent-kit/`. |
| KIT-03 | Registro das skills **consideradas e não criadas**, com motivo. |
| KIT-04 | Instruções do agente (`AGENTS.md` + `CLAUDE.md`), permissões (`.claude/settings.json`) e regras de dados que nunca chegam ao modelo. |
| KIT-05 | Prova de uso: sessões sanitizadas, commits, PRs e comparação *antes/depois* em `docs/ai-sessions/` ([engineering/ai-proof-of-use.md](engineering/ai-proof-of-use.md)). |
| KIT-06 | Salvaguardas automáticas executáveis localmente e no CI ([ADR-0012](adr/0012-automated-safeguards.md)). |
| KIT-07 | Verificação contínua das skills: `kit-lint` determinístico no CI + tarefas-ouro (*golden tasks*) reexecutáveis. |
| KIT-08 | Como um(a) colega usa o kit (guia + checklist de criação/evolução de skills). |
| KIT-09 | `AI_USAGE.md` com os 10 itens exigidos, **apenas fatos reais**. |
| KIT-10 | *(Decisão do autor, 2026-12-08)* Nenhuma skill é criada sem estar vinculada a ≥ 1 fundamento: problema real observado, regra arquitetural estabelecida ou necessidade verificável; cada skill documenta problema, escopo/quando aplicar, relação com outras skills, regras e exemplos concretos, como validar o uso e como evoluir/manter ([phase-3-plan §0.5–0.6](engineering/phase-3-plan.md)). |
| KIT-11 | *(Decisão do autor, 2026-12-08)* O `kit-lint` valida **conteúdo, estrutura, referências e consistência**, não só a existência de arquivos, e é provado por fixtures inválidas que falham; `agent-kit-maintenance` orienta a manutenção; **nenhum** registro de falha da v1 sem evidência real ([phase-3-plan §0.7–0.8](engineering/phase-3-plan.md)). |

## 7A. Critérios de aceite de execução local (bloqueantes)

A facilidade de execução é **critério de aceite**, não detalhe de documentação ([ADR-0016](adr/0016-execution-modes-local-and-compose.md)). Nenhuma fase é aceita se estes critérios (nos itens já aplicáveis) deixarem de passar.

| ID | Critério | Verificação |
|---|---|---|
| EXE-01 | **Modo local sem Docker** (Java 21 + H2): `make local` sobe a API e permite demonstrar os fluxos básicos | `scripts/verify-clean-start.sh` com `DOCKER_HOST` inválido; `LocalModeSmokeTest` |
| EXE-02 | **Modo completo com um comando**: `make up` (`docker compose up --wait`) sobe API + PostgreSQL e **Kafka** (a partir da fatia 4.5) e só retorna com tudo saudável | `scripts/verify-clean-start.sh`; smoke |
| EXE-03 | **Healthchecks e ordem de inicialização**: dependências `service_healthy`; API saudável só após o banco (e, depois, o Kafka) | `docker compose ps`; `up --wait` |
| EXE-04 | **Migrations automáticas** na subida, `validate` ativo | `DepartmentPersistenceIT`, smoke |
| EXE-05 | **Dados sintéticos de demonstração** nos perfis `local`/`docker`; **ausentes** no perfil padrão | smoke ("seed carregado"); IT `syntheticSeedIsNotLoaded…` |
| EXE-06 | **Swagger acessível** nos dois modos | smoke; `LocalModeSmokeTest` |
| EXE-07 | **Comandos simples de teste**: `make test-fast` (sem Docker) e `make test` (completo) | execução registrada |
| EXE-08 | **README** com setup, execução dos dois modos, troubleshooting e limpeza | revisão + comandos executados a partir do README |
| EXE-09 | **Clean start validado a partir de clone novo** (Maven local vazio), no repositório real após o 1º commit e no CI | `scripts/verify-clean-start.sh <repo> --fresh-m2 --with-tests` |
| EXE-10 | **H2 e mensageria em processo nunca apresentados como prova** de concorrência, Outbox, falhas, idempotência ou Kafka; esses cenários só em PostgreSQL e Kafka reais | aviso no log, `/actuator/info`, README; testes de correção em Testcontainers |
| EXE-11 | **Kafka no Compose** com healthcheck, tópico criado e fluxo de evento verificado no smoke. **Confirmado como obrigatório pelo autor (2026-12-08)**: o Compose completo mantém PostgreSQL e Kafka; o H2/local é só demonstração | fatia 4.5/Fase 6 — **pendente** |
| EXE-12 | **Tempo até a API responder** ≤ 10 min a partir do clone, com internet | medido pelo script de clean start |

Estado atual (2026-12-08): EXE-01…EXE-08 e EXE-10 implementados e verificados; **EXE-09** verificado em clone de um repositório Git temporário com Maven local vazio (**repetir no repositório real após o commit e no CI**); **EXE-12 medido só em parte** (Compose a frio: 3 min 9 s; script completo com 2 modos + testes: 6 min 29 s; modo A não foi cronometrado isoladamente); **EXE-11 pendente** (Fase 4.5). Evidência: [sessão Fase 2b](ai-sessions/2026-12-08-phase-2b-local-run.md).

**Atualização (2026-12-08, posterior):** EXE-09 também foi verificado no **repositório real** (agente: `main@b33eb28` e commit da revisão, OK 10/10) e **validado pelo autor** no GitHub com clone limpo e Java 21 (relato do autor). O texto do estado acima é o original. EXE-11 segue pendente e **obrigatório**; EXE-12 segue parcial.

## 8. Métricas de sucesso

| Métrica | Meta |
|---|---|
| Requisitos `M` do desafio com evidência verificável | 100% |
| Cobertura: G3 agregado / G1 `domain` / G2 `application` (linhas) | ≥ 80% / ≥ 90% / ≥ 90% |
| Violações arquiteturais que chegam ao `main` | 0 (CI bloqueia) |
| Perda de evento em teste de falha do broker | 0 (eventos permanecem no outbox e são reentregues) |
| Skills com baseline *antes/depois* registrado | 100% das skills criadas |
| Tempo de *cold start* para rodar local (clone → API respondendo) | ≤ 10 min seguindo o README (EXE-12) |

## 9. Riscos e premissas

| # | Risco / premissa | Mitigação |
|---|---|---|
| R-1 | ~~Boot 4.x recente; bibliotecas podem ter arestas.~~ **Mitigado**: spike de 2026-12-08 validou springdoc, Testcontainers 2.x, Flyway, Hibernate 7.4, Spring Kafka 4.2, ArchUnit, JaCoCo, PIT, Spotless ([spike](engineering/spikes/boot-4.2-spike.md)). Risco residual: arestas só visíveis no projeto real. | Boot 4.1.3 como retorno reversível. |
| R-2 | ~~Docker daemon indisponível.~~ Daemon ativo (verificado 2026-12-08); permanece pré-requisito da Fase 2. | CI como fonte da verdade. |
| R-3 | Perfil `local` (H2) divergir do PostgreSQL. **Evidenciado no spike**: `SKIP LOCKED` com limite diverge. | `local` = demonstração de instância única; correção provada só em PostgreSQL/Kafka reais. |
| R-4 | Ordem de eventos por agregado com múltiplas instâncias do relay. | Chave de partição = `employeeId`; relay com `SKIP LOCKED` e ordenação; limitação documentada ([ADR-0006](adr/0006-transactional-outbox.md)). |
| R-5 | "Vibe coding": aceitar saída de agente sem verificação. | Salvaguardas automáticas + mutation testing no domínio + revisão humana de todo PR. |
| R-6 | Histórico do diário (`AI_USAGE.md`) parecer fabricado. | Registro contemporâneo, sem preenchimento retroativo; evidências verificáveis (commits/PRs). |
| R-7 | Ferramenta usada ≠ ferramenta declarada (ver [phase-0-report](engineering/phase-0-report.md), D-01). | Registrar a ferramenta real em cada sessão. |
| A-1 | O desafio é avaliado por leitura de repositório + execução local. | README com caminho curto para rodar. |

## 10. Glossário

- **Agregado**: cluster de entidades/VOs com invariantes consistentes; acessado pela raiz.
- **Outbox**: tabela que guarda eventos na mesma transação da mudança de estado, publicados depois por um *relay*.
- **At-least-once**: um evento pode ser entregue mais de uma vez; o consumidor deve tolerar duplicatas.
- **Skill**: pacote de instruções (`SKILL.md`) carregado pelo agente sob demanda para uma tarefa específica.
