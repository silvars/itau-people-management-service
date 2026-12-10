# ADR-0009 — Contrato REST, erros e versionamento

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RF-01…RF-06, RNF-10

## Contexto
O desafio lista endpoints **sem prefixo de versão** (`GET /employees`, …) e, ao mesmo tempo, valoriza "versionamento de API com URI ou headers". `DELETE /employees/{id}` coexiste com o requisito de "inativar" colaborador e com histórico. O desafio não pede autenticação.

## Decisão
1. **Versionamento nativo do Spring Framework 7 por cabeçalho `API-Version`, versão padrão `1`.** Os caminhos literais do desafio (`/employees`, `/departments`, `/positions`) são mantidos; sem cabeçalho = v1; `API-Version: 1` explícito é aceito; versão não suportada → 400 `application/problem+json`. **Validado no spike**: `spring.mvc.apiversion.use.header=API-Version`, `.default=1`, `.supported=1`, `@XxxMapping(version = "1")`; springdoc 3.2.1 compatível. Uma v2 futura convive sem quebrar v1.
   - **Atualização da fatia 4.6** ([ADR-0019](0019-api-governance-and-operational-observability.md)): o formato aceito em `API-Version` passou a ser **somente o inteiro maior** (`1`, `2`, …); `v1`, `01`, `-1`, `1.0` e vazio resultam em 400 `UNSUPPORTED_API_VERSION` (antes o parser padrão os aceitava como v1). Procedimento para uma v2 na ADR-0019.
   - **Versão não suportada** (resolvido, validado no spike): **HTTP 400**, `type` = `…/problems/unsupported-api-version`, `code` = `UNSUPPORTED_API_VERSION`, e a extensão `supportedVersions` (lista vinda da configuração). Vale para `InvalidApiVersionException` (inclui `NotAcceptableApiVersionException`, subclasse) e `MissingApiVersionException` (não ocorre enquanto houver `default`). O `detail` **não ecoa** o valor enviado. Por que 400 e não 406: é o status que o próprio Spring usa para versão inválida; 406 é reservado à negociação de `Accept`.
   - **Achado do spike**: **não** habilitar `spring.mvc.problemdetails.enabled`; o `@ControllerAdvice` do Boot compete com o do projeto e, no teste, **venceu** (resposta sem `code`). O projeto usa **um único** `@RestControllerAdvice` que estende `ResponseEntityExceptionHandler`, com handler explícito para esse tipo de exceção (mais específico que o genérico da classe-base).
2. **`DELETE /employees/{id}` = inativação lógica** (204, idempotente se já inativo; **404** se o colaborador não existe — o desafio não exige o contrário). Nunca remove fisicamente (histórico/auditoria).
3. **Erros em RFC 9457** (`application/problem+json`) com `code` estável; `detail` não ecoa PII. **Catálogo completo de códigos e status em [spec §8.3](../spec.md)** (fonte única; skill `api-contract` aponta para ele).
   **Formato do campo `type` (resolvido)**: RFC 9457 §3.1.1 define `type` como o **identificador primário** do tipo de problema; recomenda URI **absoluta**, admite URI **não resolvível** e "encoraja" (não exige) resolvível. Decisão: `type = <base>/<slug>`, em que `<base>` = propriedade `people.api.problem-type-base-uri` (padrão `https://people-management.example/problems/`) e `<slug>` = o `code` em minúsculas com `-` (`EMPLOYEE_EMAIL_ALREADY_REGISTERED` → `employee-email-already-registered`). Regras: (i) o **slug é contrato** e nunca muda; (ii) padrão **não resolvível por desenho** (domínio reservado `.example`, sem dependência de hospedagem; a documentação humana de cada tipo fica em `docs/api/problems.md`, criado na Fase 4, e uma implantação real aponta a base para onde publicar); (iii) `title` fixo por tipo (português, não localizado); (iv) `instance` = caminho da requisição; (v) toda resposta de erro (inclusive as geradas pelo Spring) passa pelo mesmo *advice*, portanto nunca sai `about:blank`; (vi) extensões do projeto: `code` e, quando houver, `errors[]`, `supportedVersions`.
4. Regra de status: **404** = o recurso do *caminho* não existe; **422** = uma *referência dentro do corpo* não existe (departamento/cargo); **409** = conflito de unicidade; **400** = requisição inválida (corpo, parâmetro, versão).
5. Paginação por `page`/`size` (máx. 100), ordenação estável.
6. **OpenAPI** por springdoc; `docs/api/openapi.json` versionado e comparado em teste. *(Fatia 4.6: a documentação por operação, o teste de contrato **estrutural** e o snapshot `docs/api/openapi.json` existem — ver [observability §7](../architecture/observability.md#7-gerando-o-snapshot-docsapiopenapijson). O teste de contrato por diff contra o snapshot ainda não existe.)*
7. **Autenticação/autorização fora do escopo** — risco registrado; extensão natural: Spring Security + OIDC (nova ADR).

## Alternativas consideradas
- Só `/api/v1/...` ou alias duplo (`/employees` e `/api/v1/employees`): divergência/duplicação em relação aos caminhos literais do desafio (que prevalece). **Descartados** por decisão do autor (D-03).
- Versionamento por *media type*: menos descobrível no Swagger.
- `DELETE` físico: contradiz o requisito de inativar e o histórico.

## Consequências
- (+) Conformidade literal + diferencial atendido sem hacks.
- (−) Cabeçalho é menos visível que URI; documentado no Swagger/README.

## Proteção e skills
Teste de contrato OpenAPI (diff falha o build); testes de erro por endpoint. Skill: `api-contract`.
