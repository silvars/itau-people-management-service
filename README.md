# People Management Service

Serviço backend do time de **Gente & Gestão**: colaboradores, departamentos e cargos, com eventos assíncronos de domínio. Java 21 · Spring Boot 4.2 · arquitetura hexagonal + DDD · PostgreSQL · Flyway.

> **Estado do projeto (honesto):** em construção por fases. Hoje existem o esqueleto, a fatia **`POST /departments`** e os dois modos de execução abaixo. Colaboradores, cargos, Outbox, Kafka, CI e o Agent Engineering Kit ainda **não** existem — veja [Estado](#estado-do-projeto) e o [plano](docs/engineering/execution-plan.md). Diário de engenharia com agentes: [AI_USAGE.md](AI_USAGE.md).

## Começar em 2 minutos

Escolha **um** dos dois caminhos. Ambos precisam do **JDK 21** ([como ativá-lo](#pré-requisitos)); o Java padrão da sua máquina pode ser outro.

| | **A. Local (sem Docker)** | **B. Completo (Docker Compose)** |
|---|---|---|
| Comando | `make local` | `make up` |
| Sobe | API com **H2** em memória | API + **PostgreSQL** (Kafka entra na Fase 4) |
| Precisa de | JDK 21 | JDK 21 não é necessário para rodar; Docker com Compose v2 |
| Migrations | automáticas (Flyway) | automáticas (Flyway) |
| Dados de demonstração | sim (sintéticos) | sim (sintéticos) |
| Serve para | **demonstrar os fluxos básicos** | demonstrar com o banco real e ver healthchecks/ordem de subida |
| **NÃO prova** | **concorrência, Outbox, Kafka** (H2, instância única) | — (Kafka/Outbox serão provados na Fase 4 com Kafka real) |

Quando subir, em ambos: API em <http://localhost:8080> · **Swagger UI** <http://localhost:8080/swagger-ui.html> · OpenAPI <http://localhost:8080/v3/api-docs> · saúde <http://localhost:8080/actuator/health>.

Sem `make`? Use os comandos de cada modo mais abaixo.

### A. Modo local (Java 21 + H2, sem Docker)

```bash
sdk env                      # ativa Java 21 neste terminal (veja Pré-requisitos)
make local                   # = ./mvnw -q -DskipTests package && java -jar app/target/people-app-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```

Espere a linha `Started PeopleApplication` e o aviso `PERFIL LOCAL: H2 em memória, instância única ...`. Em outro terminal: `make smoke`.
Os dados vivem na memória: ao parar a API, somem (o seed é recarregado na próxima subida).

> ⚠️ **O modo local é demonstração.** O H2 se comporta de forma diferente do PostgreSQL em concorrência (`SKIP LOCKED`, comprovado no [spike](docs/engineering/spikes/boot-4.2-spike.md) §3.1) e não há Kafka. **Nenhum resultado obtido nele conta como prova de concorrência, Outbox, falhas ou idempotência** — essas provas rodam contra PostgreSQL e Kafka reais ([ADR-0016](docs/adr/0016-execution-modes-local-and-compose.md)).

### B. Modo completo (Docker Compose)

```bash
make up                      # = docker compose up -d --build --wait
make smoke                   # fluxos básicos contra http://localhost:8080
make down                    # = docker compose down -v  (para e remove contêineres e volume)
```

`--wait` só retorna quando **todos** os serviços estão saudáveis. A ordem é garantida por healthcheck: o PostgreSQL precisa estar `healthy` (`pg_isready`) para a API iniciar, e a API só é dada como pronta quando `/actuator/health` responde. O Flyway migra o banco e carrega o seed ao subir. A primeira execução baixa imagens e compila (~3 min); as seguintes usam cache.

Portas: `APP_PORT` (padrão 8080) e `POSTGRES_PORT` (5432), ex.: `APP_PORT=9090 make up`. A senha do PostgreSQL vem de `POSTGRES_PASSWORD` (padrão sintético `people`, só para desenvolvimento).

## Pré-requisitos

| Item | Para | Verificação |
|---|---|---|
| **JDK 21** | Compilar/rodar (modo A) e testes | `./mvnw -v` mostra `Java version: 21.x` |
| Docker + Compose v2 | Modo B e testes de integração | `docker info` responde |
| `make` (opcional) | Atalhos | `make help` |

O build **falha de propósito** se o JDK não for 21 (enforcer), com instruções. Para ativar o 21 sem mudar seu Java padrão:

```bash
sdk env install   # 1ª vez
sdk env           # nesta pasta; confirme com ./mvnw -v   (não use pipe: `sdk env | ...` perde as variáveis)
```

Alternativas (`sdk use`, `JAVA_HOME`, IDE) e armadilhas: [development-environment.md](docs/engineering/development-environment.md).

## Exemplos da API

Versionamento por cabeçalho `API-Version` (padrão `1`; os caminhos são os do desafio). Erros seguem RFC 9457 (`application/problem+json`) com `code` estável.

```bash
# Criar departamento (201)
curl -s -X POST localhost:8080/departments -H 'Content-Type: application/json' \
     -d '{"name":"Recursos Humanos 2","costCenterCode":"rh02"}'

# Nome duplicado, ignorando caixa e acentos (409 DEPARTMENT_NAME_ALREADY_REGISTERED)
curl -s -X POST localhost:8080/departments -H 'Content-Type: application/json' \
     -d '{"name":"recursos humanos","costCenterCode":"ZZ9999"}'

# Campos inválidos (400 VALIDATION_ERROR com errors[])
curl -s -X POST localhost:8080/departments -H 'Content-Type: application/json' -d '{"name":"","costCenterCode":"x"}'

# Versão não suportada (400 UNSUPPORTED_API_VERSION)
curl -s -X POST localhost:8080/departments -H 'Content-Type: application/json' -H 'API-Version: 2' -d '{}'
```

Catálogo completo de erros: [spec §8.3](docs/spec.md). Endpoints do desafio: `POST /departments`, `POST /positions` e, a partir da fatia 4.2, `POST/GET /employees`, `GET /employees/search` e `DELETE /employees/{id}` (**testes escritos, ainda não executados**: ver a [nota da sessão](docs/ai-sessions/2026-12-09-phase-4-2-employee.md)). Listagens devolvem `{content, page, size, totalElements, totalPages}` (`page` 0-based, `size` 1–100, padrão 20).

## Dados de demonstração (seed sintético)

Nos perfis `local` e `docker`, o Flyway carrega `infrastructure/src/main/resources/db/seed/R__seed_departments.sql`: **Recursos Humanos (RH001)**, **Tecnologia da Informação (TI001)** e **Financeiro (FIN001)**. É repetível e idempotente. **Não** é carregado no perfil padrão (produção-like). Só dados sintéticos entram no repositório ([ADR-0013](docs/adr/0013-data-handling-and-agent-permissions.md)).

## Perfis

| Perfil | Banco | Seed | Uso |
|---|---|---|---|
| *(padrão)* | PostgreSQL (`DB_URL`, `DB_USER`, `DB_PASSWORD`) | não | produção-like |
| `local` | H2 em memória | sim | modo A (demonstração, instância única) |
| `docker` | PostgreSQL do compose | sim | modo B |

Banco **padrão**: **PostgreSQL**. H2 existe apenas no perfil `local`.

## Testes

```bash
make test-fast    # unitários de domain + application; sem Docker
make test         # build completo: unitários + integração com PostgreSQL real (Testcontainers; exige Docker)
./mvnw -pl app -am test -Dtest=LocalModeSmokeTest -Dsurefire.failIfNoSpecifiedTests=false   # smoke do modo local (H2), sem Docker
```

Relatórios de cobertura: `app/target/site/jacoco-aggregate/index.html`. Mutation testing do domínio (sob demanda): `./mvnw -pl domain org.pitest:pitest-maven:mutationCoverage`.

### Quality gates

`make test` (= `./mvnw verify`) também executa **Spotless** (formatação), os gates de cobertura **G1/G2** (`domain` e `application`: ≥ 90% linhas / ≥ 80% ramos) e **G3** (agregado ≥ 80% linhas). Atalhos: `make format` (aplica a formatação), `make format-check`, `make check-migrations` e `make hooks` (pre-commit opcional). O CI (`build-test` e `quality`) roda os mesmos comandos. Detalhes, limitações e evidências: [quality-gates](docs/engineering/quality-gates.md).

### Validar um "clone novo"

```bash
scripts/verify-clean-start.sh <url-ou-caminho-do-repositório> --fresh-m2 [--with-tests]
```

Clona, usa um Maven local vazio, roda os testes rápidos, o **modo A com `DOCKER_HOST` inválido** (prova que não depende de Docker) e o **modo B**, com smoke e limpeza, e imprime um resumo.

## Troubleshooting

| Sintoma | Causa provável | Solução |
|---|---|---|
| `Este projeto exige Java 21` | Maven rodando com outro JDK (o padrão pode ser 17) | `sdk env` e confira `./mvnw -v`; ou `JAVA_HOME=…/21… ./mvnw …` |
| `sdk env` "não faz efeito" | usou `sdk env \| …` (subshell) | rode `sdk env` sozinho e verifique com `./mvnw -v` |
| `Port 8080 was already in use` | outra aplicação na porta | modo A: `… --server.port=9090`; modo B: `APP_PORT=9090 make up` |
| `port is already allocated` (5432) | PostgreSQL local ocupando a porta | `POSTGRES_PORT=5433 make up` |
| `Cannot connect to the Docker daemon` | Docker desligado | inicie o Docker Desktop; `docker info` deve responder |
| Testes de integração falham com Testcontainers | sem Docker / sem rede para baixar imagens | confira `docker info`; use `make test-fast` para o ciclo sem Docker |
| `make up` demora na 1ª vez | build do JAR e download de imagens | normal (~3 min); depois usa cache |
| Compose "unhealthy" | API não subiu | `docker compose logs app`; verifique `DB_URL` e se o Postgres está `healthy` |
| Dados "sumiram" no modo A | H2 é em memória | esperado; o seed volta ao subir |
| Dados antigos no modo B | volume persistente | `make down` (remove o volume) e `make up` |
| Aviso `SpringDoc /v3/api-docs endpoint is enabled by default` | aviso informativo do springdoc | esperado nesta fase; desabilitar em produção é decisão futura |

## Limpeza

```bash
make down      # Compose: contêineres, rede e volume do PostgreSQL
make clean     # artefatos de build (target/)
docker image rm itau-people-management-service-app   # (opcional) imagem da API
```

O modo A não deixa nada fora do repositório. (`mvn install` grava em `~/.m2`; não é necessário aqui — use `verify`.)

## Arquitetura (resumo)

Hexagonal com as camadas do desafio, como **módulos Maven**: `domain` (puro Java) → `application` (casos de uso; sem Spring) → `infrastructure` (JPA, Flyway, transação dos casos de uso) e `interfaces` (REST) → `app` (composição). `domain` e `application` não dependem de framework, e o **build impede** isso (`bannedDependencies`). Detalhes: [spec](docs/spec.md), [ADRs](docs/adr/README.md), fronteira transacional em [ADR-0015](docs/adr/0015-transaction-boundary-without-spring-in-application.md).

## Eventos assíncronos

**Ainda não implementados** (Fase 4): `EmployeeCreatedEvent` e `EmployeeStatusChangedEvent` via Transactional Outbox + Kafka, com consumidores idempotentes. Desenho: [spec §7](docs/spec.md), [ADR-0006](docs/adr/0006-transactional-outbox.md), [ADR-0007](docs/adr/0007-kafka-and-message-ports.md). O Kafka entra no Compose junto do adaptador que o usa.

## Agent Engineering Kit

**Parcialmente criado — em revisão.** Plano da Fase 3 **aprovado com ajustes** em 2026-12-08 (execução por fatia, cada operação Git/GitHub com autorização explícita do autor): [phase-3-plan](docs/engineering/phase-3-plan.md). Mergeadas as fatias 3.1 (ArchUnit) e 3.2 ([quality gates](docs/engineering/quality-gates.md)); a 3.3 (`AGENTS.md`, `CLAUDE.md`, [permissões](docs/agent-kit/data-and-permissions.md)) foi **mergeada com ressalva** (PR #11, `9da76e6`; efeito das permissões no Claude Code ainda não testado); a 3.4 está **implementada na branch `feat/phase-3-4-agent-skills`** (7 skills v1 + [kit](docs/agent-kit/README.md); sem PR, **não revisada, não mergeada**, validada por referência e comando, **sem prova de uso** e não carregada/testada no Claude Code), após o gate de [fundamentação](docs/agent-kit/foundations.md) **aprovado pelo autor com ajustes** em 2026-12-09; cada skill foi criada só depois de vinculada a um fundamento aprovado pelo autor (gate de 2026-12-09). Plano: [agent-kit-plan](docs/engineering/agent-kit-plan.md). Evidências de uso: [docs/ai-sessions/](docs/ai-sessions/README.md) (auditoria de rastreabilidade: [audit-traceability-2026-12-08](docs/ai-sessions/audit-traceability-2026-12-08.md)). Diário: [AI_USAGE.md](AI_USAGE.md).

## Estado do projeto

| Item | Estado |
|---|---|
| Esqueleto Maven (5 módulos), Java 21 verificado pelo build | ✅ |
| `POST /departments` (domínio, caso de uso, JPA, REST, erros RFC 9457) | ✅ Fase 2 encerrada e aprovada (baseline revisado) |
| Modo local (H2) e modo Compose (API + PostgreSQL), smoke e validação de clone | ✅ ([evidência](docs/ai-sessions/2026-12-08-phase-2b-local-run.md)) |
| Kafka no Compose (**obrigatório** no Compose completo), Outbox, eventos, colaboradores, cargos | ⏳ Fase 4 |
| ArchUnit (fatia 3.1) | ✅ mergeado (PR #9) |
| Spotless, gates de cobertura G1–G3, CI (`build-test`, `quality`) e pre-commit opcional (fatia 3.2) | ✅ mergeado (PR #10; [quality-gates](docs/engineering/quality-gates.md)); segurança no CI (gitleaks, dependency-review, Trivy), `clean-start`, Dependabot, PR template e `CODEOWNERS` ainda pendentes |
| `AGENTS.md`, `CLAUDE.md` e `.claude/settings.json` (fatia 3.3) | 🟡 **mergeado com ressalva** (PR #11, `9da76e6`, 2026-12-09; revisado pelo autor; [permissões](docs/agent-kit/data-and-permissions.md)). Regras de permissão ajustadas por decisão do autor em 2026-12-09. Validado **por schema** e **por CI de build**; **validação em execução real no Claude Code pendente** |
| Skills (3.4) | 🟡 **implementada na branch** `feat/phase-3-4-agent-skills` (sem PR; **não revisada nem mergeada**): 7 skills v1 em `.claude/skills/`, docs de projeto e [README do kit](docs/agent-kit/README.md); gate de [fundamentação](docs/agent-kit/foundations.md) aprovado pelo autor com ajustes (2026-12-09). Validada por referência e comando; **sem prova de uso** (Fase 4) e **não testada no Claude Code** |
| `kit-lint` (3.5) | ⏳ não iniciado |

Documentos: [PRD](docs/prd.md) · [SPEC](docs/spec.md) · [ADRs](docs/adr/README.md) · [matriz de rastreabilidade](docs/engineering/requirements-matrix.md).
