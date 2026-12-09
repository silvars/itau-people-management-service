# Agent Engineering Kit — índice e como usar

> **Estado (2026-12-09):** as **7 skills v1** da fatia 3.4 estão **implementadas e publicadas na branch `feat/phase-3-4-agent-skills`** (commit `cea473b`, 2026-12-09) — **não mergeadas, não revisadas pelo autor (revisão final pendente), sem PR**. O gate de fundamentação foi **aprovado pelo autor com ajustes** ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824)). **Nenhuma skill foi usada para construir o repositório** e **não há prova de uso** (Fase 4). `kit-lint`, `agent-kit-maintenance`, *golden tasks* e `event-driven-outbox` **não existem** (3.5 e Fase 4). Se o Claude Code de fato **carrega** estas skills **não foi verificado** (Claude Code indisponível nesta sessão) — **PENDENTE — validação real no Claude Code**.

Planos e decisões: [agent-kit-plan](../engineering/agent-kit-plan.md) · [phase-3-plan §0.5–0.6, §3.4](../engineering/phase-3-plan.md) · [ADR-0011](../adr/0011-agent-engineering-kit.md) (`Proposta`) · dados e permissões: [data-and-permissions](data-and-permissions.md).

## 1. Skills v1

| Skill | Quando carregar | Documento de projeto (14 itens + CHANGELOG) | Fundamento |
|---|---|---|---|
| [`architecture-boundaries`](../../.claude/skills/architecture-boundaries/SKILL.md) | criar/mover classe, dependência nova, teste de arquitetura falhou | [doc](architecture-boundaries.md) | R ADR-0002/0003 · P F11 |
| [`domain-modeling`](../../.claude/skills/domain-modeling/SKILL.md) | regra de negócio, VO, agregado, exceção de domínio | [doc](domain-modeling.md) | R ADR-0002/0017 · P Int. 4, F12 |
| [`application-use-cases`](../../.claude/skills/application-use-cases/SKILL.md) | caso de uso, marcador de transação, tradução de erro | [doc](application-use-cases.md) | R ADR-0015/0017 · P F5, O-3 |
| [`persistence-and-migrations`](../../.claude/skills/persistence-and-migrations/SKILL.md) | migration, entidade JPA, adaptador | [doc](persistence-and-migrations.md) | R ADR-0005 · P F9, F10, O-20 · N spike §3.1 |
| [`api-contract`](../../.claude/skills/api-contract/SKILL.md) *(escopo reduzido)* | controller, DTO, erro HTTP | [doc](api-contract.md) | R ADR-0009/0017 · P F6, O-4 |
| [`testing-and-verification`](../../.claude/skills/testing-and-verification/SKILL.md) | antes de dizer "pronto"; escrever teste; provar gate | [doc](testing-and-verification.md) | P F4, F5, F7, Int. 3, O-21 · R ADR-0010/0016 · N EXE-09 |
| [`secure-data-handling`](../../.claude/skills/secure-data-handling/SKILL.md) | seed, config, log, erro, permissões, Git/GitHub | [doc](secure-data-handling.md) | P O-18, O-26, incidente de autorização · R ADR-0013 |

**Roteamento:** `architecture-boundaries` é o ponto de entrada (diz onde o código fica) e aponta para as skills de camada; `testing-and-verification` fecha qualquer tarefa; `secure-data-handling` é transversal. `domain-modeling` e `application-use-cases` são **separadas por decisão do autor** (D-11); reavaliar a fusão **somente após a Fase 4**, com evidência de uso conjunto.

## 2. Como o time usa o kit (hoje)
1. Ler [AGENTS.md](../../AGENTS.md) (carrega sempre). As skills **não** o duplicam.
2. Abrir o agente na raiz; as skills ficam em `.claude/skills/<nome>/SKILL.md` e são carregadas pela descrição ou por `/nome` (formato do Claude Code; **carregamento real não verificado**).
3. Descrever a tarefa por requisito/ADR, não por implementação.
4. Antes de dizer "pronto": seguir `testing-and-verification` (`./mvnw -B clean verify`) e relatar comando, saída e o que **não** foi executado.
5. Se o agente errou de um modo que uma skill deveria ter evitado: **primeiro** criar teste/regra automática (ADR-0012); **depois** ajustar a skill e registrar no CHANGELOG do doc dela, com a evidência. **Não registre "falha da v1" que não aconteceu.**

Ainda **não existem**: PR template, `scripts/check-all.sh`, `kit-lint`, golden tasks. Não os cite como disponíveis.

## 3. Skills consideradas e **não** criadas (nesta fatia)
| Candidata | Decisão | Motivo |
|---|---|---|
| `event-driven-outbox` | **Fase 4** | Nasce de baseline controlado (fatia 4.3); não há evento nem outbox hoje |
| `agent-kit-maintenance` | **3.5** | Meta-skill; depende do `kit-lint`; sem falha real observada (só "necessidade") |
| `java-spring-best-practices` (genérica) | Não criar | Conhecimento genérico já está no modelo; o kit exige skills específicas do projeto |
| `git-workflow-and-commits` | Não criar | Cabe em `AGENTS.md` (regra 2) + hook; skill seria custo de contexto sem ganho |
| `docker-and-compose` | Não criar (por ora) | Mudança rara; coberto por README e smoke. *Gatilho:* 2º erro real de agente em Docker/compose |
| `ci-and-pipelines` | Não criar | CI é a defesa, não o procedimento; duplicaria o YAML |
| `observability` | Fundida | Logs/métricas de mensageria entrarão em `event-driven-outbox`; PII em log em `secure-data-handling` |
| `adr-writing` | Não criar | Template + checklist de PR bastam; revisitar se ADRs saírem inconsistentes |
| uma skill por camada (4) | Rejeitada | Feature atravessa todas as camadas |
| `code-review` (agente revisor) | Adiada | Possível subagent na Fase 5, se houver ganho sobre ArchUnit + revisão humana |
| skills por módulo de negócio | Rejeitada | Conhecimento de domínio vive em PRD/spec/código e envelhece rápido |

Fonte: [agent-kit-plan §3](../engineering/agent-kit-plan.md).

## 4. Hipóteses abertas (não são instrução de skill)
- **H-1** — receita de feature vertical (domínio → aplicação → persistência → API → testes) para `architecture-boundaries`: **sem evidência de uso; validar na Fase 4** ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824)).
- Fusão `domain-modeling` + `application-use-cases`: reavaliar **só após a Fase 4**.
- `api-contract` ganha paginação, OpenAPI versionado e teste de contrato **quando a Fase 4 os criar** (S11).

## 5. Checklist de criação e evolução de skill
1. Evidência de falha, regra ou necessidade (tipo **P/R/N**) que **exista no repositório**; "derivada de política" se não houve falha.
2. Dá para impor por compilador/ArchUnit/CI? Então imponha lá primeiro (ADR-0012); a skill explica onde e como.
3. Escopo **e não-escopo**; relação com as outras skills.
4. Aponte para ADRs/`pom.xml`/código real; **não copie** versões nem ADRs em texto.
5. Cada afirmação operacional tem um comando ou teste que a verifica — **e o comando foi executado**.
6. `SKILL.md` ≤ ~150 linhas, frontmatter portável (`name` = pasta, `description`, `metadata`).
7. `docs/agent-kit/<skill>.md` com os 14 itens, §0.6 e CHANGELOG citando a **evidência de origem**.
8. Linha neste índice; registro em `AI_USAGE.md` e `docs/ai-sessions/`.
9. *(3.5, não existe)* `kit-lint` verde; *(Fase 4)* prova de uso e golden task.

## 6. Validação da v1 (executada em 2026-12-09; logs de execução em `files/` da sessão, **não versionados**)
| Verificação | Resultado |
|---|---|
| Formato contra a documentação do Claude Code (`https://code.claude.com/docs/en/skills`, lida em 2026-12-09) | `SKILL.md` com frontmatter YAML; `name` e `description` são os campos usados; `metadata` está entre os campos do padrão *Agent Skills* aceitos fora do Claude Code; `description` truncada em 1.536 caracteres no listing (as 7 têm 435–524); corpo < 500 linhas (as 7 têm 43–65). **Carregamento pelo Claude Code não verificado** |
| Verificador de referências (script temporário **não versionado**, `/tmp`) | por skill: `name` = pasta; só `name`/`description`/`metadata`; `description` ≤ 1.536 e sem `<`/`>`; ≤ 150 linhas; seções obrigatórias; links relativos; ADRs citadas existem; caminhos e identificadores em crase existem no repositório. Resultado final: ver §6.1 |
| Comandos citados | executados um a um; ver "Validação da v1" de cada doc (inclui **1 comando errado do agente pego pela execução**: `-pl application` sem `-am`) |
| Violações controladas (temporárias, removidas, retorno ao verde) | `architecture-boundaries` (2 regras), `domain-modeling` (grep de pureza), `persistence-and-migrations` (check de migrations), `api-contract` (`ProblemCodeTest`), `secure-data-handling` (grep de literais) |
| Baseline | `./mvnw -B clean verify` BUILD SUCCESS (24 + 11 + 3 + 46; G3 99,53%) |
| **Ressalva: clean start** | `scripts/verify-clean-start.sh "$PWD" --skip-compose` → `CLEAN START OK`, mas clonou o estado **commitado na hora (`cbf38b5`)**, não o working tree com as skills; valida a **aplicação**, **não** as skills em Markdown, e **não foi reexecutado** sobre `cea473b` (só `.md` mudaram). A validação das skills é a das linhas acima |

### 6.1 Resultado do verificador de referências
Última execução (2026-12-09, após todas as correções): **7 skills, 608 tokens em crase examinados, 0 falhas**. **Prova negativa do verificador:** com uma linha temporária no `SKILL.md` de `domain-modeling` citando `NonExistentServiceXyz` e `domain/src/main/java/Fantasma.java`, ele **falhou nas 2 referências** (610 tokens, 2 falhas); linha **removida**, volta a 0. Na primeira execução ele acusou 16 itens: 7 eram links para este README (ainda não criado), 4 eram o atalho impreciso `app/config` (corrigido para "`config` (módulo `app`)", pois o caminho real é `app/src/main/java/br/com/itau/people/config/`), e 5 eram menções **intencionais** (`docs/api/openapi.json` citado 2× como inexistente, `application/problem+json`, e os artefatos temporários `TmpNow.java` e `TMP_UNMAPPED_CODE`, já removidos), que entraram numa lista de exceções do verificador. **Limite:** o verificador checa existência, não a verdade das conclusões; não é `kit-lint` (3.5) e **não está versionado**.

## 7. Limites
- As skills **não foram usadas** para construir nada; a comparação "antes × depois" é da Fase 4. O baseline da Fase 2 foi feito **sem skills**.
- A validação mostra que **referências e comandos existem e funcionam**; não mostra que um agente produz código melhor com elas.
- A revisão e a aprovação do conteúdo são do autor; a branch **foi commitada e publicada (`cea473b`) mas não mergeada** e não tem PR.
- Pendências herdadas: validação real de permissões no Claude Code; `kit-lint` (3.5); procedência do `AGENTS.md`; decisão `merge` `deny` × `ask`; ADR-0015 (revisão pessoal do autor; divergência de nomes registrada em [foundations §3](foundations.md)).
