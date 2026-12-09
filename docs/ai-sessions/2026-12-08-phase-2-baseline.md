# Sessão — Fase 2: esqueleto Maven + baseline `Department` (sem skills)

> Registro contemporâneo (2026-12-08, ~20:05–20:35 UTC−3). **Somente fatos observados.** O que não foi medido está marcado como tal.

## Metadados

| Item | Valor |
|---|---|
| Ferramenta | GitHub Copilot CLI |
| Modelo | **Não identificado** dentro da sessão (a confirmar pelo autor) |
| Sessão local | `07d64e3f-8d63-425d-b847-d07c2871166e` — **a mesma sessão** das Fases 0–1 |
| Tarefa / requisitos | RF-05, ENT-02, API-05 (`POST /departments`); evidências da [ADR-0015](../adr/0015-transaction-boundary-without-spring-in-application.md); ajustes pré-Fase 2 pedidos pelo autor (ADR-0015 detalhada, SPEC §15, Java 21) |
| **Skills usadas** | **Nenhuma.** Nenhuma skill do projeto existe (não há `.claude/skills/` nem `.github/skills/` no repositório) e nenhuma skill externa foi invocada. Isto é deliberado (D-05): baseline sem skills |
| Insumos do agente | PRD v0.2, SPEC v0.2, ADRs 0001–0015, `AGENT_EXECUTION.md`, instruções da conversa |
| Commits / PR | Durante a sessão: nenhum (sem autorização). **Depois**, com autorização do autor: commit `77edd11` ("feat: fase 2 …", trailer `Skills: none`), PR [#2](https://github.com/silvars/itau-people-management-service/pull/2) (base: #1; **mergeado** em 2026-12-08, após correção do Sonar S2068 — ver AI_USAGE O-18). Verificado em worktree isolado do commit: 47 testes, 0 falhas |
| Export da sessão | **Pendente** (exportação e sanitização ainda não feitas) |

## Confundidores declarados (limites do baseline)

1. **Não é um baseline "ingênuo":** o agente já tinha todo o contexto de PRD/SPEC/ADRs e vinha de duas fases de planejamento na mesma sessão. Isso favorece o baseline; um agente em sessão limpa tenderia a errar mais.
2. **O mesmo agente escreveu o código e os testes** (risco de testes que confirmam o código); mitigado por verificação de eficácia (§Verificações) e por revisão humana ainda **pendente**.
3. O agente conhecia o resultado do spike e das ADRs, que o orientou onde as skills depois orientarão.

## O que foi produzido

- Esqueleto Maven multi-módulo (`domain`, `application`, `infrastructure`, `interfaces`, `app`), Maven Wrapper, `.sdkmanrc`, enforcer (Java 21, convergência, `bannedDependencies` em `domain` e `application`), JaCoCo, PIT (domínio, sob demanda).
- Fatia `Department` ponta a ponta: VOs (`DepartmentName`, `CostCenterCode`, `DepartmentId`), agregado, porta de repositório, caso de uso `CreateDepartment`, adaptador JPA + migration `V1`, controller, tratamento de erros RFC 9457, composição, `docker-compose.yml` (PostgreSQL).
- Testes: **47** — `domain` 20, `application` 5 (fakes em memória), integração 22 (PostgreSQL 17 real via Testcontainers 2.0.5).
- Documentação: [development-environment](../engineering/development-environment.md), ADR-0015 detalhada, retenção/`type`/`UNSUPPORTED_API_VERSION` resolvidos na SPEC.

## Verificações executadas (comandos e resultados reais)

| Verificação | Resultado |
|---|---|
| `./mvnw clean verify` (Java 21.0.13.1) | `BUILD SUCCESS`; 47 testes, 0 falhas, na 1ª execução completa |
| `./mvnw -pl domain,application test` (sem Docker) | verde |
| Build com **Java 17** (padrão da máquina) | **falha** na fase `validate` pelo enforcer (esperado); mensagem inicial estava errada (ver achado F4) |
| Spring (`spring-core`) injetado no `domain` (violação injetada, revertida) | `bannedDependencies` **falha** apontando `org.springframework:spring-core` |
| `jakarta.persistence-api` injetado no `application` (idem) | **falha** apontando `jakarta.persistence:jakarta.persistence-api` |
| **Eficácia de `TransactionBoundaryIT`**: advisor de comandos quebrado (marcador trocado) | **2 de 5 testes falham** (proxy e rollback); restaurado em seguida |
| Smoke: PostgreSQL do compose + `java -jar` | `POST /departments` → 201; nome duplicado → 409; campos inválidos → 400 com `errors[]`; `API-Version: 2` → 400 `UNSUPPORTED_API_VERSION`; linha e `flyway_schema_history` conferidos via `psql` |
| Cobertura JaCoCo — `domain` (unitários) | linhas 41/41 (**100%**), ramos 19/20 (**95%**) |
| Cobertura JaCoCo — `application` (unitários) | linhas 43/43 (**100%**), ramos 6/6 |
| Cobertura JaCoCo agregada (unit + IT, 4 módulos) | linhas **187/188 (99,5%)** |
| PIT (`domain`) | 22 mutantes, **21 mortos (95,5%)**, 1 sobrevivente (`Department.hashCode` → `0`) |

> Estes números são **medições do baseline**, não gates (os gates G1–G3 só bloqueiam a partir da Fase 3, ADR-0010).

## Intervenções humanas

Nenhuma **durante a implementação** desta fase. O autor deu instruções e fez revisão **de documentos** antes dela (os 5 ajustes pedidos). Esses ajustes estão em [`AI_USAGE.md`](../../AI_USAGE.md) §3/§4 e **não** foram contabilizados como cumprimento do mínimo de 5 intervenções. A revisão humana do **código** do baseline está **pendente**.

## Problemas encontrados durante a execução

Lista completa, com como foram detectados e corrigidos: [baseline-findings.md](baseline-findings.md) §A.

## Atualização de status — encerramento da Fase 2 (2026-12-08, posterior)

> Os números e resultados acima são do experimento original e **não foram alterados**.

- **Revisão do baseline** aplicada e mergeada (PR #5): [sessão da revisão](2026-12-08-baseline-review.md), [baseline-findings §B](baseline-findings.md). Tag `baseline/phase-2-department` → `77edd11` preserva o baseline original.
- **Clean start** (validação posterior): executado pelo agente no repositório real (`main@b33eb28`) e sobre o commit da revisão (`08bad75`), ambos OK 10/10; e **validado pelo autor** no GitHub com clone limpo e Java 21 (relato do autor; sem log arquivado).
- **Status:** Fase 2 **tecnicamente encerrada e aprovada pelo autor**. Fase 3 não iniciada; aguarda liberação explícita.
