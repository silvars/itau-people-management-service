# ADR-0011 — Agent Engineering Kit: formato, local e granularidade

- Status: Proposta
- Data: 2026-12-08
- Requisitos: KIT-01…KIT-09

## Contexto
O kit é entregável central. Foi verificado na documentação atual (2026-12-08):
- **Claude Code** carrega skills de `.claude/skills/<nome>/SKILL.md` (padrão aberto *Agent Skills*), lê `CLAUDE.md` (aceita import `@arquivo`) e `.claude/settings.json` (permissões `allow`/`ask`/`deny`, hooks).
- **GitHub Copilot** (CLI, VS Code, cloud agent) também lê skills de `.claude/skills/` (além de `.github/skills` e `.agents/skills`) e `AGENTS.md`.
- O baseline cita Claude Code como agente principal; na prática as sessões podem usar mais de uma ferramenta (ver D-01).

## Decisão
1. **Formato portável**: skills em `.claude/skills/<nome>/SKILL.md` usando apenas campos do padrão (`name`, `description`, `metadata`; `allowed-tools` só se necessário). Sem dependência de recursos exclusivos de uma ferramenta.
2. **Instruções sempre-carregadas** curtas em `AGENTS.md` (fatos e regras absolutas: comandos, mapa de módulos, proibições de dados). `CLAUDE.md` contém apenas `@AGENTS.md` (+ nada divergente). Procedimentos longos vão para skills (carga sob demanda).
3. **Separação de papéis**: `SKILL.md` = *como o agente executa* (conciso, custa tokens). `docs/agent-kit/<skill>.md` = *por que existe, recorte, conexões, evolução* (os 14 itens do AGENT_EXECUTION §6). Evita duplicar e mantém o contexto do agente enxuto.
4. **Granularidade**: por **preocupação arquitetural** com ponto de entrada comum (`architecture-boundaries` indica a ordem das demais numa feature). Conjunto proposto e rejeitados: [engineering/agent-kit-plan.md](../engineering/agent-kit-plan.md).
5. **Skills são criadas por evidência**: v1 nasce de falhas observadas no baseline (Fase 2) ou, quando não há baseline possível, de um *baseline controlado* dedicado. Cada alteração entra no `CHANGELOG` da skill.
6. **Verificação do kit**: `kit-lint` determinístico (frontmatter, links, ADRs e caminhos existentes, tamanho máximo) no CI + *golden tasks* reexecutáveis ([engineering/agent-kit-plan.md §5](../engineering/agent-kit-plan.md)).
7. Skills nunca fixam versões nem copiam ADRs: **apontam** para `pom.xml` e `docs/adr/`.

## Alternativas consideradas
- `.github/skills`: lido só pelo ecossistema GitHub; `.claude/skills` é lido pelos dois.
- Um único `CLAUDE.md` gigante: custo constante de contexto e sem verificação.
- Um skill por camada (4): cada feature atravessa todas; preocupações como outbox/PII cruzam camadas.
- Skills "genéricas" de boas práticas Java: não demonstram conhecimento do projeto; descartado pelo AGENT_EXECUTION §6.

## Consequências
- (+) Qualquer pessoa ou agente (Claude Code ou Copilot) usa o mesmo kit.
- (−) Skills divergem do código se não forem verificadas → `kit-lint` + golden tasks + regra "erro real vira teste antes de virar texto".

## Proteção e skills
`kit-lint` no CI; PR template exige declarar skills usadas. Skill de manutenção: `agent-kit-maintenance`.
