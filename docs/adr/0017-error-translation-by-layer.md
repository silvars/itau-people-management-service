# ADR-0017 — Responsabilidade por camada na tradução de erros

- Status: Proposta (decisão do autor em 2026-12-08, na revisão do baseline `Department`; aguarda aceite formal como as demais ADRs)
- Data: 2026-12-08
- Requisitos: RN-06, RN-11, RN-12, RNF-02
- Resolve: questão de design "tradução de erros de domínio até a API" ([baseline-findings §D.1](../ai-sessions/baseline-findings.md))
- Relacionadas: [ADR-0002](0002-hexagonal-ddd-modular-monolith.md), [ADR-0009](0009-rest-api-contract-and-versioning.md), [ADR-0015](0015-transaction-boundary-without-spring-in-application.md)

## Contexto

`interfaces` não pode depender de `domain` (ADR-0002/0003), mas as regras de negócio violadas nascem no domínio. No baseline, o caso de uso lançava diretamente exceções de conflito próprias da aplicação (a verificação de unicidade estava no caso de uso) e capturava `DomainValidationException` para relançar um erro de aplicação. O padrão funcionava para um caso de uso, mas misturava quem **identifica** a regra violada com quem a **traduz**, e se repetiria em cada caso de uso.

## Decisão

Responsabilidade por camada:

| Camada | Responsabilidade | Não faz |
|---|---|---|
| **Domain** | **Identifica e lança** exceções de negócio (`DomainException` e subtipos), inclusive regras de unicidade, por meio de agregados, VOs e **serviços de domínio** | Não conhece HTTP, Spring, códigos de status nem formato de resposta |
| **Application** | **Traduz** exceções de domínio para **erros estáveis da aplicação** (`ApplicationException`: `InvalidRequestException`, `ConflictException` + `ErrorCode` estável) | Não decide status HTTP; não expõe tipos de domínio |
| **Interfaces (REST)** | **Converte** erros da aplicação em respostas HTTP e Problem Details RFC 9457 (`ProblemCode`: status, `title`, `detail`, `type`, `code`) | **Não depende de `domain`** (nenhum import) |
| *(qualquer)* | **Erro inesperado** → HTTP **500** genérico (`INTERNAL_ERROR`), sem detalhes internos; o detalhe vai só para o log do servidor | Nunca devolve mensagem, classe ou *stack trace* da exceção |

Regras:

1. **Unicidade é regra de domínio.** Um serviço de domínio (`DepartmentRegistrationService`; futuramente `EmployeeHiringService`, spec §4.3) verifica a unicidade e lança `DepartmentNameAlreadyRegisteredException` / `CostCenterAlreadyRegisteredException`. O adaptador de persistência lança **as mesmas** exceções quando o banco detecta a violação (corrida entre requisições, ADR-0015 L6).
2. **A tradução fica em `application`**, em um tradutor por módulo (`OrganizationErrors.translate`), usado pelos casos de uso. Uma exceção de domínio **sem mapeamento é devolvida como está**: a interface a trata como erro inesperado (500), nunca como resposta de negócio.
3. **`ErrorCode` é o contrato estável** entre `application` e `interfaces`; todo `ErrorCode` precisa de um `ProblemCode` correspondente (teste `ProblemCodeTest`).
4. Todas as exceções de domínio e de aplicação são **não verificadas** (rollback, ADR-0015 §4).
5. A validação de campos continua **só no domínio** (sem Bean Validation nos DTOs); `DomainValidationException` vira `InvalidRequestException` com um erro por campo.

## Exemplo concreto: departamento com nome duplicado → HTTP 409

`POST /departments` com `{"name":"recursos humanos","costCenterCode":"ZZ9999"}`, existindo "Recursos Humanos":

| # | Camada | O que acontece |
|---|---|---|
| 1 | Interfaces | `DepartmentController` monta `CreateDepartmentCommand` e chama `CreateDepartment.execute` |
| 2 | Application | O caso de uso cria os VOs e o agregado e chama `registration.ensureCanRegister(department)` |
| 3 | **Domain** | `DepartmentRegistrationService` vê `existsByName` = verdadeiro (nome normalizado, sem caixa/acentos) e **lança** `DepartmentNameAlreadyRegisteredException` (`DomainException`) |
| 4 | **Application** | O caso de uso captura `DomainException` e chama `OrganizationErrors.translate`, que devolve `ConflictException(ErrorCode.DEPARTMENT_NAME_ALREADY_REGISTERED)`; a transação faz rollback |
| 5 | **Interfaces** | `ApiExceptionHandler.conflict` obtém `ProblemCode.DEPARTMENT_NAME_ALREADY_REGISTERED` (status **409**) e responde `application/problem+json` |

Resposta: `409`, `type` = `…/problems/department-name-already-registered`, `code` = `DEPARTMENT_NAME_ALREADY_REGISTERED`, `instance` = `/departments`, `detail` = "Já existe departamento com este nome." (sem ecoar o valor enviado). Variante de corrida: o banco viola `uk_departments_name_key`, o adaptador JPA lança a **mesma** exceção de domínio no passo 3 e o fluxo segue igual a partir do 4.

Erro inesperado: uma `DomainException` sem mapeamento (ou qualquer outra exceção) chega à interface e produz `500 INTERNAL_ERROR` genérico; a mensagem interna não aparece no corpo.

## Evidência (testes)

| Afirmação | Teste |
|---|---|
| Domínio identifica e lança a unicidade | `DepartmentRegistrationServiceTest` (4) |
| Aplicação traduz domínio → erro estável | `OrganizationErrorsTest` (4); `CreateDepartmentTest` (conflitos, corrida, exceção sem mapeamento devolvida como está) |
| Interface converte e responde 409 de ponta a ponta (PostgreSQL real) | `DepartmentApiIT` (nome e centro de custo duplicados, `type`, `instance`) |
| Violação do banco vira a exceção de domínio | `DepartmentPersistenceIT` |
| Todo `ErrorCode` tem `ProblemCode`; conflitos são 409 | `ProblemCodeTest` |
| Erro inesperado e exceção de domínio sem mapeamento → 500 sem vazar detalhes | `UnexpectedErrorIT` (2) |
| `interfaces` não importa `domain` | verificação por busca de imports (nenhum); regra ArchUnit na Fase 3 |

## Alternativas consideradas

| Alternativa | Por que não |
|---|---|
| Interface importar `domain.shared.DomainException` | Acopla a camada HTTP ao domínio; contraria ADR-0002/0003. |
| Caso de uso lançar o conflito sem exceção de domínio (baseline) | O domínio não "identifica" a regra; a unicidade vira lógica da aplicação e o adaptador JPA não tem o que lançar. |
| Tradutor genérico único para todos os módulos | Acopla módulos; um tradutor por módulo mantém `organization` e `employee` independentes. |
| Mapear exceção de domínio direto para HTTP por anotação | Colocaria conceito HTTP no domínio. |

## Consequências

- (+) Cada camada tem uma única responsabilidade; `interfaces` fica livre do domínio; um erro novo exige um `ErrorCode` + `ProblemCode` (teste obriga).
- (+) Erros inesperados nunca viram resposta de negócio.
- (−) Mais classes por regra (exceção de domínio, mapeamento, `ErrorCode`, `ProblemCode`). Aceito: é o custo da independência entre camadas.
- (−) O mapeamento `ErrorCode` → `ProblemCode` é por **nome** (`valueOf`); o teste evita divergência silenciosa.

## Como é protegida e skills relacionadas

Testes acima; ArchUnit (Fase 3): `interfaces` não depende de `domain`; `ConflictException`/`InvalidRequestException` só são lançadas em `application`; exceções de domínio estendem `DomainException`. Skills (planejadas, ainda inexistentes): `application-use-cases`, `api-contract`, `domain-modeling`.
