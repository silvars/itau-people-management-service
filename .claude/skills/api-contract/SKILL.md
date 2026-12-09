---
name: api-contract
description: Mantém o contrato HTTP que existe hoje no People Management Service (módulo `interfaces`) — `POST /departments`, versionamento pelo cabeçalho `API-Version`, erros RFC 9457 com `ProblemCode`, DTOs sem Bean Validation e o único `@RestControllerAdvice`. Use ao criar ou mudar um controller, DTO, código de erro ou status HTTP, ou ao mapear um novo `ErrorCode` da aplicação. Escopo v1 reduzido ao contrato atual; não cobre regra de negócio, persistência, paginação, OpenAPI versionado nem teste de contrato (ainda inexistentes).
metadata:
  version: "1"
  owner: engineering
---

# api-contract — contrato HTTP atual (v1 reduzida)

Problema: DTO igual à entidade, erro ad hoc, advice concorrente, eco de dado da requisição em erro, quebra silenciosa de contrato. Decisões: ADR-0009 (contrato/versão/erros) e ADR-0017 (quem traduz o quê), ambas `Proposta` — cite, não trate como aceitas. O **catálogo completo** de códigos e status é `docs/spec.md §8.3` (fonte única); aqui só o que está implementado. Existe **um** endpoint.

## Escopo desta v1
**Dentro:** `POST /departments` (`DepartmentController`), `API-Version`, `ProblemCode`, `ApiExceptionHandler`, DTOs.
**Fora (futuro, Fase 4):** paginação, `docs/api/openapi.json` versionado, teste de contrato com diff — **não existem**; não os cite como existentes nem aponte comando para eles.

## Quando aplicar
- Novo/alterado controller, DTO, status, `code` de erro; novo `ErrorCode` vindo de `application`.

**Não aplique** para: decidir regra de negócio (`domain-modeling`), orquestração (`application-use-cases`), SQL (`persistence-and-migrations`).

## Regras e exemplos reais (`interfaces/src/main/java/br/com/itau/people/interfaces/rest/`)
1. **`interfaces` só conhece `application`**: o controller monta `CreateDepartmentCommand` e devolve `DepartmentResponse.from(DepartmentView)`. Sem import de `domain` (`interfacesDoNotDependOnDomain`).
2. **DTO ≠ entidade ≠ view**: `CreateDepartmentRequest`/`DepartmentResponse` são `record`s package-private. **Sem Bean Validation**: a regra do campo vive uma única vez no domínio; erro de forma (`MALFORMED_REQUEST`) e de regra (`VALIDATION_ERROR`) saem por caminhos diferentes, por decisão registrada (baseline-findings D.R).
3. **Versionamento**: `@PostMapping(path = "/departments", version = "1")`; cabeçalho `API-Version`, padrão `1` (`application.yml`, `spring.mvc.apiversion`). Versão não suportada → **400** `UNSUPPORTED_API_VERSION` com `supportedVersions`, **sem ecoar** o valor enviado.
4. **Erro = RFC 9457** (`application/problem+json`) com `type` (`<people.api.problem-type-base-uri>/<slug>`), `title`, `detail`, `status`, `instance` (caminho **sem** query string), e `code` estável. `ProblemCode` define status/título/detalhe; o `slug` é imutável (F6: `instance` já faltou uma vez).
5. **Um único advice**: `ApiExceptionHandler extends ResponseEntityExceptionHandler`. **Não** habilite `spring.mvc.problemdetails.enabled` (o advice do Boot compete e venceu no spike — O-4/ADR-0009).
6. **Quem decide o quê**: `ConflictException(ErrorCode)` → `ProblemCode.valueOf(code.name())`; `InvalidRequestException` → `VALIDATION_ERROR` + `errors[]` por campo; exceção desconhecida → **500 genérico** (`INTERNAL_ERROR`), detalhe só no log. Todo `ErrorCode` novo precisa de `ProblemCode` de mesmo nome (`ProblemCodeTest`). `ProblemCode` é a única fonte de status.
7. **Sem PII em erro**: `detail` fixo, sem eco de campo, valor ou query.
8. **Regra de status** (ADR-0009, item 4): 404 recurso do caminho inexistente; 422 referência no corpo inexistente; 409 conflito de unicidade; 400 requisição inválida.

## Como validar
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem" PATH="$JAVA_HOME/bin:$PATH"
./mvnw -pl app -am test    # DepartmentApiIT, UnexpectedErrorIT (PostgreSQL real, Docker) + ProblemCodeTest
```
Um erro novo deve ganhar asserção de `status`, `code`, `type` e `instance` no IT. Verde **não prova** compatibilidade futura: não há snapshot do contrato.

## Relação com outras skills
`application-use-cases` (de onde vêm `ErrorCode`, comando e view), `secure-data-handling` (PII em erro), `architecture-boundaries` (`interfaces` sem `domain`), `testing-and-verification`.

## Evoluir e manter
Quando a Fase 4 introduzir novos endpoints, paginação, OpenAPI versionado e teste de contrato (S11), **estenda** esta skill com o comando real, depois de ele existir. Nova versão de API ⇒ ADR. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/api-contract.md`.
