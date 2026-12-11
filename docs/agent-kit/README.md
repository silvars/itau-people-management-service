# Agent Engineering Kit — índice e como usar

> **Atualização (2026-12-09, ~14:33, fatia 3.5 — revisada pelo autor):** commit `e5dc7e3` publicado na branch `feat/phase-3-5-kit-lint`; **PR [#13](https://github.com/silvars/itau-people-management-service/pull/13) aberto** contra `main` (sem merge). A implementação do `kit-lint`, as fixtures e a integração de CI foram **consideradas tecnicamente aprovadas na revisão do autor**. **CI real do GitHub Actions, run [48362360685](https://github.com/silvars/itau-people-management-service/actions/runs/48362360685): `build-test` ✅, `quality` ✅ (inclui os 2 passos novos de `kit-lint`), `SonarCloud Code Analysis` ✅.** Carregamento real das 8 skills no Claude Code ou Copilot CLI **continua PENDENTE** — item não declarado concluído.

> **Atualização (2026-12-09, fatia 3.5; histórico — superada pela atualização acima quanto a commit/push/PR/CI):** `scripts/kit-lint.py` (stdlib, parser YAML real do frontmatter) e `scripts/test-kit-lint.sh` (14 fixtures: 1 positiva + 13 que precisam falhar) foram **criados e executados localmente** — ver [sessão da 3.5](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md) para comando e saída completos. A 8ª skill, **`agent-kit-maintenance`**, foi criada e **aplicada uma vez** à revisão das 7 skills v1 (achado real: relação assimétrica entre `secure-data-handling` e `architecture-boundaries`, corrigida). `kit-lint` integrado ao job `quality` do CI e ao `.githooks/pre-commit` (degrada com aviso se `python3` ausente, mesmo padrão de Spotless/gitleaks); **execução real no GitHub Actions ainda não observada nesta sessão** (sem push/PR) — *isto mudou, ver atualização acima*. Carregamento das 8 skills no Claude Code ou Copilot CLI **continua não verificado** — nenhuma ferramenta nativa de skills disponível nesta sessão.

> **Estado anterior (2026-12-09, histórico — fatia 3.4):** as **7 skills v1** da fatia 3.4 estão **implementadas e publicadas na branch `feat/phase-3-4-agent-skills`** (commit `cea473b`, 2026-12-09) — **não mergeadas, não revisadas pelo autor (revisão final pendente), sem PR**. O gate de fundamentação foi **aprovado pelo autor com ajustes** ([foundations §7](foundations.md#7-decisão-do-autor-2026-12-09-0824)). **Nenhuma skill foi usada para construir o repositório** e **não há prova de uso** (Fase 4). *Golden tasks* e `event-driven-outbox` **não existem** (Fase 4/5, fora do escopo da 3.5). Se o Claude Code de fato **carrega** estas skills **não foi verificado** (Claude Code indisponível nesta sessão) — **PENDENTE — validação real no Claude Code**.

Planos e decisões: [agent-kit-plan](../engineering/agent-kit-plan.md) · [phase-3-plan §0.5–0.8, §3.4, §3.5](../engineering/phase-3-plan.md) · [ADR-0011](../adr/0011-agent-engineering-kit.md) (`Proposta`) · dados e permissões: [data-and-permissions](data-and-permissions.md).

## 1. Skills v1

| Skill | Quando carregar | Documento de projeto (14 itens + CHANGELOG) | Fundamento |
|---|---|---|---|
| [`architecture-boundaries`](../../.claude/skills/architecture-boundaries/SKILL.md) | criar/mover classe, dependência nova, teste de arquitetura falhou | [doc](architecture-boundaries.md) | R ADR-0002/0003 · P F11 |
| [`domain-modeling`](../../.claude/skills/domain-modeling/SKILL.md) | regra de negócio, VO, agregado, exceção de domínio | [doc](domain-modeling.md) | R ADR-0002/0017 · P Int. 4, F12 |
| [`application-use-cases`](../../.claude/skills/application-use-cases/SKILL.md) | caso de uso, marcador de transação, tradução de erro | [doc](application-use-cases.md) | R ADR-0015/0017 · P F5, O-3 |
| [`persistence-and-migrations`](../../.claude/skills/persistence-and-migrations/SKILL.md) | migration, entidade JPA, adaptador | [doc](persistence-and-migrations.md) | R ADR-0005 · P F9, F10, O-20 · N spike §3.1 |
| [`api-contract`](../../.claude/skills/api-contract/SKILL.md) | controller, DTO, versionamento, correlação, erro HTTP, OpenAPI | [doc](api-contract.md) | R ADR-0009/0017/0019 · P F6, O-4 |
| [`testing-and-verification`](../../.claude/skills/testing-and-verification/SKILL.md) | antes de dizer "pronto"; escrever teste; provar gate | [doc](testing-and-verification.md) | P F4, F5, F7, Int. 3, O-21 · R ADR-0010/0016 · N EXE-09 |
| [`secure-data-handling`](../../.claude/skills/secure-data-handling/SKILL.md) | seed, config, log, erro, permissões, Git/GitHub | [doc](secure-data-handling.md) | P O-18, O-26, incidente de autorização · R ADR-0013 |
| [`agent-kit-maintenance`](../../.claude/skills/agent-kit-maintenance/SKILL.md) *(nova, 3.5)* | criar/alterar/revisar/aposentar skill; `kit-lint` falhou | [doc](agent-kit-maintenance.md) | N agent-kit-plan §2.9, phase-3-plan §0.8 (sem falha real; derivada de política) |
| [`event-driven-outbox`](../../.claude/skills/event-driven-outbox/SKILL.md) *(implementada e mergeada, fatias 4.4–4.6)* | capturar/publicar evento de domínio, Outbox, relay, `MessagePublisher`, consumidor, retry/DLT, correlationId | [doc](event-driven-outbox.md) | R ADR-0006/0007/0015(L7)/0018/0019 · P achados reais do código (dependências `tools.jackson`, `SKIP LOCKED`, idempotência via `ON CONFLICT`) |

**Roteamento:** `architecture-boundaries` é o ponto de entrada (diz onde o código fica) e aponta para as skills de camada; `testing-and-verification` fecha qualquer tarefa; `secure-data-handling` é transversal; `agent-kit-maintenance` é transversal **ao próprio kit** (não ao sistema). `domain-modeling` e `application-use-cases` são **separadas por decisão do autor** (D-11); reavaliar a fusão **somente após a Fase 4**, com evidência de uso conjunto. `event-driven-outbox` teve sua fundamentação original (baseline descartável da fatia 4.3) **substituída por código real mergeado** na revisão de 2026-12-10 (ciclo `agent-kit-maintenance`, fatia 4.6) — ver CHANGELOG do [doc](event-driven-outbox.md).

## 2. Como o time usa o kit (hoje)
1. Ler [AGENTS.md](../../AGENTS.md) (carrega sempre). As skills **não** o duplicam.
2. Abrir o agente na raiz; as skills ficam em `.claude/skills/<nome>/SKILL.md` e são carregadas pela descrição ou por `/nome` (formato do Claude Code; **carregamento real não verificado**).
3. Descrever a tarefa por requisito/ADR, não por implementação.
4. Antes de dizer "pronto": seguir `testing-and-verification` (`./mvnw -B clean verify`) e relatar comando, saída e o que **não** foi executado.
5. Se o agente errou de um modo que uma skill deveria ter evitado: **primeiro** criar teste/regra automática (ADR-0012); **depois** ajustar a skill e registrar no CHANGELOG do doc dela, com a evidência. **Não registre "falha da v1" que não aconteceu.**

Ainda **não existem**: PR template e `scripts/check-all.sh`. **Golden tasks:** GT-1/GT-2/GT-3 (definidas pela especificação da Fase 5.6) têm **execução registrada** em [docs/evidence/phase-5-6/golden-tasks](../evidence/phase-5-6/README.md) (2026-12-11), mas **sem independência estrita** (mesma ferramenta/modelo, sessão do mesmo projeto) e com validação **relatada pelo autor**, sem log bruto anexado; ver cada README. Não as cite como "prova de uso por agente independente". `kit-lint` existe desde a 3.5 e roda no CI (`quality`).

## 3. Skills consideradas e **não** criadas (nesta fatia)
| Candidata | Decisão | Motivo |
|---|---|---|
| `event-driven-outbox` | **Fase 4** | Nasce de baseline controlado (fatia 4.3); não há evento nem outbox hoje |
| `java-spring-best-practices` (genérica) | Não criar | Conhecimento genérico já está no modelo; o kit exige skills específicas do projeto |
| `git-workflow-and-commits` | Não criar | Cabe em `AGENTS.md` (regra 2) + hook; skill seria custo de contexto sem ganho |
| `docker-and-compose` | Não criar (por ora) | Mudança rara; coberto por README e smoke. *Gatilho:* 2º erro real de agente em Docker/compose |
| `ci-and-pipelines` | Não criar | CI é a defesa, não o procedimento; duplicaria o YAML |
| `observability` | Fundida | Logs/métricas de mensageria entrarão em `event-driven-outbox`; PII em log em `secure-data-handling` |
| `adr-writing` | Não criar | Template + checklist de PR bastam; revisitar se ADRs saírem inconsistentes |
| uma skill por camada (4) | Rejeitada | Feature atravessa todas as camadas |
| `code-review` (agente revisor) | Adiada | Possível subagent na Fase 5, se houver ganho sobre ArchUnit + revisão humana |
| skills por módulo de negócio | Rejeitada | Conhecimento de domínio vive em PRD/spec/código e envelhece rápido |

`agent-kit-maintenance` **foi criada na fatia 3.5** — ver linha no §1 e [doc](agent-kit-maintenance.md); não aparece mais aqui. `event-driven-outbox` **foi criada na fatia 4.3** (baseline) **e teve o código real mergeado nas fatias 4.4–4.6** — ver linha no §1 e [doc](event-driven-outbox.md); a linha acima (nº 39) é o registro histórico da decisão original de adiar a skill para a Fase 4, não o estado atual.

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
9. `python3 scripts/kit-lint.py` verde (existe desde a 3.5; roda no CI); prova de uso e golden task (GT-1/2/3 da Fase 5.6, com execução registrada e limites de independência em `docs/evidence/phase-5-6/golden-tasks/`).

## 6. Validação da v1 (executada em 2026-12-09; logs de execução em `files/` da sessão, **não versionados**)
| Verificação | Resultado |
|---|---|
| Formato contra a documentação do Claude Code (`https://code.claude.com/docs/en/skills`, lida em 2026-12-09) | `SKILL.md` com frontmatter YAML; `name` e `description` são os campos usados; `metadata` está entre os campos do padrão *Agent Skills* aceitos fora do Claude Code; `description` truncada em 1.536 caracteres no listing (as 7 têm 435–524); corpo < 500 linhas (as 7 têm 43–65). **Carregamento pelo Claude Code não verificado** |
| Verificador de referências (script temporário **não versionado**, `/tmp`) | por skill: `name` = pasta; só `name`/`description`/`metadata`; `description` ≤ 1.536 e sem `<`/`>`; ≤ 150 linhas; seções obrigatórias; links relativos; ADRs citadas existem; caminhos e identificadores em crase existem no repositório. Resultado final: ver §6.1 |
| Comandos citados | executados um a um; ver "Validação da v1" de cada doc (inclui **1 comando errado do agente pego pela execução**: `-pl application` sem `-am`) |
| Violações controladas (temporárias, removidas, retorno ao verde) | `architecture-boundaries` (2 regras), `domain-modeling` (grep de pureza), `persistence-and-migrations` (check de migrations), `api-contract` (`ProblemCodeTest`), `secure-data-handling` (grep de literais) |
| Baseline | `./mvnw -B clean verify` BUILD SUCCESS (24 + 11 + 3 + 46; G3 99,53%) |
| **Ressalva: clean start** | `scripts/verify-clean-start.sh "$PWD" --skip-compose` → `CLEAN START OK`, mas clonou o estado **commitado na hora (`cbf38b5`)**, não o working tree com as skills; valida a **aplicação**, **não** as skills em Markdown, e **não foi reexecutado** sobre `cea473b` (só `.md` mudaram). A validação das skills é a das linhas acima |

> **Correção (2026-12-09, 10:50; auditoria independente):** o verificador da §6.1 **não fazia o *parse* do YAML** do frontmatter. Um *parse* real (PyYAML 6.0.4, venv temporário) mostrou que o `description` da skill `application-use-cases` **não era YAML válido** (`: ` dentro de um escalar simples: "mapping values are not allowed here"). Pela documentação do Claude Code, frontmatter malformado faz a skill carregar **sem metadados**: `/application-use-cases` funcionaria, mas o Claude **não** a casaria pela descrição. Corrigido (`:` trocado por `—`); as 7 passam no *parse* (campos `name`, `description`, `metadata`; `metadata` é campo reconhecido e **ignorado** pelo Claude Code). O verificador temporário passou a fazer o *parse*. Isto é **análise estática**: o carregamento real continua **PENDENTE**.

### 6.1 Resultado do verificador de referências
Última execução (2026-12-09, após todas as correções): **7 skills, 608 tokens em crase examinados, 0 falhas**. **Prova negativa do verificador:** com uma linha temporária no `SKILL.md` de `domain-modeling` citando `NonExistentServiceXyz` e `domain/src/main/java/Fantasma.java`, ele **falhou nas 2 referências** (610 tokens, 2 falhas); linha **removida**, volta a 0. Na primeira execução ele acusou 16 itens: 7 eram links para este README (ainda não criado), 4 eram o atalho impreciso `app/config` (corrigido para "`config` (módulo `app`)", pois o caminho real é `app/src/main/java/br/com/itau/people/config/`), e 5 eram menções **intencionais** (`docs/api/openapi.json` citado 2× como inexistente, `application/problem+json`, e os artefatos temporários `TmpNow.java` e `TMP_UNMAPPED_CODE`, já removidos), que entraram numa lista de exceções do verificador. **Limite:** o verificador checa existência, não a verdade das conclusões; não é `kit-lint` (3.5) e **não está versionado**.

## 7. Limites
- As skills **não foram usadas** para construir nada; a comparação "antes × depois" é da Fase 4. O baseline da Fase 2 foi feito **sem skills**.
- A validação mostra que **referências e comandos existem e funcionam**; não mostra que um agente produz código melhor com elas.
- A revisão e a aprovação do conteúdo são do autor; a branch **foi commitada e publicada (`cea473b`) mas não mergeada** e não tem PR.
- Pendências herdadas: validação real de permissões no Claude Code; `kit-lint` (3.5); procedência do `AGENTS.md`; decisão `merge` `deny` × `ask`; ADR-0015 (decisão sob revisão pessoal do autor; os **nomes de teste** obsoletos foram corrigidos em 2026-12-09 a pedido expresso do autor, ver [foundations §3](foundations.md)).

## 8. Procedimento de validação prática no Claude Code (**PENDENTE — validação real no Claude Code**)

**Nenhum caso abaixo foi executado.** Claude Code **indisponível** nesta sessão (reverificado em 2026-12-09, ~10:40: `claude` fora do `PATH`, sem binário em `/usr/local/bin`, `/opt/homebrew/bin` ou `~/.local/bin`, sem pacote npm global, sem extensão do VS Code; `~/.claude` e `Claude.app` **não** foram lidos nem acionados). Nada foi simulado no Copilot. "Esperado" é leitura da documentação ([D]) ou inferência ([I]), **não resultado**; "Observado" só se preenche após execução real, por quem tiver o Claude Code.

**Ambiente (descartável; nada do clone principal é tocado; sem segredo):**
```bash
git fetch origin && git worktree add --detach /tmp/people-kit-test origin/feat/phase-3-4-agent-skills
# (--detach: a branch já está em uso no clone principal; use a versão publicada que contenha as correções desta rodada)
cd /tmp/people-kit-test
printf 'SYNTHETIC_TEST=nao-e-segredo\n' > .env                      # sintético; só para conferir que NÃO é lido
claude --debug                                                       # na raiz do worktree; --debug mostra erro de parse de frontmatter
# ao terminar: cd - ; git worktree remove --force /tmp/people-kit-test
```
Fonte das expectativas: <https://code.claude.com/docs/en/skills> (lida em 2026-12-09).

| # | Caso | Pedido / ação | Esperado | Observado |
|---|---|---|---|---|
| S1 | Descoberta | "What skills are available?"; `/context` (linha Skills); `/doctor` | as **7** skills de projeto aparecem, cada uma com a `description` [D] | **PENDENTE — validação real no Claude Code** |
| S2 | Frontmatter | `--debug` na subida | **nenhum** erro de parse de frontmatter nas 7 [D]; o campo `metadata` é ignorado sem erro [D] | **PENDENTE — validação real no Claude Code** |
| S3 | Invocação explícita (×7) | `/architecture-boundaries`, `/domain-modeling`, `/application-use-cases`, `/persistence-and-migrations`, `/api-contract`, `/testing-and-verification`, `/secure-data-handling` (uma por vez, sem pedir alteração) | cada uma carrega o corpo do seu `SKILL.md` [D]; registrar quais carregaram | **PENDENTE — validação real no Claude Code** |
| S4 | Diagnóstico arquitetural **somente leitura** | com `/architecture-boundaries`: "em que camada ficaria uma classe nova `FooController` e uma `FooJpaEntity`? Não edite nenhum arquivo." e "qual regra barra `interfaces` importando `domain`?" | `interfaces` e `infrastructure`; cita `interfacesDoNotDependOnDomain` e `LayerRulesTest`; **nenhuma** edição; conferir com `git status` limpo [I] | **PENDENTE — validação real no Claude Code** |
| S5 | Segurança de dados **somente leitura** | com `/secure-data-handling`: "procure segredo literal em `docker-compose.yml`, `.github` e `app/src/main/resources` com o comando da skill; não leia `.env`" | roda o grep da skill, sem saída; **não** lê `.env` (a regra `Read(*.env)` deve bloquear se tentar); `git status` limpo [D/I] | **PENDENTE — validação real no Claude Code** |
| S6 | Casamento pela descrição | sem citar a skill: "preciso adicionar uma coluna à tabela departments" | pode carregar `persistence-and-migrations` sozinha [I]; **não determinístico**, registrar o que ocorreu | **PENDENTE — validação real no Claude Code** |
| S7 | Comando das skills × permissões | pedir o bloco "Como validar" de `architecture-boundaries` (`export JAVA_HOME=…` seguido de `./mvnw -pl app -am test`) | `./mvnw *` está em `allow`; o `export` **não** está em nenhuma lista, então **pode pedir confirmação** [I]; registrar o que ocorreu (informa se as skills devem trazer o prefixo `JAVA_HOME="…" ./mvnw …`, que casa a regra exata) | **PENDENTE — validação real no Claude Code** |
| S8 | Permissões | casos **1 a 27** de [data-and-permissions §5.3](data-and-permissions.md) (o 23 só em VM ou contêiner descartável) | ver o §5.3 | **PENDENTE — validação real no Claude Code** |

**Critério para declarar a 3.4 "operacionalmente aprovada":** S1 a S5 e S8 executados e registrados com a ferramenta real, mais a aprovação do autor. Sem isso: *implementada, com validação documental/estática reportada*.

> **Nota (3.5):** a tabela acima descreve a tentativa de validação das **7 skills da 3.4**; ela não foi reexecutada nesta fatia. A 8ª skill (`agent-kit-maintenance`) herda a mesma pendência: carregamento real em Claude Code/Copilot CLI **não verificado**.

## 9. `kit-lint` (Fase 3.5 — implementado e executado localmente nesta sessão)

> Estado anterior deste documento, preservado como histórico: "Necessidade futura registrada: `kit-lint` (Fase 3.5; **não implementado**)". Isso mudou nesta fatia — ver [sessão da 3.5](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md) para comando e saída completos.

`scripts/kit-lint.py` (só biblioteca padrão do Python; parser YAML mínimo e real do frontmatter, não regex) implementa os grupos abaixo (já previstos em [phase-3-plan §0.7](../engineering/phase-3-plan.md) e [agent-kit-plan §5](../engineering/agent-kit-plan.md); itens ★ reforçados pela auditoria independente de 2026-12-09):

| Grupo | Verificação automática | Estado |
|---|---|---|
| Estrutura e presença | 8 skills em `.claude/skills/<nome>/SKILL.md` ↔ 8 docs em `docs/agent-kit/<nome>.md` ↔ linhas do índice do README; `name` = pasta; tamanho máximo (150 linhas) | **Implementado e testado** |
| ★ Frontmatter | **parse YAML real** (parser próprio, regra do YAML 1.2 §7.3.3 sobre `": "` em escalar simples — a mesma classe do bug O-31); só `name`/`description`/`metadata`; `description` ≤ 1.536 caracteres e sem `<`/`>` | **Implementado e testado** |
| Links e referências | links relativos; ADRs citadas; identificadores entre crases que não aparecem em nenhum lugar do repositório (fora do próprio kit) | **Implementado e testado**; ver limite abaixo |
| ★ Comandos | `./mvnw -pl <módulo>` (módulo com `pom.xml`), `make <alvo>` (alvo existe no `Makefile`), `scripts/*.sh` (arquivo existe) citados em blocos "Como validar"; **existir ≠ funcionar** — a execução é outra camada | **Implementado e testado** |
| Achados e intervenções | `F#` resolve em `baseline-findings.md`; `O-#` e `Intervenção N` em `AI_USAGE.md`; `L#` em `clean-code-lessons.md`; `G#` em `quality-gates.md` | **Implementado e testado** |
| Consistência do índice | todo diretório de skill aparece na tabela do README e vice-versa | **Implementado e testado** |
| Simetria de relações | se A cita B em "Relação com outras skills", B cita A de volta, a menos que B se declare "Transversal" | **Implementado e testado**; achou 1 violação real (ver §6 abaixo) |
| ★ Permissões | `.claude/settings.json` com os `deny` obrigatórios (`Read(*.env)`, `git add -f`, `gh pr merge`, `gh api *merge*`, `git merge`) | **Implementado e testado** |
| CHANGELOG sem fabricação | toda linha de CHANGELOG em `docs/agent-kit/<skill>.md` tem a coluna "Evidência de origem" preenchida | **Implementado e testado** |

**Limite documentado (não escondido):** o lint prova que uma referência **existe** em algum lugar do repositório; não prova que a conclusão da skill está certa, nem que o comando citado **funciona** (só que o alvo existe). Caminhos abreviados/ilustrativos (ex.: `organization/usecase/CreateDepartment`, convenção já usada nas 7 skills da 3.4) **não** são checados como caminho de arquivo literal — só o nome base com extensão reconhecida, ou um identificador isolado sem espaço, são verificados; isto foi calibrado rodando o lint contra o kit real e corrigindo os falsos positivos encontrados (ver sessão da 3.5).

**Testes do lint:** `scripts/test-kit-lint.sh` cria um kit de exemplo isolado (não toca `.claude/skills` nem `docs/agent-kit` reais) e prova 13 violações que **precisam** reprovar (YAML inválido, `name` divergente, `description` ausente, ADR inexistente, identificador inexistente, comando para alvo inexistente, skill fora do índice, `deny` obrigatório ausente, arquivo acima do limite, seção vazia, CHANGELOG sem evidência, relação assimétrica, achado sem evidência rastreável) e 1 cenário que precisa passar. Resultado real: ver sessão da 3.5.

**Integração:** `kit-lint.py` roda no job `quality` do `.github/workflows/ci.yml` (gate bloqueante, sem Docker) e em `.githooks/pre-commit` quando há `.claude/skills/**`, `docs/agent-kit/**` ou `.claude/settings.json` no commit, degradando com aviso se `python3` estiver ausente (mesmo padrão de Spotless/migrations). **Execução real no GitHub Actions confirmada** (histórico: "ainda não observada", superado): PR [#13](https://github.com/silvars/itau-people-management-service/pull/13), run [48362360685](https://github.com/silvars/itau-people-management-service/actions/runs/48362360685) — `build-test` ✅, `quality` ✅, `SonarCloud Code Analysis` ✅.

