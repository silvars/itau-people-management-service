# Diário de engenharia com agentes

> Este é o meu diário técnico: o que pedi aos agentes, o que decidi, o que corrigi e o que não deleguei. **Só entram fatos com fonte** (commit, log, sessão, documento); estimativa vem marcada e o que não sei fica "desconhecido". Versão integral anterior (149 KB, com todas as decisões, ocorrências e prompts literais): [diário completo](docs/archive/AI_USAGE-diario-completo-2026-12-11.md). Sessões reais exportadas e sanitizadas: [exports](docs/ai-sessions/exports/README.md).
> **Estado (2026-12-11, `main@0a2a7a1`):** fases 1–5.5 integradas; Fase 5.6 integrada (PR #30) e **não declarada concluída** — faltam aceites meus ([relatório](docs/evidence/phase-5-6/final-closure-report.md)).
> **Procedência:** consolidação, em primeira pessoa, dos registros feitos durante o projeto; nada foi acrescentado além deles e das medições da §9. Nas decisões 1, 2 e 8 o registro original deixou o motivo "a preencher"; o texto abaixo segue o que as ADRs 0003, 0006, 0007 e 0010 documentam, e a minha confirmação pessoal desses três motivos continua pendente. A §10 só sintetiza lições já registradas.

## 1. Setup

- **Ferramenta:** GitHub Copilot (Copilot SDK no VS Code). O histórico local de sessões identifica os modelos: `claude-sonnet-5.5` e `claude-sonnet-5` (e 31 chamadas a `gpt-6-luna`); os registros antigos diziam "modelo não identificado". Os *trailers* dos commits dizem "Copilot CLI" em 33 commits (rótulo herdado, divergência não resolvida: não reescrevo histórico) e "Copilot SDK (VS Code)" em 9. **Claude Code não foi usado** nas sessões: skills e permissões nunca foram validados nele.
- **Outras IAs (informado por mim, sem registro no repositório):** o plano mestre `AGENT_EXECUTION.md` foi estruturado com outra IA, e um ChatGPT revisava o diff das branches e dava o OK. Modelo/versão não registrados.
- **Configuração do agente:** `AGENTS.md` (reproduzido do bloco de instruções da sessão; procedência do texto pendente), `CLAUDE.md`, `.claude/settings.json` (allow 20 / ask 40 / deny 51), 9 skills e `scripts/kit-lint.py`.
- **Ambiente alterado:** Temurin 21 via SDKMAN (o padrão da máquina segue 17), imagens `postgres:17-alpine` e `apache/kafka:4.0.0`; ShellCheck, Gitleaks e Trivy em `~/.cache/people-tools/bin` (fora do repositório).

## 2. Divisão do trabalho e o que conta como intervenção de IA

Fases 0–3.4: agente livre, **sem skills** (de propósito: o baseline `Department` serviu para observar falhas reais antes de criá-las). Skills usadas desde a 3.5 (`agent-kit-maintenance`) e a 4.1 (as de camada). Eu aprovo, reviso e decido; o agente propõe e executa.

| Tipo de intervenção da IA | O que conta | Como comprovo |
|---|---|---|
| Geração de código | classe, SQL ou script novo escrito pelo agente | commit com `Co-authored-by: Copilot` ou `Agent:` |
| Alteração | edição de arquivo existente (código, config, docs) | idem |
| Refatoração | mudança de estrutura sem mudar comportamento (ex.: tradução de erros, `08bad75`) | commit + testes verdes |
| Testes | testes escritos ou ajustados pelo agente — risco de confirmarem o código (ADR-0010) | PIT, ITs e injeção de violações como verificação independente |
| Revisão | análise sem alterar nada (baseline, auditorias, diagnósticos) | notas em `docs/ai-sessions/` |
| Documentação | ADRs, specs, relatórios, este diário | commits `docs:` |
| Execução de comandos | Maven, Docker, scanners, `gh` | só conta com saída real; permissões em `AGENTS.md` |
| Sugestão descartada | proposta que não entrou | O-1 (Boot 3.5.x), Intervenção 1 (`@Transactional`), Intervenção 2 (mensageria em processo), R2 de `rm` |

*Intervenção humana* é outra coisa: quando revisei e o agente precisou corrigir (§4).

| Fase | Data | O que entrou | Skills |
|---|---|---|---|
| 0–1 | 12-08 | inspeção, PRD, SPEC, ADRs, spike Java 21 + Boot 4.2 | nenhuma |
| 2, 2b | 12-08 | baseline `Department`; execução local e Compose | nenhuma (deliberado) |
| 3.1–3.3 | 12-08 | ArchUnit; Spotless, JaCoCo e CI; `AGENTS.md` e permissões | nenhuma |
| 3.4, 3.5 | 12-09 | 7 skills v1; `kit-lint` e `agent-kit-maintenance` | criadas; 1ª aplicação (3.5) |
| 4.1–4.6 | 12-09 | `Position`, `Employee`, Outbox, Kafka/DLT, API governance | de camada, 1ª prova de uso |
| 5.1–5.5 | 12-10 | gaps de qualidade (ADR-0020), PIT, CI de segurança | manutenção do kit |
| 5.6 | 12-11 | prova final: Golden Tasks, injeções, Kit, Outbox (PR #28, #29, #30) | idem |


## 3. Decisões

**Decisão 1 — Estrutura Maven.** *Contexto:* o desafio exige domínio sem framework, e regra escrita em prosa ou skill não impede violação. *Agente sugeriu:* multi-módulo `domain`, `application`, `infrastructure`, `interfaces`, `app`. *Alternativas:* módulo único + ArchUnit (o `import` de Spring no domínio compila); JPMS (pesado, pouco idiomático com Spring); Spring Modulith (bom para módulos de negócio, não cobre camadas — fica para ADR futura). *Decidi:* multi-módulo, mais ArchUnit no `app` para o que o classpath não impede ([ADR-0003](docs/adr/0003-enforce-boundaries-maven-modules-archunit.md)). *Por quê:* quero que o **build falhe**: "domínio sem Spring" vira impossível de compilar. *Trade-offs:* mais POMs e build mais lento; o agente precisa saber onde criar cada classe (skill `architecture-boundaries`); **não** impede lógica de negócio vazar para um controller sem import proibido — isso é revisão humana e mutation testing. *Prova:* 18 de 18 regras ArchUnit falharam quando violadas (2026-12-08) e VI-1 na Fase 5.6.

**Decisão 2 — Mensageria.** *Contexto:* gravar no banco e publicar no Kafka são duas escritas sem transação distribuída; o desafio prefere Kafka e o projeto também precisa rodar sem Docker. *Agente sugeriu:* Outbox + porta de publicação com adaptadores `@Async` e Kafka. *Alternativas:* CDC/Debezium (componente operacional a mais), listener `AFTER_COMMIT` (janela de perda), publicar dentro da transação (acopla a API ao broker), exactly-once do Kafka (não cobre o banco), RabbitMQ/Spring Cloud Stream. *Decidi:* Transactional Outbox gravado na mesma transação, relay por polling e porta `MessagePublisher` ([ADR-0006](docs/adr/0006-transactional-outbox.md), [ADR-0007](docs/adr/0007-kafka-and-message-ports.md)). O adaptador em processo existe **só** no perfil `local` e **não substitui** testes reais de Outbox, Kafka, falha e idempotência (Intervenção 2). *Por quê:* nenhum evento perdido e broker fora do ar não derruba a API; trocar o broker é trocar o adaptador. *Trade-offs:* latência de um poll; duplicatas possíveis, logo consumidor idempotente (`UNIQUE(event_id)`); **at-least-once**, sem exactly-once e sem ordem global; dois transportes a testar; o H2 não reproduz `SKIP LOCKED` (o spike mostrou 0 linhas). *Descoberta da Fase 5.6:* com ≥2 relays a ordem **por agregado** também pode inverter (`OutboxRelayOrderingIT`); a correção está em aberto e exige nova ADR.

**Decisão 8 — Cobertura e mutação.** *Contexto:* o desafio sugere ≥80%; testes escritos pelo mesmo agente tendem a confirmar o código, não a especificação. *Agente sugeriu:* 90% em domínio/aplicação e PIT no domínio como job a estabilizar. *Decidi:* manter 90% com escopo, exclusões e gates **separados** (G1 `domain`, G2 `application`, só com testes do próprio módulo; G3 agregado ≥80%); PIT só no `domain`, não bloqueante no início, sem mutation da aplicação inteira ([ADR-0010](docs/adr/0010-testing-strategy-and-coverage.md)). *Por quê:* ITs não devem inflar a cobertura do núcleo, e cobertura de linha é fácil de "enganar" — o PIT mede se as asserções detectam defeito. *Resultado:* score 94,57% (7 sobreviventes: 4 lacunas reais, 3 equivalentes) → 97,67% (126/129) após novos testes; aprovei `mutationThreshold=90` em 2026-12-10, bloqueante no CI desde a 5.4. *Trade-offs:* CI mais lento (Testcontainers + PIT); infra e interfaces dependem de ITs; cobertura é piso, não prova; se cair, corrijo o teste, nunca o limite.

**Demais decisões (resumo; detalhe no [diário completo](docs/archive/AI_USAGE-diario-completo-2026-12-11.md) §3, mesma numeração):**

| # | Decisão | Resultado |
|---|---|---|
| 3 | Java/Boot | Java 21; Boot 4.2.0 só após spike (a sugestão 3.5.x era de memória — O-1) |
| 5 | Transação (D-06) | `application` sem Spring; marcadores + advisors na infra ([ADR-0015](docs/adr/0015-transaction-boundary-without-spring-in-application.md)); minha revisão final pendente |
| 6–7 | Versionamento e erros | header `API-Version` sem fallback; `DELETE` = inativação (404, 422) |
| 10, 24 | ADRs | não marco como aceitas antes de rever 0015–0017; só a 0019 foi aceita |
| 18 | Erros por camada | domínio lança, aplicação traduz, interface converte ([ADR-0017](docs/adr/0017-error-translation-by-layer.md)) |
| 22 | Compose | PostgreSQL + Kafka; H2/local só demonstração |
| 27 | Proteção da `main` | eu configuro pela UI, nunca por API |
| 63, 66 | Merge | **o agente não executa merge**, nem de PR nem local |

### 3.1 Autorizações (commit, push, PR, merge)

Regra desde 2026-12-08: o agente só faz `commit`, `push`, `tag` e PR com instrução explícita **minha** para aquela operação; aprovar plano não autoriza; merge é sempre meu. Lacuna conhecida: o commit direto `9ce8a19` na `main` (22:57:58) não tem instrução localizada. Cronologia completa no diário completo §3.1.

## 4. Intervenções humanas (correções que fiz ao trabalho do agente)

Doze registradas; a classificação final (documental × implementação) e o mínimo de 5 do desafio ficam para eu confirmar. A autoria de algumas revisões (eu × ChatGPT) é desconhecida (§1).

- **Intervenção 1** — agente propôs `@Transactional` em `application`; pedi para evitar Spring espalhado → ADR-0015, `bannedDependencies`, `TransactionBoundaryIT`.
- **Intervenção 2** — ITs "parametrizados" deixariam a mensageria em processo substituir os testes reais; barrei → suíte de correção só em PostgreSQL + Kafka reais.
- **Intervenção 3** — afirmou código "sem uso" sem busca de referências (só metade era verdade) → errata e regra: "sem uso" exige busca.
- **Intervenção 4** — tradução de erros em aberto no baseline; defini as camadas → ADR-0017, `ProblemCodeTest`.
- **Intervenção 5** — o check de migrations avaliava a árvore de trabalho, não o índice → corrigido (`b65152d`), 15 casos de teste.
- **Intervenção 6** — fatias 3.1–3.3 sem diário nem notas → auditoria e lição L13.
- **Intervenção 7** — "validada" sem separar schema, CI e execução real → níveis de validação explícitos.
- **Intervenção 8** — `settings.json` com curingas e `.env` mal cobertos → regra exata de `JAVA_HOME`, 13 guardas `ask`, `Read(*.env)`.
- **Intervenção 9** — "sem sobreposição de regras" (só não havia duplicata) → corrigido nos 3 documentos.
- **Intervenção 10** — receita de feature vertical apresentada como prática comprovada → rebaixada a hipótese.
- **Intervenção 11** — registros de estado desatualizados após o commit → estado antigo marcado como histórico.
- **Intervenção 12** — auditoria independente da 3.4: o verificador não fazia *parse* de YAML → corrigido; `kit-lint` o faz.

**Ocorrências do agente que a verificação pegou (não contam como intervenção humana):** O-1 Boot sugerido de memória; O-2 premissas refutadas pelo spike (`SKIP LOCKED` no H2, sufixo do DLT); O-3 justificativa errada na ADR-0015; O-4 conflito de `@ControllerAdvice`; O-5…O-16 achados F1–F12 do baseline (em `baseline-findings`); O-17 smoke quebrado no bash 3.2; O-18 senha literal no Compose (Sonar); O-19 18 issues de shell; O-20 check de migrations (= Intervenção 5); O-21 prova de G1/G2 que "passou" (`append=false`); O-22 diário desatualizado; O-23 procedência do `AGENTS.md`; O-24 rótulo da ferramenta; O-25 permissões imprecisas; O-26 `JAVA_HOME` com curinga; O-27 "sem sobreposição"; O-28 comando sem `-am`; O-29 grep de segredo com falso positivo; O-30 estado desatualizado; O-31 YAML inválido numa skill; O-32 `PATH` no `export`.

## 5. Evolução das skills

7 skills v1 criadas em 2026-12-09 (3.4) e `agent-kit-maintenance` na 3.5; depois `event-driven-outbox`. A `agent-kit-maintenance` foi aplicada três vezes: revisão do kit (3.5), `api-contract` v2 e `event-driven-outbox` v2 (4.6) e `event-driven-outbox` v3 (corrida entre `@Scheduled` e a chamada direta do teste). **Não** há prova de que o Claude Code carregou qualquer skill; `kit-lint` valida estrutura, não efeito.

## 6. Prompts e skills

### 6.1 Casos reais (exportados em [docs/ai-sessions/exports](docs/ai-sessions/exports/README.md))

| Caso | Sessão | Resultado |
|---|---|---|
| 1 — sucesso | [Fase 4.5, `ON CONFLICT` × H2](docs/ai-sessions/exports/2026-12-09-phase-4-5-h2-on-conflict-fix.md) | causa raiz confirmada por bytecode e *probe*; validei com `verify` e smoke |
| 2 — sucesso | [Fase 5.3, PIT](docs/ai-sessions/exports/2026-12-10-phase-5-3-mutation-testing-domain.md) | 7 sobreviventes classificados sem inflar o score |
| 3 — malsucedido | [Fase 5.2](docs/ai-sessions/exports/2026-12-10-phase-5-2-quality-hardening-fixes.md) | correções escritas sem poder executar; intervim em quatro turnos seguintes (erros de compilação e dois testes restantes) |

Os exports trazem os prompts literais, turno a turno (inclusive o da 5.2, que antes não estava transcrito). Outro caso malsucedido (Fase 5.6): `brew install` compilando ShellCheck/Trivy em Mac Intel foi interrompido; usei os binários oficiais.

## 7. Verificação (executada, com fonte)

`./mvnw verify` verde (445 testes = 95 + 79 + 36 + 23 + 212 por módulo; G1–G3 e Spotless); PIT 97,67%; Validation Kit `--full` com **3 execuções `PASS`** ([kit-2026-12-11](docs/evidence/phase-5-6/validation-runs/kit-2026-12-11/)); injeção de violações VI-1..3 em clone descartável; prova de que um check vermelho bloqueia o merge, em **repositório descartável** ([ci-blocking-evidence §8](docs/evidence/phase-5-6/ci-blocking-evidence.md)); `main@4cded67` com CI verde. **Não validado:** skills e permissões no Claude Code; renderização dos diagramas no GitHub.

## 8. O que não deleguei

Aprovar ADRs; decidir a ordem com ≥2 relays e a interface de reprocessamento de `FAILED`; merge e proteção da `main`; todo commit/push/PR sem instrução minha; o aceite das Golden Tasks e deste diário; validar skills no Claude Code; revisar PRD/SPEC.

## 9. Números

| Item | Valor | Fonte e limite |
|---|---|---|
| Commits | 111 (81 sem merge), de 2026-12-08 21:08 a 2026-12-11 10:11 (UTC−3) ≈ 61 h de calendário | `git log`; 34, 31, 22 e 24 commits nos dias 8, 9, 10 e 11 (incluem merges) |
| Sessões | 20 sessões, 201 prompts; de 2026-12-08 19:16 a 2026-12-11 10:07 (62,9 h de calendário) | histórico local do Copilot |
| Tempo **ativo** (estimativa) | 12,9 h (intervalos ≤15 min), 23,5 h (≤30 min), 29,4 h (≤60 min) | **estimado** por intervalos entre prompts; não é medição |
| Tempo de geração | 11,8 h somadas nas chamadas à API | medido (`duration_ms`); soma, não relógio |
| Meu tempo de revisão/decisão e das IAs externas | **desconhecido** | não há registro |
| Chamadas à API | 4.193: `claude-sonnet-5` 2.254 (53,8%), `claude-sonnet-5.5` 1.908 (45,5%), `gpt-6-luna` 31 (0,7%) | mede **uso**, não participação em código |
| Tokens | 1,32 bi de entrada (97,7% lidos do cache) e 4,9 mi de saída | idem; consulta em 2026-12-11 10:54, sessão ainda aberta |
| Participação em código | 70 de 81 commits sem merge (86%) atestam agente; nesses commits estão 98,0% das linhas adicionadas em produção/infra, scripts e configuração (10.799 de 11.022), 97,9% em testes (10.336 de 10.555) e 94,1% em docs | o *trailer* atesta uso, **não** autoria linha a linha |
| Por agente/modelo | **não mensurável** | os commits não registram o modelo |
| Custo em US$ | **desconhecido** | faltam tabela de preços/fatura; os eventos trazem `request_multiplier` e `total_nano_aiu`, que não converti |

Os 11 commits sem atestado incluem 2 do Dependabot, 3 de Golden Tasks escritas pelo agente e commitadas por mim, e ajustes meus de CI; não são "100% humanos".

## 10. O que eu faria diferente

(Síntese de lições já registradas.) Registraria no **mesmo PR** de cada fatia o diário e a nota de sessão (L13); gravaria o modelo e o caminho da sessão em cada commit, em vez de rótulos herdados; arquivaria o log bruto de toda validação que eu relato; exportaria as sessões durante a fase, não depois; validaria as skills e as permissões no Claude Code antes de chamar o kit de pronto; e fecharia a aceitação das ADRs ao fim de cada fase, para não carregar 19 ADRs `Proposta`.

## Changelog do diário

- **2026-12-08 22:25** Etapa A da Fase 3 commitada (`14196c1`), PR ainda não criado; decisões 34–36.
- **22:38** Etapa A mergeada (PR #7, `a4d1ddc`); 3.1 não iniciada.
- **22:53** `main=28b8aa3` (PR #8); correções no working tree.
- **23:50** `main=5246c19`: 3.1 (PR #9) e 3.2 (PR #10) mergeadas; 3.3 aberta (PR #11), efeito das permissões não verificado.
- **23:58** 3.3 em revisão; níveis de validação explícitos (schema ✔, CI ✔, Claude Code pendente).
- **2026-12-09 00:25** decisões de `settings.json` aplicadas (JAVA_HOME exato, 13 `ask`, `Read(*.env)`).
- **00:40** merge da PR #11 autorizado com critérios (00:27).
- **00:45** PR #11 mergeada com ressalva (`9da76e6`); 3.4 iniciada.
- **08:45** gate da 3.4 aprovado (08:24); 7 skills v1 no working tree.
- **10:10** `cea473b` publicado (26 arquivos, +932/−30).
- **10:55** auditoria independente da 3.4 tratada.
- **11:05** decisões: agente não faz merge; `deny` de `git add -f`; Actuator sem variáveis de ambiente.
- **11:15** `git add -Af` e `git merge` local bloqueados (51 `deny`); Claude Code não executado.
- **2026-12-11** Fase 5.6: casos de §6.1 (2 sucessos, 1 malsucedido), PR #30 mergeada.
- **2026-12-11 (esta versão)** diário reescrito (≤25 KB), integral arquivado, sessões exportadas, ADRs e documentação reorganizadas.
