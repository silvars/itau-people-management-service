# ADR-0016 — Modos de execução: local (H2) e completo (Docker Compose)

- Status: Proposta
- Data: 2026-12-08
- Requisitos: EXE-01…EXE-12 ([PRD §7A](../prd.md)), RNF-08, RF-12
- Evidência: [sessão Fase 2b](../ai-sessions/2026-12-08-phase-2b-local-run.md)

## Contexto

O desafio exige rodar "com ou sem container", `Dockerfile` e `docker-compose.yml` com PostgreSQL, README com execução e troubleshooting. O autor tornou a **facilidade de execução local um critério de aceite**: dois caminhos documentados **e testados**, com healthchecks, migrations automáticas, seed, Swagger, comandos simples e validação a partir de um clone novo. O autor também exigiu que **H2 não seja apresentado como prova** de concorrência ou do comportamento real de Kafka/Outbox.

## Decisão

1. **Dois modos, ambos com comando único e testados**:

   | | A. Local | B. Completo |
   |---|---|---|
   | Comando | `make local` | `make up` (`docker compose up -d --build --wait`) |
   | Perfil | `local` | `docker` |
   | Banco | H2 em memória (modo PostgreSQL) | PostgreSQL 17 |
   | Mensageria | adaptador em processo (fatia 4.5; só demonstração) | Kafka (KRaft, nó único; fatia 4.5) |
   | Docker | **não** | sim |
   | Serve para | demonstrar fluxos básicos | demonstrar com banco real, healthchecks e ordem de subida |

2. **Regra de evidência (não negociável)**: o modo A e qualquer adaptador em processo **nunca** são evidência de concorrência, Outbox, falhas, idempotência ou comportamento de Kafka. Essas provas rodam **somente** contra PostgreSQL e Kafka reais — Testcontainers (`make test`/CI) e/ou Compose. A regra é **visível ao usuário**: aviso `WARN` na subida do perfil `local`, texto em `/actuator/info` (`people.mode`), README e teste (`LocalModeSmokeTest` afirma o texto).
3. **Healthchecks e ordem de subida**: PostgreSQL com `pg_isready`; API com `/actuator/health` (e `HEALTHCHECK` na imagem); `depends_on: condition: service_healthy`; `--wait` faz o comando só retornar com **tudo saudável**. Quando o Kafka entrar: healthcheck próprio, criação explícita do tópico (retenção 7 dias, [spec §7.6](../spec.md)) e `depends_on` da API.
4. **Migrations automáticas**: Flyway na subida, em todos os perfis (`ddl-auto=validate`).
5. **Seed sintético**: migrations repetíveis e idempotentes em `db/seed/R__*.sql`, incluídas **somente** nos perfis `local` e `docker` via `spring.flyway.locations`; um IT prova que o perfil padrão **não** as carrega.
6. **Swagger**: springdoc em `/swagger-ui.html` (e `/v3/api-docs`) nos dois modos; coberto por teste e pelo smoke.
7. **Comandos simples**: `Makefile` apenas **embrulha** os comandos reais (que o README também lista); `scripts/smoke.sh` (fluxos básicos) e `scripts/verify-clean-start.sh` (clone novo, ver abaixo). Scripts portáveis para **bash 3.2** (o `bash` do macOS).
8. **Validação de clone novo**: `scripts/verify-clean-start.sh <repo>` clona, usa Maven local vazio (`--fresh-m2`), roda testes rápidos, o **modo A com `DOCKER_HOST` inválido** (prova de independência de Docker), o **modo B** (smoke e limpeza) e, opcionalmente, `./mvnw verify`. Roda no CI (job `clean-start`, Fase 3) e é reexecutado no repositório real após o primeiro commit.
9. **Kafka no Compose entra com o adaptador (fatia 4.5)**, não antes: um contêiner Kafka sem consumidor/produtor seria decorativo e sugeriria um comportamento que ainda não existe. EXE-11 fica **explicitamente pendente** até lá.
10. **Imagem**: multi-stage (JDK 21 → JRE 21), camadas por `jarmode=tools extract`, usuário não-root, `HEALTHCHECK`.

## Registro de decisão do autor (2026-12-08)

O autor **confirmou** que o **Compose completo mantém PostgreSQL e Kafka**, conforme o objetivo do projeto, e que o **perfil H2/local continua sendo apenas demonstração simplificada**. Consequências: (1) EXE-02 e EXE-11 permanecem **obrigatórios** (Compose com API + PostgreSQL + Kafka, healthchecks, tópico criado e fluxo de evento no smoke); (2) o H2/local nunca substitui o Compose completo nem os testes com Testcontainers como prova; (3) o item 9 acima (Kafka entra com o adaptador, fatia 4.5) continua sendo o **plano de entrega**, não uma redução de escopo — o momento de introdução do Kafka no Compose será reavaliado no plano da Fase 3. Registro anterior da proposta do agente: decisão 16 do `AI_USAGE.md`.

## Alternativas consideradas

| Alternativa | Por que não |
|---|---|
| Kafka no Compose já na Fase 2b | Contêiner sem uso; enganoso (item 9). |
| Só Docker (sem modo local) | Contraria o desafio ("com ou sem container") e a avaliação rápida sem Docker. |
| Só Testcontainers, sem Compose | Não entrega a experiência "um comando e usar" pedida. |
| Kafka embarcado/em processo para o modo A | Viraria evidência enganosa de Kafka; descartado (decisão D-02 do autor). |
| README sem script de validação | Documentação sem teste envelhece; o script a torna verificável. |

## Consequências

- (+) Avaliador roda a API em ~2 comandos, com ou sem Docker; o que cada modo prova está explícito.
- (+) Quebra de execução (compose, perfil, seed, comandos do README) é detectada por script e CI.
- (−) Dois dialetos (H2/PostgreSQL) a manter; mitigado por SQL portável, ITs em PostgreSQL e smoke em H2.
- (−) 1ª subida do Compose é lenta (~3 min medidos a frio); cache BuildKit reduz (~37 s medidos).
- (−) EXE-11 (Kafka no Compose) pendente até a 4.5.

## Como é protegida e skills relacionadas

`LocalModeSmokeTest`, `DepartmentPersistenceIT` (seed ausente no padrão), `scripts/smoke.sh`, `scripts/verify-clean-start.sh` (com teste negativo registrado), CI `clean-start`. Skills: `testing-and-verification` (comandos de execução e a regra de evidência), `persistence-and-migrations` (seed).

## Atualização (fatia 4.5, 2026-12-09; proposta, não validada por execução)

Kafka entrou no Compose junto do adaptador que o usa (item 9 cumprido; EXE-11 **implementado, pendente de validação real**): serviço `kafka` (`apache/kafka:4.0.0`, KRaft, nó único; imagem do spike) com *healthcheck* (`kafka-broker-api-versions.sh`) e `depends_on: service_healthy` na API; `KAFKA_PORT` (padrão 9092) só para depuração a partir do host. Os tópicos são declarados pela API na subida (`NewTopic`, retenção de 7 dias; `spring.kafka.admin.fail-fast=true` no perfil `docker`), **não** por serviço *init* — ajuste ao item 3, justificado na [ADR-0018](0018-kafka-retry-dlt-and-broker-unavailability.md#decisão) (item 9). `scripts/smoke.sh` cria departamento, cargo e colaborador, inativa-o e, no modo Compose, confere os 2 registros em `employee_events` (via `psql`) e os tópicos (via `kafka-topics.sh`); no modo local essa verificação é pulada (coberta por `LocalModeSmokeTest`). O perfil `local` passou a ligar o relay e o adaptador em processo (grupo de perfis `local` ⇒ `inprocess`).
