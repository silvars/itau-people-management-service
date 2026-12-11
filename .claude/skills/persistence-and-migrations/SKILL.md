---
name: persistence-and-migrations
description: Altera a persistência do People Management Service (módulo `infrastructure`) — migrations Flyway, entidades JPA, adaptadores de repositório e seus testes com PostgreSQL real. Use ao criar ou mudar uma tabela, coluna, constraint, seed sintético, entidade JPA ou adaptador de repositório, ou quando `scripts/check-migrations-immutable.sh` falhar. Não use para regra de negócio (`domain-modeling`) nem para contrato HTTP (`api-contract`).
metadata:
  version: "2"
  owner: engineering
---

# persistence-and-migrations — schema só por Flyway, imutável, provado em PostgreSQL

Problema: migration editada depois de publicada; SQL que só roda no H2; entidade JPA no domínio; erro de banco virando 500. Decisões: ADR-0005 (banco/Flyway) e ADR-0015 (item L6), ambas `Proposta` — cite, não trate como aceitas. Hoje há **seis** migrations (`V1`…`V6`: `departments`, `positions`, `employees`, `outbox_events`, `employee_events`, `correlation_id` no outbox) e três agregados persistidos (`Department`, `Position`, `Employee`).

## Quando aplicar
- Nova tabela/coluna/constraint/índice; novo seed; nova entidade JPA ou adaptador; falha do check de migrations.

**Não aplique** para: regra de negócio (`domain-modeling`); caso de uso (`application-use-cases`); DTO/erro HTTP (`api-contract`).

## Regras e exemplos reais
1. **Schema nasce só por Flyway**: `infrastructure/src/main/resources/db/migration/V<n>__descricao.sql`; `spring.jpa.hibernate.ddl-auto=validate` (`application.yml`). Não use `update`/`create`.
2. **Migration publicada é imutável e forward-only.** Para corrigir, crie `V<n+1>__*.sql`; nunca edite, renomeie ou apague `V1…`. O aviso Sonar `plsql` na `V1` é falso positivo conhecido (L4).
3. **SQL em subconjunto portável PostgreSQL/H2**: sem `jsonb`, `serial`, extensões; `uuid`, `varchar(n)`, `timestamp with time zone` (F10: o Hibernate 7 espera `timestamptz` para `Instant`); literal de uuid com `cast('…' as uuid)`. Ver `V1__create_departments.sql` e o seed.
4. **Tabela só nasce quando é usada** (F9: cada `V<n>` criou a tabela da fatia que a usa; ver `V1`…`V6`).
5. **Seeds sintéticos** ficam em `db/seed/R__*.sql` (repetível, idempotente, SQL portável) e só são carregados nos perfis `local`/`docker` (`flyway.locations`). Dados **sintéticos** (AGENTS.md); `R__` **não** é protegido pelo check de imutabilidade (que só olha `V*.sql`).
6. **Entidade JPA separada do domínio**, só em `infrastructure` (`DepartmentJpaEntity`, package-private) com mapeamento explícito no adaptador (`JpaDepartmentRepository.toEntity`). `Department` nunca recebe anotação.
7. **O nome da constraint é contrato**: o adaptador traduz `DataIntegrityViolationException` pelo nome (`uk_departments_name_key`, `uk_departments_cost_center_code`) nas mesmas exceções de domínio do pré-check. Renomear constraint exige migration **e** ajuste do adaptador **e** do teste.
8. **`saveAndFlush`** quando a violação de UNIQUE precisa virar erro dentro do caso de uso (ADR-0015, L6); sem flush o erro só aparece no commit, fora do alcance do `try/catch`.
9. **Precisão de tempo**: o banco guarda microssegundos; o caso de uso trunca (`CreateDepartment`); o teste prova (`storesTheCreationInstantWithoutLoss`).
10. **Teste de persistência usa PostgreSQL real** (Testcontainers, `AbstractPostgresIT`, `postgres:17-alpine`). **H2 não prova nada** além do smoke do perfil `local` (`LocalModeSmokeTest`) e do SQL portável do histórico (`JdbcEmployeeHistoryRepositoryH2Test`).
11. **Transição de status de `Employee` não usa o `@Version` do Hibernate**: `JpaEmployeeRepository.save` faz `UPDATE … WHERE status <> :status` e devolve `boolean` (ADR-0020 §1, `Proposta`; prova: `EmployeeConcurrencyIT`). Não reintroduza captura de `ObjectOptimisticLockingFailureException`: a transação já está *rollback-only* (tentativa descartada, registrada na ADR).
12. **PII fora do log do driver**: `logServerErrorDetail` desligado (`false`) nos perfis com PostgreSQL (ADR-0020 §3; prova: `SensitiveDataInLogsIT`). Não o remova do bloco `!local` de `application.yml`.

## Como validar
```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
git fetch origin
git add infrastructure/src/main/resources/db/migration   # o check lê o ÍNDICE, não o disco (não é commit)
scripts/check-migrations-immutable.sh                # 0 = ok, 1 = migration publicada alterada, 2 = base não resolvida
scripts/test-check-migrations-immutable.sh           # 15 casos do próprio check
./mvnw -pl app -am test                              # ITs de persistência em PostgreSQL real (ex.: DepartmentPersistenceIT, EmployeePersistenceIT; exige Docker)
```
Mudança só no disco, sem `git add`, **não** é vista pelo check (O-20). Verde **não prova** modelagem boa nem desempenho: prova só o que os ITs exercitam.

## Relação com outras skills
`domain-modeling` (o agregado mapeado), `application-use-cases` (L6, tradução de erro), `event-driven-outbox` (a tabela `outbox_events`, FKs e índices seguem as mesmas regras de migration imutável desta skill), `testing-and-verification` (PostgreSQL real, log de subida), `secure-data-handling` (seeds sintéticos), `architecture-boundaries` (`@Entity` só em `infrastructure`).

## Evoluir e manter
Recurso específico do PostgreSQL (ex.: `jsonb`) exige ADR que revise o subconjunto portável. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/persistence-and-migrations.md`.
