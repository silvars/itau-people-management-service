# Skill `persistence-and-migrations` — documentação de projeto

> Skill: [`.claude/skills/persistence-and-migrations/SKILL.md`](../../.claude/skills/persistence-and-migrations/SKILL.md) · versão **1** · estado: **implementada na branch `feat/phase-3-4-agent-skills` (não mergeada, não revisada pelo autor)**. Fundamentação aprovada em 2026-12-09 ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824)). Índice: [README](README.md).

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência | O que prova | O que **não** prova |
|---|---|---|---|
| **R** | [ADR-0005](../adr/0005-database-and-migrations.md) (`Proposta`): Flyway, imutável, forward-only, subconjunto portável, `validate` | Regras de migration e de teste em PostgreSQL real | — |
| **P** | F9 e F10 ([baseline-findings](../ai-sessions/baseline-findings.md)): `V1` só com `departments`; `timestamptz` para `Instant` | Ajustes de migration/tipo reais | Foram decisões antecipadas, não falhas de `validate` (F10) |
| **P (pós-plano; aceita pelo autor em 2026-12-09, no sentido específico)** | O-20 ([AI_USAGE §4](../../AI_USAGE.md), lição L12): o check de migrations avaliava a **árvore de trabalho** e foi corrigido para o **índice** (revisão do PR #10) | Verificações de imutabilidade devem comparar o que entra no commit | É falha do **script**, não de modelagem de persistência; **não** se generaliza |
| **N** | Divergência H2 × PostgreSQL ([spike §3.1](../engineering/spikes/boot-4.2-spike.md)); ADR-0015 L6 (`saveAndFlush`) | H2 não valida concorrência; erro de commit escapa do `try/catch` | Só 1 migration e 1 tabela existem |

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** `persistence-and-migrations`: migrations Flyway, entidades JPA, adaptadores de repositório e testes com PostgreSQL real.
2. **Problema.** Migration editada após publicada; SQL não portável quebrando H2; `ddl-auto=update`; entidade JPA vazando para o domínio; violação de UNIQUE virando 500.
3. **Por que existe.** Mudar schema é a ação mais difícil de reverter; precisa de processo e de prova.
4. **Por que este recorte.** Schema, entidade, adaptador e o teste que prova o mapeamento mudam juntos (o nome da constraint liga migration a adaptador).
5. **Por que não combinada/dividida.** Tabela de **domínio** ≠ tabela de **infraestrutura de mensageria**: o outbox (skill `event-driven-outbox`, Fase 4) tem semântica de entrega e testes de falha próprios. Não inclui regra de negócio nem HTTP.
6. **Entradas.** Agregado e portas, migrations existentes, `origin/main` atualizado (`git fetch origin`).
7. **Procedimento.** Escrever `V<n+1>`; ajustar entidade/adaptador; `git add` da migration; rodar o check e os ITs; conferir o log de subida (L8).
8. **Restrições.** Sem editar/renomear/apagar `V*` publicada; sem `ddl-auto` ≠ `validate`; sem `jsonb`/`serial`/extensão; sem `@Entity` fora de `infrastructure`; sem dado real em seed.
9. **Artefatos.** `V<n>__*.sql`, `R__*.sql` sintético, `*JpaEntity`, `SpringData*Repository`, `Jpa*Repository`, ITs.
10. **Critérios de qualidade.** `check-migrations-immutable.sh` = 0; ITs em PostgreSQL verdes; Flyway `validate` ok; subida sem aviso.
11. **Como verificar.** "Validação da v1" e `SKILL.md`.
12. **Relação com outras skills.** `domain-modeling`, `application-use-cases`, `testing-and-verification`, `secure-data-handling`, `architecture-boundaries`.
13. **ADRs e padrões.** ADR-0005, ADR-0015 (L6), ADR-0017 (mesma exceção de negócio do pré-check). Padrão: entidade JPA separada + mapeamento explícito.
14. **Evolução.** Recurso específico do PostgreSQL ⇒ ADR que revise o subconjunto portável; novo dado pessoal ⇒ rever `secure-data-handling`.

## Cobertura do §0.6
(1) abertura do `SKILL.md`; (2) "Quando aplicar"; (3) "Relação com outras skills"; (4) "Regras e exemplos reais" (arquivos reais); (5) "Como validar"; (6) "Evoluir e manter".

## Validação da v1 (executada em 2026-12-09, Java 21.0.13.1, Copilot; logs em `files/` da sessão, **não versionados**)
| Verificação | Comando | Resultado |
|---|---|---|
| Check no estado limpo | `scripts/check-migrations-immutable.sh` | exit 0: "nenhuma migration publicada foi alterada (base: origin/main, ancestral: 9da76e6)" |
| Suíte do check | `scripts/test-check-migrations-immutable.sh` | **15 passaram, 0 falharam** |
| **Violação controlada (índice)** | `echo "-- tmp" >> V1…sql; git add V1…sql; scripts/check-migrations-immutable.sh` | **exit 1**: "FALHA: migration já publicada em 'origin/main' foi alterada…" |
| Mudança só no disco | mesma edição, sem `git add` | **exit 0** (não vista), como o `SKILL.md` e O-20 afirmam |
| Restauração | `git restore --staged` + `git checkout -- V1…sql` | arquivo idêntico ao original; check volta a exit 0; sem resíduo no `git status` |
| Persistência em PostgreSQL real | `./mvnw -B -pl app -am test` | BUILD SUCCESS; `DepartmentPersistenceIT` 6 testes; `LocalModeSmokeTest` 4 |

**Limites:** `R__*.sql` **não** é protegido pelo check (decisão a registrar, não corrigida aqui); só existem 1 migration e 1 tabela; a validação não prova que um agente usando a skill migra melhor; a skill **não foi usada** na construção do repositório.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação: 10 regras com exemplos reais, validação com violação controlada | R: ADR-0005; P: F9, F10, O-20; N: spike §3.1, ADR-0015 L6. Sem versão anterior; sem "falha da v1" registrada |
| 1 (rev.) | 2026-12-09 | Bloco "Como validar": removida a expansão incorreta de `PATH` (fica só `export JAVA_HOME=…`) | Auditoria independente (2026-12-09): `export JAVA_HOME=… PATH="$JAVA_HOME/bin:$PATH"` na mesma instrução expande `$JAVA_HOME` **antes** de atribuí-lo (verificado: `PATH` ficou começando por `/bin`); o Maven só precisa de `JAVA_HOME` |
| 2 | 2026-12-10 | Estado atualizado (V1–V6, 3 agregados); regras 11 (transição de status sem `@Version`, ADR-0020 §1) e 12 (`logServerErrorDetail=false`, ADR-0020 §3); regra 10 cita `JdbcEmployeeHistoryRepositoryH2Test` | Revisão A-03 da Fase 5.6 ([skills-review](../evidence/phase-5-6/skills-review.md)): `infrastructure/src/main/resources/db/migration/` (V1–V6), `JpaEmployeeRepository.java` (`status <> :status`), `application.yml` (bloco `!local`), ADR-0020. Falha da v1 = **defasagem** ("uma migration, um agregado") |
