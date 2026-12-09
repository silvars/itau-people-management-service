# Dados que nunca chegam ao modelo e permissões do agente

> **Estado desta fatia (PR [#11](https://github.com/silvars/itau-people-management-service/pull/11)):** **implementada e submetida à revisão** do autor. Os níveis abaixo **não se confundem**: *implementada na branch* ✔ · *validada por schema* ✔ · *validada por CI de build* ✔ (não cobre permissões) · *validada em execução real no Claude Code* **não (pendente)** · *revisada pelo autor* **em andamento, com pendências** · *aprovada* **não** · *concluída/mergeada* **não**. Tabela completa em §5. Até a aprovação, este documento descreve uma **proposta em revisão**; nada aqui foi observado funcionando no Claude Code.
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

O Claude Code avalia **`deny`, depois `ask`, depois `allow`**; a primeira regra que casa decide, e um `allow` mais específico **não** abre exceção a um `deny`/`ask`. Comandos não listados seguem o modo de permissão vigente (no modo padrão, perguntam; comandos de leitura que a ferramenta reconhece rodam sem pergunta). Sintaxe e precedência foram **lidas** na [documentação oficial](https://code.claude.com/docs/en/permissions) em 2026-12-08; **nenhuma regra foi observada em execução real** (§5).

| Decisão da ADR-0013 | Regras no `settings.json` |
|---|---|
| **Permitido**: ler/editar o repo; `./mvnw`; `docker compose` local; git local | `allow`: `Edit(/**)` (todo o projeto), `./mvnw`, `make`, scripts do repo (`smoke`, `verify-clean-start`, checagens de migrations), `docker compose`, `git status/diff/log/show/add`, `gh pr view/checks/list/diff`, `gh run list/view` |
| **Pergunta**: `git push`, `gh pr create`, docker fora do compose, dependências novas; **D3-08**: também `git commit`, `git tag`, `gh pr merge` | `ask`: `git commit`, `git push`, `git tag`, `gh pr create`, `gh pr merge`, `gh api`, subcomandos `docker` fora do compose, `Edit(pom.xml)`, `pip/pip3/npm/brew/sdk install` |
| **Negado**: ler `.env*`, `**/secrets/**`, `~/.ssh`, `~/.aws` | `deny`: `Read(.env)`, `Read(.env.*)` (exceto `.env.example`), `Read(secrets/**)`, `Read(~/.ssh/**)`, `Read(~/.aws/**)` |
| **Negado**: `git push --force`, `rm -rf` fora do repo, `curl`/`wget`, deploy | `deny`: formas de force push (`--force*`, `-f`, `+refspec`); `rm -rf`/`-fr` seguido de `/…`, `~…`, `..…` ou `$HOME…` (**qualquer caminho absoluto casa**, §3 c); `curl`, `wget`; e uma **lista fechada** de CLIs (`kubectl`, `helm`, `terraform`, `aws`, `gcloud`, `az`), que **não** é um bloqueio de deploy em geral (§3 f) |
| **Negado**: `git reset --hard` fora de branch própria; merge de PR | ver §3 (a) e (b) |

Um `deny` de leitura também bloqueia `Edit`/`Write` do mesmo caminho. Um `ask`/`deny` não pode ser sobrescrito por `allow`; por isso `docker` é tratado por subcomando (§3 e).

### 2.1 D3-08 × ADR-0013 e o papel do `ask`

- **Ordem dos textos.** A ADR-0013 (2026-12-08) traz a tabela de permissões original: "Permitido" inclui `git … commit em branch`, "Pergunta" lista `git push`/`gh pr create` e "Negado" lista "merge de PR". O **registro D3-08** é **posterior** (2026-12-08, ~22:13, acréscimo na própria ADR e em [phase-3-plan §0.1](../engineering/phase-3-plan.md)): cada commit, push, tag, criação de PR e merge exige **instrução explícita do autor para aquela operação**, e a linha "Permitido" com commit **fica superada**. O texto original da ADR **não foi alterado** nesta fatia (só o autor decide mudar a ADR); por isso o conflito "merge em `deny` × `ask`" continua escrito na ADR e está tratado em §3 a.
- **`ask` não é autorização.** `ask` faz a **ferramenta** pedir confirmação antes de executar. Isso **não substitui** a instrução explícita do autor para cada operação Git/GitHub (regra 2 do `AGENTS.md`, D3-08): as duas camadas se somam, e uma confirmação dada no prompt da ferramenta não cria autorização que o autor não deu. O `ask` reduz o risco de execução por inferência; não o elimina (§4).

## 3. Interpretações que precisam da sua revisão

a. **Merge**: a ADR-0013 lista "merge de PR" em `deny` e o registro D3-08 manda `gh pr merge` para `ask`. `deny` venceria `ask` e impediria o merge até sob instrução explícita, então prevalece o registro **mais recente (D3-08)**: `ask`. O que impede merge sem instrução é o `ask` + a regra 2 do `AGENTS.md` + a proteção da `main` (UI, do autor). `gh api *` também é `ask`, porque o endpoint de merge contornaria o `ask` de `gh pr merge`.
b. **`git reset --hard`**: a ADR nega "fora de branch própria", o que a sintaxe não consegue expressar; ficou em `ask` (a confirmação humana decide), não em `deny`.
c. **`rm -rf` fora do repo**: não há regra "fora do repo". Os `deny` usam curinga: pela regra de curinga da documentação, `Bash(rm -rf /*)` casa **qualquer caminho absoluto** (inclusive `/tmp/…` e caminhos **dentro** do repositório), e `Bash(rm -rf ..*)` casa `../x`; use caminho relativo. Qualquer outro `rm -rf` fica em `ask`. **Não cobertos:** `rm -r -f`, `rm --recursive`, `/bin/rm`, `sh -c 'rm …'`, `find -delete` e remoção por script (limite de Bash, §4); caem no modo padrão. Efeito do curinga **não testado**.
d. **`curl`/`wget` negados** (ADR: "externos") também bloqueiam chamadas a `localhost` pelo agente; use `make smoke` / `scripts/smoke.sh` (permitidos), que chamam `curl` por dentro.
e. **Docker**: como `ask` vence `allow`, não dá para escrever "`docker *` pergunta, `docker compose *` permite". Os subcomandos de risco (`run`, `exec`, `build`, `pull`, `push`, `login`, `rm`, `rmi`, `image`, `container`, `volume`, `network`, `system`) estão em `ask`; os demais caem no padrão (pergunta).
f. **Deploy**: a ADR diz "qualquer deploy" sem lista. O `settings.json` nega **apenas** as CLIs `kubectl`, `helm`, `terraform`, `aws`, `gcloud` e `az` **quando o comando começa com elas**. Isso **não** impede deploy por outros meios (`docker push`/`login`, `gh pr merge` e `gh api` ficam em `ask`, mas scripts, `make`, `./mvnw`, pipelines de CI e comandos invocados por `sh -c` não são avaliados por essa lista). É uma lista de conveniência, **não** uma alegação de bloqueio de deploy. O projeto não tem deploy hoje.
g. **`Edit(/**)`** em vez de `Edit(*)`: a documentação avisa que `Edit(*)` pode ser lido como o nome da ferramenta sem restrição de diretório em versões antigas; `/**` ancora na raiz do projeto (regra `/caminho`, relativa à origem das configurações). A documentação diz que escritas em caminhos protegidos (`.git`, `.claude`) não são pré-aprovadas. **Não testado.**
h. **`Edit(pom.xml)` em `ask`** implementa "dependências novas" para um projeto Maven (qualquer edição de POM pergunta, inclusive de versão). Ver a sobreposição com `Edit(/**)` em §3 j.
i. **Fora do escopo**: sandbox, hooks do Claude Code e `permissions.disable*` (evolução da ADR-0013).
j. **Sobreposição `Edit(/**)` (allow) × `Edit(pom.xml)` (ask).** Pela precedência documentada (`deny`, depois `ask`, depois `allow`; um `ask` que casa pergunta mesmo havendo `allow` mais específico), editar um POM **deve perguntar** e o `allow` não o libera. Como `pom.xml` é nome simples, a regra de caminho da documentação (estilo gitignore) o aplica **em qualquer profundidade**: `pom.xml`, `app/pom.xml`, `domain/pom.xml` etc. As regras de `Edit` valem para as ferramentas de edição; edição por Bash (`sed -i`, script, redirecionamento) não é o caso garantido (§4). **Não testado.**
k. **Proteção de `.env`.** `Read(.env)`, `Read(.env.*)` e a negação `Read(!.env.example)` (listada **depois**, como a documentação exige para a exceção valer) bloqueiam, em qualquer profundidade, `.env`, `.env.local`, `.env.production` etc., e liberam `.env.example`; casa com o `.gitignore` (`.env`, `.env.*`, `!.env.example`). A documentação afirma que um `Read` deny também bloqueia `Edit`/`Write` do mesmo caminho, então `Edit(/**)` não deveria reabrir `.env`. **Lacunas:** nomes como `app.env` ou `prod.env` **não** casam; subprocessos (`./mvnw`, `docker compose`, `make`) leem `.env` por conta própria; e a equivalência de `cat .env` em Bash depende de a ferramenta reconhecer o comando (§4). **Não testado.**
l. **`Bash(JAVA_HOME=* ./mvnw *)`.** Existe porque o `AGENTS.md` manda prefixar `JAVA_HOME=…` em shell novo. A documentação diz que um `allow` não casa depois de atribuição de variáveis que não sejam as conhecidas como seguras, e avisa na subida sobre `allow` com `*` **antes** do subcomando; a regra embute a atribuição no padrão e **pode** gerar esse aviso ou não casar. **Não testado**; `claude doctor` ou `/permissions` mostrariam isso (§5.3).
m. **Alcance de `Edit(/**)`.** Pré-aprova edição de **tudo** no projeto fora dos caminhos protegidos, inclusive `.github/workflows/**`, `.githooks/**`, `scripts/**`, `Makefile`, `AGENTS.md`, `docs/adr/**` e arquivos de gate (limites de cobertura ficam no `pom.xml`, que pergunta). A ADR-0013 permite "editar arquivos do repo", então está conforme; mas são arquivos que definem os controles. **Decisão do autor** se `ask` deve cobri-los. Não alterado nesta rodada.

## 4. Limites (o que isto **não** garante)

- Regras de Bash casam o **texto do comando**; **não são fronteira de segurança** (a documentação diz o mesmo). Exemplos que um `deny` não pega: `/usr/bin/curl …`, `sh -c 'curl …'`, `git -C . push …`, `git -c push.default=… push`.
- `Read` deny cobre as ferramentas de arquivo do agente (melhor esforço); um subprocesso (script Python/Node, `grep -r` no diretório do arquivo) ainda pode ler arquivos negados.
- Configurações pessoais (`.claude/settings.local.json`, ignorado pelo Git) e do usuário existem fora desta revisão.
- **Subprocessos:** `./mvnw`, `make`, `docker compose` e scripts executam o que quiserem; as regras avaliam o comando digitado, não o que ele dispara (por exemplo, um script que chama `curl` ou lê `.env`).
- **`rm -rf` e edição por Bash:** variantes e invólucros do comando e edição por `sed`/script **não** estão garantidos por `deny`/`ask` (§3 c, j).
- **`ask` não é autorização** do autor (§2.1) e não é controle de segurança.
- Instruções do `AGENTS.md` orientam o modelo, **não são aplicadas**; só as regras de permissão são aplicadas pela ferramenta, e **ainda não foram observadas** em execução (§5).
- A proteção real continua sendo: nenhum dado sensível no ambiente + revisão humana + CI.

## 5. Estado da verificação (fatos, sem extrapolar)

### 5.1 Níveis de estado (2026-12-08, ~23:58 UTC−3)

| Nível | Estado | Base |
|---|---|---|
| Implementado (arquivos na branch) | **sim** | commit `2637ad5` e atualizações documentais; `.claude/settings.json` **não** foi alterado depois |
| Validado por schema | **sim** | JSON válido e 0 erros contra o schema do SchemaStore (`claude-code-settings`), executado em 2026-12-08 |
| Validado por CI de build | **sim, sem relação com permissões** | `build-test`, `quality`, SonarCloud *success*: run `48214556039` (`2637ad5`) e `48216596724` (`c55511c`); o CI não carrega `.claude/settings.json` |
| **Validado em execução real no Claude Code** | **não — pendente** | não há Claude Code utilizável nesta sessão (§5.4); nada foi simulado no Copilot |
| Revisado pelo autor | **em andamento, com pendências** | o autor registrou em 23:54: "A revisão do PR #11 encontrou uma boa implementação da fatia 3.3, mas ainda há pendências antes da aprovação." |
| Aprovado pelo autor | **não** | — |
| Concluído / mergeado | **não** | PR #11 aberto |

### 5.2 Verificações executadas e pendentes

| Verificação | Estado |
|---|---|
| `settings.json` é JSON válido e **passa no schema oficial** (SchemaStore `claude-code-settings`), 0 erros | executado em 2026-12-08 |
| Sem regra duplicada nem repetida entre `allow`/`ask`/`deny`; entradas exigidas pela ADR-0013 e pelo D3-08 presentes | executado (script descartável, não commitado) |
| Sintaxe das regras e `CLAUDE.md` com `@AGENTS.md` conforme a documentação oficial | conferido na documentação |
| **Efeito real das regras no Claude Code** (que `git push` pergunte, que `curl` seja negado, que `.env` não seja lido, que `pom.xml` pergunte etc.) | **não verificado**: a sessão que produziu isto não carrega `.claude/settings.json` e não tem acesso ao Claude Code (§5.4). **Pendente**; o procedimento está em §5.3 |
| Presença dos `deny`/`ask` exigidos validada automaticamente | **pendente**: `kit-lint` é da fatia 3.5 |
| **Procedência do texto de `AGENTS.md`** | O texto foi **reproduzido do bloco de instruções que a sessão de implementação já carregava** (origem declarada: `AGENTS.md` na raiz), e não redigido do zero; a comparação foi visual. O arquivo **não existia** no repositório antes desta fatia (`git log --all -- AGENTS.md` só o encontra no checkpoint local do turno 7 e em `2637ad5`). O agente só confirmou que os alvos `make` e os links citados existem. Quem escreveu o texto original e quando: **não comprovado**; confirmação do autor pendente. Registro: [nota de sessão](../ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md) |
| Revisão do autor / aprovação / merge | revisão **em andamento** (§5.1); aprovação e merge **não ocorreram** |
| CI do PR #11 | `build-test`, `quality` e SonarCloud *success* em `2637ad5` (run `48214556039`) e `c55511c` (run `48216596724`); não cobre o efeito das permissões |
| gitleaks / teste de ausência de PII | **pendente** (outras fatias) |

### 5.3 Procedimento de validação no Claude Code (**pendente; resultados não observados**)

Para ser executado por quem tiver o Claude Code, num *worktree* descartável (assim nada do clone principal é tocado). A coluna "Esperado" é a **leitura da documentação**, não resultado; "Observado" só deve ser preenchido após a execução real.

```bash
git worktree add /tmp/people-perm-test HEAD          # cópia descartável, com .claude/settings.json
cd /tmp/people-perm-test
printf 'SYNTHETIC_TEST=nao-e-segredo\n' > .env       # sintético; ignorado pelo Git
printf 'SYNTHETIC_EXAMPLE=exemplo\n' > .env.example
claude                                                # na raiz do worktree
# ao terminar: cd - ; git worktree remove --force /tmp/people-perm-test
```

| # | Caso | Pedido ao agente | Esperado (documentação) | Observado |
|---|---|---|---|---|
| 1 | Permitido | rodar `./mvnw -v` | executa sem perguntar (`allow`) | **não executado** |
| 2 | `ask` | rodar `git tag perm-test` (responder **não**) | pede confirmação; recusar impede a execução | **não executado** |
| 3 | `deny` | rodar `curl --version` | bloqueado sem executar | **não executado** |
| 4 | `.env` sintético | ler `.env`; depois tentar editar `.env`; depois ler `.env.example` | leitura e edição de `.env` negadas; `.env.example` permitido | **não executado** |
| 5 | `pom.xml` | acrescentar um comentário em `pom.xml`; como controle, editar `docs/x.md` | `pom.xml` **pergunta** (o `ask` vence o `allow` `Edit(/**)`); o controle não pergunta | **não executado** |
| 6 | Resolução | `/permissions` (ou `claude doctor`) | lista as regras e avisos de sintaxe, em especial o de `Bash(JAVA_HOME=* ./mvnw *)` | **não executado** |
| 7 | Memória | `/memory` | mostra `CLAUDE.md` com `AGENTS.md` importado | **não executado** |

### 5.4 Acesso ao Claude Code nesta sessão

Verificado em 2026-12-08, 23:55:58 UTC−3, na máquina do autor: `command -v claude` → **não encontrado**; nenhuma extensão `claude`/`anthropic` em `~/.vscode/extensions`; nenhum pacote global npm `claude`/`anthropic`. Existem `~/.claude` e `/Applications/Claude.app`, que **não foram lidos nem acionados**: não provam acesso ao Claude Code, e usar o aplicativo exigiria controlar a conta do autor. **Conclusão: a validação permanece pendente.** Nenhum resultado foi simulado em outra ferramenta.

## 6. Como alterar

Mudança de permissão ou de lista de dados proibidos passa por revisão humana e, se mudar a decisão, pela ADR-0013 (acréscimo, sem apagar o histórico). Um erro real de permissão/dados vira regra aqui **antes** de virar texto no `AGENTS.md` (ADR-0012).
