# Observabilidade e rastreabilidade (fatia 4.6)

> **Estado:** implementado e **validado pelo autor** (`./mvnw verify`/smoke confirmados em 2026-12-10, após 3 rodadas de correção de `StructuredLoggingIT` — ver [nota da correção](../ai-sessions/2026-12-09-phase-4-6-structured-logging-fix.md)). Os exemplos de resposta e de log abaixo seguem o formato definido no código e nos testes; **não são** uma captura literal de uma execução (o snapshot `docs/api/openapi.json` segue pendente — ver §6). Decisões: [ADR-0019](../adr/0019-api-governance-and-operational-observability.md) (Aceita, revisada pelo autor em 2026-12-10) e [ADR-0014](../adr/0014-observability.md) (`Proposta`). Especificação: [spec §8 e §10](../spec.md).

## 1. Correlação ponta a ponta

```mermaid
sequenceDiagram
  autonumber
  participant C as Cliente
  participant F as CorrelationIdFilter
  participant UC as Caso de uso (transação)
  participant DB as outbox_events
  participant R as OutboxRelay
  participant K as Kafka
  participant L as Listener / Consumidor

  C->>F: POST /employees  (X-Correlation-ID: req-7f3a)
  F->>F: válido? reaproveita : gera UUID · MDC.put(correlationId)
  F->>UC: segue a cadeia (logs usecase.* com correlationId)
  UC->>DB: INSERT … correlation_id = MDC (mesma transação)
  F-->>C: resposta + X-Correlation-ID: req-7f3a (finally: MDC.remove)
  R->>DB: SELECT … (linha traz correlation_id)
  R->>R: CorrelationScope.open(correlation_id) → log outbox.relay.published
  R->>K: publish (header correlation-id: req-7f3a; envelope inalterado)
  K-->>L: registro com o header
  L->>L: CorrelationScope.open(header) → logs event.recorded / retry / DLT
  L->>L: fecha o escopo (restaura o MDC anterior)
```

Regras:

- **Aceito**: `X-Correlation-ID` com `[A-Za-z0-9._:-]`, de 1 a 64 caracteres. **Ausente ou inválido** (espaço, `/`, acento, mais de 64, quebra de linha) → a API gera um UUID e segue; **nunca** rejeita a requisição por causa disso.
- **`correlationId` ≠ `eventId`**: o `eventId` identifica **um evento de domínio** e é a chave da idempotência (`employee_events.event_id`); o `correlationId` identifica a **operação** de ponta a ponta (uma requisição pode gerar vários eventos, todos com a mesma correlação).
- **Contrato do evento preservado**: o envelope (spec §7.2) e o `schemaVersion` **não mudam**; a correlação é metadado de transporte (header Kafka). A única mudança de dados é a coluna **nula** `outbox_events.correlation_id` (migration `V6`, nova; nenhuma migration anterior foi alterada): o relay publica depois, em outra thread, e precisa saber a correlação.
- **Sem vazamento de MDC**: o filtro remove a chave no `finally`; `CorrelationScope` (relay, listener Kafka, retry/DLT logger e listener em processo) restaura o valor anterior ao fechar. Mensagem sem header (anterior à 4.6) → sem correlação, nunca a de outro trabalho.

## 2. Exemplos HTTP

Requisição com correlação e versão explícitas:

```http
POST /employees HTTP/1.1
Host: localhost:8080
Content-Type: application/json
API-Version: 1
X-Correlation-ID: req-7f3a

{ "name": "Ana Souza (sintético)", "email": "ana.souza@example.test",
  "departmentId": "0b0f1f3e-0b0e-4f4e-8a54-1d4f6e8a1c11",
  "positionId": "5d3c2b1a-9e8f-4a7b-b6c5-0a1b2c3d4e5f" }
```

```http
HTTP/1.1 201
X-Correlation-ID: req-7f3a
Content-Type: application/json

{ "id": "3b241101-e2bb-4255-8caf-4136c566a962", "name": "Ana Souza (sintético)",
  "email": "ana.souza@example.test", "departmentId": "0b0f1f3e-…", "positionId": "5d3c2b1a-…",
  "status": "ACTIVE", "createdAt": "2026-12-09T22:15:30.123456Z" }
```

Sem `X-Correlation-ID`, a API gera um UUID e o devolve no mesmo cabeçalho. Erro de conflito (o `correlationId` do corpo é igual ao cabeçalho):

```http
HTTP/1.1 409
X-Correlation-ID: req-7f3a
Content-Type: application/problem+json

{ "type": "https://people-management.example/problems/employee-email-already-registered",
  "title": "E-mail já cadastrado", "status": 409,
  "detail": "Já existe colaborador com este e-mail.",
  "instance": "/employees",
  "code": "EMPLOYEE_EMAIL_ALREADY_REGISTERED",
  "correlationId": "req-7f3a" }
```

Versão inválida ou não suportada (`v1`, `01`, `1.0`, `2`, …):

```http
GET /employees HTTP/1.1
API-Version: v1
```

```http
HTTP/1.1 400
X-Correlation-ID: 7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c
Content-Type: application/problem+json

{ "type": "https://people-management.example/problems/unsupported-api-version",
  "title": "Versão de API não suportada", "status": 400,
  "detail": "A versão solicitada em API-Version não é suportada.",
  "instance": "/employees", "code": "UNSUPPORTED_API_VERSION",
  "supportedVersions": ["1"],
  "correlationId": "7f0c9b1e-6a41-4c52-9f3a-1d2e3f4a5b6c" }
```

Falha inesperada: `500 INTERNAL_ERROR` genérico (sem pilha, SQL ou mensagem interna); a pilha vai **só** para o log, com o mesmo `correlationId` — é por ele que o cliente e o operador se encontram.

## 3. Saúde: liveness ≠ readiness

| Endpoint | Conteúdo | Quando falha |
|---|---|---|
| `/actuator/health/liveness` | `livenessState` | só se o processo estiver comprometido. **Nunca** consulta banco ou Kafka: reiniciar a aplicação não traz uma dependência de volta |
| `/actuator/health/readiness` | `readinessState` + `db` | 503 sem banco: sai do balanceador, **não** é reiniciada |
| `/actuator/health` | tudo + `kafka` (perfil `kafka`) | 503 se qualquer componente cair; é **diagnóstico** |

O Kafka **não** está na readiness de propósito: com o Transactional Outbox a API continua aceitando e gravando requisições com o broker fora (os eventos ficam `PENDING` e saem quando ele volta — ADR-0006). Retirar a instância do tráfego por isso só pioraria a disponibilidade.

```json
// GET /actuator/health/readiness
{ "status": "UP", "components": { "readinessState": { "status": "UP" }, "db": { "status": "UP" } } }

// GET /actuator/health   (broker parado)  → 503
{ "status": "DOWN", "components": { "db": { "status": "UP" }, "kafka": { "status": "DOWN" }, "livenessState": { "status": "UP" }, "readinessState": { "status": "UP" } } }
```

Os componentes aparecem só com `status`; os detalhes (versão do banco, nº de brokers) ficam ocultos (`show-details: never`) porque os endpoints não têm autenticação. O health do Kafka (`KafkaHealthIndicator`) expõe, quando os detalhes estão ligados, só a contagem de brokers e, em falha, o **nome** da classe da exceção — nunca a mensagem (que poderia trazer endereços internos).

Healthchecks de contêiner: o **compose** usa a readiness (com `--wait`, o que importa é poder receber tráfego); o `HEALTHCHECK` do **Dockerfile** usa a liveness.

Endpoints expostos: somente `health` e `info`. `metrics`/`prometheus` **não** estão habilitados nesta fatia.

## 4. Logs

| Perfil | Formato |
|---|---|
| `docker` | JSON (ECS, suporte nativo do Spring Boot): uma linha por evento |
| padrão, `local`, testes | texto, com `[correlationId]` no padrão |
| outro ambiente | `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` e `APP_ENVIRONMENT=<nome>` |

Campos do JSON: `@timestamp`, `log.level`, `log.logger`, `service.name` (= `spring.application.name`), `service.environment` (= `APP_ENVIRONMENT`), `message`, e as chaves do MDC (`correlationId`). Exemplo ilustrativo (formatado):

```json
{ "@timestamp": "2026-12-09T22:15:30.456Z", "log.level": "INFO",
  "log": { "logger": "br.com.itau.people.infrastructure.logging.UseCaseLoggingInterceptor" },
  "service.name": "people-management-service", "service.environment": "docker",
  "message": "usecase.completed useCase=CreateEmployee durationMs=12",
  "correlationId": "req-7f3a" }
```

O que é registrado (chaves em `message`, no formato `evento chave=valor`):

| Evento | Nível | Onde |
|---|---|---|
| `usecase.completed` | INFO (comandos) · DEBUG (consultas) | fronteira de todo caso de uso: nome e duração |
| `usecase.rejected` | INFO | caso de uso recusou por regra (validação, conflito, não encontrado): só a classe do erro |
| `usecase.started`, `kafka.publish.acked` | DEBUG | diagnóstico fino (ligue por logger) |
| `outbox.relay.published` / `…publish_failed` / `…broker_unavailable` | INFO / WARN / WARN | relay |
| `event.recorded` / `event.duplicate_ignored` | INFO | consumidor |
| `event.consume_failed` / `event.dead_lettered` / `event.dead_letter_failed` | WARN / ERROR / ERROR | retry e DLT |
| `Erro inesperado` (com pilha) | ERROR | advice REST, uma vez por falha |

Sem duplicidade: a falha inesperada de um caso de uso **não** é registrada pela fronteira do caso de uso; quem a trata (advice REST, retry do consumidor) já a registra com a pilha. **Sem PII**: só identificadores e dados de transição; nunca o comando, a resposta, o corpo da mensagem nem a mensagem de exceção do caso de uso (RN-11, ADR-0013) — verificado por teste.

Seguir uma operação pelo identificador:

```bash
docker compose logs app | grep req-7f3a                    # JSON: uma linha por etapa
docker compose exec postgres psql -U people -d people -tAc \
  "select event_type, status, correlation_id from outbox_events where correlation_id = 'req-7f3a'"
```

## 5. Configuração (local e produção, sem segredos)

| Propriedade / variável | Efeito | Padrão |
|---|---|---|
| `management.endpoints.web.exposure.include` | endpoints expostos | `health,info` |
| `management.endpoint.health.show-components` / `show-details` | componentes visíveis / detalhes | `always` / `never` |
| `management.endpoint.health.group.liveness.include` | liveness | `livenessState` |
| `management.endpoint.health.group.readiness.include` | readiness | `readinessState,db` |
| `LOGGING_STRUCTURED_FORMAT_CONSOLE` (`logging.structured.format.console`) | JSON no console | `ecs` no perfil `docker`; vazio nos demais |
| `APP_ENVIRONMENT` (`logging.structured.ecs.service.environment`) | campo `service.environment` | `default` (`docker` no perfil docker) |
| `logging.pattern.correlation` | trecho `[correlationId]` do formato texto | `[%X{correlationId:-}] ` |
| `spring.mvc.apiversion.*` | cabeçalho, versão padrão e versões suportadas | `API-Version`, `1`, `1` |

Em produção, além do acima: os endpoints do Actuator **não têm autenticação** (fora do escopo, ADR-0009 item 7) — exponha-os só na rede interna, de preferência em porta própria (`management.server.port`) com autenticação quando houver Spring Security. Nenhuma credencial entra nos arquivos: o banco e o Kafka vêm de variáveis de ambiente (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `KAFKA_BOOTSTRAP_SERVERS`).

## 6. O que **não** está nesta fatia

Métricas Micrometer/`prometheus`, tracing distribuído (OpenTelemetry) e `eventId`/`eventType`/`employeeId` no MDC: planejamento registrado em [execution-plan §Fase 7 (backlog)](../engineering/execution-plan.md#fase-7-backlog--métricas-micrometer-e-tracing-distribuído), nada implementado. Snapshot `docs/api/openapi.json`: **gerado** (§7 abaixo) — falta só o teste de contrato por *diff* contra esse arquivo (ainda não escrito). As skills `api-contract` e `event-driven-outbox` **já foram atualizadas** (v2, 2026-12-10, ciclo `agent-kit-maintenance`) — não são mais pendência desta fatia.

## 7. Gerando o snapshot `docs/api/openapi.json`

O springdoc já serve o contrato OpenAPI real em `/v3/api-docs` (JSON; confirmado no perfil `local` por `LocalModeSmokeTest`, que verifica que o documento é **servido**, não um teste de contrato por *diff*). Gerar o snapshot é só capturar essa resposta num arquivo; nenhum código novo é necessário.

**Importante — `java` da máquina pode não ser o 21 exigido** (o padrão do macOS costuma ser 17): rodar o jar com o `java` do `PATH` falhou aqui com `UnsupportedClassVersionError` (class file version 65 = Java 21, reconhecido só até 61 = Java 17); use o caminho completo do Java 21 (`$HOME/.sdkman/candidates/java/21.0.13.1+2-tem/bin/java`), como em qualquer outro comando deste projeto.

**Pré-requisito**: o jar já reflete o código desta branch se o último `./mvnw verify` (ou `./mvnw -pl app -am package`) do autor foi depois do commit atual — confira com `ls -la app/target/people-app-*.jar` contra `git log -1 --format=%cI`. Se o jar for mais antigo que o código, rode `./mvnw -q -DskipTests package` antes (mesmo comando do alvo `local` do `Makefile`).

```bash
# 1. Subir a aplicação no perfil local (H2 em memória, sem Docker/Kafka) — mesmo comando do `make local`,
#    com o Java 21 explícito
JAVA21="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem/bin/java"
"$JAVA21" -jar app/target/people-app-0.1.0-SNAPSHOT.jar --spring.profiles.active=local &
APP_PID=$!

# 2. Esperar a app ficar pronta (liveness/readiness, ADR-0019)
until curl -fsS http://localhost:8080/actuator/health/readiness >/dev/null 2>&1; do sleep 1; done

# 3. Capturar o contrato real do endpoint que o Swagger UI consome, formatado para diff estável e legível
#    (--no-ensure-ascii preserva acentos em vez de escapar como \uXXXX)
curl -fsS http://localhost:8080/v3/api-docs | python3 -m json.tool --no-ensure-ascii > docs/api/openapi.json

# 4. Encerrar a aplicação
kill "$APP_PID"
```

**Conferência antes de integrar** (sem inventar endpoint/propriedade — o arquivo é a saída literal do springdoc, não editado à mão):
- `docs/api/openapi.json` é JSON válido (`python3 -m json.tool` já falha se não for).
- `.paths` contém exatamente `/departments`, `/positions`, `/employees`, `/employees/search`, `/employees/{id}` — nenhum a mais, nenhum a menos (ver os controllers em `interfaces/src/main/java/br/com/itau/people/interfaces/rest/`).
- Os parâmetros `API-Version` e `X-Correlation-ID` aparecem em toda operação (`OpenApiConfiguration`); o schema `ProblemResponse` aparece em `components.schemas`.
- `info.version` é `v1` (`OpenApiConfiguration.openApi()`).

**Executado** (2026-12-10, pelo agente, autorização explícita do autor para este comando específico — única exceção à restrição geral de não executar a aplicação nesta sessão): os 4 passos acima rodaram sobre o jar já gerado pelo último `./mvnw verify` do autor (sem recompilar), contra `app/target/people-app-0.1.0-SNAPSHOT.jar` (mais novo que todo o código-fonte). Resultado: `docs/api/openapi.json` com 5 caminhos (`POST /departments`, `POST /positions`, `POST /employees`, `GET /employees`, `GET /employees/search`, `DELETE /employees/{id}` — 6 operações, nenhuma inventada), `API-Version` e `X-Correlation-ID` em todas, `info.version = "v1"`, 9 schemas em `components.schemas` (incluindo `ProblemResponse`/`FieldProblem`). App encerrada logo depois (`kill`); nenhum dado foi persistido além do H2 em memória da própria execução.
