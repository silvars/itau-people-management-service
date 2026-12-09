# Estratégia de prova de uso do kit

> Status: **Consolidada v0.2 (Fase 1)**. Regra-mãe (AGENT_EXECUTION §7 e §10): **nunca inventar** sessões, commits, PRs, resultados, intervenções, prompts, custos ou percentuais. Informação ausente é registrada como *desconhecida* ou *estimativa*.

## 1. O que precisa ser provado

1. O kit foi **usado** para construir partes relevantes do sistema (não só escrito).
2. As skills **melhoraram** o resultado frente a trabalho sem skill.
3. Houve **erros reais** (do agente e das skills v1) e eles foram corrigidos de forma sistêmica.
4. O autor **domina** o que foi entregue.

## 2. O ciclo obrigatório por skill (AGENT_EXECUTION §7)

```
(1) baseline sem a skill  →  (2) registrar problemas reais  →  (3) skill v1
      →  (4) mesma classe de tarefa com a skill  →  (5) comparar  →  (6) ajustar skill (v2…) e registrar o porquê
```

| Skill | Baseline (sem skill) | Execução com skill | Comparação |
|---|---|---|---|
| 1–6 (arquitetura, domínio, aplicação, persistência, API, testes) | **Fase 2**: fatia vertical `Department` (`POST /departments`), feita por agente livre, só com PRD/spec/ADRs | **Fase 4**: fatia vertical `Position` + `Employee`, com skills, em sessão limpa | Tabela de métricas (abaixo) |
| 7 `secure-data-handling` | Observações do baseline (ex.: PII em logs/fixtures, se ocorrer). Se não ocorrer, **registrar que não ocorreu** e marcar v1 como derivada de política | Fase 4 | Verificação por teste de PII |
| 8 `event-driven-outbox` | **Início da Fase 4**: *baseline controlado* em branch descartável — agente livre implementa `EmployeeCreatedEvent` ponta a ponta; a branch é mantida/arquivada como evidência | Mesma tarefa com a skill, em nova branch | Resultado dos ITs de falha; achados do baseline |
| 9 `agent-kit-maintenance` | n/a (derivada de política) | Usada para revisar as próprias skills | Entradas de CHANGELOG |

### Métricas comparativas (preenchidas só com dados reais)

| Métrica | Fonte |
|---|---|
| Violações ArchUnit/Spotless na 1ª tentativa | Saída do build da 1ª execução |
| Nº de correções humanas necessárias | Revisão do PR / diário |
| Achados de revisão (severidade) | Comentários do PR |
| Cobertura e *mutation score* | JaCoCo / PIT |
| Testes que passam só por espelhar a implementação (amostra revisada por humano) | Revisão manual |
| Tempo da tarefa (aprox.) | Registro do autor |

**Confundidores a declarar** (viés honesto): o agente "aprende" o repositório entre as fatias; Department é mais simples que Employee; mesmo autor avalia. Mitigação: sessão nova por fatia, mesmas portas de verificação automáticas, e registro explícito de que a comparação é *indicativa*, não experimental.

## 3. Registro e evidências

### 3.1 Estrutura em `docs/ai-sessions/`

```
docs/ai-sessions/
  README.md                  # protocolo + índice (tabela) — mantido a cada sessão
  YYYY-MM-DD-<tema>.md       # uma nota por sessão relevante (modelo abaixo)
  raw/…                      # export sanitizado (quando exportável)
  evals/YYYY-MM-DD-<gt>.md   # execuções de golden tasks
```

### 3.2 Nota de sessão (modelo)

```
Sessão: <data, ferramenta e versão, modelo (se conhecido; senão "não identificado")>
Tarefa / requisito: <RF-xx / ADR-xxxx>
Skills (nome@commit) ou "nenhuma (baseline)": …
Resultado: <o que foi gerado; commits/PR>
Problemas encontrados (reais): …
Intervenções humanas: <o que, como detectada, como corrigida, o que mudou p/ não repetir>
Verificação executada (comandos + resultado): …
Export: <arquivo sanitizado | "não exportável: motivo" + evidência alternativa (commits/PR)>
```

### 3.3 Rastreabilidade verificável

- **Commits**: trailers `Agent: <ferramenta>`, `Skills: <nome@versão|none>`, `Session: docs/ai-sessions/<nota>.md` e o `Co-authored-by` quando o agente escreve o commit. Qualquer pessoa consegue `git log --grep`.
- **PRs**: um PR por fatia/fase; template exige "skills usadas", "evidência de verificação", "intervenções". Histórico de PRs preservado (sem apagar branches de baseline; sem reescrever histórico publicado).
- **Skill versionada**: cada alteração em `.claude/skills/**` entra com entrada em `docs/agent-kit/<skill>.md#changelog` citando o commit que a motivou (a falha real).
- **Índice** em `docs/ai-sessions/README.md` liga sessão ↔ commits ↔ PRs ↔ skill/versão. `kit-lint` verifica que cada link/arquivo citado existe.

### 3.4 Exportação e sanitização

1. Exportar a sessão pela ferramenta usada (Claude Code: transcrição/`/export`; Copilot CLI: `/share`) — **mecanismo exato confirmado no momento do uso**; se não existir/falhar, registrar honestamente e usar evidência alternativa.
2. `scripts/sanitize-session.sh`: remove caminhos pessoais, tokens (gitleaks), e-mails reais, nomes de pessoas não sintéticos; **revisão humana obrigatória** antes do commit.
3. Nunca commitar transcrição crua. Em dúvida, sumarizar em vez de exportar.

## 4. Diário `AI_USAGE.md`

- Criado já na Fase 1 com a estrutura exata do desafio; seções sem fatos ficam como **"Sem registros ainda"**.
- Atualizado **ao final de cada fase** (não retroativamente em lote). Números (§9): tempo é estimativa do autor; % de código por agente é estimativa metodológica explicada (ex.: linhas em commits com trailer `Agent`) ou "desconhecido"; custo só se a ferramenta informar.
- **Intervenções (mín. 5)**: só entram as que realmente ocorreram. Se, ao final, houver menos de 5, registrar o número real e **não completar** — e investigar se a revisão foi rigorosa o bastante (mais provável do que "agente perfeito").

## 5. Prova de domínio ("consigo defender qualquer parte")

- Cada PR de fatia tem uma seção **"Como eu explicaria"** escrita pelo autor (não pelo agente): 3–5 linhas sobre a decisão central.
- `docs/engineering/defense-notes.md` (Fase 6): perguntas prováveis de entrevista por componente (outbox, idempotência, ArchUnit, trade-offs) respondidas pelo autor.
- Revisão cruzada: o autor lê e comenta o diff **antes** de pedir qualquer correção ao agente.
