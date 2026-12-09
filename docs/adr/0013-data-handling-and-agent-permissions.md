# ADR-0013 — Tratamento de dados e permissões do agente

- Status: Proposta
- Data: 2026-12-08
- Requisitos: RNF-09, KIT-04, RN-11

## Contexto
O serviço lida, por natureza, com dados pessoais de colaboradores de um banco, e o desafio exige declarar **que dados nunca chegam ao modelo** e **que permissões o agente tem**.

## Decisão
### Dados
1. **Somente dados sintéticos** em código, testes, seeds, prompts e sessões exportadas (domínio `example.test`, nomes marcados `(sintético)`).
2. **Nunca ao modelo**: CPF/documentos reais, dados bancários (conta, cartão, transações), dados pessoais identificáveis reais, dumps/logs de produção, senhas, tokens, chaves privadas, `.env` reais, informação confidencial do banco além do enunciado.
3. **Minimização no produto**: eventos sem nome/e-mail; logs sem e-mail em claro (mascarado `a***@example.test`); `ProblemDetail.detail` sem PII.
4. Segredos só por variáveis de ambiente; compose usa valores de exemplo; `.env` no `.gitignore`; `gitleaks` no pre-commit e no CI.
5. Sessões exportadas passam por **sanitização** (script + revisão humana) antes de entrar em `docs/ai-sessions/`.

### Permissões do agente (`.claude/settings.json`, menor privilégio)
| | Regra |
|---|---|
| **Permitido** | Ler/editar arquivos do repo; `./mvnw …`; `docker compose` local; `git` local (status, diff, add, commit em branch); `gh pr create` **somente com autorização do humano**. |
| **Pergunta (`ask`)** | `git push`, `gh pr create`, `docker` fora do compose do projeto, instalação de dependências novas. *(Ampliado pelo registro de 2026-12-08 abaixo: também `git commit`, `git tag` e `gh pr merge`.)* |
| **Negado (`deny`)** | Ler `.env*`, `**/secrets/**`, `~/.ssh`, `~/.aws`; `git push --force`, `git reset --hard` fora de branch própria; `rm -rf` fora do repo; `curl`/`wget` externos; merge de PR; qualquer deploy. |
| **Proibido sem autorização explícita** | Sistemas corporativos/produção; dados reais; publicar dados do projeto em serviços externos. |

> Limite honesto: regras `deny` de Bash cobrem a forma usual do comando e **não são fronteira de segurança** (documentação Claude Code). A proteção real é: nenhum dado sensível existe na máquina de desenvolvimento deste projeto + `gitleaks` + revisão humana + sem credenciais no ambiente do agente.

## Alternativas consideradas
- Confiar só em instruções textuais: não é controle.
- Sandbox total do agente: desejável; registrado como evolução (container de desenvolvimento).

## Consequências
- (+) Superfície de risco pequena e explícita.
- (−) Alguns fluxos pedem confirmação (push/PR) — intencional.

## Proteção e skills
`gitleaks`, teste que garante ausência de e-mail/nome nos eventos e logs, `settings.json` versionado. Skill: `secure-data-handling`.

## Registro de decisão do autor (2026-12-08, D3-08)
*Acréscimo; o texto acima permanece, e a linha "Permitido" que citava `git … commit em branch` fica **superada** por esta regra.* A autorização é por fatia, mas **cada operação Git/GitHub — commit, push, tag, criação de PR e merge — exige instrução explícita do autor para aquela operação**. A aprovação de um plano não é autorização retroativa nem automática. O agente pode preparar alterações, rodar testes, apresentar diffs e reunir evidências. Motivo observado: push/PR/tag feitos por inferência ([AI_USAGE §3.1](../../AI_USAGE.md)). Na 3.3 isso vira `ask` em `.claude/settings.json`; o `kit-lint` verifica a presença.
