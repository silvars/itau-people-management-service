# Evidências de uso de agentes (`docs/ai-sessions/`)

Protocolo completo: [../engineering/ai-proof-of-use.md](../engineering/ai-proof-of-use.md). Diário: [../../AI_USAGE.md](../../AI_USAGE.md).

**Regra**: só entra aqui o que realmente aconteceu. Nunca commitar transcrição crua; sanitizar e revisar antes (`scripts/sanitize-session.sh`, Fase 3).

## Índice de sessões

| Data | Ferramenta / modelo | Fase / tarefa | Skills | Commits / PR | Export | Nota |
|---|---|---|---|---|---|---|
| 2026-12-08 | GitHub Copilot CLI / modelo não identificado | Fases 0–1: inspeção, verificação de fontes, rascunho e **consolidação v0.2** de PRD/SPEC/ADRs/planos; **spike** Java 21 + Boot 4.2.0 | nenhuma (não existiam) | **Nenhum ainda** (arquivos não commitados; D-13: commit/PR só com sua autorização) | **Pendente**: sessão local `07d64e3f-8d63-425d-b847-d07c2871166e`; exportação e sanitização ainda não feitas | [spike](../engineering/spikes/boot-4.2-spike.md); intervenções 1–2 e ocorrências O-1/O-2 em [AI_USAGE.md](../../AI_USAGE.md) §4 |
| 2026-12-08 | GitHub Copilot CLI / modelo não identificado | **Fase 2**: esqueleto Maven + baseline `Department` + ajustes pré-Fase 2 | **nenhuma (baseline deliberado)** | **Nenhum** (sem autorização de commit) | **Pendente** (mesma sessão local `07d64e3f-…`) | [nota](2026-12-08-phase-2-baseline.md); [achados](baseline-findings.md) (revisão humana pendente) |
| 2026-12-08 | GitHub Copilot CLI / modelo não identificado | **Fase 2b**: execução local (H2 + Compose), README, smoke, clean start | **nenhuma** | **Nenhum** (sem autorização de commit) | **Pendente** (mesma sessão local) | [nota](2026-12-08-phase-2b-local-run.md) |

## Execuções de golden tasks

Sem registros ainda (`evals/` será criada na Fase 5).
