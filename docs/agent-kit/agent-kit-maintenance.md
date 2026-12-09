# Skill `agent-kit-maintenance` — documentação de projeto

> Skill: [`.claude/skills/agent-kit-maintenance/SKILL.md`](../../.claude/skills/agent-kit-maintenance/SKILL.md) · versão **1** · estado: **implementada na fatia 3.5, aplicada uma vez à revisão do kit existente (ver [sessão da 3.5](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md))**. Índice do kit: [README](README.md).

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência (existe no repositório) | O que prova | O que **não** prova |
|---|---|---|---|
| **N** | [agent-kit-plan.md §2.9](../engineering/agent-kit-plan.md), [phase-3-plan.md §0.8](../engineering/phase-3-plan.md): "sem falha real observada — registrada como derivada de política/necessidade" | O kit precisa de um procedimento de manutenção mesmo sem ter quebrado ainda | Que alguma skill real já falhou por falta desta skill (não falhou: é a 1ª revisão) |

Esta é a única das 8 skills **sem** evidência tipo R (ADR) ou P (achado real). É intencional: o próprio plano já registra isso como aceitável para uma meta-skill de manutenção (phase-3-plan §0.8), desde que não se **finja** uma falha que não ocorreu.

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** `agent-kit-maintenance`: como criar, alterar, revisar e aposentar uma skill do kit, e como provar que o kit continua consistente (`kit-lint`).
2. **Problema que resolve.** Skills envelhecem, divergem do código, crescem sem controle, e ninguém documentava o procedimento para mudar uma sem quebrar o índice, uma relação simétrica ou uma citação de evidência.
3. **Por que existe.** O kit virou maior que "7 arquivos Markdown": tem índice, relações cruzadas, CHANGELOG com exigência de evidência e, a partir desta fatia, um lint automático. Alguém precisa documentar o procedimento, não só o conteúdo de cada skill de camada.
4. **Por que este recorte.** Só trata do kit em si (criar/alterar/revisar/aposentar skill, manter `kit-lint` verde); não entra em regra de negócio, arquitetura do sistema ou contrato HTTP — isso já é coberto pelas 7 skills de camada.
5. **Por que não combinada/dividida.** Poderia "não existir" e virar só um capítulo do README do kit; mas o plano (`agent-kit-plan §2.9`, `phase-3-plan §0.8`) já a trata como skill própria desde a v0.2, porque o checklist é um procedimento acionável (uma tarefa real: "quero mudar a skill X"), não só documentação de referência. Não foi dividida porque criar/alterar/aposentar são a mesma preocupação (manter o kit consistente).
6. **Entradas e contexto.** A skill ou mudança proposta; o achado real que a motiva (ou a marcação explícita "derivada de política"); o estado atual do índice (`docs/agent-kit/README.md`) e do `.claude/settings.json`.
7. **Procedimento.** Ver o checklist de 11 passos no `SKILL.md`: evidência → automatizável primeiro → escopo → exemplos reais → comando executado → frontmatter válido → tamanho → `kit-lint` verde → CHANGELOG com evidência → índice e `AI_USAGE.md` atualizados → relação simétrica.
8. **Restrições e proibições.** Não fabricar "falha da v1" que não ocorreu; não enfraquecer o `kit-lint` para uma skill passar; não usar esta skill para produzir código de negócio; não alterar ADR sem autorização do autor.
9. **Artefatos que pode produzir.** `.claude/skills/<nome>/SKILL.md`, `docs/agent-kit/<nome>.md`, linha no índice, entrada em `AI_USAGE.md §5`. **Não** produz código Java.
10. **Critérios de qualidade.** `python3 scripts/kit-lint.py` sem erro; `scripts/test-kit-lint.sh` continua 100% verde (a fixture não foi degradada); CHANGELOG com evidência em toda entrada nova.
11. **Como verificar.** Ver "Como validar" do `SKILL.md` e a aplicação registrada em [docs/ai-sessions/2026-12-09-phase-3-5-kit-lint.md](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md).
12. **Relação com outras skills.** Transversal (ver `SKILL.md`): toda skill de camada passa por este checklist ao ser criada ou alterada, sem precisar citá-la de volta.
13. **ADRs e padrões.** Nenhuma ADR dedicada; aponta para ADR-0011 (item 7, kit como entregável) e ADR-0012 (regra de ouro: trava automática antes de texto), ambas `Proposta`.
14. **Como evolui.** Ganha um passo novo no checklist quando o `kit-lint` ganhar uma regra nova (os dois precisam dizer a mesma coisa); ganha o procedimento de aposentadoria detalhado quando a 1ª skill real for aposentada (hoje é só o esqueleto, sem caso real).

## Cobertura do §0.6
| §0.6 | Onde está |
|---|---|
| (1) problema | `SKILL.md` (abertura) e item 2 |
| (2) quando aplicar / não | `SKILL.md` "Quando aplicar" |
| (3) relação com outras skills | `SKILL.md` "Relação com outras skills" (transversal) e item 12 |
| (4) regras e exemplos reais | `SKILL.md` "Checklist de criação ou alteração de skill" (aponta para `kit-lint.py`, `test-kit-lint.sh`, README do kit) |
| (5) como validar | `SKILL.md` "Como validar" |
| (6) como evoluir | `SKILL.md` "Evoluir e manter" e item 14 |

## Aplicação única ao kit existente (2026-12-09)
Esta skill foi aplicada, uma única vez, à revisão das 7 skills v1 já existentes (não foi usada para construí-las — elas já existiam). Achados, comandos e resultado completo: [docs/ai-sessions/2026-12-09-phase-3-5-kit-lint.md](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md). Resumo:
- `scripts/kit-lint.py` (criado nesta mesma fatia) rodado contra as 7 skills reais: 1 violação real encontrada (relação assimétrica entre `secure-data-handling` → `architecture-boundaries`, sem o inverso, e `architecture-boundaries` não está marcada "Transversal").
- Corrigida com uma linha em `architecture-boundaries/SKILL.md` e CHANGELOG correspondente em `docs/agent-kit/architecture-boundaries.md`, com a evidência sendo o próprio `kit-lint`.
- Nenhuma outra violação de conteúdo encontrada nas 7 skills (frontmatter, seções, CHANGELOG, comandos, `settings.json` — todos verdes após a correção).
- **Pendente**, preservado como já estava registrado: validação real de carregamento no Claude Code/Copilot CLI (nenhuma ferramenta de skills nativa disponível nesta sessão para reexecutar; não se declara "carregado" sem evidência de execução).

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação do checklist de criação/alteração/aposentadoria e da aplicação única ao kit existente | N: agent-kit-plan.md §2.9, phase-3-plan.md §0.8 ("sem falha real observada... derivada de política/necessidade"). Sem versão anterior |
