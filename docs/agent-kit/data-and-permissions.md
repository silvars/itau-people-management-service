# Dados que nunca chegam ao modelo e permissões do agente

> **Estado desta fatia (PR [#11](https://github.com/silvars/itau-people-management-service/pull/11)):** implementada na branch; validada no que o §5 lista; **não revisada nem aprovada pelo autor; não mergeada**. Antes do merge, este documento descreve uma proposta em revisão.
>
> Documento do kit (requisito KIT-05, fatia 3.3). **Fonte única das decisões: [ADR-0013](../adr/0013-data-handling-and-agent-permissions.md)** (status `Proposta`; não foi marcada como aceita). Este documento só mapeia a decisão para os arquivos [AGENTS.md](../../AGENTS.md) e [.claude/settings.json](../../.claude/settings.json) e registra limites e verificações. Em conflito, vale a ADR.

## 1. Dados que nunca chegam ao modelo

| Nunca | Em vez disso |
|---|---|
| CPF/documentos reais, dados bancários (conta, cartão, transações), dados pessoais identificáveis reais | dados **sintéticos** (domínio `example.test`, nomes marcados `(sintético)`) em código, testes, seeds, prompts e sessões |
| Dumps ou logs de produção; informação confidencial do banco além do enunciado | nenhum: não existem nesta máquina de desenvolvimento |
| Senhas, tokens, chaves privadas, `.env` reais | variáveis de ambiente; compose com `${VAR:-padrão-sintético}` (L3) |

Aplicação: regra 1 do `AGENTS.md` + `deny` de leitura em `settings.json` (§2). A proteção real não é a instrução: é não haver dado sensível no ambiente, revisão humana e (a implementar) gitleaks no CI e no pre-commit, ainda **pendente** (fatia de segurança do CI).

## 2. Permissões (`.claude/settings.json`, menor privilégio)

O Claude Code avalia **`deny`, depois `ask`, depois `allow`**; a primeira regra que casa decide, e um `allow` mais específico **não** abre exceção a um `deny`/`ask`. Qualquer comando não listado cai no comportamento padrão (pergunta). Sintaxe conferida na [documentação oficial](https://code.claude.com/docs/en/permissions) em 2026-12-08.

| Decisão da ADR-0013 | Regras no `settings.json` |
|---|---|
| **Permitido**: ler/editar o repo; `./mvnw`; `docker compose` local; git local | `allow`: `Edit(/**)` (todo o projeto), `./mvnw`, `make`, scripts do repo (`smoke`, `verify-clean-start`, checagens de migrations), `docker compose`, `git status/diff/log/show/add`, `gh pr view/checks/list/diff`, `gh run list/view` |
| **Pergunta**: `git push`, `gh pr create`, docker fora do compose, dependências novas; **D3-08**: também `git commit`, `git tag`, `gh pr merge` | `ask`: `git commit`, `git push`, `git tag`, `gh pr create`, `gh pr merge`, `gh api`, subcomandos `docker` fora do compose, `Edit(pom.xml)`, `pip/pip3/npm/brew/sdk install` |
| **Negado**: ler `.env*`, `**/secrets/**`, `~/.ssh`, `~/.aws` | `deny`: `Read(.env)`, `Read(.env.*)` (exceto `.env.example`), `Read(secrets/**)`, `Read(~/.ssh/**)`, `Read(~/.aws/**)` |
| **Negado**: `git push --force`, `rm -rf` fora do repo, `curl`/`wget`, deploy | `deny`: formas de force push (`--force*`, `-f`, `+refspec`); `rm -rf`/`-fr` em `/`, `~`, `..`, `$HOME`; `curl`, `wget`; `kubectl`, `helm`, `terraform`, `aws`, `gcloud`, `az` |
| **Negado**: `git reset --hard` fora de branch própria; merge de PR | ver §3 (a) e (b) |

Um `deny` de leitura também bloqueia `Edit`/`Write` do mesmo caminho. Um `ask`/`deny` não pode ser sobrescrito por `allow`; por isso `docker` é tratado por subcomando (§3 e).

## 3. Interpretações que precisam da sua revisão

a. **Merge**: a ADR-0013 lista "merge de PR" em `deny` e o registro D3-08 manda `gh pr merge` para `ask`. `deny` venceria `ask` e impediria o merge até sob instrução explícita, então prevalece o registro **mais recente (D3-08)**: `ask`. O que impede merge sem instrução é o `ask` + a regra 2 do `AGENTS.md` + a proteção da `main` (UI, do autor). `gh api *` também é `ask`, porque o endpoint de merge contornaria o `ask` de `gh pr merge`.
b. **`git reset --hard`**: a ADR nega "fora de branch própria", o que a sintaxe não consegue expressar; ficou em `ask` (a confirmação humana decide), não em `deny`.
c. **`rm -rf` fora do repo**: não há regra "fora do repo". Foram negados os alvos óbvios (`/`, `~`, `..`, `$HOME`) e qualquer outro `rm -rf` fica em `ask`.
d. **`curl`/`wget` negados** (ADR: "externos") também bloqueiam chamadas a `localhost` pelo agente; use `make smoke` / `scripts/smoke.sh` (permitidos), que chamam `curl` por dentro.
e. **Docker**: como `ask` vence `allow`, não dá para escrever "`docker *` pergunta, `docker compose *` permite". Os subcomandos de risco (`run`, `exec`, `build`, `pull`, `push`, `login`, `rm`, `rmi`, `image`, `container`, `volume`, `network`, `system`) estão em `ask`; os demais caem no padrão (pergunta).
f. **Deploy**: a ADR diz "qualquer deploy" sem lista; foram negadas as CLIs usuais de nuvem/orquestração. O projeto não tem deploy hoje.
g. **`Edit(/**)`** em vez de `Edit(*)`: a documentação avisa que `Edit(*)` pode ser lido como o nome da ferramenta sem restrição de diretório em versões antigas; `/**` ancora no diretório do projeto. Escritas em caminhos protegidos (`.git`, `.claude`) continuam exigindo confirmação.
h. **`Edit(pom.xml)` em `ask`** implementa "dependências novas" para um projeto Maven (qualquer edição de POM pergunta, inclusive de versão).
i. **Fora do escopo**: sandbox, hooks do Claude Code e `permissions.disable*` (evolução da ADR-0013).

## 4. Limites (o que isto **não** garante)

- Regras de Bash casam o **texto do comando**; **não são fronteira de segurança** (a documentação diz o mesmo). Exemplos que um `deny` não pega: `/usr/bin/curl …`, `sh -c 'curl …'`, `git -C . push …`, `git -c push.default=… push`.
- `Read` deny cobre as ferramentas de arquivo do agente (melhor esforço); um subprocesso (script Python/Node, `grep -r` no diretório do arquivo) ainda pode ler arquivos negados.
- Configurações pessoais (`.claude/settings.local.json`, ignorado pelo Git) e do usuário existem fora desta revisão.
- Instruções do `AGENTS.md` orientam o modelo, **não são aplicadas**; só as regras de permissão são aplicadas pela ferramenta.
- A proteção real continua sendo: nenhum dado sensível no ambiente + revisão humana + CI.

## 5. Estado da verificação (fatos, sem extrapolar)

| Verificação | Estado |
|---|---|
| `settings.json` é JSON válido e **passa no schema oficial** (SchemaStore `claude-code-settings`), 0 erros | executado em 2026-12-08 |
| Sem regra duplicada nem repetida entre `allow`/`ask`/`deny`; entradas exigidas pela ADR-0013 e pelo D3-08 presentes | executado (script descartável, não commitado) |
| Sintaxe das regras e `CLAUDE.md` com `@AGENTS.md` conforme a documentação oficial | conferido na documentação |
| **Efeito real das regras no Claude Code** (que `git push` pergunte, que `curl` seja negado, etc.) | **não verificado**: a sessão que produziu isto usa o GitHub Copilot CLI, que não carrega `.claude/settings.json`. Verificação pelo autor no Claude Code fica **pendente** |
| Presença dos `deny`/`ask` exigidos validada automaticamente | **pendente**: `kit-lint` é da fatia 3.5 |
| **Procedência do texto de `AGENTS.md`** | O texto foi **reproduzido do bloco de instruções que a sessão de implementação já carregava** (origem declarada: `AGENTS.md` na raiz), e não redigido do zero; a comparação foi visual. O arquivo **não existia** no repositório antes desta fatia (`git log --all -- AGENTS.md` só o encontra no checkpoint local do turno 7 e em `2637ad5`). O agente só confirmou que os alvos `make` e os links citados existem. Quem escreveu o texto original e quando: **não comprovado**; confirmação do autor pendente. Registro: [nota de sessão](../ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md) |
| Revisão do autor / aprovação / merge | **não ocorreram** até este registro |
| CI do PR #11 | `build-test`, `quality` e SonarCloud *success* no commit `2637ad5` (run `48214556039`); não cobre o efeito das permissões |
| gitleaks / teste de ausência de PII | **pendente** (outras fatias) |

## 6. Como alterar

Mudança de permissão ou de lista de dados proibidos passa por revisão humana e, se mudar a decisão, pela ADR-0013 (acréscimo, sem apagar o histórico). Um erro real de permissão/dados vira regra aqui **antes** de virar texto no `AGENTS.md` (ADR-0012).
