---
name: secure-data-handling
description: Protege dados e a conduta do agente no People Management Service — só dados sintéticos, nada de segredo literal em compose/config/CI, nada de PII em log/erro/seed, e permissões do agente (`.claude/settings.json`, `AGENTS.md`) de menor privilégio com Git/GitHub só sob autorização explícita. Use ao criar seed, fixture, config, compose, workflow, mensagem de erro ou log; ao editar `.claude/settings.json`; ou antes de qualquer commit, push, tag ou PR (o merge é só do autor). Não use para modelagem, SQL ou contrato HTTP.
metadata:
  version: "2"
  owner: engineering
---

# secure-data-handling — o que nunca entra no repositório nem no contexto do agente

Dois recortes que protegem a mesma fronteira (o que sai do repositório ou entra no contexto): **dados** e **conduta do agente**. Decisão-base: ADR-0013 (`Proposta`, cite, não trate como aceita); a decisão D3-08 é **posterior** a ela e está registrada em `docs/agent-kit/data-and-permissions.md` (fonte desta skill para permissões). A parte de **dados** é política (ADR) com uma falha real observada (O-18); a de **permissões** foi só validada contra schema — **o efeito real no Claude Code NÃO foi verificado**.

## Quando aplicar
- Novo seed, fixture, exemplo, `application*.yml`, `docker-compose.yml`, workflow, log ou mensagem de erro.
- Edição de `.claude/settings.json` ou `AGENTS.md`.
- Antes de commit, push, tag ou PR (o merge não é do agente).

## Dados
1. **Só sintéticos** (AGENTS.md, regra 1): domínio `example.test`; seeds marcados como sintéticos (`db/seed/R__seed_departments.sql`). Nunca dado real, PII, segredo, `.env` real ou dump — em código, teste, seed, prompt ou nota de sessão.
2. **Sem segredo literal** em compose/config/workflow: `${VAR:-padrão-sintético}` (L3). Exemplos corretos: `docker-compose.yml` (`POSTGRES_PASSWORD: ${POSTGRES_PASSWORD:-people}`), `application.yml` (`${DB_PASSWORD:people}`). Origem: O-18 — `POSTGRES_PASSWORD: people` literal reprovou o Sonar `yaml:S2068`.
3. **`.env`**: `.gitignore` ignora `.env` e `.env.*` e libera `.env.example`. Não crie nem leia `.env` real. Atenção: `app.env`/`prod.env` **não** são ignorados pelo `.gitignore`.
4. **Sem PII em saída**: `ProblemDetail.detail` fixo (`ProblemCode`), sem eco de valor da requisição nem de query (`api-contract`); mensagens de exceção de domínio sem dado informado; log sem e-mail em claro.
5. Dado novo que seja pessoal ⇒ revise esta skill e a ADR-0013 **antes** de persistir ou logar.

## Conduta do agente (permissões)
6. **Git/GitHub**: `commit`, `push`, `tag` e criação de PR **só sob instrução explícita do autor para aquela operação**; aprovar um plano não autoriza; **o agente não executa `merge`, nem de PR nem local** (`deny`; só o autor); nunca force push nem `git add -f` (AGENTS.md, regra 2). `ask` em `.claude/settings.json` pede confirmação na ferramenta, **mas não substitui** essa autorização.
7. **Menor privilégio**: `.claude/settings.json` com `deny` > `ask` > `allow` (documentação do Claude Code). Prefira regra **exata** a curinga antes do comando (O-26: `Bash(JAVA_HOME=* ./mvnw *)` aceitaria variáveis extras; hoje é regra exata, **não validada em execução real**).
8. **Limites honestos**: regras `deny` de Bash cobrem a forma usual do comando e **não são fronteira de segurança**; `./mvnw *` em `allow` executa código escrito pelo agente. A proteção real é: nenhum dado sensível na máquina de desenvolvimento, revisão humana e os scanners do CI (`gitleaks`, Trivy, Dependency Review no job `security`/workflow `dependency-review.yml`), que **não** provam ausência de segredo ou de vulnerabilidade.
9. **Alterar permissões** exige decisão do autor; depois valide o JSON e o schema, procure duplicatas literais, atualize `data-and-permissions.md` (§3 e §5.3) e **não** declare a regra funcional sem teste real no Claude Code.
10. Nunca declare validação no Claude Code (ou outra ferramenta) sem execução real (AGENTS.md, regra 6).

## Como validar
```bash
# 1. segredo literal em compose/CI/config (sem saída = ok; `${VAR:-x}` e `password: ""` não acusam)
grep -rnEi '^[[:space:]-]*[A-Za-z_.]*(password|secret|token|api_key)[A-Za-z_.]*"?[[:space:]]*[:=][[:space:]]*"?[^$"[:space:]#]' \
  docker-compose.yml .github app/src/main/resources infrastructure/src/main/resources
# 2. .env ignorado e .env.example liberado
git check-ignore -v .env .env.local; git check-ignore .env.example || echo ".env.example não ignorado (ok)"
# 3. settings.json: JSON válido, sem duplicata literal; schema: https://json.schemastore.org/claude-code-settings.json
python3 -c "import json;d=json.load(open('.claude/settings.json'));print({k:len(v) for k,v in d['permissions'].items() if isinstance(v,list)})"
```
O grep (1) é verificação manual, **não** controle automático. Controles automáticos hoje: `gitleaks` e Trivy (secret/misconfig) no CI, `SensitiveDataInLogsIT` (PII em log, cenários delimitados) e `kit-lint`. Não há teste que prove ausência universal de PII. Casos reais de permissão: `docs/agent-kit/data-and-permissions.md` §5.3 (**PENDENTE — validação real no Claude Code**).

## Relação com outras skills
`api-contract` (PII em erro), `persistence-and-migrations` (seeds sintéticos), `event-driven-outbox` (RN-11, sem PII no payload do envelope), `testing-and-verification` (relatar sem inventar), `architecture-boundaries` (não contornar controles).

## Evoluir e manter
Novo campo pessoal ⇒ revisar classificação; nova integração ⇒ revisar fluxos de dados; gitleaks/segurança no CI e a validação real de permissões, quando existirem, entram aqui com o comando real. Fundamentação, 14 itens e CHANGELOG: `docs/agent-kit/secure-data-handling.md`.
