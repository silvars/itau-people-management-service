# A-01 — Candidatos a casos reais para o `AI_USAGE.md` (**para sua confirmação; nada foi escrito no `AI_USAGE.md`**)

> **Documento arquivado em 2026-12-11 (histórico, não atualizado).** Candidatos a casos de uso de IA levantados na rodada 1 da Fase 5.6. Preservado como registro e para rastreabilidade; **não** descreve o estado atual. Estado vigente: [AI_USAGE.md](../../../AI_USAGE.md).


> Fonte: histórico **local** de sessões do Copilot desta máquina (consulta somente leitura) cruzado com registros versionados no repositório. Ferramenta: as sessões se identificam como GitHub Copilot (Copilot SDK no VS Code); **modelo não identificado** nelas (mesma ressalva de `AI_USAGE.md` §1). O histórico de sessões **não está no repositório**; por isso cada candidato aponta também para registros versionados. Prompts abaixo são **trechos fiéis** (não parafraseados quando entre aspas); resultados e validações são resumos de respostas e registros citados. Nenhum token, credencial ou dado pessoal foi copiado.
> Regras: não escolhi os três casos por você; **lacunas** estão marcadas como tal. Cada candidato tem os 7 campos pedidos.

## Candidatos a caso **bem-sucedido**

### S1 — Falha intermitente do CI (`OutboxRelayIT`): diagnóstico, proposta, correção
| Campo | Conteúdo |
|---|---|
| 1. Sessão / data | Sessão local `9088c3b3-1c8a-465b-8f79-1a6066afd53b`, turnos 4–7, 2026-12-10 (~22:30–22:50 UTC−3) |
| 2. Prompt | T4: "nao, avalia agora a quebra do CI de test: `<URL do job no GitHub Actions>`" (na mesma sessão o T0 já fixara a regra "NAO Altere nada, me diga o que é"); T5: "Qual a proposta de FIX?"; T6: "ok"; T7: "commit e push" |
| 3. Resultado do agente | Diagnóstico: `OutboxRelayIT.afterTheBrokerRecoversPendingRowsArePublishedInOrder` esperava `PUBLISHED` e viu `PENDING`; **corrida** entre a 1ª execução automática de `@Scheduled(fixedDelayString=…)` (dispara no boot) e a chamada direta do teste a `pollAndPublish()` via `FOR UPDATE SKIP LOCKED`; não regressão do commit anterior (que só tocou `scripts/validate.sh`). Correção: `initialDelayString` configurável (`people.outbox.relay.initial-delay-ms`, padrão `0`) e ITs fixando 1 h. Registrou L22, atualizou a skill `event-driven-outbox` (v2→v3), CHANGELOG e `AI_USAGE.md` §5 |
| 4. Validação | O agente relatou execução local (T6): `kit-lint` OK; `test-kit-lint.sh` 14/0; ITs do relay **9/9**; Spotless verde. `AI_USAGE.md` §5 registra "8/8" para `OutboxRelayIT` (**divergência de contagem 8 × 9 entre o texto do agente e o registro: a conferir**, provavelmente 8 só de `OutboxRelayIT` + 1 do `OutboxRelayConcurrencyIT`). Confirmação independente: PR #23 mergeada e CI da `main@3e164a7` verde ([run 48685472492](https://github.com/silvars/itau-people-management-service/actions/runs/48685472492)) — **comprova a suíte, não a ausência de flaky** |
| 5. Intervenção humana | Autor controlou o escopo (diagnóstico antes de alterar; pediu proposta; aprovou com "ok"); mandou commit/push e abriu/mergeou a PR |
| 6. Por que é sucesso | Causa raiz identificada por evidência (log do job), correção mínima sem mudar comportamento de produção, lição registrada como teste/regra (ADR-0012) |
| 7. Evidências | `OutboxRelay.java` (`initialDelayString`), `docs/engineering/clean-code-lessons.md` L22, `docs/agent-kit/event-driven-outbox.md` CHANGELOG v3, `AI_USAGE.md` §5, commit `16df061`, PR #23 |
| **Lacunas** | Não consegui ver, por esta via, o log bruto do job falho nem a saída bruta dos 9 testes; "reproduzido 8/8 sem falha local" (§5) é argumento de **intermitência**, não prova da correção |

### S2 — `ON CONFLICT (event_id)` incompatível com H2 no perfil `local` (Fase 4.5)
| Campo | Conteúdo |
|---|---|
| 1. Sessão / data | Sessão `76132775-b199-437c-9eb5-d75f87ca785d`, turno 1, 2026-12-09 (~21:26+) |
| 2. Prompt | "Identificamos uma falha durante a validação da Fase 4.5. No perfil `local`, o `InProcessEmployeeEventsListener` recebe o evento, mas a persistência falha em `JdbcEmployeeHistoryRepository.appendIfAbsent()`. Erro: `BadSqlGrammarException`. SQL incompatível com H2: `INSERT ... ON CONFLICT (event_id) DO NOTHING` … Quero que você investigue e corrija o problema sem enfraquecer a arquitetura ou os critérios de qualidade." (seguem 7 diretrizes: inspecionar perfis, avaliar padronizar o local em PostgreSQL, preservar idempotência, etc.) |
| 3. Resultado | Causa raiz: o H2 2.5.252, mesmo em `MODE=PostgreSQL`, só aceita `ON CONFLICT DO NOTHING` **sem** lista de colunas — confirmado por `javap` no parser do H2 e por probe isolado (reproduziu o erro; sem alvo funcionou, inclusive com 20 threads gravando o mesmo `event_id` → 1 linha). Correção: remover a lista de colunas; teste novo `JdbcEmployeeHistoryRepositoryH2Test` |
| 4. Validação | Na sessão: só leitura estática e probes fora do Maven (restrição do pedido). **Validação real pelo autor**, em sessão posterior: `./mvnw verify` BUILD SUCCESS (305 testes), `make up` + `make smoke` 15/15, log do modo local com `event.recorded` e sem `BadSqlGrammarException` (nota da sessão, "Atualização … validação real pelo autor") |
| 5. Intervenção humana | Autor detectou o defeito ao validar e definiu as diretrizes (incluindo a pergunta "padronizar local em PostgreSQL?", que ficou **descartada** — fundamentação na nota); executou a validação real |
| 6. Por que é sucesso | Hipótese confrontada com evidência executável antes de alterar; correção cirúrgica; falha antes invisível ganhou teste (o perfil `local` não tinha teste do SQL) |
| 7. Evidências | [nota da sessão](../../ai-sessions/2026-12-09-phase-4-5-h2-postgresql-fix.md), `JdbcEmployeeHistoryRepositoryH2Test`, ADR-0018 item 12, README (troubleshooting `BadSqlGrammarException`) |
| **Lacunas** | A saída bruta da validação real do autor **não está arquivada** no repositório (só o relato na nota) |

### S3 — Mutation testing do `domain` (Fase 5.3): classificar 7 sobreviventes sem inflar o score
| Campo | Conteúdo |
|---|---|
| 1. Sessão / data | Sessão `c5f8c25a-6a75-494f-b949-c2294e2ae21e`, turnos 0–2+, 2026-12-10 (~21:20–22:00) |
| 2. Prompt | T0: "# Fase 5.3 — Mutation Testing no Domain … Avaliar a efetividade dos testes unitários do módulo `domain` usando PIT …, identificar mutantes sobreviventes e propor um limiar de qualidade baseado em evidências reais." com regras obrigatórias (branch nova; só `domain`; "Não executar Maven, Docker, builds, testes ou scripts"; não alterar produção; sem commit/push). T2: o autor cola o resultado real do PIT (129 mutações, 122 mortas, 7 sobreviventes) e pede análise individual |
| 3. Resultado | Diagnóstico da config do PIT; corrigiu a divergência do comando documentado; classificou os 7 sobreviventes: **4 lacunas reais** (`Email.isLetterOrDigit` fronteiras `'0'`/`'9'`; `Email.toString`; `PersonName.toString`) e **3 equivalentes** (`hashCode` de `Employee`/`Position`/`Department`), sem teste artificial para os equivalentes; recomendou `mutationThreshold=90` |
| 4. Validação | Execução real do PIT **pelo autor** (BUILD SUCCESS, 94,57%); depois os testes corrigidos e o limiar; **CI** `mutation` com `mutations.xml` real: 97,67% (126/129) — [run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851), segundo `execution-plan.md` |
| 5. Intervenção humana | Autor limitou escopo (T1: não criar job no CI nem ativar limiar antes de analisar), executou o PIT localmente, aprovou o limiar |
| 6. Por que é sucesso | Separou lacuna real de mutante equivalente com justificativa verificável (busca de uso como chave de `Map`/`Set`); recusou "melhorar o número" artificialmente |
| 7. Evidências | [nota da sessão](../../ai-sessions/2026-12-10-phase-5-3-mutation-testing-diagnosis.md), `domain/pom.xml`, `EmailTest`, `PersonNameTest`, execution-plan Etapa 5.3 |
| **Lacunas** | O T1 (aprovação com limites) e o T2 (resultado) foram colados pelo autor; a saída bruta do PIT local não está versionada |

### S4 — Trivy image na PR #24: recusa de "validado" sem evidência e correção por origem real
| Campo | Conteúdo |
|---|---|
| 1. Sessão / data | Sessão `fa8d9a28-79d1-4365-a002-78b1cd05b168`, turnos 8–13, 2026-12-11 (~00:19–00:40 UTC−3) |
| 2. Prompt | T8: "# Diagnóstico do CI — PR #24 — Security / Trivy Image … Workflow run `48677624093` …" (relatório colado pelo autor); T10: "validações estão OK"; T11: link do run `48680979159` "NO ci, mudou" |
| 3. Resultado | Rastreou a origem dos CVEs (`lz4-java`, `snappy-java` via `kafka-clients` gerenciado pelo BOM; `libc*` da imagem base), corrigiu com override em `dependencyManagement` e workaround documentado no `Dockerfile`. No T10, **recusou registrar "validado"** sem comando e saída ("preciso da evidência real — regra 3 do `AGENTS.md`"). No T11 baixou os artefatos do run e inspecionou os JSONs (0 vulnerabilidades com correção; o que falhava era *misconfiguration*) |
| 4. Validação | CI da PR #24 verde em `d9e58af` ([run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851)); artefatos inspecionados (relato no `execution-plan.md`); validação local do autor (relato colado no T13) |
| 5. Intervenção humana | Autor trouxe o log do CI, executou os comandos locais e registrou o resultado; o agente exigiu a evidência antes de afirmar |
| 6. Por que é sucesso | O agente aplicou a regra 3 (afirmar exige evidência) contra a pressa do autor; correção guiada por artefato real, não por suposição |
| 7. Evidências | [nota da sessão](../../ai-sessions/2026-12-10-phase-5-4-5-5-ci-security.md), `Dockerfile`, `pom.xml` (`lz4-java.version`, `snappy-java.version`), `.github/workflows/ci.yml`, runs [48677624093](https://github.com/silvars/itau-people-management-service/actions/runs/48677624093), [48680979159](https://github.com/silvars/itau-people-management-service/actions/runs/48680979159), [48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851) |
| **Lacunas** | A saída bruta dos comandos locais do autor (`dpkg-query`, Trivy) **não** está versionada; o workaround de glibc é **temporário** (limitação declarada) |

## Candidatos a caso **malsucedido / com correção humana**

### F1 — Fase 5.2: correções escritas sem executar, falhas em cascata até a causa real (gap A2)
| Campo | Conteúdo |
|---|---|
| 1. Sessão / data | Sessão `b1af7184-352a-408f-bf65-553eb9e97831`, turnos 4–9, 2026-12-10 (~18:22–19:22) |
| 2. Prompt | T4: "# Fase 5.2 — Correções dos gaps identificados na Fase 5.1 … Implementar as correções dos seis problemas … preservando a arquitetura existente …" (restrição: agente não executa Maven/Docker). T5: "# Correção pontual — Fase 5.2: A validação local identificou erro de compilação em `CreateEmployeeTest` (linhas 208 e 235) …". T6: "# Correção de compilação — fronteira arquitetural …". T7: "dando erro ainda, nao consegue investigar e resolver?". T9: "Correção final dos dois testes restantes … 18 aprovados e 2 falhas … Identificar a exceção original que gera cada HTTP 500 … Corrigir a causa real, sem adicionar catches genéricos" |
| 3. Resultado | **Falhas do agente (fatos):** (a) `EmployeeRepository.save` mudou de `void` para `boolean` e duas implementações anônimas em `CreateEmployeeTest` deixaram de compilar (T5); (b) a 1ª correção do gap B4 colocou um tipo de persistência (`DataIntegrityViolationException`) em `ApiExceptionHandler` (módulo `interfaces`), que **não tem** `spring-tx`/`spring-orm` no classpath: não compilava e violava a fronteira de módulos (T6, segundo o próprio relatório do agente); (c) em T7 o agente não achou o erro por leitura e pediu a saída do Maven; (d) a 1ª correção do gap A2 (capturar `ObjectOptimisticLockingFailureException` e decidir por leitura SQL) **falhou em execução real**: a transação ficava *rollback-only* e o `commit` lançava `UnexpectedRollbackException` (T9: "A exceção real **não** era a que eu supunha"). Correção final: `UPDATE` condicional (`status <> :status`) e sanitização universal do log |
| 4. Validação | Execuções reais **do autor** (20 testes: 6 falhas na 5.1; depois 18/2; depois compilação; depois Spotless) e leitura dos relatórios Surefire; `./mvnw verify` verde reportado na PR #21 (mergeada). Também: a tentativa descartada está **registrada** na ADR-0020 §1 e §Alternativas |
| 5. Intervenção humana | Autor executou cada build, colou as saídas, endureceu o prompt (T9: causa raiz obrigatória, "sem catches genéricos", preservar RN-05), restringiu escopo ("Corrija exclusivamente…") e decidiu a política D1 (204 idempotente) |
| 6. Por que é falha | O agente, **sem poder executar**, entregou código que não compilava duas vezes, violou uma regra de arquitetura (que o ArchUnit/compilação barrou) e acertou a concorrência só na 3ª tentativa, com evidência real |
| 7. Evidências | [ADR-0020](../../adr/0020-phase-5-quality-hardening-fixes.md) §1/Alternativas, `EmployeeConcurrencyIT`, `SensitiveDataInLogsIT`, `JpaEmployeeRepository`, PR #21; `AI_USAGE.md` §4 (a registrar como intervenção) |
| **Lacunas** | Os textos das saídas do Maven colados pelo autor (T5/T6/T9) estão só na sessão local; **não** foram arquivados no repositório. O Spotless dos T10–T14 (3 rodadas de reformatação) é parte do mesmo caso |

### F2 — Spotless "sem divergência" por simulação estática (mesma sessão, T13)
| Campo | Conteúdo |
|---|---|
| 1. Sessão / data | `b1af7184-…`, turnos 10–14, 2026-12-10 (~19:32–20:06) |
| 2. Prompt | T13: "Corrija exclusivamente as violações de formatação identificadas pelo Spotless nestes três arquivos: `MvcErrorMappingIT`, `EmployeeConcurrencyIT`, `OutboxRelayConcurrencyIT`. Use o diff apresentado pelo `spotless:check` como referência …" |
| 3. Resultado | O agente **não** encontrou divergência por análise estática ("todas as linhas estão dentro de 100 colunas … todo parágrafo Javadoc já está compactado") e pediu o diff; ao receber o diff real (T14), a correção era **colapsar** cadeias/lambdas — algo que a simulação de quebra de linha não previa. O build do módulo `people-app` falhou por Spotless (2 min 23 s) |
| 4. Validação | Diff real do `spotless:check` colado pelo autor (T14); correção aplicada e depois build seguinte |
| 5. Intervenção humana | Autor forneceu o diff exato e executou o build; decidiu o comando para retomar o reactor (`-rf :people-app`), que o agente teve de corrigir em T17 (precisa de `install` ou invocação única) |
| 6. Por que é falha | Evidencia o limite de "validar" formatação sem executar a ferramenta: o agente tinha convicção sem prova; foi honesto ao pedir o diff, mas o resultado estático estava errado quanto ao *comportamento* do formatador |
| 7. Evidências | Sessão local (sem registro versionado ainda). **Não há nota em `docs/ai-sessions/` para a 5.1/5.2** — lacuna de registro |
| **Lacunas** | Sem arquivo versionado; precisaria ser registrado em `AI_USAGE.md` a partir do seu relato |

### F3 — Fatia 4.6: hipótese descartada e causa não confirmada (`StructuredLoggingIT`)
| Campo | Conteúdo |
|---|---|
| 1. Sessão / data | Nota versionada ([phase-4-6-structured-logging-fix](../../ai-sessions/2026-12-09-phase-4-6-structured-logging-fix.md)); sessão local **provável** `6b992a6b-c314-4a7f-bcd4-f96654dd3684` (4.6, 2026-12-09/10) — **correspondência não verificada**, não li os turnos dessa sessão |
| 2. Prompt | Autor colou `Tests run: 76, Failures: 1 — StructuredLoggingIT.eachLogIsOneJsonLineWithTheStandardFieldsAndTheCorrelationId:64 sem log JSON do caso de uso na saída` |
| 3. Resultado | 1ª hipótese (temporização de `@SpringBootTest(properties=…)` × `LoggingApplicationListener`) **refutada** por `javap` e duas sondas; causa raiz atribuída ao `CapturedOutput` frágil com Logback único por JVM e contextos cacheados; teste **redesenhado**. A nota afirma: "**não foi possível confirmar** o mecanismo exato da falha … sem rodar a suíte real" |
| 4. Validação | Nenhuma por execução do agente (restrição); validação posterior do autor **a confirmar** (a PR #20 foi mergeada com CI verde) |
| 5. Intervenção humana | Autor executou `./mvnw verify` e reportou a falha |
| 6. Por que é falha | A 1ª hipótese estava errada e a causa final ficou **sem confirmação por execução** |
| 7. Evidências | [nota da sessão](../../ai-sessions/2026-12-09-phase-4-6-structured-logging-fix.md) |
| **Lacunas** | Não verifiquei se o autor registrou o resultado do teste redesenhado em execução real (a PR #20 mergeada com CI verde é evidência indireta) |

## Diferenças entre os candidatos (para sua escolha)

- **S1 e S4** têm evidência de CI (links); **S2** tem nota versionada e validação real do autor, mas sem log arquivado; **S3** tem a melhor trilha quantitativa (score PIT 94,57% → 97,67%).
- **F1** é a falha mais rica e **está registrada em ADR** (tentativa descartada com evidência), mas a trilha bruta é local; **F2** é a mais didática sobre "validar sem executar"; **F3** é a única com causa **não confirmada**.
- Sugestão (não decisão): S1 ou S2 + S3 (ou S4) como sucessos; F1 como falha, com F2 como detalhe. **A escolha e o texto final são seus**; depois da sua confirmação eu redijo as entradas no `AI_USAGE.md` (substituindo a frase "Sem registros ainda de **prompts**" do §6) sem acrescentar nada que não esteja acima.
