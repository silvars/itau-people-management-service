---
name: architecture-boundaries
description: Decide em qual módulo e camada do People Management Service (domain, application, infrastructure, interfaces, app) um código novo pertence, e como corrigir uma violação das regras ArchUnit ou do enforcer. Use ao criar ou mover classes e pacotes, ao adicionar dependência entre módulos, ou quando `./mvnw -pl app -am test` falhar em LayerRulesTest, FrameworkIsolationRulesTest, DesignConventionsRulesTest ou ModuleIsolationRulesTest. Não use para decidir modelagem, SQL ou contrato HTTP (skills irmãs).
metadata:
  version: "3"
  owner: engineering
---

# architecture-boundaries — onde cada coisa fica

Problema: o agente coloca código na camada errada ou importa o que não pode. O erro do ArchUnit diz **o que** quebrou; esta skill diz **onde o código deveria estar**. Decisões: ADR-0002 e ADR-0003 (`docs/adr/`), ambas `Proposta` — cite, não trate como aceitas. O mapa de módulos e a direção das dependências estão no `AGENTS.md`: **não os copie**.

## Quando aplicar
- Vai criar, mover ou renomear classe/pacote, ou adicionar dependência (`pom.xml`, `import`).
- O teste de arquitetura ou o `validate` do Maven falhou.

**Não aplique** para: modelar o agregado (`domain-modeling`), escrever o caso de uso (`application-use-cases`), SQL/JPA (`persistence-and-migrations`), controller/erro HTTP (`api-contract`).

## Onde fica o quê (exemplos reais, módulos `organization` e `employee`)
| Preciso de… | Fica em | Exemplo real |
|---|---|---|
| Agregado, VO, regra e exceção de negócio | `domain` | `Department`, `DepartmentName`, `CostCenterAlreadyRegisteredException` |
| Porta de repositório de agregado | `domain` | `DepartmentRepository` (ADR-0002, item 4) |
| Porta que **não** é de agregado (ids, relógio) | `application` | `application/shared/IdGenerator` |
| Caso de uso, comando, view, tradução de erro | `application` | `usecase/CreateDepartment`, `CreateDepartmentCommand`, `OrganizationErrors` |
| Entidade JPA, Spring Data, adaptador de porta, transação, Flyway | `infrastructure` | `DepartmentJpaEntity`, `JpaDepartmentRepository`, `TransactionalUseCaseConfig` |
| Outbox, relay, Kafka, consumidor | `infrastructure` (`outbox`, `messaging`) | `OutboxDomainEventPublisher`, `OutboxRelay`, `KafkaMessagePublisher`, `EmployeeEventsKafkaListener` |
| Controller, DTO HTTP, erro HTTP | `interfaces` | `DepartmentController`, `ApiExceptionHandler`, `ProblemCode` |
| Montar beans (única camada que vê todas) | `app` (`config`) | `UseCaseConfiguration` |

Pacote base: `br.com.itau.people.<camada>.<módulo>`. Pacote fora dessas camadas **falha** (`ensureAllClassesAreContainedInArchitecture`).

## Catálogo de violações (regra → o que barra → como corrigir)
Código em `app/src/test/java/br/com/itau/people/architecture/`; a mensagem do teste traz o `because(...)`.

| Regra (classe) | O que barra | Como corrigir |
|---|---|---|
| `layersOnlyDependInward` (Layer) | seta para fora; classe em pacote não mapeado | mova a classe para a camada certa; extraia uma **porta** na camada interna e implemente-a fora |
| `interfacesDoNotDependOnDomain` | `interfaces` importa `domain` | use comando/view de `application`; o erro chega traduzido (ADR-0017). Não reexporte tipo de domínio |
| `interfacesDoNotDependOnInfrastructure`, `infrastructureDoesNotDependOnInterfaces` | adaptadores se conhecendo | a composição fica em `config` (módulo `app`); passe pela porta |
| `domainIsFrameworkFree` (FrameworkIsolation) | Spring/Jakarta/JPA/Hibernate no domínio | remova; o que for JPA vai para `infrastructure` |
| `applicationIsFrameworkFree` | Spring/Jakarta em `application` | injete por construtor, sem anotação; o bean nasce em `config` (módulo `app`) |
| `transactionalClassesOnlyInInfrastructure`, `transactionalMethodsOnlyInInfrastructure` | `@Transactional` fora de `infrastructure` | **remova**; o marcador do caso de uso decide (`application-use-cases`) |
| `entitiesOnlyInInfrastructure` | `@Entity` fora de `infrastructure` | crie `...JpaEntity` em `infrastructure` e mapeie (`persistence-and-migrations`) |
| `domainAndApplicationDoNotKnowKafka`, `kafkaOnlyInMessagingPackage` (FrameworkIsolation) | Kafka fora de `infrastructure.messaging` | mova para `infrastructure/messaging` (ex.: `KafkaMessagePublisher`); `application` só publica via a porta `DomainEventPublisher` (`event-driven-outbox`) |
| `useCases*`, `useCasesDoNotDependOnEachOther`, `executeDoesNotDeclareCheckedExceptions`, `*ThrowablesAreUnchecked`, `repositoryPortsAreInterfaces` (DesignConventions) | convenções de caso de uso, exceção e porta | `application-use-cases` e `domain-modeling` |
| `organizationDoesNotDependOnEmployee` (ModuleIsolation) | `organization` depender de `employee` | `employee` existe desde a fatia 4.2; a regra é **provada** por `ModuleIsolationRuleProofTest` (GT-3, Fase 5.6), que a avalia contra um *fixture* de violação em `src/test/java` (a prova vive no próprio teste, sem arquivo temporário) |

## Regras
1. Violação em teste de arquitetura: **corrija o código**. Não edite, enfraqueça, exclua nem suprima a regra; se a regra estiver errada, proponha **ADR**.
2. Módulo, camada ou dependência Maven novos **exigem ADR**. `domain` só tem dependência de teste; `application` só depende de `domain` e o `bannedDependencies` barra Spring/Jakarta.
3. Não crie abstração sem uso real nesta tarefa (AGENTS.md, L7).
4. Regra nova nasce com **violação controlada** que a faça falhar (arquivo temporário, removido depois — ou, preferível quando couber, um teste que avalia a própria regra contra um *fixture* em `src/test/java`, como `ModuleIsolationRuleProofTest`). Regra que passa sem nada a barrar é vacuosa: marque-a e registre a prova.

## Como validar
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -pl app -am test    # -am é obrigatório
./mvnw -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false   # uma classe
```
Verde = as setas e convenções codificadas valem. **Não prova** que o desenho está bom.

## Relação com outras skills
Ponto de entrada para `domain-modeling`, `application-use-cases`, `persistence-and-migrations` e `api-contract`; `testing-and-verification` diz o que rodar antes de declarar "pronto"; `secure-data-handling` também se aplica aqui (não contornar os controles de permissão ao mover/criar código).

## Evoluir e manter
Nova regra ArchUnit ⇒ nova linha no catálogo (com prova de violação). Mudança de módulos ⇒ ADR e revisão desta skill. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/architecture-boundaries.md`.
