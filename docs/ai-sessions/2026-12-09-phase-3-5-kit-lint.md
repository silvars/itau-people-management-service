# Sessão — Fase 3.5: `kit-lint`, `agent-kit-maintenance` e aplicação única ao kit

> Registro escrito a partir dos comandos executados nesta sessão (saída colada abaixo, não reconstituída de memória). **Não há transcrição exportada nem sanitizada** desta sessão (mesma limitação já registrada nas notas da 3.1–3.4). Relação com notas anteriores: [3.4 — skills v1](2026-12-09-phase-3-4-skills-v1.md), [3.3 — encerramento e início da 3.4](2026-12-09-phase-3-3-closure-and-3-4-start.md). Índice do kit: [docs/agent-kit/README.md](../agent-kit/README.md).

## Metadados

| Item | Valor |
|---|---|
| Ferramenta / modelo | Agente assistente usando Copilot SDK no VS Code (identidade declarada na própria sessão) |
| Branch / base | `main` (local), sem commit/push/PR nesta sessão — todas as mudanças ficaram no working tree *(histórico; superado — ver §10: commit `e5dc7e3`, branch `feat/phase-3-5-kit-lint`, PR [#13](https://github.com/silvars/itau-people-management-service/pull/13) aberto, sem merge)* |
| Skills usadas para construir | **Nenhuma.** `kit-lint` e `agent-kit-maintenance` foram **criados** nesta sessão; `agent-kit-maintenance` foi **aplicada uma vez**, depois de criada, à revisão das 7 skills já existentes (não à sua própria construção) |
| Docker | Disponível nesta sessão (`docker info` OK) — permitiu rodar `./mvnw -B clean verify` completo ao final |
| Export | Não houve |

## 1. Ponto de partida (verificado nesta sessão, não assumido do histórico de conversa)

Antes de qualquer alteração, os arquivos reais foram lidos (não o histórico de chat): `docs/engineering/phase-3-plan.md` (§0.6–0.8, §3.5, §5), `docs/engineering/agent-kit-plan.md` (§2.9, §5, §6), `docs/agent-kit/README.md`, `AGENT_EXECUTION.md` (§6), `AI_USAGE.md`, `.github/workflows/ci.yml`, `.githooks/pre-commit`, `.claude/settings.json` e as 7 skills + 7 docs de projeto. Confirmado: `scripts/kit-lint.py`, fixtures, `agent-kit-maintenance`, integração de CI/pre-commit **não existiam**; `main` continha só as 7 skills v1 da fatia 3.4 (mergeada).

## 2. `scripts/kit-lint.py` — o que foi implementado

Só biblioteca padrão do Python (`argparse`, `json`, `re`, `pathlib`, `dataclasses`) — sem dependência externa, confirmado por leitura do próprio arquivo (nenhum `import` fora da stdlib). 818 linhas.

### Parser YAML do frontmatter
Não é regex disfarçado de parser: implementa mapeamento de bloco (1 nível de aninhamento, como `metadata:` → `version`/`owner`), escalares com aspas simples/duplas, e a regra real do **YAML 1.2 §7.3.3** (estilo *plain*) de que um escalar simples não pode conter `": "` nem terminar em `":"` — é exatamente a classe do bug **O-31** já registrado em `AI_USAGE.md` (um `description` inválido que "passava" num verificador por regex). Confirmado por fixture (§4, caso "YAML inválido").

### Regras implementadas
| Grupo | Regra |
|---|---|
| Frontmatter | `name` = pasta; `description` presente, ≤ 1.536 caracteres, sem `<`/`>`; `metadata.version`/`owner` presentes |
| Tamanho | `SKILL.md` ≤ 150 linhas não vazias (phase-3-plan §3.5) |
| Estrutura | H1 presente; seções "Quando aplicar", "Como validar", "Relação com outras skills", "Evoluir e manter" presentes e com ≥ 30 caracteres de conteúdo (não "vazias") |
| Referências | links relativos resolvem; `ADR-NNNN` citada tem `docs/adr/NNNN-*.md`; identificador/arquivo entre crases existe em algum lugar do repositório **fora do próprio kit** (prova negativa já descrita em `docs/agent-kit/README.md §6.1`); lista de exceções documentadas (`docs/api/openapi.json`, `application/problem+json`, `TmpNow.java`, `TMP_UNMAPPED_CODE`) |
| Achados citados | `F#` resolve em `baseline-findings.md`; `O-#`/`Intervenção N` em `AI_USAGE.md`; `L#` em `clean-code-lessons.md`; `G#` em `quality-gates.md` |
| Comandos | `./mvnw -pl <módulo>` exige `<módulo>/pom.xml`; `make <alvo>` exige o alvo no `Makefile`; `scripts/*.sh` exige o arquivo |
| Documento de projeto | `docs/agent-kit/<skill>.md` existe; 14 itens numerados 1–14; seção "Fundamentação" com pelo menos um `**R**`/`**P**`/`**N**`; CHANGELOG com ≥ 1 linha de dado e "Evidência de origem" não vazia em todas |
| Índice | toda pasta de skill aparece em `docs/agent-kit/README.md` e vice-versa |
| Simetria | se A cita B em "Relação com outras skills", B cita A de volta, a menos que A **ou** B se declare "Transversal" |
| `settings.json` | JSON válido; `permissions.deny` contém `Read(*.env)`, `git add -f`, `gh pr merge`, `gh api *merge*`, `git merge` |

### Saída
`ERROR <arquivo>: <mensagem>` para bloqueante, `WARN` para aviso (nenhum aviso emitido até agora); exit code 1 se houver `ERROR`, senão 0. Determinístico (sem rede, sem hora do sistema, listas ordenadas).

### Limite documentado
Existência ≠ corretude da conclusão, nem que o comando citado **funciona** (só que o alvo existe). Caminhos abreviados/ilustrativos (ex.: `organization/usecase/CreateDepartment`, convenção já usada nas 7 skills) **não são** verificados como caminho de arquivo literal — só nome de arquivo com extensão reconhecida, ou identificador isolado sem espaço, são checados. Essa calibração veio de rodar o lint contra o kit real e corrigir os falsos positivos (ver §3).

## 3. Calibração contra o kit real (dogfooding)

Primeira execução contra as 7 skills reais: **21 erros**, quase todos falsos positivos (frases com espaço dentro de crases tratadas como identificador único, comentário `#` dentro de bloco bash confundido com heading Markdown, aspas literais e flags de CLI como `-DskipTests` tratadas como identificador, `@RestControllerAdvice` falhando por causa de `\b` antes de um caractere não alfanumérico). Cada falso positivo foi corrigido no código do lint (não escondido/ignorado) e documentado em comentário no próprio `kit-lint.py`. Após as correções:

```
$ python3 scripts/kit-lint.py
1 erro(s), 0 aviso(s)
ERROR .claude/skills/secure-data-handling/SKILL.md: relação assimétrica: 'secure-data-handling' cita 'architecture-boundaries', mas 'architecture-boundaries' não cita 'secure-data-handling' de volta (e 'architecture-boundaries' não está marcada como transversal)
```

Este **não é um falso positivo**: é um achado real de documentação (ver §6).

## 4. `scripts/test-kit-lint.sh` — fixtures positivas e negativas

Mesmo padrão de `scripts/test-check-migrations-immutable.sh` (repositório/kit temporário, mutação de 1 coisa por caso, `trap` de limpeza). Fixture "boa": 2 skills de exemplo (`sample-skill-a`, `sample-skill-b`), simétricas, com ADR, achado `F1`/`L1`, `O-1`, `Intervenção 1`, módulo Maven, alvo de `Makefile` e script próprios — isolada em `mktemp -d`, **não toca** `.claude/skills` nem `docs/agent-kit` reais.

14 casos (1 positivo + 13 negativos), cobrindo exatamente os quatro citados pelo plano (seção vazia, referência quebrada, relação assimétrica, falha sem evidência) mais os pedidos explicitamente nesta tarefa:

```
$ /bin/bash scripts/test-kit-lint.sh
== caso bom (sem mutação)
  ok    kit de exemplo, sem violação, passa (exit 0)
== frontmatter
  ok    YAML inválido (': ' em escalar simples) (exit 1, mensagem encontrada)
  ok    'name' divergente da pasta (exit 1, mensagem encontrada)
  ok    skill sem 'description' (exit 1, mensagem encontrada)
== referências
  ok    ADR citada que não existe (exit 1, mensagem encontrada)
  ok    identificador citado que não existe em lugar nenhum do repositório (exit 1, mensagem encontrada)
== comandos
  ok    comando cita alvo de Makefile inexistente (exit 1, mensagem encontrada)
== índice
  ok    skill ausente do índice (exit 1, mensagem encontrada)
== settings.json
  ok    regra de segurança obrigatória ausente em settings.json (exit 1, mensagem encontrada)
== tamanho
  ok    SKILL.md acima do limite de linhas (exit 1, mensagem encontrada)
== estrutura
  ok    seção obrigatória vazia/curta demais (exit 1, mensagem encontrada)
== CHANGELOG
  ok    linha de CHANGELOG sem evidência de origem (exit 1, mensagem encontrada)
== simetria
  ok    relação assimétrica entre skills (exit 1, mensagem encontrada)
== achado sem evidência rastreável
  ok    identificador de achado sem evidência rastreável (exit 1, mensagem encontrada)

14 passaram, 0 falharam
```

`shellcheck` **não está instalado localmente** nesta máquina (`command -v shellcheck` falhou); não foi instalado sem autorização (regra de menor privilégio). O job `quality` do CI já roda `shellcheck --severity=warning scripts/*.sh .githooks/pre-commit`, glob que cobre `scripts/test-kit-lint.sh` automaticamente — **execução real no GitHub Actions ainda não observada** (sem push nesta sessão) *(histórico; superado — ver §10: `shellcheck` rodou e passou no job `quality` do run [48362360685](https://github.com/silvars/itau-people-management-service/actions/runs/48362360685))*.

## 5. `agent-kit-maintenance` — criação

`.claude/skills/agent-kit-maintenance/SKILL.md` (46 linhas) + `docs/agent-kit/agent-kit-maintenance.md` (14 itens, Fundamentação tipo **N** — "derivada de política/necessidade", sem falha real fabricada, conforme `phase-3-plan.md §0.8`). Checklist de 11 passos para criar/alterar skill; procedimento de aposentadoria registrado como esqueleto (nenhuma skill foi aposentada ainda). Relação marcada **"Transversal"** (trata do kit em si, não do sistema) — decisão espelhada no `kit-lint`: uma skill transversal fica isenta de exigir simetria em ambos os sentidos (ver §6).

## 6. Aplicação única de `agent-kit-maintenance` ao kit existente

Seguindo o próprio checklist da skill recém-criada, ela foi aplicada (não para se construir, mas para revisar as 7 skills já existentes):

1. **Rodar `kit-lint` contra o kit real** (§3): 1 violação real, não fabricada — `secure-data-handling` cita `architecture-boundaries` na relação, mas o inverso não existia, e `architecture-boundaries` não está marcada "Transversal" (a única exceção documentada hoje é `testing-and-verification`).
2. **Correção mínima e registrada**: acrescentada uma frase em [`architecture-boundaries/SKILL.md`](../../.claude/skills/architecture-boundaries/SKILL.md) ("`secure-data-handling` também se aplica aqui (não contornar os controles de permissão ao mover/criar código)"), com entrada de CHANGELOG em [`docs/agent-kit/architecture-boundaries.md`](../agent-kit/architecture-boundaries.md) citando esta sessão como evidência. Nenhuma outra decisão já aprovada pelo autor foi alterada.
3. **Reexecução do `kit-lint`** após a correção e após a criação da própria `agent-kit-maintenance`: ver §7 (resultado final).
4. **Nenhuma outra violação de conteúdo** encontrada nas 7 skills originais (frontmatter, seções, CHANGELOG, comandos, índice e `settings.json` — todos verdes).
5. **Pendência preservada, não fabricada como resolvida**: carregamento real das 8 skills em Claude Code/Copilot CLI continua **PENDENTE — validação real em ferramenta nativa de skills**, porque nenhuma destas ferramentas esteve disponível nesta sessão (mesma limitação já registrada em `docs/agent-kit/README.md §8` para a 3.4).

## 7. Integração ao CI e ao pre-commit

- `.github/workflows/ci.yml`, job `quality`: adicionados os passos `kit-lint (frontmatter, referências e consistência do kit)` (`python3 scripts/kit-lint.py`) e `Testes do kit-lint (fixtures positivas e negativas)` (`scripts/test-kit-lint.sh`), depois do ShellCheck existente. `ubuntu-latest` (Ubuntu 24.04) traz Python 3.12.3 pré-instalado — confirmado na documentação oficial do runner (`actions/runner-images`, lida nesta sessão), sem precisar de `actions/setup-python`. Nenhum job ou critério existente foi removido ou enfraquecido.
- `.githooks/pre-commit`: novo bloco que roda `python3 scripts/kit-lint.py` quando há arquivo em `.claude/skills/`, `docs/agent-kit/` ou `.claude/settings.json` no commit; degrada com aviso (não bloqueia) se `python3` estiver ausente — mesmo padrão já usado para Spotless e migrations (D3-07).
- **Testado localmente de verdade** (não só "deveria funcionar"): instalado `core.hooksPath=.githooks` temporariamente, staged o novo `SKILL.md` de `agent-kit-maintenance`, executado `./.githooks/pre-commit` diretamente (sem criar commit):
  ```
  [pre-commit] kit-lint (Agent Engineering Kit)...
  4 erro(s), 0 aviso(s)
  ERROR docs/agent-kit/agent-kit-maintenance.md: link relativo não resolve: ../ai-sessions/2026-12-09-phase-3-5-kit-lint.md
  ...
  [pre-commit] kit-lint reprovou. Corrija a skill/doc acima e tente de novo.
  exit:1
  ```
  (Os 4 erros eram o link para esta própria nota de sessão, que ainda não existia no momento do teste — confirma que o hook roda e bloqueia de verdade, não um "deveria".) Arquivo destagado depois; `core.hooksPath` removido ao final, restaurando o estado anterior do clone local.
- **Execução real no GitHub Actions**: não observada nesta sessão (sem push/PR autorizado) *(histórico; superado — ver §10)*.

## 8. Validação final (após todos os arquivos criados, incluindo esta nota)

```
$ python3 scripts/kit-lint.py
OK: kit-lint sem violações bloqueantes em /Users/rodrigo/Development/Workspace/itau-people-management-service
```

```
$ /bin/bash scripts/test-kit-lint.sh
14 passaram, 0 falharam
```

```
$ ./.githooks/pre-commit   # (com o SKILL.md de agent-kit-maintenance staged de novo)
[pre-commit] kit-lint (Agent Engineering Kit)...
OK: kit-lint sem violações bloqueantes em ...
```

`./mvnw -B clean verify` (confirma que nada em `domain`/`application`/`infrastructure`/`interfaces`/`app` foi afetado — esta fatia não tocou código Java, POM nem ADR):
```
[INFO] Reactor Summary for people-management-service 0.1.0-SNAPSHOT:
[INFO] people-management-service .......................... SUCCESS
[INFO] people-domain ...................................... SUCCESS
[INFO] people-application .................................. SUCCESS
[INFO] people-infrastructure ............................... SUCCESS
[INFO] people-interfaces .................................... SUCCESS
[INFO] people-app ........................................... SUCCESS
[INFO] BUILD SUCCESS
```
`app`: 47 testes (18 regras ArchUnit inclusas), G3 = 99,53% (211/212) — idêntico ao baseline anterior à fatia.

## 9. O que ficou pendente (sem fabricar conclusão)

> *Tabela escrita antes do commit/push/PR desta fatia. Ver §10 para o estado após a revisão do autor — a linha de CI foi resolvida; as demais permanecem.*

| Pendência | Estado |
|---|---|
| Carregamento real das 8 skills em Claude Code ou Copilot CLI | **PENDENTE** — nenhuma ferramenta nativa de skills disponível nesta sessão |
| `kit-lint`/`test-kit-lint.sh` verdes no GitHub Actions | **Não observado** — nenhum push/PR nesta sessão; só execução local *(histórico; superado — ver §10: run [48362360685](https://github.com/silvars/itau-people-management-service/actions/runs/48362360685), `quality` pass)* |
| *Golden tasks*, *violation injection* em CI, `event-driven-outbox` | **Fora de escopo** (Fase 4/5), não iniciados, por decisão explícita do plano e da instrução desta tarefa |
| Aposentadoria de skill | Procedimento documentado, **nunca exercido** (nenhuma skill foi aposentada) |
| `shellcheck` local | **Não executado** (ferramenta ausente; instalar exigiria autorização não pedida nesta tarefa) *(execução real confirmada no CI — ver §10 e §4)* |

## 10. Atualização pós-revisão (2026-12-09, ~14:33) — commit, push, PR e CI real

O autor revisou a PR e considerou a implementação do `kit-lint`, das fixtures e da integração de CI **tecnicamente aprovada**, pedindo nesta rodada só correções documentais (as marcações "histórico; superado" acima e esta seção). **Sem merge** — decisão do autor, explicitamente reservada para depois.

- **Commit**: `e5dc7e3`, branch `feat/phase-3-5-kit-lint` (criada a partir de `main` em `d846a53`).
- **Push**: `git push -u origin feat/phase-3-5-kit-lint`.
- **PR**: [#13](https://github.com/silvars/itau-people-management-service/pull/13), aberto via `gh pr create --base main --head feat/phase-3-5-kit-lint`, estado `OPEN`, **sem merge**.
- **CI real** (run [48362360685](https://github.com/silvars/itau-people-management-service/actions/runs/48362360685), `gh run view 48362360685 --json status,conclusion` → `{"conclusion":"success","status":"completed"}`):
  ```
  SonarCloud Code Analysis   pass   19s
  build-test                 pass   1m24s
  quality                    pass   12s
  ```
  Log do job `quality` conferido linha a linha (`gh run view 48362360685 --job 148512098573 --log`): `ShellCheck (warning ou pior)` rodou sem nenhum código `SC####` reportado; `kit-lint (frontmatter, referências e consistência do kit)` → `OK: kit-lint sem violações bloqueantes`; `Testes do kit-lint (fixtures positivas e negativas)` → `14 passaram, 0 falharam`, mesma saída da execução local (§4). Isto é a 1ª vez que o `kit-lint` roda de fato no GitHub Actions, não só localmente.
- **Não alterado nesta rodada**: nenhuma linha de código do lint, nenhuma fixture nova, nenhum teste adicional — escopo restrito a correção documental e rastreabilidade, por instrução explícita do autor.
- **Continua pendente, não fabricado como concluído**: carregamento real das 8 skills em Claude Code ou Copilot CLI (nenhuma ferramenta nativa disponível nesta sessão); aprovação final e merge da PR #13 (decisão exclusiva do autor).
