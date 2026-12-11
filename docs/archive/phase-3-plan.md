# Plano da Fase 3 — Kit de engenharia com agentes + salvaguardas essenciais

> **Documento arquivado em 2026-12-11 (histórico, não atualizado).** Plano da Fase 3 (salvaguardas, kit e skills), aprovado com ajustes em 2026-12-08. Preservado como registro e para rastreabilidade; **não** descreve o estado atual. Estado vigente: [docs/engineering/quality-gates.md](../engineering/quality-gates.md) e [docs/agent-kit/README.md](../agent-kit/README.md).


> **Status (2026-12-08, ~22:13): APROVADO COM AJUSTES pelo autor; execução por fatia, com autorização explícita para **cada** operação Git/GitHub.** Nenhuma fatia foi implementada; a **Etapa A (correções documentais)** está em revisão. *(Texto de ~22:13, histórico.)*
> **Atualização (2026-12-09, ~14:33, estado atual; Fase 3.5 revisada pelo autor):** commit `e5dc7e3` publicado na branch `feat/phase-3-5-kit-lint`; **PR [#13](https://github.com/silvars/itau-people-management-service/pull/13) aberto** contra `main`. A implementação do `kit-lint`, as fixtures e a integração de CI foram **consideradas tecnicamente aprovadas na revisão do autor**. **Checks reais do GitHub Actions, run [48362360685](https://github.com/silvars/itau-people-management-service/actions/runs/48362360685): `build-test` ✅, `quality` ✅ (inclui os 2 passos novos de `kit-lint`), `SonarCloud Code Analysis` ✅.** **Sem merge** (aguardando aprovação final do autor, após as correções documentais desta rodada). **Carregamento real das 8 skills em Claude Code/Copilot CLI continua PENDENTE** — não declarado concluído.
> **Atualização (2026-12-09, ~13:55, histórico — superada pela atualização acima quanto a commit/push/PR/CI):** `main` = `origin/main` = `d846a53` (PR #12 da 3.4, mergeado pelo autor). Nesta sessão, **no working tree, sem commit/push/PR**: `scripts/kit-lint.py`, `scripts/test-kit-lint.sh` (14 fixtures), skill 9 `agent-kit-maintenance` (criada e **aplicada uma vez** ao kit, achado real corrigido), CI (`quality`) e `.githooks/pre-commit` integrados e testados localmente. Detalhe completo: [§3.5](#35--kit-lint-e-agent-kit-maintenance-ampliado-0608) e [nota da sessão](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md). **Carregamento real das 8 skills em Claude Code/Copilot CLI continua PENDENTE** (herdado da 3.4, nenhuma ferramenta nativa disponível nesta sessão); execução real no GitHub Actions **não observada** (sem push) — *isto mudou, ver atualização acima*.
> **Atualização (2026-12-09, 11:05, estado atual; sem commit/push desta rodada):** decisões do autor aplicadas no working tree — merge de PR = `deny` (ADR-0013 por acréscimo), `deny` de `git add -f` + `*.env` no `.gitignore`, Actuator sem contribuinte de ambiente (`ExecutionModeInfo`; `clean verify` BUILD SUCCESS, G3 99,53%). Claude Code real **não executado**; a 3.4 **não** está operacionalmente aprovada; `kit-lint` (3.5) não iniciado.
> **Atualização (2026-12-09, 10:55, histórico quanto a merge, `git add` e Actuator):** a auditoria técnica independente da 3.4 foi tratada no working tree (ADR-0015 só nos nomes de teste; YAML inválido de `application-use-cases`; `PATH` em 6 skills). **Pendentes de decisão do autor:** política de merge, `git add`, Actuator. **Claude Code real: não executado — a 3.4 NÃO está operacionalmente aprovada.** `kit-lint` (3.5) não iniciado. Registro: [nota §8](../ai-sessions/2026-12-09-phase-3-4-skills-v1.md#8-auditoria-técnica-independente-da-34-2026-12-09-1030-a-1055).
> **Atualização (2026-12-09, 10:10, histórico quanto à auditoria; o estado de Git permanece):** `main` em `9da76e6`; **3.3 mergeada com ressalva** (validação real no Claude Code **PENDENTE**). **3.4:** gate de fundamentação aprovado pelo autor com ajustes (08:24); as **7 skills v1** estão **commitadas e publicadas** na branch `feat/phase-3-4-agent-skills` (`origin` = `cea473b`, 26 arquivos, +932/−30; **sem PR**). *Implementadas* e com *validação documental reportada*; **revisão final do autor: pendente**; não mergeadas; **PENDENTES:** execução real no Claude Code, prova de uso (Fase 4), `kit-lint` (3.5). 3.5 não iniciada. Registro: [nota §7](../ai-sessions/2026-12-09-phase-3-4-skills-v1.md#7-pós-commit-correção-de-registros-2026-12-09-1010).
> **Atualização (2026-12-09, 08:45, histórico; superada pela de 10:10 no que toca a commit/push e ao HEAD):** `main` em `9da76e6`; **3.3 mergeada com ressalva** (validação real no Claude Code **PENDENTE**). **3.4:** o autor **aprovou o gate de fundamentação com ajustes** (08:24) e as **7 skills v1** estão **implementadas no working tree da branch** `feat/phase-3-4-agent-skills` (HEAD `cbf38b5`; **sem commit, push ou PR**; não revisadas, não mergeadas, sem prova de uso, não testadas no Claude Code); 3.5 não iniciada. Registro: [gate e skills v1](../ai-sessions/2026-12-09-phase-3-4-skills-v1.md).
> **Atualização (2026-12-09, 00:45, histórico; superada pela de 08:45):** `main` em `9da76e6`. **3.3 mergeada com ressalva** (PR #11, merge commit `9da76e6`, 00:34:56; critérios avaliados abaixo; validação real no Claude Code **PENDENTE**; **não** "concluída sem pendências"). **3.4 iniciada** em `feat/phase-3-4-agent-skills` (base `9da76e6`) apenas no primeiro passo do gate (rascunho de [fundamentação](../agent-kit/foundations.md)); **bloqueada** pela revisão do autor; nenhuma skill existe; sem PR. 3.5 não iniciada. Registro: [encerramento da 3.3 e início da 3.4](../ai-sessions/2026-12-09-phase-3-3-closure-and-3-4-start.md).
> **Atualização (2026-12-09, 00:25, histórico; superada pela de 00:45):** igual à de 23:58, e as regras de `.claude/settings.json` foram **ajustadas por decisão do autor (00:15)**: `JAVA_HOME` por regra exata, 13 guardas de edição em `ask`, `Read(*.env)`; remoção R0 mantido; pacote C não aplicado. A 3.3 continua **submetida à revisão** (PR #11 aberto; **não aprovada, não mergeada**); **validação em execução real no Claude Code: PENDENTE** (casos 1–24 não executados). Registro: [nota da 3.3](../ai-sessions/2026-12-08-phase-3-3-agent-config.md).
> **Atualização (23:58, histórico; superada pela de 00:25 nas regras de permissão):** igual à de 23:50, exceto a **3.3**, que está **implementada e submetida à revisão do autor** (PR #11 aberto; revisão **em andamento, com pendências**; **não aprovada, não concluída, não mergeada**). Níveis (ver [data-and-permissions §5.1](../agent-kit/data-and-permissions.md)): *implementada na branch* ✔ · *validada por schema* ✔ · *validada por CI de build* ✔ (sem relação com permissões) · ***validada em execução real no Claude Code: pendente*** · *aprovada pelo autor*: não. Nota dedicada: [sessão 3.3](../ai-sessions/2026-12-08-phase-3-3-agent-config.md).
> **Atualização (23:50, histórico; superada pela de 23:58 no que toca à 3.3):** `main` em `5246c19` (merge do PR #10). **3.1** (ArchUnit): **mergeada** (PR #9, *squash* `c9b6a3e`). **3.2**: **mergeada** (PR #10), com **escopo menor que o previsto neste plano** (ver §4, "Estado real"). **3.3**: **implementada e validada só na branch** — PR #11 **aberto, sem revisão e sem aprovação do autor, não mergeado**. **3.4 e 3.5: não iniciadas.** Distinção usada a partir daqui: *implementado* (código/arquivos na branch) ≠ *validado* (comando executado, com resultado) ≠ *revisado* ≠ *aprovado* ≠ *mergeado*. Registro das fatias: [nota de sessão](../ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md); auditoria: [audit-traceability-2026-12-08](audit-traceability-2026-12-08.md).
> **Atualização (22:53, histórico; superada pela de 23:50):** `main` em `28b8aa3` (merge do PR #8, com os registros pós-merge e o baseline pré-3.1); só existe a branch `main`; **3.1 não iniciada**.
> **Atualização (22:38, histórico):** Etapa A **mergeada** (PR #7: `14196c1` + `13a5942`; merge `a4d1ddc`); branch apagada; **3.1 não iniciada** (proposta de implementação em revisão, sem código).
> **Atualização (22:25, histórico):** Etapa A commitada como `14196c1` e publicada em `docs/phase-3-plan-approval` (autorização de 22:18 para commit e push); **PR não criado**; revisão documental **aprovada em conteúdo, com ajustes** (§0.10–0.11, aplicados no working tree **sem commit**); **fatia 3.1 não iniciada**.
> *Texto original do status, preservado:* "PROPOSTA. Nada deste plano foi iniciado. A Fase 2 está encerrada e aprovada pelo autor (2026-12-08). A implementação só começa após liberação explícita do autor."
> **Precedência:** a seção **0** (ajustes do autor) e a **§8.1** (resolução das decisões) prevalecem sobre o texto original das demais seções, que foi **mantido** para preservar o histórico da proposta. Base: [execution-plan](execution-plan.md), [agent-kit-plan](agent-kit-plan.md), [safeguards-strategy](../engineering/safeguards-strategy.md), [ADR-0011](../adr/0011-agent-engineering-kit.md), [ADR-0012](../adr/0012-automated-safeguards.md), [ADR-0013](../adr/0013-data-handling-and-agent-permissions.md).

## 0. Ajustes e condições do autor (2026-12-08) — prevalecem

### 0.1 Regras de autorização (D3-08)
- O agente **pode**: preparar alterações, executar testes e comandos locais, apresentar diffs e reunir evidências.
- O agente **não faz**, sem instrução **explícita do autor para aquela operação**: `commit`, `push`, `tag`, criação de PR e `merge`.
- A aprovação deste plano **não** é autorização retroativa nem automática para essas operações. Cada fatia é apresentada para revisão antes da próxima; **não há avanço automático**.

### 0.2 O que mudou em relação à proposta original
| Tema | Proposta original | Decisão do autor | Efeito |
|---|---|---|---|
| Aceite das ADRs (D3-01) | aceitar após ler 0015/0016/0017 | **Não** marcar como definitivamente aceitas; o autor revisa pessoalmente 0015, 0016 e 0017 antes da aprovação final | ADRs permanecem `Proposta`; skills citam ADRs sem declará-las aceitas |
| Kafka (D3-02) | (a) fatia 4.5 | Confirmado: Kafka no Compose **e** smoke de eventos **na 4.5**; **não antecipar** | Nada de Kafka na Fase 3 |
| Formatação (D3-03) | google-java-format, commit isolado | Aprovado; commit **isolado**, sem mudança funcional; preservar rastreabilidade do baseline | Ver 3.1 |
| Proteção de `main` (D3-04) | agente aplica via `gh api` | **Autor** configura pela UI do GitHub; o agente **não** altera a proteção por API | O agente apenas lista os nomes dos checks quando existirem |
| Sonar (D3-05) | informativo | Informativo; **gitleaks e verificação de dependências com critérios explícitos e bloqueantes no CI** | §0.4 |
| Ferramenta de IA (D3-06) | registrar a real | Registrar a ferramenta **realmente usada** por sessão; **nenhuma** validação declarada no Claude Code (ou outra) sem evidência de execução | §0.6 |
| Pre-commit (D3-07) | degradar com aviso | Aviso permitido se faltar ferramenta local; **gates obrigatórios no CI** | 3.2 |
| PIT (D3-09) | informativo | Informativo **até a Fase 5** | sem mudança |
| `Department.restore` (D3-10) | manter até a Fase 4 | Manter; **não alterar o baseline antecipadamente** | sem mudança |

### 0.3 Sequência obrigatória
1. **Etapa A — correções documentais** → apresentar arquivos, resumo, diff completo, validações e pendências → **aguardar autorização explícita** para commit/PR.
2. **Etapa B — fatia 3.1 somente** (ArchUnit, Spotless/google-java-format em commit isolado, JaCoCo G1–G3) → apresentar diff, comandos e resultados, **impacto sobre o baseline**, limitações e decisões pendentes → **parar** e aguardar revisão/autorização.
3. 3.2 (CI, hooks, templates) → 3.3 (`AGENTS.md`, `settings.json`) → 3.4 (skills e documentação) → 3.5 (`kit-lint`, `agent-kit-maintenance`). Cada fatia independente, verificável, **apresentada para revisão antes da próxima**.

### 0.4 Critérios explícitos de segurança no CI (D3-05)
A segurança **não** depende de análise informativa. Critérios (todos **bloqueantes**, jobs `quality`/`security`):

| Controle | Critério de reprovação | Exceção permitida |
|---|---|---|
| **gitleaks** (PR: commits do PR; `main`: histórico completo) | **Qualquer** achado | Só via `.gitleaks.toml` com comentário de justificativa + issue; revisão humana |
| **dependency-review** (PR) | Dependência nova ou alterada com vulnerabilidade de severidade **alta ou crítica** | Lista de exceções com justificativa e prazo |
| **Trivy** (sistema de arquivos: vulnerabilidades, segredos e *misconfiguration* de `Dockerfile`/`docker-compose.yml`) | Achado **HIGH ou CRITICAL** (vulnerabilidades com correção disponível; segredo/misconfig sempre) | `.trivyignore` com justificativa + issue |
| **Dependabot** | Informativo (abre PRs de atualização, inclusive de segurança) | — |
| **SonarCloud** | **Informativo** (não bloqueia; falsos positivos marcados pelo autor na UI) | — |

Os nomes finais dos checks (`build-test`, `quality`, `security`, `clean-start`, …) serão informados ao autor quando existirem, para que ele os marque como obrigatórios na UI.

### 0.5 Condição de aceite do kit — fundamentação obrigatória (antes de criar as sete skills)
Nenhuma skill é criada antes de o **autor revisar** `docs/agent-kit/foundations.md` (primeiro passo da 3.4), que vincula **cada** skill a ≥ 1 fundamento de, pelo menos, um destes tipos: **(P)** problema real observado no desenvolvimento · **(R)** regra arquitetural estabelecida · **(N)** necessidade verificável do projeto. Fundamentos já disponíveis (rascunho; sem skill criada) *(atualização 2026-12-09, 08:24: o autor aprovou o gate com ajustes; as skills foram criadas depois, ver §3.4)*:

| Skill | Fundamentos (tipo → evidência no repositório) |
|---|---|
| `architecture-boundaries` | **R** ADR-0002/0003 · **P** F11 (Maven não impede `interfaces → domain`) |
| `domain-modeling` | **R** ADR-0002, ADR-0017 · **P** Intervenção 4 (domínio deve lançar o conflito), F12/§B.4 (não testar o que o contrato não exige) |
| `application-use-cases` | **R** ADR-0015, ADR-0017 · **P** F5 (`@Lazy`), O-3 (limitações verificadas por experimento) |
| `persistence-and-migrations` | **R** ADR-0005 (imutabilidade) · **P** F9, F10 · **N** divergência H2×PostgreSQL (spike §3.1), ADR-0015 L6 (`saveAndFlush`) |
| `api-contract` | **R** ADR-0009, ADR-0017 · **P** F6 (`instance` ausente), O-4 (advice conflitante) |
| `testing-and-verification` | **P** F4, F5, F7, G1, Int3 · **R** ADR-0010, ADR-0016 (H2 não é prova) · **N** clean start (EXE-09) |
| `secure-data-handling` | **P** O-18 (Sonar S2068), incidente de autorização (AI_USAGE §3.1) · **R** ADR-0013 |
| `agent-kit-maintenance` | **N** o kit envelhece e precisa de revisão/manutenção verificável (ADR-0011 item 7). **Sem falha real observada** — registrada como "derivada de política/necessidade", não como falha |

### 0.6 Condição de aceite — conteúdo de cada skill
Cada `SKILL.md` (e seu `docs/agent-kit/<skill>.md`) documenta, com conteúdo real e não só títulos: **(1)** problema que resolve; **(2)** escopo e **quando aplicar** (e quando **não**); **(3)** relação com outras skills; **(4)** regras e **exemplos concretos** (trechos/arquivos reais do repositório); **(5)** **como validar o uso** (comandos/testes executáveis); **(6)** **como evoluir e manter**. Mantém também o bloco de **fundamentação** (§0.5) e os 14 itens do AGENT_EXECUTION §6 no documento de projeto.

### 0.7 `kit-lint` valida conteúdo, não só existência (3.5)
| Grupo | O que valida |
|---|---|
| **Estrutura** | frontmatter portável; `name` = pasta; seções obrigatórias presentes, **não vazias** e com tamanho mínimo; tamanho máximo; índice completo |
| **Conteúdo** | cada regra tem exemplo; exemplos apontam para arquivos/símbolos que **existem** (busca); "como validar" cita comando que existe (alvo do `Makefile`, módulo Maven, script); bloco de fundamentação com ≥ 1 evidência de tipo P/R/N |
| **Referências** | links, ADRs, caminhos, scripts e IDs de achados (`F#`, `O-#`, `Int#`, `L#`) **resolvem**; commits citados existem (`git cat-file`) |
| **Consistência** | relações entre skills **simétricas**; skills listadas em `docs/agent-kit/README.md`, `AGENTS.md` e na pasta batem; `settings.json` com os `ask`/`deny` exigidos; skills não repetem versões do `pom.xml`; **todo registro de "falha da v1" no CHANGELOG exige evidência vinculada e existente** (anti-fabricação) |

O `kit-lint` terá **testes com fixtures ruins** (seção vazia, referência quebrada, relação assimétrica, falha sem evidência) que **precisam falhar**; sem isso o lint não é considerado verificado.

### 0.8 `agent-kit-maintenance`
Orienta a **revisão e manutenção** do kit: quando criar/alterar/aposentar uma skill, checklist (evidência → regra automática possível? → escopo → exemplos reais → validação → CHANGELOG → `kit-lint` → registro no `AI_USAGE.md`), e como registrar uma falha **real** como evidência de evolução. **Não cria registros fictícios**: o histórico de falhas da v1 só existirá quando ocorrerem de fato (Fase 4 em diante).

### 0.9 Registro de ferramenta por sessão (D3-06)
Cada sessão registra a ferramenta e o modelo **efetivamente** usados. A carga das skills só é declarada verificada na ferramenta em que houver **evidência de execução**; do contrário, fica **pendente**. Nenhuma validação no Claude Code é afirmada sem evidência fornecida.

### 0.10 Validação das regras da 3.1 × validação sistemática da Fase 5 (ajuste do autor, 22:25)

São duas validações **distintas**; nenhuma está concluída (nada foi executado).

**Fatia 3.1 — validação local obrigatória** (executada pelo agente, no working tree, sem CI):
1. Cada regra arquitetural nova tem um **teste** que demonstra o comportamento esperado (passa no baseline corrigido).
2. Quando aplicável, faz-se uma **violação controlada** da regra (ex.: `import` proibido em `domain`; `interfaces` importando `domain`; formatação fora do padrão; remoção de teste para derrubar a cobertura).
3. A violação **faz o teste ou o build falhar** (o agente registra o comando e o trecho real da falha).
4. A alteração é **revertida**.
5. O baseline corrigido **volta a passar** (`./mvnw verify`, comando e resultado registrados).
6. Comandos e resultados **reais** vão para a nota de sessão da 3.1, numa tabela *regra → violação → comando → falha esperada → resultado real*. As colunas de resultado só são preenchidas **após** a execução. A violação **não** é commitada (D3-08).
Aceite da 3.1: tabela completa e baseline verde; **não** se declara regra "validada" antes da linha correspondente ter resultado real.

**Fase 5 — validação sistemática:** incorporar essas violações controladas ao mecanismo automatizado de verificação previsto para a fase ([safeguards §4](../engineering/safeguards-strategy.md), [ADR-0012](../adr/0012-automated-safeguards.md) item 7) e garantir que sejam **reproduzíveis no CI**, no escopo aprovado da Fase 5. A 3.1 **não** substitui a Fase 5, e a Fase 5 **não** dispensa a validação local da 3.1.

### 0.11 Gate de segurança do Trivy verificável (ajuste do autor, 22:25; pré-requisito da 3.2)

Documentar critérios não basta. Antes de declarar o gate de segurança implementado, o agente **valida a configuração e os comandos reais do CI** e registra o resultado. Itens abaixo são **requisitos de verificação**, não resultados; **nada foi executado** e o Trivy **não está instalado** localmente. Versões e sintaxe de opções só entram nos documentos depois de verificadas na documentação oficial (lição O-1).

| # | O que confirmar (com execução real) | Ponto de atenção já identificado |
|---|---|---|
| T1 | **Scanners** executados (`vuln`, `secret`, `misconfig`) e por quê | O critério do §0.4 mistura "HIGH/CRITICAL com correção" e "segredo/misconfig sempre" |
| T2 | **Escopo**: arquivos (`fs` na raiz, exclusões justificadas, ex.: `target/`) e **imagens** (a imagem da API construída pelo `Dockerfile`: dentro ou fora do escopo da 3.2?) | A decisão de incluir ou não a imagem é do autor; fica explícita antes da implementação |
| T3 | O critério **HIGH/CRITICAL com correção disponível** é **realmente aplicado**: severidade, `exit code` e filtro de "sem correção" confirmados na execução | Em geral o filtro de severidade vale para todos os scanners; se o mesmo comando filtrar por HIGH/CRITICAL, um segredo ou *misconfiguration* de severidade menor **não** reprovaria, contrariando "sempre". Provável solução: **duas execuções** (vulnerabilidades com filtro; segredo/misconfig sem filtro de severidade). **A confirmar por execução**, não assumido |
| T4 | Tratamento de **secrets** e **misconfigurations** (`Dockerfile`, `docker-compose.yml`): o que reprova e o que é só aviso | Em conflito com o Sonar (S2068 já tratado, O-18) |
| T5 | **Exceções**: formato, local e regra de rastreabilidade | Cada exceção exige **justificativa**, **issue/ADR** e **prazo**; um verificador automatizado (script) reprova exceção sem esses campos; vale também para gitleaks (`.gitleaks.toml`) e dependency-review |
| T6 | **Execução real do comando configurado** e registro de: versão, comando, saída resumida e *exit code*, no baseline limpo | Local via contêiner/binário **só com autorização do autor** (instalar ferramenta ou usar `docker` fora do compose é `ask`) ou no próprio CI |
| T7 | **Prova negativa controlada**: violações **não commitadas** e revertidas (segredo sintético de padrão conhecido, `misconfig` no `Dockerfile`, dependência vulnerável conhecida) fazem o gate **falhar**; exceção com justificativa suprime; exceção **sem** justificativa é rejeitada | Só vale quando executada; o agente não afirma o resultado antes |

Gitleaks e dependency-review seguem o mesmo princípio (T3, T5–T7 aplicados a cada um). **Status do gate de segurança: Especificado, não executado, não validado.**

## 1. Objetivo e princípio

Transformar o que **realmente aconteceu** no baseline em (a) **travas automáticas** e (b) **skills v1** que orientam o agente, com o kit tratado como entregável central.

**Regra de ouro (ADR-0012): erro real vira teste/regra automática primeiro; só depois, se ainda fizer sentido, texto de skill.** Por isso as salvaguardas vêm **antes** das skills. Nenhuma skill nasce sem evidência rastreável (achado `F#`/`G#`, ocorrência `O-#`, intervenção `Int#`, ou política/ADR marcada como tal).

**Honestidade sobre a prova de uso:** na Fase 3 as skills só **nascem**. O ciclo "execução com a skill → comparação com o baseline → ajuste da skill" acontece na **Fase 4** (fatia `Position` vs. baseline `Department`, tag `baseline/phase-2-department`). O registro de "o que deu errado na v1 das skills" só existirá depois de elas serem usadas. A Fase 3 **não** fabrica esse histórico.

## 2. Ponto de partida (fatos)

| Item | Estado |
|---|---|
| Baseline `Department` (tag `baseline/phase-2-department`), revisão posterior, 66 testes, cobertura 99,5% | ✅ aprovado |
| Execução local (H2) e Compose (API + PostgreSQL), clean start OK no GitHub | ✅ aprovado |
| ADRs 0001–0017 | todas **Proposta** (aceite formal pendente — decisão D3-01) |
| `.github/` (CI, templates, dependabot) | **não existe** |
| Proteção de branch em `main` | **não protegida** |
| SonarCloud (análise automática) | ativo nos PRs; reprovou S2068 uma vez (corrigido); 3 falsos positivos `plsql` na V1 |
| `gitleaks`, `trivy`, `shellcheck` locais | **ausentes** |
| Formatação (Spotless/google-java-format) | não configurada; **simulação: reformataria 20 de 49 arquivos Java** (96+/42−), mudança só de estilo |
| Skills, `AGENTS.md`, `.claude/` | **não existem** |

*A tabela acima é o estado de partida da proposta (2026-12-08, ~22:13), mantido como histórico. Em 23:50: `.github/workflows/ci.yml`, ArchUnit, Spotless e JaCoCo (G1–G3) existem na `main`; `AGENTS.md`, `CLAUDE.md` e `.claude/settings.json` existem **só na branch** do PR #11; skills não existem; a proteção da `main` e o SonarCloud não mudaram por ação do agente.*

## 3. Evidência de entrada → destino (rastreabilidade)

Cada linha: o que o baseline mostrou → **trava automática** (T) e/ou **skill/instrução** (S).

| Evidência real | Trava (T) | Skill / `AGENTS.md` (S) |
|---|---|---|
| F11 `interfaces` enxerga `domain` por transitividade | ArchUnit: `interfaces` ⊄ `domain` | `architecture-boundaries` |
| Int4 + ADR-0017 (quem lança/traduz/converte erro) | ArchUnit; `ProblemCodeTest` (já existe) | `application-use-cases`, `api-contract`, `domain-modeling` |
| ADR-0015 L1–L10 (transação por marcador; exceção verificada comita; nesting) | ArchUnit: marcador único, não-`final`, sem dependência entre casos de uso, `execute` sem exceção verificada | `application-use-cases` |
| F5 avisos de subida (injeção antecipada) | *(teste de log: avaliar custo)* | `testing-and-verification` (inspecionar o log do smoke) |
| F6 `instance` ausente (desvio spec↔código) | testes de contrato (já cobrem) | `api-contract` |
| F9/F10 migrations (numeração, `timestamptz`), L6 `saveAndFlush`, divergência H2 | script **migrations-imutáveis** | `persistence-and-migrations` |
| F7/F12, Int3 (afirmar "sem uso" sem buscar) | JaCoCo G1–G3; PIT informativo | `testing-and-verification`; regra em `AGENTS.md` |
| F4 Java 21 / F1–F2 shell / F8 `~/.m2` / G1 bash 3.2 | enforcer (já existe); `shellcheck` | `AGENTS.md` (ambiente, `JAVA_HOME` em shell novo), `testing-and-verification` |
| O-18 senha literal no compose (Sonar S2068) | **gitleaks**; Sonar; (já corrigido) | `secure-data-handling` |
| Incidente de autorização (AI_USAGE §3.1) | `.claude/settings.json` (`ask` em push/PR); PR template | `AGENTS.md` (regra: só commit/push/PR/merge sob instrução), `secure-data-handling` |
| Spike O-3/O-4 (afirmações sobre biblioteca sem teste) | — | `AGENTS.md`: "afirmação sobre biblioteca/banco exige teste executável" |
| Kit envelhece | **kit-lint** | `agent-kit-maintenance` |

## 4. Fatias (um PR por fatia, merge humano, em ordem)

> Em nenhuma fatia a skill sendo criada é usada para construí-la. Ao fim da 3.5, `agent-kit-maintenance` é aplicada **uma vez** à revisão do próprio kit (registrada).

### 3.1 — Salvaguardas no build (`./mvnw verify`)
- **ArchUnit** (módulo `app`, regras abaixo), **Spotless** (google-java-format) com **um** commit isolado de reformatação (20/49 arquivos), **JaCoCo G1–G3** bloqueando (G1/G2 ≥ 90% linhas e ≥ 80% ramos por módulo, só testes do módulo; G3 ≥ 80% agregado; valores atuais: `domain` 100% linhas / 96% ramos, `application` 100%/100%, agregado 99,5%), PIT **informativo**.
- **Regras ArchUnit**: (1) `domain` sem Spring/Jakarta/JPA (redundante ao Maven, como rede dupla); (2) `application` sem Spring/Jakarta; (3) **`interfaces` ⊄ `domain`**, `interfaces` ⊄ `infrastructure`, `infrastructure` ⊄ `interfaces`; (4) camadas (hexagonal); (5) casos de uso em `..usecase..`: exatamente um marcador, não-`final`, sem depender de outro caso de uso, `execute` sem exceção verificada; (6) exceções de `domain`/`application` estendem `RuntimeException`; (7) `@Transactional` e entidades JPA só em `infrastructure`; (8) sem ciclos entre módulos de negócio (`organization` ↛ `employee`); (9) portas de repositório são interfaces.
- **Aceite**: verde no baseline atual; **cada regra provada uma vez por violação injetada e revertida** (registrado); gates reprovam se a cobertura cair (provado). *(A prova sistemática com CI é a Fase 5.)* **[Esclarecido, §0.10: validação local obrigatória na 3.1 = teste + violação controlada + falha observada + reversão + baseline verde + comandos e resultados reais; a validação sistemática reproduzível no CI é da Fase 5. Nada disso foi executado.]**
- **[Estado real (23:50)]** Executada **somente com ArchUnit** (escopo do autor em 22:58); Spotless e JaCoCo G1–G3 foram executados na 3.2. **Mergeada:** PR #9 (*squash* `c9b6a3e`, criado e mergeado pela conta do autor). Validação local do §0.10: **18 de 18** regras falharam com violações controladas e o baseline voltou a verde (46 testes no `app`); a tabela *regra → violação → resultado* está na [nota de sessão](../ai-sessions/2026-12-08-phase-3-slices-3-1-to-3-3.md) (execução única e combinada; logs fora do repositório; nada commitado). R8 é **vacuosa** hoje (`employee` não existe) e só foi provada com um `employee` artificial. "Gates reprovam se a cobertura cair": provado na 3.2. PIT continua informativo e **fora do CI**. A validação sistemática da Fase 5 **não** foi feita.

### 3.2 — CI e processo **[critérios de segurança explícitos, §0.4]**
- **Antes de declarar o gate de segurança implementado**, executar a verificação do §0.11 (Trivy, gitleaks e dependency-review com comandos reais).
- GitHub Actions: `build-test` (Temurin 21, `./mvnw verify`), `quality` (Spotless, gitleaks, migrations-imutáveis, shellcheck), `clean-start` (`scripts/verify-clean-start.sh`, EXE-09), `security` (dependency-review; Trivy do sistema de arquivos), `mutation` (PIT, **não bloqueante**). Dependabot, PR template (skills usadas, evidência, intervenções, ADR afetada), `CODEOWNERS`.
- Scripts: `scripts/check-migrations-immutable.sh`, `scripts/install-hooks.sh` + `.githooks/pre-commit` (Spotless, gitleaks e checagens rápidas; **degrada com aviso** se a ferramenta não estiver instalada; o CI é a verdade).
- **Aceite**: CI verde num PR; `clean-start` roda no CI; a proteção de `main` (checks obrigatórios + 1 revisão humana + sem *force push*) **só é aplicada com autorização** (decisão D3-04). **[Ajustado, §0.2: o autor configura pela UI; o agente não altera a proteção por API.]**
- **[Estado real (23:50)]** **Mergeada** (PR #10, merge `5246c19`) com **escopo menor que o acima**. Entraram: Spotless com commit `style:` isolado, JaCoCo G1–G3, jobs `build-test` e `quality` (Spotless, migrations imutáveis **com testes**, ShellCheck), pre-commit e `install-hooks.sh`, atalhos no Makefile e [quality-gates](../engineering/quality-gates.md). **Não entraram e não têm fatia atribuída (decisão do autor pendente):** gitleaks, dependency-review, Trivy e a verificação do §0.11 (**especificado, não executado, não validado**), job `clean-start` (EXE-09 segue manual), job `mutation`, Dependabot, PR template, `CODEOWNERS`. Aceite: "CI verde num PR" **atendido** (runs `48212263171`, `48213446917`, push na `main` `48213961178`); "`clean-start` roda no CI" **não atendido**. A proteção da `main` é do autor (UI); **não verificada** pelo agente.

### 3.3 — Instruções e permissões do agente
- `AGENTS.md` curto (comandos, mapa de módulos, ambiente Java 21, regras absolutas: dados sintéticos, "afirmar exige evidência/busca", "versões só após verificar", "commit/push/PR/merge só sob instrução") e `CLAUDE.md` com `@AGENTS.md`.
- `.claude/settings.json` (menor privilégio, ADR-0013): `allow` build/testes locais e `git` local; `ask` para `git push`, `gh pr create`, `docker` fora do compose, dependências novas **[ampliado, §0.1: também `git commit`, `git tag` e `gh pr merge`, pois cada operação exige instrução explícita]**; `deny` leitura de `.env*`/segredos, `push --force`, `rm -rf` fora do repo, rede externa por shell, merge, deploy. Limite honesto documentado: `deny` de Bash **não é fronteira de segurança**.
- **Aceite**: `kit-lint` verifica a presença dos `deny` obrigatórios; documento "dados que nunca chegam ao modelo / permissões" no kit.
- **[Estado real (23:50; snapshot histórico, superado pelo item seguinte)]** **Implementada e validada só na branch** (PR #11, **aberto**; CI *success*); **não revisada, não aprovada, não mergeada**. Entregue: `AGENTS.md` (texto **reproduzido** do bloco de instruções da sessão; procedência pendente do autor), `CLAUDE.md`, `.claude/settings.json` (validado contra o *schema* do SchemaStore) e [data-and-permissions](../agent-kit/data-and-permissions.md). Aceite: "documento de dados/permissões" entregue (em revisão); "`kit-lint` verifica a presença dos `deny`" **pendente (3.5)**. **Não verificado:** o efeito das regras no Claude Code. Interpretações que exigem decisão do autor (merge `ask` × `deny`, `reset --hard`, `rm -rf`, docker, `curl`): documento §3.
- **[Estado real (23:58; snapshot histórico, superado pelo item seguinte)]** **Implementada e submetida à revisão do autor** (PR #11 aberto; revisão **em andamento, com pendências**; **não aprovada, não concluída, não mergeada**). Níveis: implementada na branch ✔ · validada por schema ✔ (0 erros) · validada por CI de build ✔ (runs `48214556039` e `48216596724`; sem relação com permissões) · **validada em execução real no Claude Code: pendente** (sem acesso nesta sessão, verificado em 23:55:58; procedimento em [data-and-permissions §5.3](../agent-kit/data-and-permissions.md)) · aprovada pelo autor: não. Critérios de aceite acima **preservados e não atendidos por inteiro** (o `kit-lint` é da 3.5). D3-08 documentado como **posterior** à ADR-0013 e `ask` ≠ autorização do autor ([§2.1](../agent-kit/data-and-permissions.md)); **ADR-0013 não alterada**.
- **[Estado real (00:25)]** **Continua implementada e submetida à revisão** (não aprovada, não concluída, não mergeada). `.claude/settings.json` ajustado conforme as decisões do autor de 00:15 ([documento §2.2](../agent-kit/data-and-permissions.md)): regra exata de `JAVA_HOME` (curinga removido), `ask` para `.github/**`, `.githooks/**`, `scripts/**`, `Makefile`, `mvnw`/`mvnw.cmd`, `AGENTS.md`, `CLAUDE.md`, `docs/adr/**`, `.gitignore`, testes ArchUnit, `Dockerfile` e `docker-compose.yml`, e `Read(*.env)`; remoção **R0 mantido** (R2 e pacote C registrados como propostas futuras, §7 do documento). Níveis: implementada ✔ · validada por schema ✔ (reexecutada) · validada por CI de build ✔ (sem relação com permissões) · **validada em execução real no Claude Code: PENDENTE** (casos 1–24 do §5.3 não executados; Claude Code ausente, reverificado às 00:18; a regra exata de `JAVA_HOME` depende dessa validação) · aprovada pelo autor: as **regras** foram aprovadas para implementação, **a fatia não**. `kit-lint` segue pendente (3.5).
- **[Avaliação dos critérios de conclusão da 3.3 (2026-12-09, ~00:40; aplicada no merge de 00:34:56, `9da76e6`)]** O autor autorizou o merge da PR #11 "desde que os critérios de conclusão da fase sejam atendidos" (00:27). Resultado: **atendidos com ressalva documentada**.

  | Critério (plano §4 3.3, §0.9, §0.2) | Situação |
  |---|---|
  | `AGENTS.md` curto + `CLAUDE.md` com `@AGENTS.md` | ✔ presentes (texto do `AGENTS.md` reproduzido do bloco de instruções da sessão; procedência pendente do autor) |
  | `.claude/settings.json` de menor privilégio (ADR-0013; `ask` para commit, push, tag, PR e merge por D3-08) | ✔ implementado; regras revisadas por decisão do autor (00:15); schema 0 erros |
  | Documento de dados que nunca chegam ao modelo e permissões | ✔ [data-and-permissions](../agent-kit/data-and-permissions.md); limites honestos documentados |
  | "`kit-lint` verifica a presença dos `deny` obrigatórios" | **pendente — pertence à 3.5** (o plano atribui o `kit-lint` à 3.5); registrado como herança, não como cumprido |
  | Validação declarada só com evidência de execução (D3-06, §0.9) | **ressalva:** validação **real no Claude Code PENDENTE** (Claude Code ausente, reverificado 00:29; casos 1–24 do §5.3 não executados). O plano **permite** encerrar com o item "pendente, não concluído" |
  | Checks do CI (`build-test`, `quality`) e Sonar (informativo) | ✔ *success* no head; `./mvnw verify` local: BUILD SUCCESS (24 + 11 + 3 + 46 testes, G3 = 99,53%) |
  | Conteúdo da PR | ✔ 16 arquivos esperados: `AGENTS.md`, `CLAUDE.md`, `.claude/settings.json`, documentação; **nenhum** Java, POM, teste ou CI |

  Por isso o status da fatia ao ser mergeada é **"mergeada com ressalva"**, nunca "concluída sem pendências". Pendências herdadas: validação real no Claude Code, `kit-lint` (3.5), procedência do `AGENTS.md`, decisão do autor sobre o conflito `merge`: `deny` (ADR-0013) × `ask` (D3-08).

### 3.4 — Skills v1 (7) + documentação do kit **[condicionado ao gate de fundamentação, §0.5–0.6]**
Skills: `architecture-boundaries`, `domain-modeling`, `application-use-cases`, `persistence-and-migrations`, `api-contract`, `testing-and-verification`, `secure-data-handling` (formato portável `.claude/skills/<nome>/SKILL.md`, ≤ ~150 linhas, **apontam** para ADRs/`pom.xml`/código real, não copiam).
Para **cada** uma: `docs/agent-kit/<skill>.md` com os **14 itens** do AGENT_EXECUTION §6 e **CHANGELOG da v1 citando a evidência de origem** (tabela do §3); mais `docs/agent-kit/README.md` (como o time usa, skills **consideradas e não criadas**, checklist de criação/evolução).
`event-driven-outbox` **não** nasce aqui (baseline controlado do outbox na fatia 4.3).
- **Aceite**: toda skill com ≥ 1 evidência rastreável (ou marcada "derivada de política"); recorte e conexões justificados; nenhuma versão/ADR copiada em texto.
- **[Estado real (23:50; histórico)]** Não iniciada. Depende da revisão da 3.3 e do gate de fundamentação (§0.5–0.6).
- **[Estado real (2026-12-09, 00:45; histórico, superado pelo de 08:45)]** **Iniciada, bloqueada pelo gate.** Branch `feat/phase-3-4-agent-skills`, criada de `main` em `9da76e6`; **sem PR** (não autorizado). **Escopo autorizado e executado:** só o primeiro passo, [docs/agent-kit/foundations.md](../agent-kit/foundations.md) (rascunho: 7 skills + `agent-kit-maintenance` informativa; 55 referências verificadas por busca; 2 divergências do plano com o repositório registradas). **Critérios de aceite (acima): nenhum cumprido ainda.** **Bloqueio real:** revisão do autor do `foundations.md` (6 decisões em §4 dele); até lá não se criam `.claude/skills/**`, `docs/agent-kit/<skill>.md` (14 itens + CHANGELOG), `docs/agent-kit/README.md` nem registros de "falha da v1" (não existem). **Próximos passos após a aprovação:** skills na ordem 1 → 7; `SKILL.md` ≤ ~150 linhas apontando para ADRs/`pom.xml`/código real; doc de 14 itens e CHANGELOG com a evidência de origem; nenhuma skill usada para se construir; depois o README do kit.
- **[Estado real (2026-12-09, 10:10)]** Skills v1 **commitadas e publicadas** em `cea473b` (09:53, instrução explícita; 26 arquivos, +932/−30), na branch `feat/phase-3-4-agent-skills`, **sem PR**. Status da fatia, sem mudança: *implementada na branch*, *validação documental reportada* (referências e comandos executados), **revisão final do autor pendente**, **não** mergeada, **não** "concluída"; Claude Code real, prova de uso e `kit-lint` **pendentes**. **Ressalva:** o clean start foi feito sobre o estado **commitado** (`cbf38b5`), não sobre o working tree com as skills, e **não valida as skills em Markdown**. Registro: [nota §7](../ai-sessions/2026-12-09-phase-3-4-skills-v1.md#7-pós-commit-correção-de-registros-2026-12-09-1010).
- **[Estado real (2026-12-09, 08:45; histórico quanto a commit/push)]** **Gate aprovado pelo autor com ajustes (08:24)** ([foundations §7](../agent-kit/foundations.md#7-decisão-do-autor-2026-12-09-0824)): receita de feature vertical fora da v1 (hipótese H-1, Fase 4); O-20/O-21/O-26 aceitas só no sentido específico; `domain-modeling` e `application-use-cases` separadas (fusão só após a Fase 4); `api-contract` com escopo reduzido (OpenAPI/paginação/teste de contrato = futuro, S11); `agent-kit-plan` corrigido; **ADR-0015 intocada**. **7 skills v1 + 7 docs de projeto + [README do kit](../agent-kit/README.md) implementados no working tree da branch `feat/phase-3-4-agent-skills`** (HEAD `cbf38b5`; **sem commit, push ou PR**: o autor pediu o diff completo antes de qualquer Git de escrita). Só `.md`; nenhum Java, POM, teste, CI ou ADR alterado. **Critérios de aceite (acima), com o que se sabe e o que não:** toda skill com ≥ 1 evidência rastreável e coluna "o que não prova" ✔ (a verificar pelo autor); recorte e conexões justificados ✔ (itens 4, 5 e 12 de cada doc); nenhuma versão/ADR copiada em texto ✔ (as skills apontam; verificador de referências 0 falhas em 608 tokens); `SKILL.md` ≤ ~150 linhas ✔ (43–65); 14 itens + CHANGELOG com a evidência de origem ✔; README do kit com "consideradas e não criadas" e checklist ✔. **Não comprovado:** revisão e aprovação do autor; carregamento das skills e efeito das permissões no Claude Code (**PENDENTE**); prova de uso (Fase 4); `kit-lint` (3.5). Status da fatia: **implementada na branch, validada por referência e comando, aguardando revisão** — **não** "concluída", **não** mergeada. Registro: [nota](../ai-sessions/2026-12-09-phase-3-4-skills-v1.md).

### 3.5 — `kit-lint` e `agent-kit-maintenance` **[ampliado, §0.6–0.8]**
- `scripts/kit-lint.py` (stdlib; roda no CI e no pre-commit): frontmatter portável, `name` = pasta, `description`, links/ADRs/caminhos/comandos citados existem, tamanho máximo, `settings.json` com `deny`, índice de skills completo.
- `agent-kit-maintenance` (skill 9): como criar/alterar/aposentar skill; aplicada **uma vez** à revisão do kit.
- **Verificação de carga**: listar as skills no **Copilot CLI** (nova sessão, registrado) e pelo autor no **Claude Code** (registrado como "verificado pelo autor"); sem isso o item fica **pendente**, não "concluído".
- **Aceite**: `kit-lint` verde no CI; evidência de carga registrada com a ferramenta real.
- **[Estado real (23:50)]** **Não iniciada.**
- **[Entradas registradas em 2026-12-09, 10:50 — auditoria independente da 3.4; a 3.5 continua NÃO iniciada]** o `kit-lint` deve incluir **parse YAML real** do frontmatter (um `description` inválido em `application-use-cases` passou pelo primeiro verificador), checagem de que comandos citados apontam para alvos existentes, coerência de estado documental (HEAD/commit/contagens), nomes de teste/regra citados em ADRs e a presença das regras de `settings.json` conforme a decisão do autor sobre `git add` e merge. Lista completa em [docs/agent-kit/README.md §9](../agent-kit/README.md); procedimento de validação prática (pendente) em §8.
- **[Estado real (2026-12-09, ~13:55; histórico — superado pelo item abaixo quanto a commit/push/PR/CI)]** **Implementada e validada localmente, sem commit/push/PR.** `scripts/kit-lint.py` (stdlib, parser YAML real do frontmatter conforme exigido acima) e `scripts/test-kit-lint.sh` (14 fixtures: 1 positiva + 13 negativas, cobrindo os 4 casos mínimos do §0.7 — seção vazia, referência quebrada, relação assimétrica, falha sem evidência — mais `name` divergente, `description` ausente, YAML inválido, ADR/identificador inexistente, comando para alvo inexistente, skill fora do índice, `deny` ausente, tamanho acima do limite) criados e **executados**: `kit-lint` 0 erros contra as 8 skills reais (1 achado real corrigido: assimetria `secure-data-handling` ↔ `architecture-boundaries`); `test-kit-lint.sh` 14/14. Skill 9 (`agent-kit-maintenance`) criada e **aplicada uma vez** ao kit existente, como previsto. Integrado ao job `quality` do CI e ao `.githooks/pre-commit` (testado localmente de verdade, não só "deveria funcionar"). **Verificação de carga no Copilot CLI/Claude Code: PENDENTE** (nenhuma ferramenta nativa de skills disponível nesta sessão) — item **não** declarado concluído. Execução real no GitHub Actions **não observada** (sem push) — *isto mudou, ver item abaixo*. Registro completo: [nota da sessão](../ai-sessions/2026-12-09-phase-3-5-kit-lint.md).
- **[Estado real (2026-12-09, ~14:33)]** Commit `e5dc7e3` + push na branch `feat/phase-3-5-kit-lint`; **PR [#13](https://github.com/silvars/itau-people-management-service/pull/13) aberto** (sem merge). **Implementação tecnicamente aprovada na revisão do autor.** CI real, run [48362360685](https://github.com/silvars/itau-people-management-service/actions/runs/48362360685): `build-test` ✅, `quality` ✅ (2 passos novos de `kit-lint` executados de verdade pelo GitHub Actions), `SonarCloud Code Analysis` ✅. **Pendente, não declarado concluído:** carregamento real das 8 skills em Claude Code/Copilot CLI; aprovação final e merge (sob decisão explícita do autor).

## 5. Critérios de aceite da fase

1. `./mvnw verify` roda ArchUnit + Spotless + JaCoCo (G1–G3), verde no baseline; regras provadas por violação injetada.
2. CI (build-test, quality, clean-start, security) verde; EXE-09 automático.
3. `AGENTS.md`, `.claude/settings.json`, PR template, hooks e `kit-lint` presentes e verificados.
4. 7 skills + `agent-kit-maintenance`, cada uma com doc de 14 itens e CHANGELOG com evidência de origem.
5. `AI_USAGE.md` (§1 setup, §2 divisão, §5 evolução), matriz e `docs/ai-sessions/` atualizados **só com fatos**; autorizações de commit/push/PR/merge registradas.
6. **Nenhuma** skill usada para gerar código de produto; fim da fase = **gate humano** (você revisa antes da Fase 4).
7. *(Ajuste do autor)* Cada skill com fundamento P/R/N revisado pelo autor **antes** de existir, conteúdo mínimo do §0.6 e `kit-lint` de conteúdo (§0.7) provado por fixtures que falham.
8. *(Ajuste do autor)* gitleaks, dependency-review e Trivy com critérios bloqueantes do §0.4 **e verificados por execução real (§0.11)**; Sonar informativo.
9. *(Ajuste do autor)* Nenhuma operação Git/GitHub sem instrução explícita; evidências de sessão com a ferramenta real; sem validação declarada em ferramenta sem evidência.

## 6. Fora do escopo da Fase 3

`Position`/`Employee`, outbox, Kafka (app e Compose — **confirmado pelo autor: fatia 4.5, não antecipar**) e smoke de eventos, *golden tasks* e *violation injection* em CI (Fase 5), skill `event-driven-outbox` (4.3), PIT bloqueante, Dockerfile/Compose novos, qualquer reescrita do baseline.

## 7. Riscos

| Risco | Mitigação |
|---|---|
| Reformatação de 20 arquivos polui o diff | commit **isolado** `style:` sem mudança de comportamento; testes antes/depois |
| Skills especulativas (sem evidência) | tabela do §3; `kit-lint` exige "origem" no CHANGELOG |
| Regras ArchUnit com falso positivo bloqueando trabalho | exceção só com comentário + issue/ADR (safeguards §5) |
| CI lento (Testcontainers + clean-start) | jobs paralelos; `clean-start` só em PR/`main`; PIT fora do caminho crítico |
| Skills não carregarem na ferramenta do autor | verificação explícita nas duas ferramentas; item pendente se não verificado |
| Eu agir além do autorizado (já ocorreu, AI_USAGE §3.1) | `ask` no `settings.json`; commit/push/PR/merge só sob instrução explícita |
| Sonar automático gera falsos positivos que não dá para suprimir por arquivo | marcação manual na UI (autor) ou tratá-lo como informativo |

## 8. Decisões que preciso de você antes de começar *(recomendações originais do agente, preservadas; resolução em §8.1)*

| ID | Decisão | Recomendação |
|---|---|---|
| **D3-01** | Marcar as ADRs 0001–0017 como **Aceita**? (as skills as referenciam) | Aceitar após sua leitura de 0015, 0016 e 0017; as demais já foram aprovadas na Fase 1 |
| **D3-02** | **Quando** o Kafka entra no Compose (obrigatório, decisão sua): (a) fatia 4.5, junto do adaptador; (b) já na Fase 3, só como infraestrutura saudável **sem uso** (rotulado), para o clean start já cobrir PostgreSQL + Kafka | (a); se preferir (b), vira fatia 3.2b e o smoke de evento fica para a 4.5 |
| **D3-03** | Formatador: google-java-format padrão (2 espaços, o estilo atual) com reformatação isolada | Sim |
| **D3-04** | Posso configurar a **proteção de `main`** (checks obrigatórios, 1 revisão humana, sem *force push*) via `gh api`, ou prefere configurar na UI? | Você autoriza e eu aplico; checks obrigatórios: `build-test`, `quality`, `clean-start` |
| **D3-05** | Sonar: obrigatório ou informativo? (3 falsos positivos `plsql`; análise automática não aceita exclusão por arquivo) | Informativo; falsos positivos marcados por você na UI |
| **D3-06** | Agente das sessões da Fase 4: **Claude Code** (AGENT_EXECUTION) ou **Copilot CLI** (usado até aqui)? Define onde provar a carga das skills e qual `settings.json` é testado | Registrar a ferramenta real por sessão; você verifica a carga no Claude Code |
| **D3-07** | Pre-commit: **degradar com aviso** se `gitleaks`/`shellcheck` não estiverem instalados (CI obrigatório) ou exigir instalação local? | Degradar |
| **D3-08** | Autorização de processo: posso **commitar, fazer push e abrir PR por fatia** (nunca mergear), ou quer autorizar a cada passo? | Autorização por fatia, explícita |
| **D3-09** | PIT segue **informativo** até a Fase 5 (como na ADR-0010)? | Sim |
| **D3-10** | `Department.restore`: manter até a Fase 4 (proposta) | Sim |

### 8.1 Resolução das decisões (2026-12-08, ~22:13)

| ID | Recomendação original do agente | **Decisão do autor** | Coincide? |
|---|---|---|---|
| D3-01 | Aceitar as ADRs 0001–0017 após ler 0015, 0016 e 0017 | **Não** marcar como definitivamente aceitas ainda; o autor revisa pessoalmente 0015, 0016 e 0017 antes da aprovação final; preservar o histórico das decisões anteriores | **Não** (mais conservadora) |
| D3-02 | Kafka na fatia 4.5 | Compose completo = PostgreSQL + Kafka; H2/local só demonstração; Kafka no Compose e smoke de eventos **na 4.5**, sem antecipar | Sim |
| D3-03 | google-java-format com reformatação isolada | Aprovado; commit **isolado**, sem alterações funcionais; preservar rastreabilidade do baseline | Sim |
| D3-04 | Autor autoriza e o agente aplica a proteção via `gh api` | **Não** alterar a proteção por API; o autor configura pela UI | **Não** |
| D3-05 | Sonar informativo | Sonar informativo; **gitleaks e dependências com critérios explícitos no CI**; segurança não pode depender só de análise informativa | Parcial (adiciona critérios) |
| D3-06 | Registrar a ferramenta real; autor verifica carga no Claude Code | Registrar a ferramenta **realmente usada**; sem declarar validação em outra ferramenta sem evidência de execução | Sim (reforçado) |
| D3-07 | Degradar com aviso | Aviso permitido; **gates obrigatórios no CI** | Sim |
| D3-08 | Autorização por fatia; commit/push/PR sem merge pelo agente | Autorização por fatia, mas **cada operação Git/GitHub exige instrução explícita**; aprovação do plano **não** é autorização retroativa nem automática | **Não** (mais restritiva) |
| D3-09 | PIT informativo | Informativo até a Fase 5 | Sim |
| D3-10 | Manter `Department.restore` até a Fase 4 | Manter; não alterar o baseline antecipadamente | Sim |

## 9. Ordem e pontos de revisão

3.1 → 3.2 → 3.3 → 3.4 → 3.5, **um PR por fatia**, cada uma com revisão e merge seus **(ajuste: o agente só abre PR/faz merge sob instrução explícita; ver §0.1 e §0.3)**. Pontos de parada naturais: após 3.1 (travas), após 3.3 (permissões), após 3.5 (kit completo, **gate para a Fase 4**). Registro contínuo (nunca retroativo em lote) em `AI_USAGE.md` e `docs/ai-sessions/`.
