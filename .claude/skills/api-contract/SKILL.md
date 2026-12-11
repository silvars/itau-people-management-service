---
name: api-contract
description: Mantém o contrato HTTP do People Management Service (módulo `interfaces`) — departamentos, cargos e colaboradores (criar, listar, buscar, inativar), versionamento estrito pelo cabeçalho `API-Version` (`ApiVersions`/`MajorApiVersionParser`), correlação (`X-Correlation-ID`), erros RFC 9457 com `ProblemCode`/`ProblemResponse`, DTOs sem Bean Validation, OpenAPI por operação e o único `@RestControllerAdvice`. Use ao criar ou mudar um controller, DTO, código de erro, status HTTP, anotação OpenAPI, ou ao mapear um novo `ErrorCode` da aplicação. Não cobre regra de negócio, persistência nem o fluxo de eventos (Outbox/Kafka).
metadata:
  version: "3"
  owner: engineering
---

# api-contract — contrato HTTP, versionamento e erros

Problema: DTO igual à entidade, erro ad hoc, advice concorrente, eco de dado da requisição em erro, quebra silenciosa de contrato, parser de versão leniente demais, OpenAPI desatualizado em relação ao DTO real. Decisões: ADR-0009 (contrato/versão/erros), ADR-0017 (quem traduz o quê) e ADR-0019 (versionamento estrito, correlação, OpenAPI), todas `Proposta` — cite, não trate como aceitas. O **catálogo completo** de códigos e status é `docs/spec.md §8.3` (fonte única); aqui só o que está implementado.

## Escopo
**Dentro:** `POST /departments`, `POST /positions`, `POST /employees`, `GET /employees`, `GET /employees/search`, `DELETE /employees/{id}` (`interfaces/src/main/java/br/com/itau/people/interfaces/rest/{organization,employee}/`); `API-Version`/`X-Correlation-ID`; `ProblemCode`/`ProblemResponse`; `ApiExceptionHandler`; `OpenApiConfiguration` (`app/.../config`).
**Fora:** teste de contrato que compara `docs/api/openapi.json` por diff a cada execução (o arquivo existe — gerado em 2026-12-10, ver [observability §7](../../../docs/architecture/observability.md#7-gerando-o-snapshot-docsapiopenapijson) — mas nada o reconfere automaticamente ainda) e paginação por cursor (hoje é offset, `PageResponse`, suficiente para o volume atual).

## Quando aplicar
Novo/alterado controller, DTO, status, `code` de erro, anotação `@Operation`/`@ApiResponse`; novo `ErrorCode` vindo de `application`; mudança na política de versionamento ou de correlação.

**Não aplique** para: decidir regra de negócio (`domain-modeling`), orquestração (`application-use-cases`), SQL (`persistence-and-migrations`), contrato do evento publicado no Kafka (`event-driven-outbox`).

## Regras e exemplos reais (`interfaces/src/main/java/br/com/itau/people/interfaces/rest/`)
1. **`interfaces` só conhece `application`**: todo controller monta um `*Command`/`*Query` e devolve um `*Response.from(*View)`. Sem import de `domain` (`interfacesDoNotDependOnDomain`).
2. **DTO ≠ entidade ≠ view**: `record`s package-private. **Sem Bean Validation**: a regra do campo vive uma única vez no domínio; erro de forma (`MALFORMED_REQUEST`) e de regra (`VALIDATION_ERROR`) saem por caminhos diferentes, por decisão registrada (baseline-findings D.R).
3. **Versionamento estrito** (ADR-0019): `MajorApiVersionParser` (registrado por `ApiVersioningConfiguration`) só aceita o inteiro maior, sem sinal, sem zero à esquerda, sem prefixo (`1`, `2`, …) — o parser semântico padrão do Spring é leniente demais (aceitava `v1`, `01`, `-1`, `1.0` como versão `1`). Toda rota de negócio declara `version = ApiVersions.V1`: uma rota sem versão responderia a qualquer uma, e `ApiVersioningIT` reprova esse caso. Header ausente → versão padrão (`spring.mvc.apiversion.default`); formato inválido ou versão não suportada → **400** `UNSUPPORTED_API_VERSION` com `supportedVersions`, **sem ecoar** o valor enviado (cobre `InvalidApiVersionException` e `MissingApiVersionException`, a segunda é subclasse da primeira).
4. **Correlação de ponta a ponta** (ADR-0019): `CorrelationIdFilter` (`@Order(HIGHEST_PRECEDENCE)`) aproveita um `X-Correlation-ID` válido ou gera um UUID, publica no MDC durante toda a requisição (sempre limpo no `finally` — threads do servidor são reaproveitadas) e devolve o mesmo valor no cabeçalho da resposta, inclusive em erro. `CorrelationId` (`application.shared`) decide validade (até 64 caracteres, `[A-Za-z0-9._:-]`); `CorrelationId.MDC_KEY` é a chave do MDC. Não é o `eventId` do envelope de evento — responsabilidades diferentes (ver `event-driven-outbox`).
5. **Erro = RFC 9457** (`application/problem+json`) com `type` (`<people.api.problem-type-base-uri>/<slug>`), `title`, `detail`, `status`, `instance` (caminho **sem** query string), `code` estável e **`correlationId`** (do MDC, quando presente). `ProblemResponse` (`@Schema`) é a forma documentada no OpenAPI; `ApiErrorContractIT` garante que nenhum campo emitido pelo `ProblemDetail` real fica fora desse esquema. `ProblemCode` define status/título/detalhe; o `slug` é imutável (F6: `instance` já faltou uma vez).
6. **Um único advice**: `ApiExceptionHandler extends ResponseEntityExceptionHandler`. **Não** habilite `spring.mvc.problemdetails.enabled` (o advice do Boot compete e venceu no spike — O-4/ADR-0009).
7. **Quem decide o quê**: `ConflictException(ErrorCode)` → `ProblemCode.valueOf(code.name())`; `NotFoundException` → 404; `ReferenceNotFoundException` → 422; `InvalidRequestException` → `VALIDATION_ERROR` + `errors[]` por campo; exceção desconhecida → **500 genérico** (`INTERNAL_ERROR`), detalhe só no log (`UnexpectedErrorIT` prova que a resposta não vaza stack trace/SQL/mensagem interna). Todo `ErrorCode` novo precisa de `ProblemCode` de mesmo nome (`ProblemCodeTest`). `ProblemCode` é a única fonte de status.
8. **Sem PII em erro**: `detail` fixo, sem eco de campo, valor ou query.
9. **Regra de status** (ADR-0009, item 4): 404 recurso do caminho inexistente; 422 referência no corpo inexistente; 409 conflito de unicidade; 400 requisição inválida.
10. **OpenAPI por camadas**: o que é específico de uma operação (resumo, parâmetros, respostas, `@ExampleObject` com `ProblemExamples.*`) vive nas anotações do controller/DTO; o que é transversal (cabeçalhos `API-Version`/`X-Correlation-ID` em toda operação, a resposta 500 quando a operação não a declara, tags) vive em `OpenApiConfiguration` (`app/.../config`, um `GlobalOperationCustomizer`) — **não repita** o cabeçalho transversal em cada controller.
11. **406 e 413 saem pelo mesmo caminho dos demais erros** (ADR-0020 §5–6, `Proposta`): `ApiExceptionHandler` sobrescreve `handleHttpMediaTypeNotAcceptable` → `ProblemCode.NOT_ACCEPTABLE`; `RequestBodySizeLimitInterceptor` rejeita `Content-Length` > 1 MiB com `PayloadTooLargeException` → `ProblemCode.PAYLOAD_TOO_LARGE`. Prova: `MvcErrorMappingIT`, `RequestBodyLimitIT`. Limite conhecido: `Content-Length` falso e `chunked` não são barrados.

## Como validar
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -pl app -am test -Dtest='*RulesTest,ApiVersioningIT,ApiErrorContractIT,OpenApiContractIT,CorrelationIdApiIT,UnexpectedErrorIT,MvcErrorMappingIT,RequestBodyLimitIT' -Dsurefire.failIfNoSpecifiedTests=false
```
Um erro novo deve ganhar asserção de `status`, `code`, `type`, `instance` e `correlationId` no IT. Verde **não prova** compatibilidade futura entre versões: `docs/api/openapi.json` existe como snapshot, mas nenhum teste o compara por diff a cada execução.

## Relação com outras skills
`application-use-cases` (de onde vêm `ErrorCode`, comando e view), `event-driven-outbox` (propagação do `correlationId` da requisição para o envelope do evento; `correlationId` ≠ `eventId`), `secure-data-handling` (PII em erro), `architecture-boundaries` (`interfaces` sem `domain`), `testing-and-verification`.

## Evoluir e manter
Introduzir a versão `2` de uma rota: **manter** a `1` respondendo como hoje, adicionar `version = ApiVersions.V2` à nova rota/handler e um `@ExampleObject` próprio se o corpo mudar — nunca remover a `1` sem uma janela de depreciação decidida pelo autor e uma ADR. O snapshot `docs/api/openapi.json` existe (regenere-o — procedimento em `observability.md §7` — sempre que o contrato mudar); o teste que o compara por diff a cada execução é o próximo item pendente. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/api-contract.md`.
