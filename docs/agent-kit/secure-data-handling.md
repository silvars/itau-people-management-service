# Skill `secure-data-handling` — documentação de projeto

> Skill: [`.claude/skills/secure-data-handling/SKILL.md`](../../.claude/skills/secure-data-handling/SKILL.md) · versão **1** · estado: **implementada na branch `feat/phase-3-4-agent-skills` (não mergeada, não revisada pelo autor)**. Fundamentação aprovada em 2026-12-09 ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824)). Índice: [README](README.md). Fonte das permissões: [data-and-permissions](data-and-permissions.md).

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência | O que prova | O que **não** prova |
|---|---|---|---|
| **P** | O-18 ([AI_USAGE §4](../../AI_USAGE.md)): Sonar `yaml:S2068` por `POSTGRES_PASSWORD: people` literal no compose; corrigido com `${POSTGRES_PASSWORD:-people}` | Senha literal em config é apontada e evitável | O valor era sintético; foi o único achado de dados |
| **P** | Incidente de autorização ([AI_USAGE §3.1](../../AI_USAGE.md)): separa o que o autor pediu literalmente do que o agente fez por inferência | Git/GitHub exigem instrução explícita para **cada** operação | — |
| **P (pós-plano; aceita pelo autor em 2026-12-09, no sentido específico)** | O-26: regra `allow` com curinga antes do comando (`Bash(JAVA_HOME=* ./mvnw *)`) | Curinga antes do comando amplia o que a regra aceita; hoje é regra exata | **Não** prova que a regra exata funcione: depende de teste real no Claude Code (**PENDENTE**) |
| **R** | [ADR-0013](../adr/0013-data-handling-and-agent-permissions.md) (`Proposta`); D3-08, posterior à ADR | Dado sintético, sem segredo literal, permissões de menor privilégio | A parte de **dados** é política (R) com 1 evidência real (O-18) |

**Limites declarados:** `gitleaks` e o teste de ausência de PII **não existem**; o efeito de `.claude/settings.json` **não foi validado no Claude Code**. O conflito `merge` em `deny` (ADR-0013) × `ask` (D3-08) foi **resolvido pelo autor em 2026-12-09: `deny`** (o agente não executa merge); efeito real no Claude Code **PENDENTE**.

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** `secure-data-handling`: dados sintéticos/sem segredo/sem PII e conduta do agente (permissões e autorização Git/GitHub).
2. **Problema.** PII em log/erro/seed/fixture; segredo literal em arquivo; dado real em prompt; permissões amplas; operação Git sem autorização.
3. **Por que existe.** O que sai do repositório ou entra no contexto do agente é uma fronteira só (ADR-0013); a falha é cara e silenciosa.
4. **Por que este recorte.** Dados **e** conduta do agente: ambos protegem a mesma fronteira; separar obrigaria carregar duas skills em toda tarefa que toca config.
5. **Por que não combinada/dividida.** Não absorve contrato de erro (`api-contract`) nem seeds de SQL (`persistence-and-migrations`); só os apontamentos de segurança.
6. **Entradas.** Arquivo ou operação em questão; `AGENTS.md`; `.claude/settings.json`; ADR-0013.
7. **Procedimento.** Classificar o dado; trocar literal por `${VAR:-padrão-sintético}`; rodar os 3 comandos de validação; para permissões, pedir decisão do autor, validar JSON/schema e atualizar `data-and-permissions.md`.
8. **Restrições.** Sem dado real/PII/segredo/`.env`/dump; sem Git/GitHub sem instrução explícita; sem afirmar que regra de permissão funciona sem teste real; sem tratar a ADR-0013 como aceita.
9. **Artefatos.** Config/seed/compose sintéticos; ajustes em `.claude/settings.json` **somente** com decisão do autor.
10. **Critérios de qualidade.** Grep de literais sem saída; `.env` ignorado; JSON/schema válidos; sem PII em saída.
11. **Como verificar.** "Validação da v1" e `SKILL.md`.
12. **Relação com outras skills.** `api-contract`, `persistence-and-migrations`, `testing-and-verification`, `architecture-boundaries`.
13. **ADRs e padrões.** ADR-0013 (+ D3-08, posterior); `AGENTS.md` regras 1, 2, 3, 6; lições L3, L16.
14. **Evolução.** Campo pessoal novo ⇒ rever classificação; integração nova ⇒ rever fluxos; gitleaks e validação real de permissões entram com comando real quando existirem.

## Cobertura do §0.6
(1) abertura; (2) "Quando aplicar"; (3) "Relação com outras skills"; (4) "Dados" e "Conduta" (arquivos reais: `docker-compose.yml`, `application.yml`, `.gitignore`, `.claude/settings.json`); (5) "Como validar"; (6) "Evoluir e manter".

## Validação da v1 (executada em 2026-12-09, Copilot; logs em `files/` da sessão, **não versionados**)
| Verificação | Comando | Resultado |
|---|---|---|
| Literais em compose/CI/config | grep do `SKILL.md` (1) em `docker-compose.yml .github app/src/main/resources infrastructure/src/main/resources` | **sem saída** (exit 1). `POSTGRES_PASSWORD: ${…:-people}` e `password: ""` **não** acusam (testado) |
| **Prova negativa** | mesmo grep em arquivo temporário (em `/tmp`, fora do repositório) com `POSTGRES_PASSWORD: segredo123` e `token: "abc"` | **detectou as 2 linhas** (exit 0); arquivo removido. *(A primeira versão do padrão acusava `${VAR:-x}` como literal — falso positivo achado nesta execução; padrão corrigido e reprovado nos dois sentidos antes de entrar no `SKILL.md`)* |
| `.gitignore` | `git check-ignore` | `.env` e `.env.local` **ignorados**; `.env.example` **não** ignorado; **`app.env` não ignorado** (a skill avisa; as regras `Read(*.env)` do `settings.json` são outra camada, **não testada**) |
| `settings.json` | `jsonschema` 4.26.0 (venv temporário, removido) contra o schema do SchemaStore | **0 erros**; allow 20 / ask 41 / deny 28 *(medição de 2026-12-09 08:30; depois da decisão do autor: allow 20 / ask 40 / deny 36)*; **0 duplicatas literais** |
| gitleaks | `command -v gitleaks`; busca em `.github`, `.githooks`, `scripts`, `Makefile`, `pom.xml` | não instalado e **não configurado** (confirma a lacuna declarada) |
| Efeito real das permissões | — | **PENDENTE — validação real no Claude Code** (casos 1–24 de [data-and-permissions §5.3](data-and-permissions.md)); Claude Code indisponível; nada simulado no Copilot |

**Limites:** o grep é verificação manual, não controle automático; a validação de `settings.json` é só de **schema**; a validação não prova que um agente usando a skill protege melhor os dados; a skill **não foi usada** na construção do repositório.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação: regras de dados e de conduta, grep de literais com prova nos dois sentidos, validação de schema | P: O-18, incidente de autorização, O-26; R: ADR-0013 (+ D3-08). Sem versão anterior; sem "falha da v1" registrada |
| 1 (rev.) | 2026-12-09 | Regra 6 e gatilhos: o agente **não executa `merge`** (`deny`); `git add -f` proibido | Decisão do autor em 2026-12-09 ("o agente não pode executar merge de PR"; aprovar a proteção contra `git add -f`); registrada na ADR-0013 por acréscimo e em `data-and-permissions` §3 a e o |
| 1 (rev.) | 2026-12-09 | Regra 6: o agente não executa `merge` **nem local** (`git merge`) | Decisão do autor em 2026-12-09 (11:06): "o agente NÃO execute merge, nem de PR nem localmente"; `git merge` não tinha regra e passou a `deny`; registrada na ADR-0013 por acréscimo |
| 2 | 2026-12-10 | Regra 8 e "Como validar": `gitleaks`/Trivy/Dependency Review existem no CI e `SensitiveDataInLogsIT` cobre PII em log (cenários delimitados); `kit-lint` existe; sem prometer ausência universal | Revisão A-03 da Fase 5.6 ([skills-review](../evidence/phase-5-6/skills-review.md)): `.github/workflows/ci.yml` (job `security`), `.github/workflows/dependency-review.yml`, `SensitiveDataInLogsIT.java`, `scripts/kit-lint.py`. Falha da v1 = **defasagem** ("(futuro) `gitleaks`", "não existem hoje") |
