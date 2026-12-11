# Sessão — Gate da 3.4 aprovado e skills v1 (1 → 7)

> **Registro posterior** (2026-12-09, ~08:40 UTC−3), escrito a partir dos comandos executados e dos logs da sessão (em `files/`, **fora do repositório**). **Não há transcrição exportada nem sanitizada.** Relação com as notas anteriores: [encerramento da 3.3 e início da 3.4](2026-12-09-phase-3-3-closure-and-3-4-start.md), [3.3](2026-12-08-phase-3-3-agent-config.md), [3.1–3.3](2026-12-08-phase-3-slices-3-1-to-3-3.md). Auditoria: [audit-traceability-2026-12-08](../archive/audit-traceability-2026-12-08.md). Índice do kit: [docs/agent-kit/README.md](../agent-kit/README.md).

## Metadados

| Item | Valor |
|---|---|
| Ferramenta / modelo | Rótulo herdado dos *trailers* ("GitHub Copilot CLI"); a sessão se descreve como assistente usando Copilot SDK no VS Code (**divergência a confirmar pelo autor**). **Modelo não identificado** |
| Sessão | `~/.copilot/session-state/4d485aa3-4714-4bfa-98ab-b777461190a7/` (logs em `files/`, prefixo `3-4-`, fora do repositório) |
| Skills usadas | **Nenhuma.** As skills foram **criadas** nesta sessão e **não** foram usadas para construí-las nem para nada mais |
| Branch / base | `feat/phase-3-4-agent-skills`; `main` = `9da76e6`. **Estado atual (10:10): HEAD = remota = `cea473b`** (`docs(3.4): aprova o gate de fundamentação e cria as 7 skills v1 com o kit`), commit e push feitos às ~09:55 sob instrução explícita do autor (ver [§7](#7-pós-commit-correção-de-registros-2026-12-09-1010)); **sem PR**. *(Estado no momento da escrita desta nota, ~08:40, **histórico**: HEAD `cbf38b5` = remota, trabalho no working tree, sem commit nem push, porque o autor pediu o diff antes de qualquer operação Git/GitHub.)* |
| Instrução do autor (08:24) | Ver §1, citações literais |
| Export | **Não houve** |

## 1. Instrução e decisões do autor (2026-12-09, 08:24; mensagem recebida na sessão)

Citações literais (trechos); o registro completo por decisão está em [foundations §7](../agent-kit/foundations.md#7-decisão-do-autor-2026-12-09-0824).

| # | Autor | O agente fez |
|---|---|---|
| 1 | "Aprovo o gate de fundamentação com os seguintes ajustes e decisões" · "`architecture-boundaries` não deve apresentar a receita de feature vertical como prática comprovada. Retire essa afirmação da v1 ou registre-a como hipótese a validar na Fase 4." | Receita **fora** do `SKILL.md`; registrada só como **H-1** (foundations §7, README do kit §4, plano do kit) |
| 2 | "Aceito O-20, O-21 e O-26 como evidências pós-plano, preservando a natureza específica de cada achado e sem generalizações." | Citadas nos docs das skills 4, 6 e 7 **com a coluna "o que não prova"** |
| 3 | "Mantenha `domain-modeling` e `application-use-cases` separadas, conforme D-11. Reavalie a fusão somente após a Fase 4, com evidência de uso conjunto." | Duas skills; gatilho de reavaliação nos dois docs e no README |
| 4 | "Crie `api-contract` na 3.4 com escopo reduzido ao contrato que existe hoje. Não referencie `docs/api/openapi.json` nem testes OpenAPI como existentes." | Escopo = `POST /departments`, `API-Version`, `ProblemCode`, único advice. `docs/api/openapi.json` só aparece como **inexistente/futuro** |
| 5 | "Corrija `docs/engineering/agent-kit-plan.md` para refletir as classes ArchUnit reais e o comando executável correto. Registre OpenAPI como futuro. **Não altere a ADR-0015**" | Plano corrigido (§2.1, §2.5, cabeçalho e nota datada). **ADR-0015 intocada** |
| 6 | "pode iniciar a criação das skills na ordem 1 → 7, seguindo os critérios do §0.6" · "não autoriza merge, criação de PR ou início da 3.5" · "valide cada skill com evidências reais e apresente o diff completo para revisão antes de qualquer operação Git/GitHub não autorizada" | Skills 1 → 7 criadas e validadas; **nenhuma** operação Git/GitHub de escrita |

## 2. O que foi produzido (todos `.md`; nenhum Java, POM, teste, CI ou ADR)

| Skill | `SKILL.md` (linhas) | Doc de projeto (14 itens + CHANGELOG) | Validação real (resumo; detalhes no doc) |
|---|---|---|---|
| `architecture-boundaries` | 65 | [doc](../agent-kit/architecture-boundaries.md) | `-pl app -am test` verde (4+5+7+2 regras); violação controlada: `layersOnlyDependInward` e `interfacesDoNotDependOnDomain` falharam; removida; verde |
| `domain-modeling` | 45 | [doc](../agent-kit/domain-modeling.md) | `-pl domain verify` (24 testes, G1); PIT 23/24 (96%); grep de pureza com prova negativa |
| `application-use-cases` | 46 | [doc](../agent-kit/application-use-cases.md) | `-pl application -am verify` (G2); ITs de transação; **comando sem `-am` falhou** (O-28) |
| `persistence-and-migrations` | 45 | [doc](../agent-kit/persistence-and-migrations.md) | check de migrations: exit 0 limpo, **exit 1** com `V1` alterada e staged, exit 0 só no disco; 15/15 da suíte; restaurado |
| `api-contract` | 43 | [doc](../agent-kit/api-contract.md) | ITs HTTP verdes; `ErrorCode` sem `ProblemCode` → `ProblemCodeTest` falhou; restaurado |
| `testing-and-verification` | 56 | [doc](../agent-kit/testing-and-verification.md) | `clean verify` BUILD SUCCESS (G3 99,53%); Java 17 reprovado pelo enforcer; subida local sem `not eligible`; clean start OK |
| `secure-data-handling` | 48 | [doc](../agent-kit/secure-data-handling.md) | grep de literais nos dois sentidos; `.gitignore`; schema do `settings.json` 0 erros; gitleaks ausente |

Também: [docs/agent-kit/README.md](../agent-kit/README.md) (índice, como usar, consideradas e não criadas, checklist, validação) e ajustes em [foundations.md](../agent-kit/foundations.md) (§7) e [agent-kit-plan.md](../archive/agent-kit-plan.md).

## 3. Ocorrências do agente nesta etapa (detectadas pela própria verificação; não são intervenção humana)

- **O-28 — Comando de validação errado no `SKILL.md`.** O agente escreveu `./mvnw -pl application verify`; a execução real falhou (`Could not find artifact …people-domain:jar:0.1.0-SNAPSHOT`) por falta de `-am` (a mesma lição já estava no `AGENTS.md`). Corrigido no `SKILL.md` para `-pl application -am verify` e reexecutado (verde). **Nota:** um comando documentado só vale depois de executado.
- **O-29 — Padrão de grep de segredo com falso positivo.** A 1ª versão acusava `${POSTGRES_PASSWORD:-people}`; achado ao provar o grep nos dois sentidos; padrão corrigido e reprovado (violação detectada, formas permitidas não acusam) antes de entrar no `SKILL.md`.
- **Atalho impreciso `app/config`** (caminho inexistente) nos `SKILL.md` e docs; achado pelo verificador de referências; corrigido para "`config` (módulo `app`)".
- **Processo (sem efeito no repositório):** a 1ª tentativa de subir o jar usou o Java 17 padrão (`UnsupportedClassVersionError`, classe compilada para 21); refeita com o binário do Java 21. Um `export JAVA_HOME=… PATH=$JAVA_HOME/bin:$PATH` numa só linha não atualiza o `PATH` com o novo valor (o shell expande antes de atribuir); o Maven não foi afetado porque lê `JAVA_HOME`.

## 4. Observações **sem decisão** (achadas ao validar; nenhuma corrigida)

| Observação | Evidência | Quem decide |
|---|---|---|
| Aviso do Flyway na subida: H2 2.5.252 mais novo que a versão verificada (2.3.2) | log de subida do perfil `local`; busca nos docs sem registro prévio | autor (registrar ou ignorar) |
| `app.env`/`prod.env` **não** são ignorados pelo `.gitignore` (só `.env` e `.env.*`) | `git check-ignore` | autor |
| Seeds `R__*.sql` **não** são cobertos pelo check de migrations imutáveis (só `V*.sql`) | `scripts/check-migrations-immutable.sh` (regex `/V[0-9]+__`) | autor |
| Pureza do domínio (`Instant.now()`/`UUID.randomUUID()`) **não** tem regra ArchUnit; só um grep manual na skill | nenhuma regra em `architecture/` cita `now()`/`randomUUID` | autor (candidata a regra; ADR-0012) |
| Há `OpenApiConfiguration` (springdoc) e `LocalModeSmokeTest` verifica que o documento é **servido**; isso não é teste de contrato nem snapshot | `config` (módulo `app`), `LocalModeSmokeTest` | informativo (a skill 5 não o usa como verificação) |
| A ADR-0015 (revisão pessoal do autor) ainda cita `ArchitectureTest.applicationHasNoSpring` | [foundations §3](../agent-kit/foundations.md) | autor |
| PIT: 1 mutante sobrevive (23/24), contagem idêntica à da revisão do baseline (sobrevivente `hashCode`, F12); **identidade do sobrevivente de hoje não verificada** | log do PIT; AI_USAGE §7 (diário completo arquivado: `docs/archive/AI_USAGE-diario-completo-2026-12-11.md`) | autor, se quiser |

## 5. Comandos executados e resultado (Java 21.0.13.1; Copilot)

`./mvnw -B -pl app -am test` (BUILD SUCCESS; 24 + 11 + 3 + 46); `./mvnw -B -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false` (falha com violação; verde depois); `./mvnw -B -pl domain verify`; PIT do `domain`; `./mvnw -B -pl application verify` (**falhou**, O-28) e `-pl application -am verify` (verde); `scripts/check-migrations-immutable.sh`, `scripts/test-check-migrations-immutable.sh` (15/15); `./mvnw -B -pl interfaces -am test -Dtest=ProblemCodeTest …` (falha com violação; verde depois); `./mvnw -B clean verify` (BUILD SUCCESS, 50 s); `./mvnw -B validate` com Java 17 (reprovado, esperado); jar do `verify` em perfil `local` na porta 18080 (health UP, `POST /departments` 201; processo encerrado, porta livre); `scripts/verify-clean-start.sh "$PWD" --skip-compose` (OK; clonou o estado **commitado**); `jsonschema` 4.26.0 em venv temporário (removido) contra o schema do SchemaStore; verificador de referências temporário em `/tmp` (não versionado; 608 tokens, 0 falhas, com prova negativa).

## 6. Limitações

- **Não executados:** modo Compose do clean start; os casos 1–24 do §5.3 de [data-and-permissions](../agent-kit/data-and-permissions.md) no Claude Code (**PENDENTE — validação real no Claude Code**); gitleaks e shellcheck (não instalados).
- **Se o Claude Code carrega as skills** (descoberta em `.claude/skills/`) **não foi verificado**; o formato segue a documentação oficial lida em 2026-12-09.
- A validação prova que **referências e comandos existem e funcionam**, não que um agente produz código melhor com as skills. **Não há prova de uso** (Fase 4).
- Os registros foram escritos pelo próprio agente; a **aprovação do conteúdo é do autor**, que ainda não revisou o diff.
- Sem transcrição exportada; esta nota é reconstrução factual a partir dos comandos e logs.

## 7. Pós-commit: correção de registros (2026-12-09, 10:10)

Registro posterior, escrito depois do commit/push e da revisão do autor. As seções 1–6 acima **permanecem como escritas às ~08:40** (estado antes do commit).

### 7.1 Instruções do autor e operações Git realizadas

| Quando | Instrução do autor (literal) | O que o agente fez |
|---|---|---|
| 09:53 | "faça o commit e mande para o remote" | Conferiu `git fetch`, só `.md` no working tree e `git diff --check`; `git add -A`; **commit `cea473b`** (`docs(3.4): aprova o gate de fundamentação e cria as 7 skills v1 com o kit`) e `git push origin feat/phase-3-4-agent-skills` (`cbf38b5..cea473b`). Nenhum PR, merge, tag ou outra branch |
| 10:04 | "Faça uma correção final documental na branch […] sem alterar as 7 skills v1 nem refazer a implementação." · "faça novo commit e push" | Esta correção: só registros; as 7 `SKILL.md` e os 7 docs de projeto **não** foram alterados. Commit e push dela: ver `git log` (o hash não pode constar do próprio commit). Nenhum PR, merge, tag ou outra branch |

O pedido de 10:04 também listava "confirmação de que não houve novas operações Git remotas"; como o próprio pedido autorizou "novo commit e push", a confirmação precisa é: **as únicas operações remotas desta etapa são o push de `cea473b` (09:53) e o push do commit desta correção (10:04)**; nada além disso.

### 7.2 Estado remoto atual
`origin/feat/phase-3-4-agent-skills` = `cea473b` (antes deste commit de correção); `origin/main` = `9da76e6`; 0 PRs abertos. Os registros que diziam "HEAD `cbf38b5`" ou "sem commit/push" descreviam o estado **de ~08:45**, anterior ao commit de 09:53, e foram marcados como **histórico**.

### 7.3 Reconciliação da contagem
| Fonte | Arquivos | Inserções | Remoções |
|---|---|---|---|
| GitHub (`compare cbf38b5...cea473b`, via `gh api`) | **26** | **+932** | **−30** |
| `git diff --numstat cbf38b5 cea473b` (local) | 26 | 932 | 30 |
| Soma pré-commit (diffstat dos 10 arquivos modificados + `wc -l` dos 16 novos) | 10 + 16 = **26** | 91 + 841 = **932** | **30** |
| Contagem apontada na revisão do autor | 24 | +917 | −19 |

- **A contagem correta é 26 arquivos, +932/−30**: 10 modificados (+91/−30) e 16 novos (841 linhas: 7 `SKILL.md`, 7 docs de projeto, `docs/agent-kit/README.md` e esta nota). Os três métodos concordam (o GitHub e o `numstat` leem o mesmo commit; a soma pré-commit foi feita antes dele).
- **Origem de 24/+917/−19: não determinada.** Esses números **não constam de nenhum registro do repositório** (busca sem ocorrência) **nem de uma saída de comando desta sessão** que eu possa apontar; o relatório de entrega do agente informou 26 arquivos, +932/−30 depois do commit e `10 files changed, 91 insertions, 30 deletions` (só os arquivos já rastreados) antes dele.
- **Coincidência aritmética verificada, não causa:** 24/+917/−19 equivale **exatamente** ao total do commit **sem** `docs/archive/agent-kit-plan.md` (+10/−8) e `docs/archive/phase-3-plan.md` (+5/−3); entre todos os pares de arquivos do commit, é a **única** combinação que fecha a diferença (−2 arquivos, −15, −11). **Por que esses dois arquivos teriam ficado de fora da contagem apontada não foi determinado**; não se afirma que foi esse o motivo.

### 7.4 Ressalva preservada: clean start
O `scripts/verify-clean-start.sh "$PWD" --skip-compose` **clonou o estado commitado na hora (`cbf38b5`), não o working tree** com as skills; portanto o resultado `CLEAN START OK` valida a **aplicação** (build, testes unitários, subida local e smoke) **no commit anterior**, e **não valida as skills nem os documentos Markdown**. Isso **não foi reexecutado** sobre `cea473b` nesta correção (ela só altera `.md`). A validação das skills é a descrita em cada doc (referências e comandos executados, violações controladas, verificador de referências), **não** o clean start.

### 7.5 Status honesto, sem mudança
**Implementadas** na branch e **commitadas/publicadas** (`cea473b`); **validação documental reportada** (referências e comandos executados; ver §5); **revisão final do autor: pendente**; **não** mergeadas, **sem PR**; **PENDENTES:** execução real no Claude Code (inclui carregamento das skills e os casos 1–24 de permissões), **prova de uso** (Fase 4) e `kit-lint` (3.5, não iniciada).

## 8. Auditoria técnica independente da 3.4 (2026-12-09, 10:30 a 10:55)

Registro posterior. **Instrução do autor (10:28):** "Quero que você revise e trate os pontos identificados na auditoria técnica independente da Phase 3.4"; "Não quero uma reescrita desnecessária das 7 skills"; "Não faça commit, push, criação de PR, merge ou qualquer operação Git de escrita"; "Não declare a Phase 3.4 como operacionalmente aprovada se os testes reais de carregamento, invocação e permissões ainda não tiverem sido executados." O relatório da auditoria **não foi fornecido**: os pontos tratados são os listados na instrução. **Estado de partida:** `HEAD` = `origin/feat/phase-3-4-agent-skills` = `b6c3a6b` (`git fetch` feito), árvore limpa. **Esta rodada não commitou nem publicou nada** (as alterações estão no working tree).

### 8.1 Achados e tratamento

| # | Achado | Evidência | Tratamento | Estado |
|---|---|---|---|---|
| 2.1 | **Política de merge:** a ADR-0013 se contradiz (linha "Pergunta" ampliada inclui `gh pr merge`; linha "Negado" inclui "merge de PR"); `settings.json` tem `ask`; S21 de `safeguards-strategy` lista "merge" | leitura da ADR-0013 (l. 22–23, 40), `settings.json`, [data-and-permissions §3 a](../agent-kit/data-and-permissions.md) | **Nenhuma decisão tomada.** Proposta A/B/C com a alternativa mais segura (B, `deny`) e o custo (impede os merges delegados já praticados). ADR-0013 e `settings.json` **intactos** | **PENDENTE — decisão do autor** |
| 2.2 | **`Bash(git add *)` em `allow`:** `git add -A`/`.` coloca `app.env`/`prod.env` no índice (o `.gitignore` só cobre `.env` e `.env.*`); `git add -f` burla o `.gitignore`; o `ask` de `git commit` não mostra os arquivos | demonstração em repositório sintético em `/tmp` (comportamento do **Git**, não do Claude Code); [§3 o](../agent-kit/data-and-permissions.md) | Menor ajuste **proposto**: `deny` em `git add -f`/`--force` (+ `*.env` no `.gitignore`, convenção de conferir o índice). **Não** se restringe a migrations (o fluxo real usa `git add -A`). `settings.json` **intacto**; casos 25–27 adicionados ao §5.3 | **PENDENTE — decisão do autor**; efeito no Claude Code **PENDENTE** |
| 2.3 | **ADR-0015** citava `ArchitectureTest` (classe inexistente) e `ArchitectureTest.applicationHasNoSpring` | busca no código; 9 nomes verificados por `grep` | **Corrigido** (tabela §6.2 e §7), **só nomes de teste**, por pedido expresso do autor; decisão e status (`Proposta`) intocados | Feito (no working tree) |
| 2.4 | **Nota "terminando em §6":** não houve truncamento | `git log --follow`: a nota nasceu em `cea473b` com 72 linhas e **terminava** em "Sem transcrição exportada" (§6 era a última seção); `b6c3a6b` acrescentou o §7 (106 linhas); o remoto (`gh api`, ref `cea473b`) confere | **Nada a restaurar.** A leitura de "termina em §6" corresponde ao estado de `cea473b`; hoje a nota tem §7 e este §8 | Encerrado |
| 2.5 | **`/actuator/info`:** `management.info.env.enabled: true` | app local (jar do `verify`, perfil `local`, Java 21, porta 18081) com a variável **sintética** `INFO_SYNTHETIC_PROBE=valor-sintetico-teste`: `/actuator` expõe só `health` e `info`; `info` devolveu `{"synthetic":{"probe":"valor-sintetico-teste"},"people":{"mode":"…"}}`; `env`, `configprops`, `beans`, `mappings`, `heapdump`, `threaddump`, `loggers` → **404**; `health` sem detalhes | **Sem vazamento do que existe hoje** (só o `info.people.mode`, texto fixo). **Risco condicional comprovado:** qualquer variável de ambiente `INFO_*` aparece no `/actuator/info`. Sem autenticação (fora do escopo, ADR-0009). Mitigação mínima **proposta**, não aplicada: `management.info.env.enabled=false` no perfil padrão **exige** ajustar `LocalModeSmokeTest` (usa o `info`) — é alteração de código/configuração fora do escopo desta rodada | **PENDENTE — decisão do autor** |
| 3 | **Frontmatter YAML inválido** em `application-use-cases` | PyYAML 6.0.4: "mapping values are not allowed here"; doc do Claude Code: frontmatter malformado ⇒ skill sem metadados | **Corrigido** (`:` → `—`); as 7 passam no *parse*; verificador passou a fazer o *parse* | Corrigido; carregamento real **PENDENTE** |
| 3 | **`PATH="$JAVA_HOME/bin:$PATH"` no mesmo `export`** (6 skills) expande `$JAVA_HOME` antes de atribuí-lo | teste em `bash -c`: `PATH` começou por `/bin` | Removida a parte do `PATH` (o Maven só lê `JAVA_HOME`) | Corrigido |
| 3 | **Regra "Proibido: reutilizar `restore`"** em `domain-modeling` sem base além do javadoc | `.restore(` só em `DepartmentTest`; javadoc de `Department.restore` | Reformulada para o que o código sustenta | Corrigido |
| 3 | **Comandos das skills × `settings.json`:** `export JAVA_HOME=…` não está em nenhuma lista (pode pedir confirmação); `grep`, `git fetch`, `git check-ignore`, `python3` também não | comparação das regras `allow`/`ask` com os blocos "Como validar" | **Não alterado**: não é contradição, e o efeito real é inferência. Caso **S7** (README do kit §8) registra a verificação | **PENDENTE — Claude Code** |

### 8.2 Revisão estática das 7 skills

Verificador temporário (`/tmp`, **não versionado**; reconstruído nesta rodada e agora com *parse* YAML): **608 tokens em crase**, 7 `SKILL.md` com 43–65 linhas, `name` = pasta, `description` 435–524 caracteres sem `<`/`>`, links, ADRs, caminhos e identificadores **existem**; **0 falhas** depois das correções. **Não alterei skills sem problema identificado.** Conferido à mão: nomes das 9 regras ArchUnit citadas no código; comandos `make test-fast`/`format-check`, `scripts/*` e `-Dtest=… -Dsurefire.failIfNoSpecifiedTests=false` já executados na rodada anterior. **Limite:** análise estática; "o comando existe" ≠ "o agente o usa bem".

### 8.3 Claude Code real: **NÃO executado**

`claude` fora do `PATH`; sem binário em `/usr/local/bin`, `/opt/homebrew/bin` ou `~/.local/bin`; sem pacote npm global; sem extensão do VS Code. `~/.claude` e `Claude.app` **não** foram lidos nem acionados. **Nenhum** dos casos S1–S8 (descoberta, invocação das 7, diagnóstico arquitetural e de dados somente leitura, permissões 1–27) foi executado; **nada foi simulado**. O procedimento está pronto em [docs/agent-kit/README.md §8](../agent-kit/README.md). **A 3.4 NÃO está operacionalmente aprovada.**

### 8.4 Comandos desta rodada e resultados
`git fetch` + `git rev-parse` (HEAD = remota = `b6c3a6b`); `gh api` (nota no remoto); `git log --follow`; app local com sonda `INFO_*` (e encerrado; porta livre); repositório sintético de `git add` em `/tmp` (removido); `bash -c` do `export`; PyYAML 6.0.4 em venv temporário (removido) — **1 de 7 inválido → 7 de 7 válidos**; verificador de referências (608 tokens, 0 falhas); `grep` dos 9 nomes ArchUnit no código. **Não executei** `./mvnw verify` nesta rodada: só `.md` e `SKILL.md` foram alterados (nenhum Java, POM, teste ou CI).

### 8.5 Riscos residuais e decisões que dependem do autor *(itens 1 a 3 **resolvidos** pelo autor em 10:41, ver §9; o texto abaixo é o registro original)*
1. **Merge** (`ask` × `deny`): escolher A, B ou C ([§3 a](../agent-kit/data-and-permissions.md)) e alinhar ADR-0013 (acréscimo) e S21.
2. **`git add`**: aprovar (ou não) o `deny` de `git add -f`, o `*.env` no `.gitignore` e as convenções opcionais ([§3 o](../agent-kit/data-and-permissions.md)).
3. **Actuator**: aceitar o risco condicional de `INFO_*`, ou aprovar `info.env.enabled=false` com o ajuste correspondente de `LocalModeSmokeTest`.
4. **Validação real no Claude Code** (S1–S8): quem tiver a ferramenta; o caso 23 só em VM ou contêiner descartável.
5. Pendências herdadas: prova de uso (Fase 4), `kit-lint` (3.5, **não iniciado**; requisitos em [README do kit §9](../agent-kit/README.md)), procedência do `AGENTS.md`, G-24.
6. **Commit/push** destas correções: dependem de instrução explícita do autor.

## 9. Decisões do autor sobre merge, `git add` e Actuator (2026-12-09, 10:41 em diante)

Registro posterior. **Estado de partida:** `HEAD` = `origin` = `b0c1449` (commit e push da rodada de auditoria, autorizados às 10:39). **Esta rodada, até o momento do registro, não commitou nem publicou nada** (alterações no working tree). As decisões abaixo **resolvem** as pendências 1 a 3 do §8.5.

### 9.1 Instruções literais do autor
1. "ADR-0013: o agente Não pode executar merge de PR ou essa operação deve ficar sempre sob minha aprovação" — a frase admitia duas leituras; o agente **perguntou** e o autor respondeu: **"B: deny — o agente NÃO executa merge; só você"**.
2. "Sobre git add: aprovar a proteção contra `git add -f` e incluir `*.env` no `.gitignore`, depois de confirmar que isso não prejudica arquivos legítimos do projeto".
3. "Sobre ACTUATOR: desabilitar a exposição de variáveis de ambiente no endpoint, caso você não tenha uma necessidade explícita de publicar esses dados".

### 9.2 O que foi aplicado

| Decisão | Alteração | Evidência |
|---|---|---|
| Merge: `deny` | `.claude/settings.json`: `gh pr merge` saiu de `ask`; entraram em `deny` `Bash(gh pr merge)`, `Bash(gh pr merge *)` e `Bash(gh api *merge*)` (o `gh api *` genérico segue `ask`). ADR-0013: **acréscimo** datado (texto original intacto). `AGENTS.md` regra 2 e skill `secure-data-handling` (regra 6, gatilhos): o agente não executa merge. `data-and-permissions` §3 a, tabela §2 e casos 28–29 | JSON válido; schema SchemaStore **0 erros**; allow 20 / ask 40 / deny 36; **0 duplicatas**, 0 regras repetidas entre listas; exceção `Read(!.env.example)` continua depois das negações `Read` |
| `git add -f`: `deny` | `deny` em `git add -f`, `-f *`, `* -f`, `* -f *` e `*--force*` | idem; casos 25–26 atualizados |
| `*.env` no `.gitignore` | linha `*.env` antes de `!.env.example` | **Conferência de arquivos legítimos:** 0 arquivos rastreados passam a ser ignorados (`git ls-files -c -i --exclude-standard`); 0 não rastreados mudam de estado; no repositório sintético, `.env`, `.env.local`, `app.env`, `prod.env` e `docs/dev.env` ficam ignorados e `.env.example`, `.envrc`, `env.sh`, `environment.md`, `application-env.yml`, `src/env.yml` e `config/env/readme.md` **não** |
| Actuator | `management.info.env.enabled: false` em `application.yml`; novo `app/.../config/ExecutionModeInfo.java` (um `InfoContributor` que publica **só** `people.mode`); teste novo `LocalModeSmokeTest.infoEndpointPublishesOnlyTheExecutionMode` (propriedade sintética `info.probe.synthetic` não pode aparecer) | **Vermelho antes da correção** (`Expected no value at JSON path "$.probe" but found: {synthetic=valor-sintetico-de-teste}`), **verde depois** (5 testes); `./mvnw -B clean verify` **BUILD SUCCESS**: 24 + 11 + 3 + 47, G1/G2 atendidos, G3 = 99,53% (211/212), Spotless limpo |

**Sobre a condição "caso você não tenha necessidade explícita":** **há** uma necessidade explícita, mas só de **um** dado: o `info.people.mode`, que anuncia o modo de execução (salvaguarda EXE-10/ADR-0016, asserido por `LocalModeSmokeTest`). Por isso o contribuinte de ambiente (que publicava **toda** propriedade `info.*` e toda variável `INFO_*`) foi desligado e o modo passou a sair por um contribuinte próprio. O conteúdo de `/actuator/info` **não mudou** para o que já era publicado (`{"people":{"mode":"…"}}`).

### 9.3 Limites e pendências
- **Efeito real de `deny` de merge, de `git add -f` e de `gh api *merge*` no Claude Code: PENDENTE — validação real no Claude Code** (casos 25–29); `deny` de Bash **não é fronteira de segurança**: `git merge` local e comandos `gh` sem a palavra `merge` não são cobertos; `git add -Af` (flag combinada) não é coberto pelo padrão.
- Um `*.env` legítimo futuro exigirá `!` explícito no `.gitignore`.
- O `/actuator/info` segue **sem autenticação** (fora do escopo, ADR-0009); só `health` e `info` estão expostos.
- A rodada alterou **código** (`ExecutionModeInfo`, teste) e `application.yml`, por decisão expressa do autor sobre o Actuator; as 7 skills só mudaram na regra de merge/`git add -f` de `secure-data-handling`.
- Mantidos: Claude Code real **não executado**; a 3.4 **não** está operacionalmente aprovada; `kit-lint` (3.5) não iniciado; **commit/push** desta rodada dependem de instrução explícita.

## 10. Verificação de `git add -Af` e `git merge` local (2026-12-09, 11:06)

Registro posterior. **Estado de partida:** `HEAD` = `origin` = `1f0202b`. Instrução do autor (literal): "Verifique somente estes dois pontos"; `git add -Af` — "confirme se essa forma combinada consegue contornar as regras atuais de `deny`. Se conseguir, proponha e aplique a correção mínima, preservando o fluxo legítimo de staging"; `git merge` — "minha decisão é que o agente NÃO execute merge, nem de PR nem localmente. Verifique se `git merge` está efetivamente bloqueado […] Se não estiver, aplique a proteção"; "Não rode Maven novamente"; "Não altere outros pontos já revisados". A mensagem trazia também "Não faça commit, push, PR ou merge" **e** "Pode commitar e fazer o push" (instruções conflitantes); o agente **não** commitou e perguntou ao autor.

| Ponto | Resultado | Evidência |
|---|---|---|
| `git add -Af` contornava os `deny`? | **Sim.** `-Af`, `-fA` e `-uf` não casavam nenhum dos 5 `deny` e casavam o `allow` `git add *` | Git (repositório sintético em `/tmp`, removido): `git add -A` → `.gitignore`, `ok.txt`; `git add -Af` e `-fA` → **também `.env` e `app.env`**. Emulação estática das regras (aproximação do curinga documentado em <https://code.claude.com/docs/en/permissions>; **não** é o Claude Code) |
| Correção | 9 `deny` novos, com curinga só **depois** do `f`: `git add -f*` e `git add -Xf*` (X = `A u v n N p i e`) | emulação: os 14 comandos com `f` combinado e o merge negados; 18 comandos legítimos (`git add -A`, `.`, `-A docs/spec.md`, `-A infrastructure/.../Foo.java`, `-u`, `-v x`, `-N x`, `-p`, `-n -A`, `-- arquivo`, diretório de migrations, `git merge-base`, `status`, `diff`, `log`, `show`, `fetch`, `commit`) **inalterados**. `-A*f*` foi **descartado**: o `*` casa espaços e negaria `git add -A docs/foo.md` |
| `git merge` bloqueado? | **Não.** Não havia regra (nem `allow`, nem `deny`): caía no modo padrão (pergunta) | busca nas 3 listas; emulação |
| Proteção | `deny`: `git merge`, `git merge *`, `git -C * merge`, `git -C * merge *`, `git -c * merge`, `git -c * merge *` (a documentação diz que `git -C . push` não casa `git push *`; vale igual para `merge`) | emulação; `git merge-base` não afetado |

**Validação:** `settings.json` JSON válido; schema SchemaStore (jsonschema, venv temporário removido) **0 erros**; allow 20 / ask 40 / **deny 51** (era 36); **0 duplicatas**, 0 regras repetidas entre listas; `Read(!.env.example)` ainda depois das negações; `git diff --check` exit 0. **Maven não foi executado** (nenhuma mudança Java). Uma "falha" da emulação (`FOO=1 git merge x` apareceu como não negado) é limite do emulador: a documentação diz que `deny` casa **mesmo com atribuição de variável antes do comando**; **não** foi verificado no Claude Code.

**Limites e pendências:** (i) **não cobertos:** `git add -Anf`/`-vAf` (3+ letras com `f` fora da 1ª posição), `git pull` (merge implícito; **decisão do autor pendente**), `git --git-dir=… merge`, `sh -c 'git merge …'`; (ii) com `-C`/`-c`, mensagem de commit contendo ` merge ` também seria negada; (iii) **efeito real no Claude Code: PENDENTE — validação real no Claude Code** (casos 25, 26, 28, 29 e novos 30, 31, 32 de [data-and-permissions §5.3](../agent-kit/data-and-permissions.md)); `deny` de Bash não é fronteira de segurança; (iv) **commit/push** desta rodada: aguardando resposta do autor sobre a instrução conflitante.
