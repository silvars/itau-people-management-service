# Arquivo documental (histórico)

Documentos preservados para **rastreabilidade**, movidos para fora da navegação principal em 2026-12-11. Eles registram o plano e o raciocínio **da época**; **não** descrevem o estado atual do projeto. Estado vigente: [README](../../README.md), [AI_USAGE.md](../../AI_USAGE.md), [relatório de fechamento da Fase 5.6](../evidence/phase-5-6/final-closure-report.md) e [ADRs](../adr/README.md).

| Documento | O que é | Caminho anterior |
|---|---|---|
| [phase-0-report.md](phase-0-report.md) | Relatório da Fase 0 (inspeção, decisões D-01…D-13) | `docs/engineering/phase-0-report.md` |
| [phase-3-plan.md](phase-3-plan.md) | Plano da Fase 3 (salvaguardas, kit, skills) | `docs/engineering/phase-3-plan.md` |
| [agent-kit-plan.md](agent-kit-plan.md) | Plano do Agent Engineering Kit (anterior às skills) | `docs/engineering/agent-kit-plan.md` |
| [execution-plan.md](execution-plan.md) | Plano de execução por fases e registro de status até a 5.6 | `docs/engineering/execution-plan.md` |
| [requirements-matrix.md](requirements-matrix.md) | Matriz de rastreabilidade de requisitos | `docs/engineering/requirements-matrix.md` |
| [audit-traceability-2026-12-08.md](audit-traceability-2026-12-08.md) | Auditoria de rastreabilidade (2026-12-08, 23:50) | `docs/ai-sessions/audit-traceability-2026-12-08.md` |
| [phase-5-6/report-round-1.md](phase-5-6/report-round-1.md) | Relatório da rodada 1 da Fase 5.6 | `docs/evidence/phase-5-6/report-round-1.md` |
| [phase-5-6/ai-usage-candidates.md](phase-5-6/ai-usage-candidates.md) | Candidatos a casos de uso de IA (rodada 1 da 5.6) | `docs/evidence/phase-5-6/ai-usage/candidates.md` |

O histórico Git preserva as versões anteriores (`git log --follow <arquivo>`). Os documentos do kit (`scripts/kit-lint.py`, skills) citam alguns destes arquivos pelo **nome**; o caminho vigente é o desta tabela.

Não foi movido: `AGENT_EXECUTION.md` (plano mestre do autor, permanece na raiz por decisão D-13) — ele ainda cita `docs/prd.md` (hoje [`docs/PRD.md`](../PRD.md)) por ser o texto original.
