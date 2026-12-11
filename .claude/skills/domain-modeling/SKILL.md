---
name: domain-modeling
description: Modela e altera o domínio Java puro do People Management Service (módulo `domain`) — agregados, value objects, invariantes, serviços de domínio, exceções de negócio e seus testes unitários. Use ao criar ou mudar uma regra de negócio, um VO, um agregado, uma exceção de domínio ou a porta de repositório de um agregado. Não use para caso de uso, transação ou tradução de erro (`application-use-cases`), nem para JPA/SQL (`persistence-and-migrations`).
metadata:
  version: "2"
  owner: engineering
---

# domain-modeling — domínio puro e determinístico

Problema: regra de negócio espalhada em controller/caso de uso, modelo anêmico, domínio acoplado a framework, relógio e UUID globais. Decisões: ADR-0002 (itens 3, 4 e 6) e ADR-0017, ambas `Proposta` — cite, não trate como aceitas. Hoje existem os módulos `organization` (`Department`, `Position`) e `employee` (`Employee`, `EmployeeHiringService`, `Email`, `PersonName`, `EmployeeCreatedEvent`, `EmployeeStatusChangedEvent`): os padrões abaixo vêm **deles**, não de um catálogo genérico de DDD (os exemplos usam `Department` por ser o mais simples; `Employee` acrescenta eventos de domínio via `pullDomainEvents()`).

## Quando aplicar
- Nova invariante, VO, agregado, exceção de negócio, serviço de domínio ou porta de repositório.
- Alterar uma regra existente de `domain`.

**Não aplique** para: orquestração, comando/view, tradução de erro, transação (`application-use-cases`); entidade JPA, SQL (`persistence-and-migrations`); onde o arquivo vai (`architecture-boundaries`).

## Padrões (exemplos reais em `domain/src/main/java/br/com/itau/people/domain/`)
1. **Agregado imutável, sem setters, construção controlada.** `organization/Department`: classe `final`, construtor privado, `create(...)` e `restore(...)` estáticos, `Objects.requireNonNull` em cada parte, igualdade por identidade (`id`).
2. **VO é `record` que valida e normaliza no construtor compacto.** `DepartmentName` (trim, 2–100), `CostCenterCode` (trim, maiúsculas, `[A-Z0-9]{4,12}`), `DepartmentId`. Falha ⇒ `DomainValidationException(campo, mensagem)`, com o **nome do campo da API** (`"name"`, `"costCenterCode"`).
3. **Id e relógio entram por parâmetro.** `Department.create(id, name, code, Instant now)`; o domínio nunca chama `Instant.now()`/`UUID.randomUUID()` (`IdGenerator` é porta de `application`; o `Clock` é injetado no caso de uso).
4. **Regra sobre a coleção ⇒ serviço de domínio.** Unicidade de nome/centro de custo é de `DepartmentRegistrationService`, não do agregado; ele consulta a porta `DepartmentRepository` e lança a exceção de negócio.
5. **Exceção de negócio:** estende `DomainException` (que é `RuntimeException`), mensagem sem dado de requisição, **sem** HTTP/status/código (`CostCenterAlreadyRegisteredException`). A tradução é de `application` (ADR-0017).
6. **Porta de repositório de agregado é interface em `domain`** (`DepartmentRepository`); a implementação é de `infrastructure`.
7. **Testes:** JUnit 5 + AssertJ, sem Spring, **fake em memória** da porta (`InMemoryDepartmentRepository` nos testes), nome de teste descreve comportamento (`rejectsDuplicateNameIgnoringCaseAndAccents`). Não force teste só para matar mutante que o contrato não exige (F12: `Department.hashCode` → `0` foi aceito, ver baseline-findings §B.4).

## Proibido
Import de Spring/Jakarta/JPA/Hibernate; setter público; `static` com relógio ou UUID; exceção verificada; anotação de persistência; mensagem de erro com PII. Usar `Department.restore` fora de adaptador de persistência: o javadoc o reserva a eles; hoje só um teste o usa e a manutenção dele está em aberto para a Fase 4 (baseline-findings D.R).

## Como validar
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -pl domain verify                       # testes + gate G1 (>= 90% linhas / 80% ramos)
./mvnw -pl app -am test                        # ArchUnit: domainIsFrameworkFree, domainThrowablesAreUnchecked
grep -rnE "Instant\.now|UUID\.randomUUID|LocalDate(Time)?\.now" domain/src/main   # sem saída = ok (não há regra ArchUnit para isto)
./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false   # PIT: falha abaixo de mutationThreshold=90 (domain/pom.xml); roda também no job `mutation` do CI
```
G1 e ArchUnit **não** provam que a regra de negócio está certa; só os testes do comportamento provam.

## Relação com outras skills
`architecture-boundaries` (onde fica); `application-use-cases` (quem chama o domínio e traduz o erro); `persistence-and-migrations` (mapeamento do agregado); `event-driven-outbox` (o evento de domínio nasce no agregado, sem PII — `pullDomainEvents()`); `testing-and-verification` (definição de pronto).

## Evoluir e manter
Novo padrão (especificação, novo VO compartilhado) só entra na **segunda** ocorrência real. Esta skill e `application-use-cases` são **separadas** por decisão do autor; reavaliar a fusão **somente após a Fase 4**, com evidência de uso conjunto. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/domain-modeling.md`.
