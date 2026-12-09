# Evidências de uso de agentes (`docs/ai-sessions/`)

Protocolo completo: [../engineering/ai-proof-of-use.md](../engineering/ai-proof-of-use.md). Diário: [../../AI_USAGE.md](../../AI_USAGE.md).

**Regra**: só entra aqui o que realmente aconteceu. Nunca commitar transcrição crua; sanitizar e revisar antes (`scripts/sanitize-session.sh`, Fase 3).

## Índice de sessões

| Data | Ferramenta / modelo | Fase / tarefa | Skills | Commits / PR | Export | Nota |
|---|---|---|---|---|---|---|
| 2026-12-08 | GitHub Copilot CLI / modelo não identificado | Fases 0–1: inspeção, verificação de fontes, rascunho e **consolidação v0.2** de PRD/SPEC/ADRs/planos; **spike** Java 21 + Boot 4.2.0 | nenhuma (não existiam) | `774e9bd`, `2d8f20a` — PR [#1](https://github.com/silvars/itau-people-management-service/pull/1) (mergeado em 2026-12-08) | **Pendente**: sessão local `07d64e3f-8d63-425d-b847-d07c2871166e`; exportação e sanitização ainda não feitas | [spike](../engineering/spikes/boot-4.2-spike.md); intervenções 1–2 e ocorrências O-1/O-2 em [AI_USAGE.md](../../AI_USAGE.md) §4 |
| 2026-12-08 | GitHub Copilot CLI / modelo não identificado | **Fase 2**: esqueleto Maven + baseline `Department` + ajustes pré-Fase 2 | **nenhuma (baseline deliberado)** | `77edd11` — PR [#2](https://github.com/silvars/itau-people-management-service/pull/2) (mergeado em 2026-12-08) | **Pendente** (mesma sessão local `07d64e3f-…`) | [nota](2026-12-08-phase-2-baseline.md); [achados](baseline-findings.md) (revisão humana pendente) |
| 2026-12-08 | GitHub Copilot CLI / modelo não identificado | **Fase 2b**: execução local (H2 + Compose), README, smoke, clean start | **nenhuma** | `1120197` — PR [#3](https://github.com/silvars/itau-people-management-service/pull/3) (mergeado em 2026-12-08) | **Pendente** (mesma sessão local) | [nota](2026-12-08-phase-2b-local-run.md) |
| 2026-12-08 | GitHub Copilot CLI / modelo não identificado | **Revisão posterior do baseline** (Seção B, ADR-0017, errata, PIT) | **nenhuma** | `08bad75` + `bac90e0` — PR [#5](https://github.com/silvars/itau-people-management-service/pull/5) (mergeado); tag `baseline/phase-2-department` = `77edd11` | **Pendente** | [nota](2026-12-08-baseline-review.md) |
| 2026-12-08 | GitHub Copilot CLI / modelo não identificado | **Pré-Fase 3**: correção de issues de shell do Sonar; aprovação do plano da Fase 3 com ajustes; **Etapa A** (consolidação documental) | **nenhuma** | `e2060c1` + `d294ccc` — PR [#6](https://github.com/silvars/itau-people-management-service/pull/6) (mergeado, `7bdd1e0`); Etapa A: *histórico ~22:15 "sem commit"*; *estado de 22:25:* `14196c1` publicada, PR não criado; **posterior (22:30): `13a5942` + PR [#7](https://github.com/silvars/itau-people-management-service/pull/7) mergeado, `a4d1ddc`; posterior (22:49): `7057d8d` + PR [#8](https://github.com/silvars/itau-people-management-service/pull/8) mergeado, `28b8aa3`** | **Pendente** | [nota](2026-12-08-pre-phase-3.md) |

> Os commits foram feitos **depois** das sessões, com autorização do autor; o histórico git não registra o momento das sessões. Sessões ainda **não exportadas**.

> **Status (2026-12-08, ~22:05):** Fases 2 e 2b **tecnicamente encerradas e aprovadas pelo autor**; autorizações de commit/push/PR/merge: ver [AI_USAGE §3.1](../../AI_USAGE.md).

## Execuções de golden tasks

Sem registros ainda (`evals/` será criada na Fase 5).
