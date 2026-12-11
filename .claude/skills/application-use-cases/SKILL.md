---
name: application-use-cases
description: Cria ou altera casos de uso do People Management Service (módulo `application`, Java puro) — comandos, views, marcador de transação `CommandUseCase`/`QueryUseCase`, portas de aplicação, tradução de exceções de domínio em erros estáveis, e seus testes com fakes. Use ao adicionar um caso de uso, mudar a fronteira transacional, mapear um novo erro de negócio ou quando falhar `useCases*`/`executeDoesNotDeclareCheckedExceptions` no ArchUnit. Não use para regra de negócio (`domain-modeling`), SQL/JPA ou resposta HTTP.
metadata:
  version: "2"
  owner: engineering
---

# application-use-cases — casos de uso sem Spring, transação pelo marcador

Problema: lógica de negócio no controller, transação declarada com `@Transactional` em `application`, caso de uso chamando outro, erro de domínio vazando para HTTP. Decisões: ADR-0015 (transação) e ADR-0017 (erros por camada), ambas `Proposta` e a ADR-0015 está **sob revisão pessoal do autor** — cite, não trate como aceitas e **não as edite**. Hoje há **um** caso de uso (`CreateDepartment`).

## Quando aplicar
- Novo caso de uso; novo comando/view; novo erro de negócio a traduzir; mudança no que roda dentro da transação.

**Não aplique** para: invariantes e VOs (`domain-modeling`); `@Entity`, SQL, adaptador (`persistence-and-migrations`); status HTTP e corpo de erro (`api-contract`).

## Padrões (exemplos reais em `application/src/main/java/br/com/itau/people/application/`)
1. **Um caso de uso = uma classe Java pura, não-`final`, com um único `execute`**, que implementa **exatamente um** marcador: `CommandUseCase` (escrita) ou `QueryUseCase` (somente leitura). Ex.: `organization/usecase/CreateDepartment implements CommandUseCase`. A **infraestrutura** abre a transação a partir do marcador (`TransactionalUseCaseConfig`); `application` não importa Spring/Jakarta.
2. **A transação é implícita pelo tipo**: quem lê o caso de uso não vê `@Transactional`. Escreva isso num comentário curto quando relevante; **nunca** anote.
3. **Entrada e saída próprias**: `CreateDepartmentCommand` (record de `String`) entra; `DepartmentView` (record, `from(Department)`) sai. Nenhum tipo de `domain` chega a `interfaces`.
4. **Dependências por construtor, composição em `config` (módulo `app`)**: `UseCaseConfiguration` cria o bean. Tempo e ids vêm de `Clock` e da porta `IdGenerator`.
5. **Erros**: o caso de uso captura `DomainException` e relança `OrganizationErrors.translate(e)` → `ConflictException(ErrorCode)` ou `InvalidRequestException(campos)`. Exceção de domínio **sem mapeamento volta como está** (a interface a trata como 500). Todo `ErrorCode` novo exige o `ProblemCode` correspondente (`ProblemCodeTest`).
6. **Todas as exceções são não verificadas** (`ApplicationException`): exceção verificada **comita** a transação (ADR-0015, L2). `execute` não declara exceção verificada.
7. **Caso de uso não chama outro caso de uso** (aninhar participa da transação do externo, L3). Reuse via serviço de domínio ou porta.
8. **Falha que só aparece no commit** (UNIQUE) escapa do `try/catch` do caso de uso; por isso o adaptador de repositório usa `saveAndFlush` (L6; ver `persistence-and-migrations`).
9. **Testes com fakes das portas, não mocks de interação** (ADR-0010): `CreateDepartmentTest` com `InMemoryDepartmentRepository`; o tradutor tem teste próprio (`OrganizationErrorsTest`).

## Proibido
Importar Spring/Jakarta/JPA/web/Kafka; `@Transactional`; classe `final` ou abstrata; mais de um marcador; chamar outro caso de uso; devolver tipo de `domain`; decidir status HTTP; publicar direto em broker (o evento sai por `DomainEventPublisher`, que grava no Outbox; ver `event-driven-outbox`).

## Como validar
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -pl application -am verify # testes + gate G2 (>= 90% linhas / 80% ramos), só testes do módulo; sem -am falha (domain não resolvido)
./mvnw -pl app -am test           # ArchUnit (DesignConventionsRulesTest, FrameworkIsolationRulesTest) + ITs
./mvnw -B verify                  # TransactionBoundaryIT (comando comita, RuntimeException reverte,
                                  # exceção verificada comita, query é read-only); exige Docker
```
Verde **não prova** a semântica de negócio; prova convenções e o comportamento transacional já testado.

## Relação com outras skills
`domain-modeling` (o que o caso de uso chama); `persistence-and-migrations` (adaptadores); `api-contract` (consome comando/view e `ErrorCode`); `event-driven-outbox` (o caso de uso chama `pullDomainEvents()` + a porta `DomainEventPublisher`, dentro do mesmo `execute()`); `architecture-boundaries` (onde fica); `testing-and-verification`. **Skills separadas por decisão do autor** (D-11); reavaliar fusão com `domain-modeling` **só após a Fase 4**.

## Evoluir e manter
Leitura complexa ⇒ avaliar *read-model* (nova ADR). Isolamento/propagação por caso de uso ⇒ ADR (L8). Se a ADR-0015 for revisada pelo autor, **revise esta skill** (inclusive as referências de regra, ver doc). Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/application-use-cases.md`.
