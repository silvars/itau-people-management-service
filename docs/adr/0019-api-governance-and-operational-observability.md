# ADR-0019 — API governance e observabilidade operacional (fatia 4.6)

- Status: Aceita (revisada e aprovada pelo autor em 2026-12-10, após a validação manual de `./mvnw verify`/smoke da fatia 4.6)
- Data: 2026-12-09
- Requisitos: RNF-06, RNF-10, DIF-01; complementa [ADR-0009](0009-rest-api-contract-and-versioning.md) e [ADR-0014](0014-observability.md), sem alterar o que elas decidem

## Contexto
A fatia 4.6 fecha o contrato HTTP (versionamento, OpenAPI, erros) e torna o serviço operável (saúde, logs, rastreabilidade). Partia-se de: versionamento por `API-Version` já funcionando (parser padrão do Spring, leniente), springdoc sem documentação por operação, erros RFC 9457 sem identificador de correlação (a spec o prometia para a 4.6), `/actuator/health` único (sem liveness/readiness separados, sem Kafka) e logs só em texto, sem correlação. As ADRs 0009 e 0014 decidiram o rumo; esta registra as escolhas de implementação que **não** estavam decididas e as que divergem do texto anterior.

## Decisão

### 1. Política de `API-Version`
| Entrada | Resultado |
|---|---|
| Cabeçalho ausente | versão padrão (`1`) — mantém o contrato do desafio (caminhos literais, sem prefixo) |
| `API-Version: 1` | v1 |
| Qualquer outro valor (`2`, `v1`, `01`, `-1`, `1.0`, vazio, texto) | **400** `UNSUPPORTED_API_VERSION` com `supportedVersions`; o valor enviado nunca é ecoado |

- **Mudança de comportamento, justificada**: o parser padrão do Spring (semântico) aceitava `v1`, `01`, `-1` e `1.0` como a versão 1 (verificado por execução do parser em 2026-12-09). Isso dá vários valores para a mesma versão, ruim para um contrato e para cache. O bean `MajorApiVersionParser` aceita **só inteiro positivo sem zeros à esquerda** (`[1-9][0-9]{0,5}`); o Spring Boot o aplica automaticamente. Quem enviava `v1`/`1.0`/`01` passa a receber 400 (nenhum cliente conhecido; o desafio e o README só documentam `1`).
- **Centralização**: formato em `MajorApiVersionParser`; constante `ApiVersions.V1` usada por todo mapeamento; origem do cabeçalho, padrão e versões suportadas em `spring.mvc.apiversion.*` (única fonte, lida também pelo advice e pelo OpenAPI). `ApiVersioningIT` reprova uma rota de negócio sem `version` ou com versão fora da lista de suportadas.
- **Como introduzir a v2 sem quebrar a v1**: (a) acrescentar `2` a `spring.mvc.apiversion.supported`; (b) o que **não** mudou na v2 passa de `version = "1"` para a *baseline* `"1+"` (senão uma chamada `API-Version: 2` àquela rota cairia em 400); (c) o que mudou ganha um novo método com `version = "2"`; (d) manter os testes de compatibilidade da v1; (e) a política de descontinuação (`Deprecation`/`Sunset`, `StandardApiVersionDeprecationHandler` do Spring) é decisão da época — **não** implementada agora, sem v2.

### 2. Correlação ponta a ponta
- **Entrada** (`CorrelationIdFilter`, `interfaces`): lê `X-Correlation-ID`; se válido (`[A-Za-z0-9._:-]{1,64}`, política única em `application.shared.CorrelationId`) é reaproveitado; ausente **ou inválido** → gera UUID (a requisição **não** é rejeitada). O valor volta no mesmo cabeçalho da resposta (definido antes da cadeia: vale também em erros e em rota inexistente) e fica no **MDC** (`correlationId`), removido no `finally`.
- **Erros**: todo `ProblemDetail` leva `correlationId` (inclusive os gerados pelo Spring, por `handleExceptionInternal`).
- **Outbox**: `outbox_events.correlation_id varchar(64)` **nulo** (migration `V6`, nova; nenhuma anterior foi alterada). **Justificativa**: o relay publica depois, em outra thread; sem persistir, a correlação se perderia. Preenchido a partir do MDC no momento em que o caso de uso grava o evento (mesma transação).
- **Kafka**: header `correlation-id` na mensagem (também no DLT, que preserva os headers originais). O **envelope e o `schemaVersion` do evento não mudam**: correlação é metadado de transporte, não dado do evento. `correlationId` ≠ `eventId` (o `eventId` identifica um evento e é a chave da idempotência).
- **Consumo**: o listener Kafka, o retry/DLT logger e o listener em processo abrem um `CorrelationScope` (MDC com restauração do valor anterior) por mensagem; o relay faz o mesmo por linha. Mensagem sem header (anterior à 4.6) → sem correlação; **nunca** herda a de outro trabalho.
- Por que `CorrelationId` fica em `application.shared`: `interfaces` e `infrastructure` não se conhecem (ArchUnit) e ambos dependem de `application`; é Java puro (sem logger), então a regra de validade é única.

### 3. Saúde (Actuator)
| Endpoint | Conteúdo | Falha → |
|---|---|---|
| `/actuator/health/liveness` | `livenessState` apenas | só o próprio processo; **nunca** banco ou Kafka |
| `/actuator/health/readiness` | `readinessState` + `db` | 503: sai do balanceador |
| `/actuator/health` | tudo, inclusive `kafka` (perfil `kafka`) | 503 se qualquer componente cair (diagnóstico) |

- **Kafka fica de fora da readiness por desenho**: com o Outbox, `POST` continua gravando com o broker fora; derrubar a prontidão por isso só reduziria a disponibilidade (ADR-0006). O broker aparece no agregado como diagnóstico. O Spring Boot não traz indicador de Kafka: `KafkaHealthIndicator` (módulo `infrastructure.messaging`, `AdminClient.describeCluster` com timeout de 2 s, expõe só a contagem de brokers e o *nome* da classe da exceção).
- Exposição: `health` e `info`; `show-components: always`, `show-details: never` (sem autenticação — ADR-0009 item 7). **Não** se habilitam `metrics`/`prometheus` nesta fatia (ver ADR-0014: métricas continuam planejadas, fora do escopo da 4.6). Em produção, considerar `management.server.port` separado e autenticação.
- `docker-compose.yml` usa a **readiness** como healthcheck (o que `--wait` precisa); o `HEALTHCHECK` do `Dockerfile` usa a **liveness**.

### 4. Logs
- **Formato**: JSON no perfil `docker` (suporte nativo do Spring Boot, `logging.structured.format.console=ecs`; campos `@timestamp`, `log.level`, `log.logger`, `service.name`, `service.environment` — `APP_ENVIRONMENT` — e o MDC, com `correlationId`). Texto nos demais, com `[correlationId]` no padrão. Em outro ambiente: `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`.
- **Casos de uso** (`UseCaseLoggingInterceptor`, mesmo mecanismo de marcadores da ADR-0015, por fora da transação): `usecase.completed` (INFO para comandos, DEBUG para consultas), `usecase.rejected` (INFO, só a classe do erro de aplicação), `usecase.started` (DEBUG). Falha inesperada **não** é logada aqui (o advice REST e o retry do consumidor já a registram com a pilha: evita duplicidade). Nunca o comando, a resposta nem a mensagem da exceção.
- **Mensageria**: `outbox.relay.published` (INFO), `kafka.publish.acked` (DEBUG), `event.recorded`/`event.duplicate_ignored` e os logs de retry/DLT (já existentes) agora com correlação.
- Nenhum PII: só identificadores (RN-11), provado por teste (`CorrelationFlowIT`).

### 5. OpenAPI
Anotações `io.swagger.v3.oas.annotations` em controllers e DTOs de `interfaces` (dependência só de anotações, `swagger-annotations` 3.0.0 — a mesma versão que o springdoc 3.2.1 resolve); itens transversais em `OpenApiConfiguration` (`app`), para não se repetirem por operação: tags e descrição, o cabeçalho `X-Correlation-ID` (requisição e resposta), a descrição da política do `API-Version` (o próprio springdoc 3.2.1 já documenta o cabeçalho, com os valores mapeados e o padrão) e a resposta 500. `ProblemResponse` existe só para documentar o erro; o teste `ApiErrorContractIT` garante que nada emitido fica fora dele. O contrato é verificado por **estrutura** (`OpenApiContractIT`: endpoints, respostas, esquemas × DTOs reais por reflexão, exemplos válidos). O **snapshot** `docs/api/openapi.json` prometido na ADR-0009 (item 6) foi **gerado em 2026-12-10** a partir de `/v3/api-docs` com a aplicação rodando no perfil `local` (procedimento e resultado em [observability §7](../architecture/observability.md#7-gerando-o-snapshot-docsapiopenapijson)); o teste de contrato **por diff** contra esse snapshot ainda não existe.

## Alternativas consideradas
- **Correlação no envelope do evento**: mudaria o contrato publicado (`schemaVersion`) e misturaria metadado com dado; descartada (header Kafka basta).
- **Micrometer Tracing / OpenTelemetry**: traria `traceId`/`spanId` e propagação padronizada, mas é dependência e infraestrutura além do escopo; extensão futura (nova ADR). O `correlationId` não impede a adoção.
- **Manter o parser semântico** com testes: aceitaria `1.0`/`v1`; preferiu-se o contrato estrito.
- **Kafka na readiness**: descartado (acima).
- **Segunda porta de gerenciamento**: recomendável em produção, mas muda o compose, o healthcheck e o smoke; fica como recomendação.
- **Logs JSON em todos os perfis**: pioraria `make local` e os ITs; o perfil `docker`/variável de ambiente cobre a produção.

## Consequências
- (+) Cliente, log, outbox e consumidor se encontram por um identificador; liveness/readiness com semântica correta; contrato HTTP documentado e testado.
- (−) 400 para formatos de versão antes tolerados; uma coluna nova no outbox (nula); o `AdminClient` do health mantém uma conexão ao broker; sem tracing distribuído; snapshot OpenAPI pendente.

## Como é protegida (salvaguarda) e skills relacionadas
`MajorApiVersionParserTest`, `ApiVersioningIT` (inclui "toda rota tem versão suportada"), `CorrelationIdTest`, `CorrelationScopeTest`, `CorrelationIdApiIT`, `CorrelationFlowIT` (HTTP → outbox → Kafka → consumidor + ausência de PII), `EmployeeEventsConsumerIT` e `OutboxRelayIT` (isolamento do MDC), `HealthEndpointsIT`, `HealthProbeSemanticsIT`, `KafkaHealthIT`, `KafkaHealthIndicatorTest`, `StructuredLoggingIT`, `UseCaseLoggingInterceptorTest`, `OpenApiContractIT`, `ApiErrorContractIT`, `UnexpectedErrorIT`. ArchUnit inalterado. Skills: `api-contract`, `event-driven-outbox`, `secure-data-handling` — **ainda não atualizadas** para a 4.6 (ciclo da `agent-kit-maintenance` pendente).
