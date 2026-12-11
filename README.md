# People Management Service

Serviço backend do time de **Gente & Gestão**: colaboradores, departamentos e cargos, com eventos assíncronos de domínio. Java 21 · Spring Boot 4.2 · arquitetura hexagonal + DDD · PostgreSQL · Flyway.

> **Estado (2026-12-11; PR #28 da Fase 5.6 mergeada pelo autor em `main@d8e7803`, CI pós-merge verde — [run 48720300161](https://github.com/silvars/itau-people-management-service/actions/runs/48720300161), 5 jobs `success`):** fases 1 a 5.5 integradas; **Fase 5.6 (prova final de qualidade e conformidade) integrada à `main`, mas com itens pendentes — não declarada concluída** — veja [fechamento](docs/evidence/phase-5-6/final-closure-report.md) e o [índice de evidências](docs/evidence/phase-5-6/README.md). O CI roda `build-test`, `quality`, `mutation`, `clean-start` e `security` mais o Dependency Review em PR; o ruleset da `main` **exige** os cinco primeiros checks, mas o **bloqueio efetivo do merge ainda não foi demonstrado** ([ci-blocking-evidence](docs/evidence/phase-5-6/ci-blocking-evidence.md) §6). Diário de engenharia com agentes: [AI_USAGE.md](AI_USAGE.md).

## Visão executiva

**Problema.** O time de Gente & Gestão precisa cadastrar e inativar colaboradores com regras de negócio validadas, saber o que mudou e propagar essas mudanças de forma confiável e assíncrona ([PRD](docs/prd.md)).

**Capacidades implementadas.** API REST versionada por cabeçalho (`API-Version`) para departamentos, cargos e colaboradores (criar, listar, buscar, inativar), erros RFC 9457 com código estável e `correlationId`; eventos `EmployeeCreatedEvent` e `EmployeeStatusChangedEvent` por **Transactional Outbox → relay → Kafka → consumidor idempotente → `employee_events`**, com retry, backoff e DLT; liveness/readiness e logs estruturados.

**Arquitetura e tecnologias.** Java 21, Spring Boot 4.2, PostgreSQL, Flyway, Kafka, hexagonal + DDD em 5 módulos Maven (`domain`, `application`, `infrastructure`, `interfaces`, `app`); dependências **impostas** por Maven Enforcer e ArchUnit. Diagramas: [sequência do fluxo real](docs/architecture/diagrams/sequence-flow.mmd) · [módulos e dependências](docs/architecture/diagrams/module-dependencies.mmd) ([notas e fontes](docs/architecture/diagrams/README.md)).

**Garantia de entrega (sem exagero).** *At-least-once* do relay ao Kafka com consumidor idempotente (`UNIQUE(event_id)`); **não** é exactly-once e **não** há ordem global (só por agregado, e **com um único relay**: com ≥2 instâncias um evento posterior pode ser publicado antes do anterior, defeito provado por `OutboxRelayOrderingIT` e pendente de decisão em ADR). Detalhe, testes e riscos: [revisão Outbox/Kafka](docs/evidence/phase-5-6/outbox-kafka-review.md).

**Como executar e validar.** `make local` (H2, sem Docker) ou `make up` (Compose: API + PostgreSQL + Kafka); `make smoke`; `make test` (= `./mvnw verify`). Ver [Começar em 2 minutos](#começar-em-2-minutos) e [Testes](#testes).

**Controles de qualidade e segurança (o que existe e o que prova).**

| Controle | Onde | Evidência |
|---|---|---|
| Testes unitários, ITs com PostgreSQL/Kafka reais (Testcontainers), ArchUnit, Spotless, cobertura G1–G3 | job `build-test` | [quality-gates](docs/engineering/quality-gates.md) |
| Mutation testing (PIT, só `domain`, limiar 90%) | job `mutation` | score 97,67% (126/129) no [run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851), segundo o [plano](docs/engineering/execution-plan.md) |
| Clean start (modo local + Compose) | job `clean-start` | mesmo run |
| Gitleaks, Trivy (FS e imagem), Dependency Review, Dependabot | job `security`, `dependency-review.yml` | [safeguards-strategy](docs/engineering/safeguards-strategy.md) §2.1 |
| Migrations imutáveis, ShellCheck, `kit-lint` | job `quality` | [quality-gates §2](docs/engineering/quality-gates.md) |

Estes controles **detectam**; não é afirmado que sejam suficientes. Limites e riscos residuais de segurança (sem autenticação/autorização por decisão documentada, sem TLS/CORS/headers, Swagger em todos os perfis): [revisão de segurança](docs/evidence/phase-5-6/security-review.md).

**Decisões técnicas.** [ADRs](docs/adr/README.md) (todas `Proposta`, aguardando aprovação formal), [SPEC](docs/spec.md), [PRD](docs/prd.md). **Uso de IA e evidências:** [AI_USAGE.md](AI_USAGE.md), [Agent Engineering Kit](docs/agent-kit/README.md), [roteiro de defesa técnica](docs/engineering/defense-notes.md), [evidências da Fase 5.6](docs/evidence/phase-5-6/README.md).

**Estado da Fase 5.6 — comprovado (com limites).** *Falha e recuperação locais:* três injeções reversíveis executadas pelo autor — ArchUnit (`LayerRulesTest`, 2 falhas), Spotless (`spotless:check`) e teste unitário (`PersonNameTest`, 1 falha) — cada uma com `BUILD FAILURE` e depois `BUILD SUCCESS` ([resultados e logs](docs/evidence/phase-5-6/violation-injection/README.md); logs só na máquina do autor). *Golden Tasks:* GT-1 (diagnóstico negativo, sem alteração de código), GT-2 (testes do contrato de logging do retry/DLT) e GT-3 (prova da regra de isolamento entre módulos), com independência parcial e validação relatada pelo autor. *Validação integrada:* `./mvnw -pl app -am verify` com `BUILD SUCCESS`, seis módulos `SUCCESS` e cobertura agregada de linhas de 98,20% (1202/1224) — relato do autor, cobertura corroborada por artefato local. *Validation Kit:* duas execuções locais classificadas **`INCOMPLETE`** (ShellCheck, Gitleaks, Trivy FS e Trivy image `NOTRUN`); o `verify` é evidência **separada** e não transforma o Kit em `PASS` ([validation-runs](docs/evidence/phase-5-6/validation-runs/README.md)).

**Ainda pendente ou não provado na Fase 5.6** (não declarado como feito): prova de que o CI **bloqueia** o merge (os checks obrigatórios no ruleset não bastam; as injeções acima foram **locais**), validação final reproduzível (nenhum `PASS` completo do Validation Kit), `main` verde no commit desta rodada de fechamento (a `main@d8e7803` **teve** CI verde — [run 48720300161](https://github.com/silvars/itau-people-management-service/actions/runs/48720300161) —, mas o commit `3e7f408` desta rodada, na branch `chore/phase-5-6-final-closure` e ainda sem PR, **não foi validado pelo CI**), aprovação formal das ADRs (ADR-0020 segue `Proposta`), revisão do autor dos casos de [AI_USAGE §6.1](AI_USAGE.md) e execução **local** do `kit-lint` após a v3 de `architecture-boundaries` (no CI, os passos `kit-lint` e `Testes do kit-lint` passaram em `main@d8e7803`, [run 48720300161](https://github.com/silvars/itau-people-management-service/actions/runs/48720300161)). **Limites mantidos:** entrega *at-least-once* (duplicatas possíveis; sem exactly-once nem ordem global; ordem por agregado com vários relays **não** provada); o teste de logging da GT-2 não prova falha real de publicação no DLT nem ausência universal de PII; revisões de segurança e Outbox/Kafka listam itens parciais/pendentes — não há segurança abrangente declarada.

## Começar em 2 minutos

Escolha **um** dos dois caminhos. Ambos precisam do **JDK 21** ([como ativá-lo](#pré-requisitos)); o Java padrão da sua máquina pode ser outro.

| | **A. Local (sem Docker)** | **B. Completo (Docker Compose)** |
|---|---|---|
| Comando | `make local` | `make up` |
| Sobe | API com **H2** em memória (relay + adaptador de eventos **em processo**) | API + **PostgreSQL** + **Kafka** (KRaft, nó único) |
| Precisa de | JDK 21 | JDK 21 não é necessário para rodar; Docker com Compose v2 |
| Migrations | automáticas (Flyway) | automáticas (Flyway) |
| Dados de demonstração | sim (sintéticos) | sim (sintéticos) |
| Serve para | **demonstrar os fluxos básicos** | demonstrar com o banco real e ver healthchecks/ordem de subida |
| **NÃO prova** | **concorrência, Outbox, Kafka, idempotência, DLT** (H2, instância única, sem broker) | — (é o modo que demonstra o fluxo com Kafka real; a prova automatizada está nos ITs com Testcontainers) |

Quando subir, em ambos: API em <http://localhost:8080> · **Swagger UI** <http://localhost:8080/swagger-ui.html> · OpenAPI <http://localhost:8080/v3/api-docs> · saúde <http://localhost:8080/actuator/health> (liveness: `/actuator/health/liveness`, readiness: `/actuator/health/readiness`).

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

`--wait` só retorna quando **todos** os serviços estão saudáveis. A ordem é garantida por healthcheck: PostgreSQL (`pg_isready`) e **Kafka** (`kafka-broker-api-versions.sh`) precisam estar `healthy` para a API iniciar, e a API só é dada como pronta quando `/actuator/health/readiness` responde (a prontidão depende do banco; o Kafka fora do ar não a derruba, pois o Outbox guarda os eventos — [ADR-0019](docs/adr/0019-api-governance-and-operational-observability.md)). O Flyway migra o banco e carrega o seed ao subir; a API declara os tópicos do Kafka (`people.employee-events.v1`, 3 partições, retenção de 7 dias, e o DLT `people.employee-events.v1.dlt`) e **não sobe** se não conseguir. A primeira execução baixa imagens e compila (~3 min); as seguintes usam cache.

Portas: `APP_PORT` (padrão 8080), `POSTGRES_PORT` (5432) e `KAFKA_PORT` (9092, só para depurar a partir do host; a API usa `kafka:29092` dentro da rede do compose), ex.: `APP_PORT=9090 make up`. A senha do PostgreSQL vem de `POSTGRES_PASSWORD` (padrão sintético `people`, só para desenvolvimento).

Ver o fluxo de eventos funcionando (depois do `make smoke`, que cria um colaborador e o inativa):

```bash
docker compose exec postgres psql -U people -d people -c "select event_type, count(*) from employee_events group by event_type"   # histórico gravado pelo consumidor
docker compose exec postgres psql -U people -d people -c "select status, count(*) from outbox_events group by status"            # outbox: PUBLISHED
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --describe --topic people.employee-events.v1
docker compose logs app | grep -E "event\.(recorded|duplicate_ignored|dead_lettered)"                                              # logs do consumo (JSON no perfil docker)
docker compose logs app | grep "<correlationId>"                                                                                  # a trilha de uma operação (veja Observabilidade)
```

Fluxo, idempotência, retry/DLT e reprocessamento: [docs/architecture/event-flow.md](docs/architecture/event-flow.md).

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

Versionamento por cabeçalho `API-Version` (padrão `1`; os caminhos são os do desafio; só o inteiro maior é aceito). Erros seguem RFC 9457 (`application/problem+json`) com `code` estável e `correlationId`.

```bash
# Criar departamento (201); -i mostra o cabeçalho X-Correlation-ID gerado pela API
curl -si -X POST localhost:8080/departments -H 'Content-Type: application/json' \
     -d '{"name":"Recursos Humanos 2","costCenterCode":"rh02"}'

# Nome duplicado, ignorando caixa e acentos (409 DEPARTMENT_NAME_ALREADY_REGISTERED)
curl -s -X POST localhost:8080/departments -H 'Content-Type: application/json' \
     -d '{"name":"recursos humanos","costCenterCode":"ZZ9999"}'

# Campos inválidos (400 VALIDATION_ERROR com errors[])
curl -s -X POST localhost:8080/departments -H 'Content-Type: application/json' -d '{"name":"","costCenterCode":"x"}'

# Versão não suportada ou em formato inválido (400 UNSUPPORTED_API_VERSION)
curl -s -X POST localhost:8080/departments -H 'Content-Type: application/json' -H 'API-Version: 2' -d '{}'

# Correlação: seu identificador volta na resposta, no corpo do erro e nos logs
curl -si localhost:8080/employees -H 'X-Correlation-ID: minha-chamada-001'
```

Catálogo completo de erros: [spec §8.3](docs/spec.md). Endpoints do desafio: `POST /departments`, `POST /positions`, `POST/GET /employees`, `GET /employees/search` e `DELETE /employees/{id}` (fatias 4.1, 4.2 e 4.6, mergeadas — PRs #14, #15, #20; cobertos por ITs em `app/src/test/.../integration/`, executados no job `build-test` do CI). Listagens devolvem `{content, page, size, totalElements, totalPages}` (`page` 0-based, `size` 1–100, padrão 20). Cada operação está documentada no Swagger UI (parâmetros, respostas, erros e exemplos).

## Observabilidade e rastreabilidade

*Fatia 4.6 — mergeada (PR #20); testes no job `build-test` do CI.* Guia completo, exemplos HTTP e como configurar local/produção: [docs/architecture/observability.md](docs/architecture/observability.md). Decisões: [ADR-0019](docs/adr/0019-api-governance-and-operational-observability.md) (proposta).

| O quê | Como |
|---|---|
| Correlação | `X-Correlation-ID` (válido: `[A-Za-z0-9._:-]{1,64}`) é reaproveitado; ausente ou inválido, a API gera um UUID. Volta no cabeçalho da resposta e em todo erro (`correlationId`), aparece nos logs, é gravado no outbox e viaja como header Kafka `correlation-id` até o consumidor. **Não** é o `eventId`; o envelope do evento não muda |
| Saúde | `/actuator/health/liveness` (processo vivo; não depende de banco nem Kafka) · `/actuator/health/readiness` (banco) · `/actuator/health` (agregado, com `db` e `kafka`) |
| Logs | Perfil `docker`: JSON (ECS) com `@timestamp`, `log.level`, `log.logger`, `service.name`, `service.environment` e `correlationId`. Demais perfis: texto com `[correlationId]`. Em outro ambiente: `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` e `APP_ENVIRONMENT=<nome>` |
| Endpoints operacionais | Só `health` e `info` (sem autenticação: veja o risco registrado na ADR-0009) |

## Dados de demonstração (seed sintético)

Nos perfis `local` e `docker`, o Flyway carrega `infrastructure/src/main/resources/db/seed/R__seed_departments.sql`: **Recursos Humanos (RH001)**, **Tecnologia da Informação (TI001)** e **Financeiro (FIN001)**. É repetível e idempotente. **Não** é carregado no perfil padrão (produção-like). Só dados sintéticos entram no repositório ([ADR-0013](docs/adr/0013-data-handling-and-agent-permissions.md)).

## Perfis

| Perfil | Banco | Seed | Transporte de eventos | Uso |
|---|---|---|---|---|
| *(padrão)* | PostgreSQL (`DB_URL`, `DB_USER`, `DB_PASSWORD`) | não | nenhum (relay desligado) | produção-like; define `KAFKA_BOOTSTRAP_SERVERS` e ative o perfil `kafka` para usar Kafka |
| `local` (⇒ `inprocess`) | H2 em memória | sim | adaptador em processo (demonstração; sem retry/DLT) | modo A (demonstração, instância única) |
| `docker` (⇒ `kafka`) | PostgreSQL do compose | sim | Kafka (`KAFKA_BOOTSTRAP_SERVERS`) | modo B |

Banco **padrão**: **PostgreSQL**. H2 existe apenas no perfil `local`. O perfil `kafka` é ativado automaticamente pelo `docker` (grupo de perfis em `application.yml`); `inprocess`, pelo `local`.

## Testes

```bash
make test-fast    # unitários de domain + application; sem Docker
make test         # build completo: unitários + integração com PostgreSQL e Kafka reais (Testcontainers; exige Docker)
./mvnw -pl app -am test -Dtest=LocalModeSmokeTest -Dsurefire.failIfNoSpecifiedTests=false   # smoke do modo local (H2), sem Docker
```

Relatórios de cobertura: `app/target/site/jacoco-aggregate/index.html`. Mutation testing do domínio (limiar 90%, também no CI): `./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false`.

### Quality gates

`make test` (= `./mvnw verify`) também executa **Spotless** (formatação), os gates de cobertura **G1/G2** (`domain` e `application`: ≥ 90% linhas / ≥ 80% ramos) e **G3** (agregado ≥ 80% linhas). Atalhos: `make format` (aplica a formatação), `make format-check`, `make check-migrations` e `make hooks` (pre-commit opcional). O CI roda os mesmos comandos nos jobs `build-test`, `quality`, `mutation`, `clean-start` e `security` (e o Dependency Review em PR). Detalhes, limitações e evidências: [quality-gates](docs/engineering/quality-gates.md).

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
| Compose "unhealthy" | API não subiu | `docker compose logs app`; verifique `DB_URL`, se o Postgres está `healthy` e se o Kafka está `healthy` (`docker compose ps`) |
| `kafka` demora a ficar `healthy` | JVM do broker iniciando (até ~2 min) | aguarde; `docker compose logs kafka` |
| API não sobe: "Could not configure topics" / falha ao declarar tópicos | Kafka indisponível na subida (`spring.kafka.admin.fail-fast` no perfil `docker`) | `docker compose up -d` de novo depois que o `kafka` estiver `healthy` |
| Evento não chega ao histórico | relay desligado, Kafka parado ou mensagem no DLT | `outbox_events` (`PENDING`/`FAILED` e `last_error`), `docker compose logs app \| grep event\.`, DLT em [event-flow](docs/architecture/event-flow.md#reprocessamento-a-partir-do-dlt) |
| `port is already allocated` (9092) | Kafka local ocupando a porta | `KAFKA_PORT=19092 make up` |
| `BadSqlGrammarException` / erro de sintaxe no modo A (H2) ao criar ou inativar um colaborador | SQL não portável entre PostgreSQL e H2 (corrigido na fatia 4.5: `ON CONFLICT` sem lista de colunas no alvo — [ADR-0018 item 12](docs/adr/0018-kafka-retry-dlt-and-broker-unavailability.md), [ADR-0005](docs/adr/0005-database-and-migrations.md)) | garanta que o código está atualizado (`git log --oneline -- infrastructure/.../JdbcEmployeeHistoryRepository.java`); se reaparecer em SQL novo, teste direto contra o H2 antes de assumir portabilidade — ver `JdbcEmployeeHistoryRepositoryH2Test` como modelo |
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

`EmployeeCreatedEvent` e `EmployeeStatusChangedEvent` seguem **Transactional Outbox → relay → Kafka → consumidor idempotente → `employee_events`**, com retry, **DLT** (`people.employee-events.v1.dlt`) e log estruturado por evento. **Implementado na fatia 4.5 e mergeado (PR #19).** Validação reportada na época pelo autor (`./mvnw verify` `BUILD SUCCESS`, 305 testes; `make up` + `make smoke` 15/15 com PostgreSQL e Kafka reais — [nota da sessão](docs/ai-sessions/2026-12-09-phase-4-5-kafka-consumers.md)); hoje os ITs de mensageria rodam no job `build-test` do CI. Reentrega e idempotência sob concorrência real estão cobertas por `JdbcEmployeeHistoryRepositoryH2Test` e `EmployeeEventsConsumerIT`. Fluxo completo, diagramas e reprocessamento: [docs/architecture/event-flow.md](docs/architecture/event-flow.md). Decisões: [spec §7](docs/spec.md), [ADR-0006](docs/adr/0006-transactional-outbox.md), [ADR-0007](docs/adr/0007-kafka-and-message-ports.md), [ADR-0008](docs/adr/0008-idempotent-consumers-and-history.md), [ADR-0018](docs/adr/0018-kafka-retry-dlt-and-broker-unavailability.md) (todas `Proposta` — itens específicos aguardam revisão humana, ver ADR-0018). O modo local usa um adaptador em processo, só para demonstração.

## Agent Engineering Kit

**Skills 3.4/3.5/4.x mergeadas** (PRs #12, #13, #16): 9 skills em `.claude/skills/` (7 de camada, `agent-kit-maintenance` e `event-driven-outbox`), `kit-lint` no CI, `AGENTS.md`/`CLAUDE.md`/`.claude/settings.json` (PR #11, mergeada com ressalva). **Revisadas na Fase 5.6 (A-03)** contra o código real: [skills-review](docs/evidence/phase-5-6/skills-review.md). **Pendentes:** carregamento real das skills e efeito das permissões **no Claude Code** (nunca validados); prova de uso por agente **estritamente independente** (as Golden Tasks GT-1/2/3 foram executadas, com independência parcial e validação relatada pelo autor). Plano: [agent-kit-plan](docs/engineering/agent-kit-plan.md); índice: [docs/agent-kit](docs/agent-kit/README.md); evidências: [docs/ai-sessions/](docs/ai-sessions/README.md). Diário: [AI_USAGE.md](AI_USAGE.md).

## Estado do projeto

| Item | Estado |
|---|---|
| Esqueleto Maven (5 módulos), Java 21 verificado pelo build | ✅ |
| `POST /departments` (domínio, caso de uso, JPA, REST, erros RFC 9457) | ✅ Fase 2 encerrada e aprovada (baseline revisado) |
| Modo local (H2) e modo Compose (API + PostgreSQL), smoke e validação de clone | ✅ ([evidência](docs/ai-sessions/2026-12-08-phase-2b-local-run.md)) |
| Kafka no Compose, consumidores, idempotência, DLT, fluxo de evento no smoke (fatia 4.5) | ✅ **mergeado (PR #19)**; validação local reportada pelo autor (305 testes, `make smoke` 15/15 — **EXE-11 confirmado**, [evidência](docs/ai-sessions/2026-12-09-phase-4-5-kafka-consumers.md)); ITs de mensageria rodam hoje no `build-test` do CI |
| Colaboradores, cargos e Outbox (fatias 4.1, 4.2, 4.4) | ✅ mergeados na `main` |
| API governance e observabilidade (fatia 4.6): `API-Version`, OpenAPI por operação, `correlationId`, liveness/readiness, logs JSON | ✅ **mergeada (PR #20)**; métricas Micrometer e tracing distribuído seguem **fora** ([ADR-0019](docs/adr/0019-api-governance-and-operational-observability.md)) |
| Fase 5.1/5.2 — gaps de concorrência, ordem do outbox, PII em log, 406/413 | ✅ **mergeada (PR #21)**; decisões na [ADR-0020](docs/adr/0020-phase-5-quality-hardening-fixes.md) (`Proposta`) |
| Fase 5.3 — mutation testing (PIT) do `domain`, limiar 90% | ✅ **mergeada (PR #22)** |
| Fases 5.4/5.5 — CI (`mutation`, `clean-start`, `security`), Dependency Review, Dependabot | ✅ **mergeadas (PR #24)**; ruleset da `main` exige `build-test`, `quality`, `clean-start`, `mutation`, `security` (não exige `dependency-review`); bloqueio não demonstrado |
| ArchUnit (fatia 3.1) | ✅ mergeado (PR #9) |
| Spotless, gates de cobertura G1–G3, CI `build-test`/`quality` e pre-commit opcional (fatia 3.2) | ✅ mergeado (PR #10; [quality-gates](docs/engineering/quality-gates.md)); PR template e `CODEOWNERS` seguem pendentes |
| `AGENTS.md`, `CLAUDE.md` e `.claude/settings.json` (fatia 3.3) | 🟡 **mergeado com ressalva** (PR #11): validado **por schema** e **por CI de build**; **efeito real no Claude Code pendente** ([permissões](docs/agent-kit/data-and-permissions.md)) |
| Skills e `kit-lint` (fatias 3.4, 3.5, 4.3) | 🟡 **mergeados** (PRs #12, #13, #16); `kit-lint` no CI; revisadas na 5.6 ([skills-review](docs/evidence/phase-5-6/skills-review.md)); Golden Tasks executadas com **independência parcial** ([GT-1](docs/evidence/phase-5-6/golden-tasks/GT-1/README.md), [GT-2](docs/evidence/phase-5-6/golden-tasks/GT-2/README.md), [GT-3](docs/evidence/phase-5-6/golden-tasks/GT-3/README.md)); **não carregadas/testadas no Claude Code** |
| **Fase 5.6** — prova final (AI_USAGE, Golden Tasks, Violation Injection, CI bloqueante, validação final) | 🟡 **em andamento, não concluída**; feitos (com limites): `AI_USAGE` §6.1, GT-1/2/3, Violation Injection VI-1..VI-3 (falha e recuperação locais), 3 execuções catalogadas (Kit `INCOMPLETE` ×2 + `verify` separado), revisões, diagramas, defesa; **pendentes:** prova de bloqueio do CI, validação final (`PASS` do Kit), CI verde no commit desta rodada de fechamento (`3e7f408`, ainda sem PR; a `main@d8e7803` já tem CI verde, run 48720300161) — [índice](docs/evidence/phase-5-6/README.md) |

Documentos: [PRD](docs/prd.md) · [SPEC](docs/spec.md) · [ADRs](docs/adr/README.md) · [matriz de rastreabilidade](docs/engineering/requirements-matrix.md) · [diagramas](docs/architecture/diagrams/README.md) · [evidências da Fase 5.6](docs/evidence/phase-5-6/README.md) · [roteiro de defesa técnica](docs/engineering/defense-notes.md).
