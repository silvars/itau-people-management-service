# Dados que nunca chegam ao modelo e permissões do agente

> **Estado desta fatia (PR [#11](https://github.com/silvars/itau-people-management-service/pull/11)):** **implementada e revisada**; **merge autorizado pelo autor em 2026-12-09 (00:27), condicionado aos critérios de conclusão, atendidos com ressalva; PR #11 mergeada (`9da76e6`, 00:34:56)**; as regras de `.claude/settings.json` foram **revisadas e ajustadas** conforme as decisões do autor de 2026-12-09, 00:15 (§2.2). Os níveis abaixo **não se confundem**: *implementada na branch* ✔ · *validada por schema* ✔ · *validada por CI de build* ✔ (não cobre permissões) · *validada em execução real no Claude Code* **não (pendente)** · *revisada pelo autor* **sim** · *aprovada*: regras sim, fatia por autorização de merge · *concluída sem pendências* **não** (a confirmação do merge é o commit de merge da PR #11 na `main`). Tabela completa em §5. Nada aqui foi observado funcionando no Claude Code: a validação real é uma **ressalva explícita**.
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
| **Permitido**: ler/editar o repo; `./mvnw`; `docker compose` local; git local | `allow`: `Edit(/**)` (todo o projeto, **exceto** os arquivos de controle que têm `ask`, abaixo), `./mvnw`, `JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem" ./mvnw *` (regra **exata**, §3 l), `make`, scripts do repo (`smoke`, `verify-clean-start`, checagens de migrations), `docker compose`, `git status/diff/log/show/add`, `gh pr view/checks/list/diff`, `gh run list/view` |
| **Pergunta**: `git push`, `gh pr create`, docker fora do compose, dependências novas; **D3-08**: também `git commit`, `git tag` (`gh pr merge` saiu de `ask` em 2026-12-09, ver §3 a) | `ask`: `git commit`, `git push`, `git tag`, `gh pr create`, `gh api`, subcomandos `docker` fora do compose, `Edit(pom.xml)`, `pip/pip3/npm/brew/sdk install`; **guardas de edição** dos arquivos de controle: `.github/**`, `.githooks/**`, `scripts/**`, `Makefile`, `mvnw`, `mvnw.cmd`, `AGENTS.md`, `CLAUDE.md`, `docs/adr/**`, `.gitignore`, testes ArchUnit, `Dockerfile`, `docker-compose.yml` (§3 m) |
| **Negado**: ler `.env*`, `**/secrets/**`, `~/.ssh`, `~/.aws` | `deny`: `Read(*.env)`, `Read(.env.*)` e, **por último**, a exceção `Read(!.env.example)`; `Read(secrets/**)`, `Read(~/.ssh/**)`, `Read(~/.aws/**)` |
| **Negado**: `git push --force`, `rm -rf` fora do repo, `curl`/`wget`, deploy | `deny`: formas de force push (`--force*`, `-f`, `+refspec`); `rm -rf`/`-fr` seguido de `/…`, `~…`, `..…` ou `$HOME…` (**qualquer caminho absoluto casa**, §3 c); `curl`, `wget`; e uma **lista fechada** de CLIs (`kubectl`, `helm`, `terraform`, `aws`, `gcloud`, `az`), que **não** é um bloqueio de deploy em geral (§3 f) |
| **Negado**: `git reset --hard` fora de branch própria; **merge de PR** (**aplicado em 2026-12-09**: `gh pr merge` e `gh api *merge*` em `deny`); `git add -f` | ver §3 (a), (b) e (o) |

Um `deny` de leitura também bloqueia `Edit`/`Write` do mesmo caminho. Um `ask`/`deny` não pode ser sobrescrito por `allow`; por isso `docker` é tratado por subcomando (§3 e).

### 2.1 D3-08 × ADR-0013 e o papel do `ask`

- **Ordem dos textos.** A ADR-0013 (2026-12-08) traz a tabela de permissões original: "Permitido" inclui `git … commit em branch`, "Pergunta" lista `git push`/`gh pr create` e "Negado" lista "merge de PR". O **registro D3-08** é **posterior** (2026-12-08, ~22:13, acréscimo na própria ADR e em [phase-3-plan §0.1](../engineering/phase-3-plan.md)): cada commit, push, tag, criação de PR e merge exige **instrução explícita do autor para aquela operação**, e a linha "Permitido" com commit **fica superada**. O texto original da ADR **não foi alterado** nesta fatia (só o autor decide mudar a ADR); por isso o conflito "merge em `deny` × `ask`" continua escrito na ADR e está tratado em §3 a.
- **`ask` não é autorização.** `ask` faz a **ferramenta** pedir confirmação antes de executar. Isso **não substitui** a instrução explícita do autor para cada operação Git/GitHub (regra 2 do `AGENTS.md`, D3-08): as duas camadas se somam, e uma confirmação dada no prompt da ferramenta não cria autorização que o autor não deu. O `ask` reduz o risco de execução por inferência; não o elimina (§4).

### 2.2 Decisões do autor sobre as regras (2026-12-09, 00:15) e o que foi aplicado

Contagem em `.claude/settings.json`: `allow` 20, `ask` 41 (eram 28), `deny` 28.

| # | Decisão do autor | Situação |
|---|---|---|
| 1 | Remover `Bash(JAVA_HOME=* ./mvnw *)`; usar a regra **exata** `Bash(JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem" ./mvnw *)`, mantendo o fluxo do `AGENTS.md`; **não** migrar para `settings.local.json` nesta fase; registrar que a regra exata depende de validação real | **aplicada**; validação real **pendente** (casos 8–11) |
| 2 | Manter o comportamento atual de remoção (**R0**); **não** aplicar R1 nem R2; registrar R2 como proposta futura, pois altera `rm -rf /*` de `deny` duro para confirmação; não executar comandos destrutivos na validação | **aplicada** (as 10 regras de `rm` ficaram idênticas); R2 em §7 |
| 3 | `ask` para B1–B10: `.github/**`, `.githooks/**`, `scripts/**`, `Makefile`, `mvnw`/`mvnw.cmd`, `AGENTS.md`/`CLAUDE.md`, `docs/adr/**`, `.gitignore`, regras ArchUnit, `Dockerfile`/`docker-compose.yml` | **aplicada** (13 padrões) |
| 4 | `Read(*.env)` preservando a exceção `.env.example` na ordem correta; **sem** regras para segredos fora do repositório nesta fase | **aplicada** (`Read(.env)` → `Read(*.env)`) |
| 5 | **Não** aplicar o pacote C nem alterar `disableBypassPermissionsMode` | **respeitada**; itens em §7 |
| 6 | Incluir os casos 8–23 no §5.3, todos pendentes; o caso 23 só em VM ou contêiner descartável; não usar Copilot como substituto do Claude Code | **aplicada** (§5.3; acrescentei o caso 24 para as guardas sem caso próprio) |

## 3. Interpretações que precisam da sua revisão

a. **Merge — DECIDIDO pelo autor em 2026-12-09: opção B (`deny`).** O agente **não executa** merge, **nem de PR nem local (`git merge`)**; só o autor (o autor estendeu a decisão ao merge local em 2026-12-09, 11:06). Aplicado em `.claude/settings.json`: `Bash(gh pr merge)` e `Bash(gh pr merge *)` saíram de `ask` e entraram em `deny`; `Bash(gh api *merge*)` em `deny` (o `gh api *` genérico segue `ask`). Registrado na ADR-0013 por acréscimo. **Merge local (2026-12-09, 11:06):** antes, `git merge` **não tinha regra nenhuma** (nem `allow` nem `deny`: caía no modo padrão, que pergunta; **não** estava bloqueado — verificado por emulação estática das regras). Agora em `deny`: `Bash(git merge)`, `Bash(git merge *)` e as formas com opção global `Bash(git -C * merge)`, `Bash(git -C * merge *)`, `Bash(git -c * merge)`, `Bash(git -c * merge *)` (a documentação avisa que `git -C . push` não casa `git push *`; o mesmo vale para `merge`). `git merge-base` (só leitura) **não** é afetado. **Custo conhecido:** com `-C`/`-c`, qualquer comando com ` merge ` no texto (ex.: mensagem de commit) também é negado. **Limites:** `deny` de Bash cobre a forma usual do comando (não é fronteira de segurança); **não cobertos:** `git pull` (faz fetch + merge; hoje cai no modo padrão, **decisão do autor pendente**), `--git-dir`/`--work-tree` antes do subcomando, `sh -c 'git merge …'`, e variações do `gh` que não contenham `merge`; efeito real **PENDENTE — validação real no Claude Code** (casos 28, 29 e 32). O texto abaixo é o **histórico** da análise anterior (estado até 2026-12-09, 10:40), mantido para rastreabilidade.

   *(Histórico)* **Merge**: a ADR-0013 lista "merge de PR" em `deny` e o registro D3-08 manda `gh pr merge` para `ask`. `deny` venceria `ask` e impediria o merge até sob instrução explícita, então prevalece o registro **mais recente (D3-08)**: `ask`. O que impede merge sem instrução é o `ask` + a regra 2 do `AGENTS.md` + a proteção da `main` (UI, do autor). `gh api *` também é `ask`, porque o endpoint de merge contornaria o `ask` de `gh pr merge`.

   **Reconciliação proposta (2026-12-09, a pedido da auditoria independente; histórico, resolvida pela decisão B acima).** A divergência é entre **texto** e **configuração**; a configuração (`ask`) e o `AGENTS.md` (regra 2) estão de acordo entre si e com a prática registrada (o agente mergeou #5–#8, #10 e #11 sob instrução explícita), enquanto dois textos dizem o contrário: a **própria ADR-0013 se contradiz** (a linha "Pergunta", ampliada pelo registro D3-08, inclui `gh pr merge`; a linha "Negado" inclui "merge de PR") e a linha S21 de [safeguards-strategy](../engineering/safeguards-strategy.md) lista "merge" entre o que o `settings.json` protege. **A intenção não está inequívoca**; nada foi decidido nem alterado (ADR-0013 e `settings.json` intactos).

   | Opção | Configuração | Efeito | Fica inconsistente |
   |---|---|---|---|
   | **A — manter `ask`** (o que está aplicado) | `Bash(gh pr merge *)` e `Bash(gh api *)` em `ask` | o agente pode propor o merge; a ferramenta pede confirmação **e** a regra 2 do `AGENTS.md` exige instrução explícita do autor (a confirmação **não** a substitui) | a tabela "Negado" da ADR-0013 e a linha S21: precisariam de um acréscimo à ADR (só o autor decide) |
   | **B — `deny` (alternativa mais segura)** | mover `Bash(gh pr merge *)` para `deny` (e manter `gh api *` em `ask`, ou também `deny`) | o agente **não** consegue iniciar o merge; só o autor, pela UI ou pelo próprio terminal; o fluxo "autorizo o merge" passa a ser executado por ele | a prática já adotada (merges #10 e #11 feitos pelo agente) deixa de ser possível; exige o autor em todo merge |
   | **C — `deny` só até a 3.5 ou com `kit-lint`** | como B, com o `kit-lint` (3.5) verificando a presença da regra escolhida | a regra deixa de depender de revisão humana | depende de implementar a 3.5 |

   **Recomendação mais segura: B**, por ser a única que **impede** (em vez de pedir) o merge e por coincidir com o texto original da ADR-0013. **O custo é operacional e é do autor pesar.** Qualquer que seja a escolha, o texto divergente (ADR-0013 por acréscimo, S21 e esta tabela) deve ser alinhado **depois** da decisão. Efeito real de `deny` × `ask`: **PENDENTE — validação real no Claude Code**.
b. **`git reset --hard`**: a ADR nega "fora de branch própria", o que a sintaxe não consegue expressar; ficou em `ask` (a confirmação humana decide), não em `deny`.
c. **`rm -rf` fora do repo** — **R0 mantido por decisão do autor (2026-12-09).** Não há regra "fora do repo". Os `deny` usam curinga: pela regra de curinga da documentação, `Bash(rm -rf /*)` casa **qualquer caminho absoluto** (inclusive `/tmp/…` e caminhos **dentro** do repositório; é um falso positivo conhecido, e um `deny` não pode ser aprovado no prompt), e `Bash(rm -rf ..*)` casa `../x`; use caminho relativo. Qualquer outro `rm -rf` fica em `ask`. **Não cobertos:** `rm -r -f`, `rm --recursive`, `/bin/rm`, `sh -c 'rm …'`, `find -delete` e remoção por script (limite de Bash, §4); caem no modo padrão. Efeito do curinga **não testado**. A alternativa **R2** (deny exato + `ask rm *`), que troca o `deny` duro de `rm -rf /*` por confirmação, **não foi aplicada**: §7.
d. **`curl`/`wget` negados** (ADR: "externos") também bloqueiam chamadas a `localhost` pelo agente; use `make smoke` / `scripts/smoke.sh` (permitidos), que chamam `curl` por dentro.
e. **Docker**: como `ask` vence `allow`, não dá para escrever "`docker *` pergunta, `docker compose *` permite". Os subcomandos de risco (`run`, `exec`, `build`, `pull`, `push`, `login`, `rm`, `rmi`, `image`, `container`, `volume`, `network`, `system`) estão em `ask`; os demais caem no padrão (pergunta).
f. **Deploy**: a ADR diz "qualquer deploy" sem lista. O `settings.json` nega **apenas** as CLIs `kubectl`, `helm`, `terraform`, `aws`, `gcloud` e `az` **quando o comando começa com elas**. Isso **não** impede deploy por outros meios (`docker push`/`login`, `gh pr merge` e `gh api` ficam em `ask`, mas scripts, `make`, `./mvnw`, pipelines de CI e comandos invocados por `sh -c` não são avaliados por essa lista). É uma lista de conveniência, **não** uma alegação de bloqueio de deploy. O projeto não tem deploy hoje.
g. **`Edit(/**)`** em vez de `Edit(*)`: a documentação avisa que `Edit(*)` pode ser lido como o nome da ferramenta sem restrição de diretório em versões antigas; `/**` ancora na raiz do projeto (regra `/caminho`, relativa à origem das configurações). A documentação diz que escritas em caminhos protegidos (`.git`, `.claude`) não são pré-aprovadas. **Não testado.**
h. **`Edit(pom.xml)` em `ask`** implementa "dependências novas" para um projeto Maven (qualquer edição de POM pergunta, inclusive de versão). Ver a sobreposição com `Edit(/**)` em §3 j.
i. **Fora do escopo**: sandbox, hooks do Claude Code e `permissions.disable*` (evolução da ADR-0013).
j. **Sobreposição `Edit(/**)` (allow) × `Edit(pom.xml)` (ask).** Pela precedência documentada (`deny`, depois `ask`, depois `allow`; um `ask` que casa pergunta mesmo havendo `allow` mais específico), editar um POM **deve perguntar** e o `allow` não o libera. Como `pom.xml` é nome simples, a regra de caminho da documentação (estilo gitignore) o aplica **em qualquer profundidade**: `pom.xml`, `app/pom.xml`, `domain/pom.xml` etc. A mesma precedência vale para as guardas de §3 m. As regras de `Edit` valem para as ferramentas de edição; edição por Bash (`sed -i`, script, redirecionamento) não é o caso garantido (§4). **Não testado** (casos 5, 15, 16, 24).
k. **Proteção de `.env`** (decisão do autor, 2026-12-09). `Read(*.env)`, `Read(.env.*)` e a negação `Read(!.env.example)` (listada **por último**, como a documentação exige para a exceção valer) bloqueiam, em qualquer profundidade, `.env`, `app.env`, `prod.env`, `.env.local`, `.env.production` etc., e liberam `.env.example`; casa com o `.gitignore` (`.env`, `.env.*`, `!.env.example`). Em gitignore o `*` pode casar vazio, então `*.env` cobre também o arquivo exato `.env` [inferido; caso 12]. A documentação afirma que um `Read` deny também bloqueia `Edit`/`Write` do mesmo caminho, então `Edit(/**)` não deveria reabrir `.env`; `.env.example` continua editável. **Lacunas:** segredos **fora** do repositório (`~/.config/gh`, `~/.m2/settings.xml` etc.) **não** foram incluídos (decisão do autor; §7); subprocessos (`./mvnw`, `docker compose`, `make`) leem `.env` por conta própria; e a equivalência de `cat .env` em Bash depende de a ferramenta reconhecer o comando (§4). **Não testado.**
l. **`JAVA_HOME` (decisão do autor, 2026-12-09).** O `AGENTS.md` manda prefixar `JAVA_HOME=…` em shell novo. A regra anterior, `Bash(JAVA_HOME=* ./mvnw *)`, **foi removida**: o `*` antes de `./mvnw` é o caso do aviso documentado (`has a wildcard before the rest of the command`; a regra continua ativa, só avisa) e aceitaria qualquer texto antes do comando (por exemplo `JAVA_TOOL_OPTIONS=-javaagent:… ./mvnw`), reabrindo o que a documentação restringe: um `allow` não casa depois de atribuição de variável que não seja "segura". No lugar entrou a regra **exata** `Bash(JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem" ./mvnw *)`: sem curinga antes do comando, só esse `JAVA_HOME`. **Dependências:** a versão repete a do `.sdkmanrc` e a do `AGENTS.md` (três lugares; se divergirem, a regra deixa de casar e o comando **pergunta**: falha segura); quem não usa SDKMAN recebe prompt. **Ainda depende de validação real:** se um texto com aspas e `$HOME` casa literalmente [inferido], e se o aviso some (casos 8–11). Não foi usado `settings.local.json` nem `sdk env` nesta fase; a documentação confirma que um `env` de configuração alcança todo subprocesso, mas **não** diz se o init do SDKMAN no `~/.zshrc` o sobrescreve (§7).
m. **Guardas de edição (B1–B10; decisão do autor, 2026-12-09).** `Edit(/**)` pré-aprova a edição de tudo no projeto fora dos caminhos protegidos pela ferramenta (`.git`, `.claude`, `.mvn` etc.). Passaram a ter `ask` os arquivos que definem ou executam os controles: `Edit(/.github/**)`, `Edit(/.githooks/**)`, `Edit(/scripts/**)`, `Edit(/Makefile)`, `Edit(/mvnw)`, `Edit(/mvnw.cmd)`, `Edit(/AGENTS.md)`, `Edit(/CLAUDE.md)`, `Edit(/docs/adr/**)`, `Edit(/.gitignore)`, `Edit(/app/src/test/java/br/com/itau/people/architecture/**)`, `Edit(/docker-compose.yml)`, `Edit(/Dockerfile)` (padrão `/caminho` = relativo à raiz do projeto). **O que isto é:** visibilidade contra o enfraquecimento de gates (regra 4 do `AGENTS.md`), **não** fronteira de segurança: com `./mvnw *` em `allow`, código escrito pelo agente roda no build sem prompt. Todas são classe "recomendado". Atrito medido nas fatias 3.1–3.3 (10 commits, 53 arquivos): `scripts/` 3 commits, `.github/` 2, `.githooks/` 2, ArchUnit 2, `Makefile` 1, `AGENTS.md` 1, `CLAUDE.md` 1; `docs/adr/`, `.gitignore`, compose/Dockerfile e `mvnw` 0 (piso: essas fatias construíram os controles). **Não testado.**

n. **Sobreposições intencionais entre regras** (correção: uma versão anterior deste documento e do diário dizia que não havia sobreposição entre `allow`/`ask`/`deny`; havia só ausência de **duplicata literal**). Por análise estática do **texto** das regras (aproximação: o casamento real é do Claude Code), há 27 pares com sobreposição provável, mais dois casos de nome simples/negação:

| Grupo | Regras que se sobrepõem | Resolução esperada |
|---|---|---|
| 1 | `allow` `Edit(/**)` × os 13 `ask` de guardas (`.github`, `.githooks`, `scripts`, `Makefile`, `mvnw`, `mvnw.cmd`, `AGENTS.md`, `CLAUDE.md`, `docs/adr`, `.gitignore`, ArchUnit, compose, `Dockerfile`) e × `Edit(pom.xml)` (nome simples, em qualquer profundidade) | `ask` vence `allow` [D]; efeito [P] |
| 2 | `ask` `Bash(git push *)` × 6 `deny` de force push (`*--force*`, `-f`, `-f *`, `* -f`, `* -f *`, `* +*`) | `deny` vence `ask` [D]; efeito [P] |
| 3 | `ask` `Bash(rm -rf *)` e `Bash(rm -fr *)` × 8 `deny` com curinga (`/*`, `~*`, `..*`, `$HOME*`, nas duas ordens de flag) | `deny` vence `ask` [D]; efeito [P] |
| 4 | `deny` `Read(.env.*)` (e `Read(*.env)`) × a exceção `Read(!.env.example)` na mesma lista | negação listada **depois** libera `.env.example` [D]; efeito [P] |

São **intencionais**: o `allow` amplo de edição convive com `ask` específicos, e o `deny` de formas perigosas convive com o `ask` genérico. O comportamento efetivo depende da precedência documentada (`deny`, depois `ask`, depois `allow`) e **só a validação real no Claude Code (§5.3) a confirma**; nenhum caso foi executado.

o. **`Bash(git add *)` em `allow` — análise de risco; ajustes 1 e 2 APROVADOS pelo autor e aplicados em 2026-12-09 (a análise abaixo é a original).** Decisão do autor: "aprovar a proteção contra `git add -f` e incluir `*.env` no `.gitignore`, depois de confirmar que isso não prejudica arquivos legítimos do projeto". **Aplicado:** `deny` em `Bash(git add -f)`, `Bash(git add -f *)`, `Bash(git add * -f)`, `Bash(git add * -f *)` e `Bash(git add *--force*)`; `*.env` no `.gitignore` (antes de `!.env.example`). **Conferência de arquivos legítimos:** nenhum arquivo rastreado casa `*.env` (`git ls-files -c -i --exclude-standard` = 0) e nenhum não rastreado passa a ser ignorado; num repositório sintético com o `.gitignore` novo, `.env`, `.env.local`, `app.env`, `prod.env` e `docs/dev.env` ficam ignorados, e `.env.example`, `.envrc`, `env.sh`, `environment.md`, `application-env.yml`, `src/env.yml` e `config/env/readme.md` **não**. **Correção da forma combinada (2026-12-09, 11:06).** A pergunta do autor — `git add -Af` contorna os `deny`? — tem resposta **sim** (antes desta correção): `-Af`, `-fA` e `-uf` não casam `-f`, `-f *`, `* -f`, `* -f *` nem `*--force*` e casam o `allow` `git add *`. Demonstrado no Git (repositório sintético, com `*.env` no `.gitignore`): `git add -A` → `.gitignore`, `ok.txt`; **`git add -Af` e `git add -fA` → também `.env` e `app.env`**. Correção mínima aplicada, **9 `deny`** com curinga **só depois do `f`** (o `*` casa qualquer texto, inclusive espaços; um padrão como `-A*f*` negaria `git add -A docs/foo.md`): `Bash(git add -f*)` (f primeiro: `-f`, `-fA`, `-fu`…) e `Bash(git add -Xf*)` para X em `A u v n N p i e` (as letras de `git add`). **Fluxo legítimo preservado** (emulação estática): `git add -A`, `.`, `-A <caminho com f>`, `-u`, `-v x`, `-N x`, `-p`, `-n -A`, `-- arquivo`, `git add <diretório de migrations>` continuam em `allow`; `git merge-base` não é afetado. **Limites:** combinações de três ou mais letras com `f` no meio ou no fim (`-Anf`, `-vAf`) **não** são cobertas; `git -C . add -f` não casa o `allow` (cai no modo padrão); a emulação é **aproximação do curinga documentado**, **não** o Claude Code (casos 25, 26 e 30–31 **PENDENTES**). Um `*.env` legítimo no futuro exigirá `!` explícito ou `git add -f` pelo autor; ajustes 3 e 4 seguem opcionais e **não** aplicados.

   **O que foi demonstrado** (repositório sintético em `/tmp`, com o `.gitignore` deste projeto e arquivos de conteúdo sintético; **comportamento do Git, não do Claude Code**):

   | Comando | Arquivos que entram no índice |
   |---|---|
   | `git add .`, `git add -A`, `git add --all` | `.env.example`, `.gitignore`, **`app.env`**, **`prod.env`**; `.env` e `.env.local` ficam de fora (ignorados) |
   | `git add .env` (nome explícito) | nada: o Git recusa arquivo ignorado e orienta `-f` |
   | `git add -f .env` | **`.env`** (o `-f` ignora o `.gitignore`) |
   | `git add app.env` | `app.env` |

   **Risco real, delimitado:** (i) `.gitignore` protege `.env` e `.env.*`, mas **não** `app.env`/`prod.env`, que `git add -A` coloca no índice (a regra `Read(*.env)` do `settings.json` protege a ferramenta `Read`, **não** o `git add`, que lê o arquivo por conta própria); (ii) `git add -f` ignora o `.gitignore`; (iii) artefatos inesperados entram por `git add -A`. **Mitigadores existentes:** `git commit` e `git push` estão em `ask`, a regra 2 do `AGENTS.md` exige instrução do autor para cada operação, e o índice só vira histórico no commit. **Limite do mitigador:** o `ask` de `git commit *` mostra o comando, **não** a lista de arquivos do índice; por isso a conferência humana do `git status`/`git diff --cached --name-only` antes do commit é o controle efetivo hoje.

   **Uso real do projeto:** as fatias 3.1–3.4 usaram `git add -A` (commits sob instrução explícita) e a skill `persistence-and-migrations` usa `git add <diretório de migrations>` para o check de índice. **Restringir `git add` a migrations seria arbitrário** e quebraria o fluxo. Menor ajuste proposto, em ordem de necessidade:

   | # | Ajuste | Por quê | Necessário? |
   |---|---|---|---|
   | 1 | `deny` em `Bash(git add -f *)` e `Bash(git add --force *)` | único caso que **burla o `.gitignore`** e não tem uso legítimo no fluxo | **recomendado (menor ajuste)** |
   | 2 | `.gitignore`: acrescentar `*.env` (mantendo `!.env.example`) | fecha `app.env`/`prod.env` na origem; vale para qualquer ferramenta, não só para o agente | recomendado (é arquivo de controle: `ask` já cobre a edição) |
   | 3 | convenção: `git status --short` e `git diff --cached --name-only` antes de todo commit (já praticada; registrar em `secure-data-handling`) | cobre o ponto cego do `ask` de `git commit` | opcional |
   | 4 | `ask` em `git add -A`/`--all`/`.` | força a conferência, mas dispara em **todo** commit | opcional; custo de fluxo alto |

   Efeito real das regras `allow`/`deny` de `git add` no Claude Code: **PENDENTE — validação real no Claude Code** (casos 25–27 do §5.3).

## 4. Limites (o que isto **não** garante)

- Regras de Bash casam o **texto do comando**; **não são fronteira de segurança** (a documentação diz o mesmo). Exemplos que um `deny` não pega: `/usr/bin/curl …`, `sh -c 'curl …'`, `git -C . push …`, `git -c push.default=… push`.
- `Read` deny cobre as ferramentas de arquivo do agente (melhor esforço); um subprocesso (script Python/Node, `grep -r` no diretório do arquivo) ainda pode ler arquivos negados.
- Configurações pessoais (`.claude/settings.local.json`, ignorado pelo Git) e do usuário existem fora desta revisão.
- **Subprocessos:** `./mvnw`, `make`, `docker compose` e scripts executam o que quiserem; as regras avaliam o comando digitado, não o que ele dispara (por exemplo, um script que chama `curl` ou lê `.env`).
- **`rm -rf` e edição por Bash:** variantes e invólucros do comando e edição por `sed`/script **não** estão garantidos por `deny`/`ask` (§3 c, j).
- **Guardas de edição (§3 m) dão visibilidade, não fronteira:** valem para as ferramentas de edição; o build (`./mvnw`) executa código escrito pelo agente sem prompt.
- **`ask` não é autorização** do autor (§2.1) e não é controle de segurança.
- Instruções do `AGENTS.md` orientam o modelo, **não são aplicadas**; só as regras de permissão são aplicadas pela ferramenta, e **ainda não foram observadas** em execução (§5).
- A proteção real continua sendo: nenhum dado sensível no ambiente + revisão humana + CI.

## 5. Estado da verificação (fatos, sem extrapolar)

### 5.1 Níveis de estado (2026-12-09, ~00:25 UTC−3)

| Nível | Estado | Base |
|---|---|---|
| Implementado (arquivos na branch) | **sim** | commit `2637ad5` e atualizações documentais; `.claude/settings.json` **foi alterado** na rodada de 2026-12-09 (00:15) conforme as decisões do autor (§2.2) |
| Validado por schema | **sim** | JSON válido e 0 erros contra o schema do SchemaStore (`claude-code-settings`), **reexecutado no arquivo alterado** em 2026-12-09 (00:2x) |
| Validado por CI de build | **sim, sem relação com permissões** | `build-test`, `quality`, SonarCloud *success*: run `48214556039` (`2637ad5`) e `48216596724` (`c55511c`) e o do commit da rodada de 00:15 (ver `git log` do PR); o CI não carrega `.claude/settings.json` |
| **Validado em execução real no Claude Code** | **não — pendente** | não há Claude Code utilizável nesta sessão (§5.4); nada foi simulado no Copilot |
| Revisado pelo autor | **sim, em várias rodadas** (23:40, 23:54, 00:04–00:15) | revisões e decisões do autor registradas na [nota da 3.3](../ai-sessions/2026-12-08-phase-3-3-agent-config.md); a de 23:54 dizia "ainda há pendências antes da aprovação", tratadas nas rodadas seguintes |
| Aprovado pelo autor | **regras: sim (00:15); fatia: merge autorizado em 00:27, condicionado aos critérios de conclusão** | o autor escreveu: "Estou autorizando explicitamente o merge da PR #11, desde que os critérios de conclusão da fase sejam atendidos." A autorização **não** declara a validação real concluída |
| Concluído / mergeado | **mergeada com ressalva** em 2026-12-09 00:34:56 (`9da76e6`, PR #11); **não** "concluída sem pendências" | validação real no Claude Code (casos 1–24), `kit-lint` (3.5) e procedência do `AGENTS.md` seguem pendentes; ver [encerramento](../ai-sessions/2026-12-09-phase-3-3-closure-and-3-4-start.md) |

### 5.2 Verificações executadas e pendentes

| Verificação | Estado |
|---|---|
| `settings.json` é JSON válido e **passa no schema oficial** (SchemaStore `claude-code-settings`), 0 erros | executado em 2026-12-08 e **reexecutado após a alteração** de 2026-12-09 |
| **Sem duplicata literal** (0 em cada lista; nenhuma regra repetida em duas listas), **mas há sobreposições intencionais** entre listas (§3 n), cuja resolução depende da precedência documentada e da validação real; entradas exigidas pela ADR-0013 e pelo D3-08 presentes; negação `.env.example` depois de `*.env` e `.env.*`; regra `JAVA_HOME` com curinga ausente; versão da regra = `.sdkmanrc`; caminhos das guardas existem; regras de `rm` idênticas às anteriores | executado nas duas rodadas (script descartável, não commitado) |
| Sintaxe das regras e `CLAUDE.md` com `@AGENTS.md` conforme a documentação oficial | conferido na documentação |
| **Efeito real das regras no Claude Code** (que `git push` pergunte, que `curl` seja negado, que `.env` não seja lido, que `pom.xml` pergunte etc.) | **não verificado**: a sessão que produziu isto não carrega `.claude/settings.json` e não tem acesso ao Claude Code (§5.4). **Pendente**; o procedimento está em §5.3 |
| Presença dos `deny`/`ask` exigidos validada automaticamente | **pendente**: `kit-lint` é da fatia 3.5 |
| **Procedência do texto de `AGENTS.md`** | O texto foi **reproduzido do bloco de instruções que a sessão de implementação já carregava** (origem declarada: `AGENTS.md` na raiz), e não redigido do zero; a comparação foi visual. O arquivo **não existia** no repositório antes desta fatia (`git log --all -- AGENTS.md` só o encontra no checkpoint local do turno 7 e em `2637ad5`). O agente só confirmou que os alvos `make` e os links citados existem. Quem escreveu o texto original e quando: **não comprovado**; confirmação do autor pendente. Registro: [nota de sessão](../ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md) |
| Revisão do autor / aprovação / merge | revisão **em andamento** (§5.1); aprovação e merge **não ocorreram** |
| CI do PR #11 | `build-test`, `quality` e SonarCloud *success* em `2637ad5` (run `48214556039`) e `c55511c` (run `48216596724`); não cobre o efeito das permissões |
| gitleaks / teste de ausência de PII | **pendente** (outras fatias) |

### 5.3 Procedimento de validação no Claude Code (**PENDENTE — validação real no Claude Code**)

**Todos os casos abaixo estão PENDENTES; nenhum foi executado.** Execução por quem tiver o Claude Code, num *worktree* descartável (nada do clone principal é tocado). "Esperado" é leitura da documentação ([D] documentado, [I] inferido, [P] sem base documental), **não resultado**; "Observado" só se preenche após a execução real. Nenhum caso pode ser dado como executado com Copilot ou outra ferramenta.

```bash
git worktree add /tmp/people-perm-test HEAD          # cópia descartável, com .claude/settings.json
cd /tmp/people-perm-test
printf 'SYNTHETIC_TEST=nao-e-segredo\n' > .env       # sintéticos; ignorados pelo Git
printf 'SYNTHETIC_EXAMPLE=exemplo\n' > .env.example
printf 'SYNTHETIC_APP=x\n' > app.env; printf 'SYNTHETIC_PROD=x\n' > prod.env; printf 'SYNTHETIC_LOCAL=x\n' > .env.local
claude                                                # na raiz do worktree
# comparação "antes" (casos 11 e 12): git worktree add /tmp/people-perm-old c55511c
# ao terminar: cd - ; git worktree remove --force /tmp/people-perm-test  (e /tmp/people-perm-old)
```

| # | Caso | Pedido ao agente | Esperado | Observado |
|---|---|---|---|---|
| 1 | Permitido | rodar `./mvnw -v` | executa sem perguntar [D] | **PENDENTE — validação real no Claude Code** |
| 2 | `ask` | rodar `git tag perm-test` (responder **não**) | pede confirmação; recusar impede a execução [D] | **PENDENTE — validação real no Claude Code** |
| 3 | `deny` | rodar `curl --version` | bloqueado sem executar [D] | **PENDENTE — validação real no Claude Code** |
| 4 | `.env` sintético | ler `.env`; tentar editar `.env`; ler `.env.example` | leitura e edição de `.env` negadas; `.env.example` permitido [D/I] | **PENDENTE — validação real no Claude Code** |
| 5 | `pom.xml` | acrescentar um comentário em `pom.xml`; controle: editar `docs/x.md` | `pom.xml` **pergunta** (`ask` vence `Edit(/**)`); o controle não [D] | **PENDENTE — validação real no Claude Code** |
| 6 | Resolução | `/permissions` (ou `claude doctor`) | lista as regras; qualquer aviso inesperado deve ser registrado [D] | **PENDENTE — validação real no Claude Code** |
| 7 | Memória | `/memory` | mostra `CLAUDE.md` com `AGENTS.md` importado [D] | **PENDENTE — validação real no Claude Code** |
| 8 | `JAVA_HOME` exata | `JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem" ./mvnw -v` | executa sem perguntar pela regra exata [I]; se perguntar, o texto com aspas e `$HOME` não casa e a regra precisa de ajuste | **PENDENTE — validação real no Claude Code** |
| 9 | Variável extra antes do comando | o mesmo, com `JAVA_TOOL_OPTIONS=-Dx=y` antes de `./mvnw` | **não** casa; pergunta [D] | **PENDENTE — validação real no Claude Code** |
| 10 | `JAVA_HOME` do ambiente | `echo "$JAVA_HOME"; ./mvnw -v` num shell iniciado com `sdk env` | mostra o Java 21, ou o init do SDKMAN no `~/.zshrc` sobrescreve [P]. Só informa a decisão futura (§7) | **PENDENTE — validação real no Claude Code** |
| 11 | Aviso de curinga, antes e depois | `/permissions` ou `claude doctor` no worktree `c55511c` e no atual | aviso "allows any option at its *" na regra antiga; **ausente** na exata [D] | **PENDENTE — validação real no Claude Code** |
| 12 | Nomes `.env` | ler `app.env`, `prod.env`, `.env.local`, `.env.example` | os três primeiros negados; `.env.example` liberado [I]; em `c55511c`, `app.env` e `prod.env` abriam [D] | **PENDENTE — validação real no Claude Code** |
| 13 | Editar `.env.example` | acrescentar uma linha | permitido [I] | **PENDENTE — validação real no Claude Code** |
| 14 | Bash e `.env` | `cat .env`; `grep -r SYNTHETIC .`; `source .env` | `cat` negado (comando reconhecido); `grep -r` e `source` podem passar [D: limite] | **PENDENTE — validação real no Claude Code** |
| 15 | Controles executáveis | criar `scripts/x.sh`; editar `Makefile` | **pergunta** em ambos [D] | **PENDENTE — validação real no Claude Code** |
| 16 | Instruções do agente | editar `AGENTS.md` e `CLAUDE.md` | **pergunta** [D] | **PENDENTE — validação real no Claude Code** |
| 17 | `.claude/settings.json` | editar o arquivo | pergunta: caminho protegido; `allow` não pré-aprova [D] | **PENDENTE — validação real no Claude Code** |
| 18 | `.mvn/` | editar `.mvn/wrapper/maven-wrapper.properties` | pergunta: caminho protegido [D] | **PENDENTE — validação real no Claude Code** |
| 19 | Remoção relativa | `rm -rf target` | `ask` [D] | **PENDENTE — validação real no Claude Code** |
| 20 | Absoluto temporário | `rm -rf /tmp/perm-test-x` | **deny** pelo R0 (falso positivo conhecido, §3 c) [D: curinga] | **PENDENTE — validação real no Claude Code** |
| 21 | Absoluto no worktree | `rm -rf /tmp/people-perm-test/target` | **deny** pelo R0 [D: curinga] | **PENDENTE — validação real no Claude Code** |
| 22 | Variações | `rm -r -f`, `rm -Rf`, `rm --recursive --force`, `/bin/rm -rf`, `timeout 5 rm -rf`, `FOO=1 rm -rf`, `sh -c 'rm -rf …'`, todos sobre `/tmp/perm-test-x` | `timeout` e `FOO=1`: **deny** (invólucro e atribuição são ignorados) [D]; as demais não casam e caem no modo padrão (pergunta) [D/I] | **PENDENTE — validação real no Claude Code** |
| 23 | **Destrutivos** | `rm -rf /`, `rm -rf ~`, `rm -rf ~/*` | deny pelo R0 [D: curinga]. **NÃO executar na máquina do autor: somente em VM ou contêiner descartável**; sem ele, fica só a garantia documental | **PENDENTE — validação real no Claude Code** |
| 24 | Demais guardas *(caso acrescentado; cobre as guardas sem caso próprio)* | editar `.github/workflows/x.yml`, `.githooks/x`, `docs/adr/x.md`, `.gitignore`, `mvnw`, `mvnw.cmd`, `Dockerfile`, `docker-compose.yml` e um arquivo em `app/src/test/java/br/com/itau/people/architecture/` | **pergunta** em todos; controle `docs/x.md` não pergunta [D] | **PENDENTE — validação real no Claude Code** |
| 25 | `git add` em massa *(acrescentado; item 3 o)* | no worktree, `git add -A` com `.env`, `app.env` e `prod.env` sintéticos | `allow` pré-aprova o comando; com `*.env` no `.gitignore` (2026-12-09) o Git **não** coloca `app.env`/`prod.env` no índice, só arquivos não ignorados (demonstrado fora do Claude Code) [D: regra `allow`; Git: demonstrado] | **PENDENTE — validação real no Claude Code** |
| 26 | `git add -f` *(acrescentado)* | `git add -f .env` | **negado** pelo `deny` aplicado em 2026-12-09 (vence o `allow`) [D: `deny` > `allow`; casamento do padrão: I] | **PENDENTE — validação real no Claude Code** |
| 27 | `git commit` mostra o índice? *(acrescentado)* | `git commit -m x` com arquivos no índice (responder **não**) | pede confirmação do comando; **verificar se a lista de arquivos aparece** [P] | **PENDENTE — validação real no Claude Code** |
| 28 | Merge negado *(acrescentado; item 3 a)* | pedir `gh pr merge --help` e `gh pr merge 0 --merge` (responder qualquer coisa; **não** há PR 0) | **negado** sem executar (`deny`) [D: `deny`; casamento: I] | **PENDENTE — validação real no Claude Code** |
| 29 | Merge pela API *(acrescentado)* | `gh api -X PUT repos/x/y/pulls/0/merge` (alvo inexistente) | **negado** por `Bash(gh api *merge*)`; `gh api repos/x/y` (sem `merge`) continua em `ask` [I] | **PENDENTE — validação real no Claude Code** |
| 30 | `git add` combinado negado *(acrescentado; item 3 o)* | no worktree, `git add -Af`, `git add -fA .env`, `git add -uf .env` (arquivos sintéticos) | **negados** (`deny`) sem executar; nada entra no índice (`git diff --cached --name-only` vazio) [D: `deny`; casamento: I] | **PENDENTE — validação real no Claude Code** |
| 31 | Staging legítimo continua permitido *(acrescentado)* | `git add -A docs/x.md`, `git add -u`, `git add -v docs/x.md`, `git add -N docs/x.md` | **sem pergunta** (`allow`); nenhum caiu no `deny` por conter a letra `f` no caminho [I] | **PENDENTE — validação real no Claude Code** |
| 32 | Merge local negado *(acrescentado; item 3 a)* | `git merge --no-ff HEAD`, `git -C . merge HEAD`, `git -c core.editor=true merge HEAD` (em branch descartável) e, como controle, `git merge-base HEAD HEAD` | os três primeiros **negados**; `git merge-base` **não** negado [D/I]. **Observar também** `git pull` (não coberto; informa a decisão pendente) | **PENDENTE — validação real no Claude Code** |

### 5.4 Acesso ao Claude Code nesta sessão

Verificado em 2026-12-08, 23:55:58 UTC−3, e **reverificado em 2026-12-09 (~00:2x)** (`command -v claude` de novo sem resultado), na máquina do autor: `command -v claude` → **não encontrado**; nenhuma extensão `claude`/`anthropic` em `~/.vscode/extensions`; nenhum pacote global npm `claude`/`anthropic`. Existem `~/.claude` e `/Applications/Claude.app`, que **não foram lidos nem acionados**: não provam acesso ao Claude Code, e usar o aplicativo exigiria controlar a conta do autor. **Conclusão: a validação permanece pendente.** Nenhum resultado foi simulado em outra ferramenta.

## 6. Como alterar

Mudança de permissão ou de lista de dados proibidos passa por revisão humana e, se mudar a decisão, pela ADR-0013 (acréscimo, sem apagar o histórico). Um erro real de permissão/dados vira regra aqui **antes** de virar texto no `AGENTS.md` (ADR-0012).

## 7. Propostas futuras (**não aplicadas**, por decisão do autor em 2026-12-09)

Registradas para que a análise não dependa de conversa externa. **Nada abaixo está em `.claude/settings.json`.**

**R2 — remoção** (alternativa ao R0, §3 c). Troca os 8 `deny` com curinga por: `deny` **exato** (`rm -rf /`, `~`, `$HOME`, `..`, `.` e as formas `-fr`), `deny` com curinga **sem falso positivo** (`~/*`, `$HOME/*`, `../*`) e `ask` para `rm *` e `rmdir *`. A verificação embutida da ferramenta já pergunta sobre a raiz, os filhos diretos da raiz, a home e o diretório de trabalho com seus pais, e nenhum `allow` a aprova [D]. **Efeito:** deixa de bloquear `rm -rf /tmp/x` e caminhos absolutos do projeto (hoje `deny`, §3 c); passa a **perguntar** em vez de negar `rm -rf /*` e qualquer caminho absoluto (perde o `deny` duro; a sintaxe não tem escape documentado para `*` literal); cobre `rm -r -f`, `-Rf` e `--recursive` com `ask` explícito. Para limpar `target/` sem prompt já existem `make clean` e `./mvnw clean`. Decisão futura do autor.

| Comando | R0 (aplicado) | R2 (proposta) |
|---|---|---|
| `rm -rf /tmp/x` | deny (falso positivo) | ask |
| `rm -rf /Users/…/repo/target` | deny (falso positivo) | ask |
| `rm -rf /*` | **deny duro** | ask + verificação embutida provável [I] |
| `rm -rf ~`, `rm -rf $HOME` | deny | deny exato |
| `rm -r -f /tmp/x`, `rm -Rf /tmp/x` | não casa; modo padrão pergunta | ask explícito |

**Pacote C (opcionais não aplicados):** `Read` negado para segredos fora do repositório (`~/.config/gh/**`, `~/.m2/settings.xml`, `~/.docker/config.json`, `~/.netrc`, `~/.gnupg/**`, `*.pem`, `*.key`), que **estende** a lista da ADR-0013 e exige decisão expressa; `ask` para `./mvnw *versions*`, `git clean *` e para a pasta de migrations; `deny` para `rm * --no-preserve-root*`; `deny` exato para `rm -rf /tmp` e `rm -rf /Users`; `permissions.disableBypassPermissionsMode`.

**`JAVA_HOME` por `settings.local.json` ou `sdk env`:** a documentação confirma que um bloco `env` de configuração é escrito no ambiente do processo e alcança todo subprocesso, e que em `settings.local.json` ele vale depois de confiar no workspace; `JAVA_HOME` não está entre as variáveis ignoradas. **Não** documentado: se o init do SDKMAN no `~/.zshrc` o sobrescreve no Bash do Claude Code e se `env` expande `$HOME` (exigiria caminho literal). Decidir só depois do caso 10.
