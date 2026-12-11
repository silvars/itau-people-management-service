# Skill `api-contract` — documentação de projeto

> Skill: [`.claude/skills/api-contract/SKILL.md`](../../.claude/skills/api-contract/SKILL.md) · versão **1 (escopo reduzido)** · estado: **implementada na branch `feat/phase-3-4-agent-skills` (não mergeada, não revisada pelo autor)**. Fundamentação aprovada em 2026-12-09 com escopo reduzido ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824), decisão 4). Índice: [README](README.md).

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência | O que prova | O que **não** prova |
|---|---|---|---|
| **R** | [ADR-0009](../adr/0009-rest-api-contract-and-versioning.md), [ADR-0017](../adr/0017-error-translation-by-layer.md) (`Proposta`) | Versionamento por cabeçalho, RFC 9457 com `code` estável, `interfaces` só fala com `application` | — |
| **P** | F6 ([baseline-findings](../ai-sessions/baseline-findings.md)): respostas de erro sem `instance`, desvio spec × código, achado por `curl` | Contrato de erro precisa de asserção | Foi 1 campo de 1 endpoint |
| **P** | O-4 ([AI_USAGE §4](../../AI_USAGE.md)): o advice do Boot venceu o advice próprio (achado do spike) | Um único advice; não habilitar `spring.mvc.problemdetails.enabled` | — |

## Escopo reduzido (decisão do autor, 2026-12-09)
**Dentro:** o contrato que existe hoje — `POST /departments`, `API-Version`, `ProblemCode`, único `@RestControllerAdvice`, DTOs sem Bean Validation.
**Fora, registrado como futuro (Fase 4, salvaguarda S11):** paginação, `docs/api/openapi.json` versionado e teste de contrato com diff. **Nenhum deles existe**; a skill e este documento não os apontam como existentes nem como comando de verificação.

> Nota de precisão: há `OpenApiConfiguration` (springdoc) em `config` (módulo `app`) e o `LocalModeSmokeTest` verifica que o documento é **servido** no perfil `local`. Isso **não** é teste de contrato nem snapshot versionado, e por isso não é usado como verificação desta skill.

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** `api-contract`: manter o contrato HTTP atual (controller, DTO, versionamento, erros RFC 9457).
2. **Problema.** DTO = entidade; erros ad hoc; advice concorrente; PII em erro; `instance` ausente.
3. **Por que existe.** O contrato de erro precisa de um único ponto e de asserção de teste (F6, O-4).
4. **Por que este recorte.** Controller, DTO, `ProblemCode` e advice mudam juntos e só tocam `interfaces`.
5. **Por que não combinada/dividida.** Não decide regra de negócio nem persistência; OpenAPI/paginação ficam **de fora da v1** porque não existem, e entram quando a Fase 4 os criar (a skill será estendida então, nunca antes).
6. **Entradas.** Requisito, `ErrorCode` e `ProblemCode` existentes, `docs/spec.md §8.3`.
7. **Procedimento.** Escolher status pela regra da ADR-0009 (item 4); criar/estender comando e view (`application`); DTO `record`; mapear `ErrorCode` → `ProblemCode`; escrever a asserção no IT (`status`, `code`, `type`, `instance`).
8. **Restrições.** Sem import de `domain`; sem Bean Validation; sem `problemdetails.enabled`; sem eco de dado da requisição; sem segundo advice.
9. **Artefatos.** Controller, DTOs, `ProblemCode`, handler no advice, ITs.
10. **Critérios de qualidade.** ITs e `ProblemCodeTest` verdes; ArchUnit verde; resposta de erro com `type`, `code`, `instance`.
11. **Como verificar.** "Validação da v1" e `SKILL.md`.
12. **Relação com outras skills.** `application-use-cases`, `secure-data-handling`, `architecture-boundaries`, `testing-and-verification`.
13. **ADRs e padrões.** ADR-0009, ADR-0017; spec §8.3 (catálogo completo, fonte única).
14. **Evolução.** Fase 4: novos endpoints, paginação, OpenAPI versionado e teste de contrato ⇒ estender a skill com o comando real **depois** de existir; nova versão de API ⇒ ADR.

## Cobertura do §0.6
(1) abertura; (2) "Escopo desta v1" e "Quando aplicar"; (3) "Relação com outras skills"; (4) "Regras e exemplos reais" (arquivos reais); (5) "Como validar"; (6) "Evoluir e manter".

## Validação da v1 (executada em 2026-12-09, Java 21.0.13.1, Copilot; logs em `files/` da sessão, **não versionados**)
| Verificação | Comando | Resultado |
|---|---|---|
| Contrato HTTP em PostgreSQL real | `./mvnw -B -pl app -am test` | BUILD SUCCESS; `DepartmentApiIT` 11, `UnexpectedErrorIT` 2, `ProblemCodeTest` 3 |
| `instance` asserido | busca em `app/src/test/.../integration/` | `$.instance` em `DepartmentApiIT` (`/departments`, `/does-not-exist`) e `UnexpectedErrorIT` |
| **Violação controlada** (regra 6: todo `ErrorCode` precisa de `ProblemCode`) | adicionado `TMP_UNMAPPED_CODE` a `ErrorCode`; `./mvnw -B -pl interfaces -am test -Dtest=ProblemCodeTest -Dsurefire.failIfNoSpecifiedTests=false` | **falhou**: `everyApplicationErrorCodeHasAnHttpProblem` com `IllegalArgumentException: No enum constant …ProblemCode.TMP_UNMAPPED_CODE` (erro de execução, não mensagem de asserção); arquivo **restaurado idêntico**; mesmo comando voltou a verde (3 testes); sem resíduo no `git status` |

**Limites:** não há snapshot do contrato nem teste de contrato; a skill cobre **um** endpoint; as regras 404/422 da ADR-0009 só estão descritas, não exercidas (só há 404 de rota inexistente e 405); a validação não prova que um agente usando a skill desenha melhor a API; a skill **não foi usada** na construção do repositório.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação com **escopo reduzido** ao contrato existente (decisão do autor); OpenAPI/paginação/teste de contrato registrados como futuro | R: ADR-0009/0017; P: F6, O-4. Sem versão anterior; sem "falha da v1" registrada |
| 1 (rev.) | 2026-12-09 | Bloco "Como validar": removida a expansão incorreta de `PATH` (fica só `export JAVA_HOME=…`) | Auditoria independente (2026-12-09): `export JAVA_HOME=… PATH="$JAVA_HOME/bin:$PATH"` na mesma instrução expande `$JAVA_HOME` **antes** de atribuí-lo (verificado: `PATH` ficou começando por `/bin`); o Maven só precisa de `JAVA_HOME` |
| 2 | 2026-12-10 | Reescrita pelo ciclo `agent-kit-maintenance`: a skill estava **defasada** em relação ao código (citava "existe um endpoint", "OpenAPI versionado não existe") depois das fatias 4.1–4.6 terem adicionado `POST /positions`, `POST/GET/DELETE /employees`, `GET /employees/search`, versionamento estrito (`MajorApiVersionParser`/ADR-0019), correlação (`X-Correlation-ID`), `ProblemResponse`/`ProblemExamples` e `OpenApiConfiguration` por operação. Escopo passou de "v1 reduzida, 1 endpoint" para o contrato real de 6 endpoints; snapshot `docs/api/openapi.json` segue **pendente** (exige executar a app, decisão do autor) | Decisão do autor (fatia 4.6, item "Próximos passos" nº 3: "Atualizar as skills pelo ciclo da agent-kit-maintenance"), aplicada após o autor confirmar validação manual de `./mvnw verify` e smoke da fatia 4.6 em 2026-12-10. Achados: código real em `interfaces/src/main/java/br/com/itau/people/interfaces/rest/{employee,organization,shared}/`, `app/.../config/OpenApiConfiguration.java` |
| 3 | 2026-12-10 | Regra 11 (406 `NOT_ACCEPTABLE` e 413 `PAYLOAD_TOO_LARGE` pelo mesmo advice) e comando de validação com `MvcErrorMappingIT`/`RequestBodyLimitIT` | Revisão A-03 da Fase 5.6 ([skills-review](../evidence/phase-5-6/skills-review.md)): a v2 (4.6) não cobria o que a ADR-0020 §5–6 (etapa 5.2) acrescentou — `ProblemCode.java` (`NOT_ACCEPTABLE`, `PAYLOAD_TOO_LARGE`), `RequestBodySizeLimitInterceptor.java`, `MvcErrorMappingIT.java`, `RequestBodyLimitIT.java`. Falha = **defasagem** |
