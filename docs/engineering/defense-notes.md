# Roteiro de defesa técnica (Fase 5.6, C-04)

> Respostas **preparadas a partir de evidência já no repositório**. Quando uma evidência ainda não existe ou é só relato (bloqueio de merge demonstrado, `PASS` completo do Validation Kit, aprovação das ADRs), o roteiro diz isso — **não** responda como se existisse.
> **Atualização de 2026-12-11** (cenários 1, 3, 4 e 5 e perguntas-relâmpago revisados): Golden Tasks executadas (com limites), casos de IA registrados no `AI_USAGE.md` §6.1, ruleset com checks obrigatórios, três execuções reais catalogadas e **três Violation Injections executadas pelo autor (falha e recuperação locais)**. **Fase 5.6 não concluída.** Cada cenário: pergunta provável → resposta estruturada → o que mostrar → evidência → o que reconhecer.
> Preparado pelo agente a partir de leitura; **a fala é do autor**. Os números citados têm fonte (link ou arquivo).

## Cenário 1 — Arquitetura hexagonal, módulos e direção das dependências

**Pergunta provável:** "Como você garante que o domínio não depende de framework e que a camada REST não conhece o domínio?"

**Resposta estruturada**
1. Cinco módulos Maven: `domain` (Java puro) ← `application` (casos de uso, sem Spring) ← `infrastructure` (JPA, Flyway, Kafka, transação) e `interfaces` (REST) ← `app` (composição).
2. A regra não é convenção: é **imposta** por duas camadas — Maven Enforcer (`bannedDependencies` em `domain`/`application`) e ArchUnit (`LayerRulesTest`, `FrameworkIsolationRulesTest`, `DesignConventionsRulesTest`, `ModuleIsolationRulesTest`).
3. Portas: repositórios de agregado são interfaces em `domain`; portas de aplicação (`DomainEventPublisher`, `IdGenerator`, `EmployeeHistoryRepository`) em `application`; adaptadores em `infrastructure`.
4. A transação é de `infrastructure` (marcadores `CommandUseCase`/`QueryUseCase` + advisor), não `@Transactional` em `application` (ADR-0015).
5. `interfaces` só importa `application`; erros chegam traduzidos (ADR-0017).

**Mostrar:** [module-dependencies.mmd](../architecture/diagrams/module-dependencies.mmd); `app/src/test/java/br/com/itau/people/architecture/LayerRulesTest.java`; `pom.xml` de `interfaces` (sem `people-domain`).
**Evidência:** regras ArchUnit no job `build-test`; violação controlada das 18 regras iniciais registrada em [diário completo §7](../archive/AI_USAGE-diario-completo-2026-12-11.md) ("Fatia 3.1: 18 de 18 falharam"); `ModuleIsolationRuleProofTest` (GT-3) prova a regra de módulos contra um *fixture*; **VI-1** (Violation Injection da 5.6): uma classe temporária em `interfaces` com campo do tipo `EmployeeId` (de `domain`) fez `LayerRulesTest.interfacesDoNotDependOnDomain` e `layersOnlyDependInward` falharem (4 testes, 2 falhas, `BUILD FAILURE`), e, removida a classe, `LayerRulesTest` voltou a 4 testes sem falha e `BUILD SUCCESS` ([violation-injection](../evidence/phase-5-6/violation-injection/README.md); logs `VI-1-fail.log`/`VI-1-after.log` só na máquina do autor).
**Reconhecer:** 19 das 20 ADRs estão `Proposta` (só a 0019 foi aceita; [status e decisões abertas](../adr/README.md)); a VI-1 prova **estas duas regras** para **um** tipo de dependência (campo), **localmente** — não as demais regras nem o bloqueio do merge; a tentativa anterior com `ModuleIsolationRulesTest` passou porque aquela regra não cobre a dependência injetada e **não** conta como prova; a prova de `organizationDoesNotDependOnEmployee` (GT-3) tem validação **relatada pelo autor**, sem log bruto, e cobre só a direção `organization → employee` ([GT-3 §10](../evidence/phase-5-6/golden-tasks/GT-3/README.md)); ArchUnit prova as regras codificadas, não que o desenho é bom.

## Cenário 2 — Consistência transacional e o problema que o Outbox resolve

**Pergunta provável:** "Por que não publicar no Kafka direto do caso de uso?"

**Resposta estruturada**
1. Problema: dupla escrita (banco + broker) sem transação distribuída — ou perde evento, ou publica evento de algo que sofreu rollback.
2. Solução: o caso de uso grava o colaborador e a linha em `outbox_events` **na mesma transação** (`CreateEmployee.execute`: `save` → `pullDomainEvents()` → `DomainEventPublisher.publish` → `OutboxDomainEventPublisher`). Falha na escrita do Outbox derruba o colaborador também.
3. A publicação é assíncrona, depois do commit, pelo relay (polling com `SELECT … FOR UPDATE SKIP LOCKED`); se o broker cai, o evento fica `PENDING` e a API continua gravando.
4. Custo aceito: latência de até um intervalo de polling, duplicatas possíveis (tratadas no consumidor), tabela que cresce.

**Mostrar:** [sequence-flow.mmd](../architecture/diagrams/sequence-flow.mmd) (retângulo verde = uma transação); `CreateEmployee.java`, `OutboxDomainEventPublisher.java`.
**Evidência (testes que existem; rodam no `build-test` do CI):** `OutboxAtomicityFailureIT#aFailureWhileWritingTheOutboxRollsBackTheEmployeeToo`, `OutboxToKafkaFlowIT#whileTheBrokerIsDownTheApiKeepsWorkingAndTheEventIsDeliveredAfterItRecovers`. Detalhe: [outbox-kafka-review](../evidence/phase-5-6/outbox-kafka-review.md) §2 cenários 1 e 4.
**Reconhecer:** não há transação distribuída; a tabela é limpa pelo `OutboxRetentionJob` (só `PUBLISHED` > 7 dias, em lotes; `PENDING`/`FAILED` nunca — `OutboxRetentionIT`), ligado no perfil `docker`; eventos `FAILED` exigem reprocessamento **manual** ([runbook](../runbooks/outbox-failed-reprocessing.md)), sem trilha de auditoria no banco (decisão pendente).

## Cenário 3 — Relay, Kafka, consumidores, idempotência, retry e DLT

**Pergunta provável:** "É exactly-once? E se o consumidor receber duas vezes? E a ordem?"

**Resposta estruturada**
1. **Não é exactly-once.** É *at-least-once* do relay ao Kafka (`acks=all`, produtor idempotente, ack síncrono, `PUBLISHED` só depois do ack): uma queda entre o ack e o `UPDATE` reenvia.
2. O consumidor é **idempotente**: `employee_events.event_id` é `UNIQUE` e o `INSERT … ON CONFLICT DO NOTHING` devolve `RECORDED` ou `DUPLICATE_IGNORED`; o `ack` ao Kafka só depois do processamento.
3. Falhas: não recuperáveis (`MalformedEventException`, `UnsupportedEventException`) vão ao DLT na 1ª; recuperáveis têm 4 retries com backoff exponencial (1 s × 2, teto 15 s) e depois DLT (`people.employee-events.v1.dlt`). No relay, broker indisponível **não** consome tentativa; recusa da mensagem faz `attempts++` até `FAILED` (5).
4. Ordem: chave Kafka = `aggregateId` ⇒ ordem **por agregado no Kafka**; **não há ordem global**. **Defeito conhecido e provado:** com **≥2 relays**, `SKIP LOCKED` pode publicar o evento N+1 de um agregado antes do N (`OutboxRelayOrderingIT`); com um relay a ordem vale. Alternativas e trade-offs (relay único, *advisory lock*, elegibilidade por agregado, consumidor tolerante) estão em [outbox-kafka-review §6.1](../evidence/phase-5-6/outbox-kafka-review.md); a escolha exige ADR do autor.
5. Replay do DLT: manual (republicar o corpo no tópico original), exercitado em teste.

**Mostrar:** `OutboxRelay.java`, `KafkaMessagingConfiguration.java`, `JdbcEmployeeHistoryRepository.java`, [event-flow.md](../architecture/event-flow.md).
**Evidência de execução local:** nas duas execuções do Validation Kit ([validation-runs](../evidence/phase-5-6/validation-runs/README.md)) o Compose real terminou com todas as linhas do Outbox `PUBLISHED` (`max_tentativas` 0), `event_id` distintos em `employee_events` e DLT vazio — cenário feliz, **não** prova de falha/duplicata.
**Evidência:** `EmployeeEventsRetryLoggerTest` (GT-2: contrato dos logs `event.consume_failed`/`dead_lettered`/`dead_letter_failed`, validação relatada pelo autor; chama os métodos/callbacks diretamente — a falha **real** de publicação no DLT é provada por `EmployeeEventsDeadLetterFailureIT` (broker Kafka congelado: o Spring invoca `recoveryFailed`, o log não contém o corpo, a mensagem é reentregue e vai ao DLT quando o broker volta); `InProcessEmployeeEventsListener`, com `event.in_process_consume_failed`, ficou fora do escopo), `EmployeeEventsConsumerIT` (`aRedeliveredMessageProducesASingleHistoryRow`, `concurrentAttemptsToRecordTheSameEventIdResultInExactlyOneRowInPostgres`, `exhaustedRetriesOfARecoverableFailureGoToTheDeadLetterTopic`, `aDeadLetteredMessageCanBeReprocessedAfterTheCauseIsFixed`), `OutboxRelayIT`, `CorrelationFlowIT`.
**Reconhecer (riscos residuais, da [revisão](../evidence/phase-5-6/outbox-kafka-review.md)):** com ≥2 instâncias do relay a ordem por agregado **não é garantida** (defeito provado, correção pendente de ADR); linhas `FAILED` do Outbox não têm reprocessamento automático (runbook manual); sem métricas de fluxo nem alerta de DLT; sem ferramenta de replay.

## Cenário 4 — Qualidade, mutation testing, Violation Injection e CI bloqueante

**Pergunta provável:** "Como você sabe que seus testes e gates funcionam? O CI realmente impede código ruim?"

**Resposta estruturada**
1. Camadas: Spotless, G1/G2/G3 de cobertura, ArchUnit, ITs com PostgreSQL e Kafka reais, migrations imutáveis, ShellCheck, `kit-lint`.
2. Cobertura mede execução, não asserts ⇒ **PIT no `domain`**: 94,57% na 1ª medição, 4 lacunas reais corrigidas, limiar bloqueante 90%; 97,67% (126/129) no CI, com 3 sobreviventes equivalentes (`hashCode`) justificados.
3. Segurança no CI: Gitleaks, Trivy FS/imagem, Dependency Review, Dependabot.
4. O CI **detectou** problemas reais: CVEs HIGH em `lz4-java`/`snappy-java`/glibc e uma misconfiguration na PR #24 — corrigidos até ficar verde.
5. **Violation Injection (executada pelo autor, localmente; uma violação por vez, revertida):** **VI-1** ArchUnit — classe temporária em `interfaces` com campo de tipo `domain` ⇒ `LayerRulesTest` 4 testes, 2 falhas, `BUILD FAILURE`; depois da remoção, 4 testes sem falha e `BUILD SUCCESS`. **VI-2** Spotless — classe mal formatada em `domain/src/test` ⇒ `spotless:check` `BUILD FAILURE` em `people-domain`; depois da remoção, `BUILD SUCCESS` nos seis módulos. **VI-3** teste unitário — expectativa de `PersonNameTest.doesNotExposeTheNameInToString` trocada para `PersonName[VIOLACAO]` ⇒ `make test-fast` com 1 falha em 95 testes do `domain`; depois do `git restore`, `domain` 95 e `application` 79 testes sem falha, `BUILD SUCCESS`. Detalhe, logs e limites: [violation-injection](../evidence/phase-5-6/violation-injection/README.md). Antes houve violações controladas pontuais (ArchUnit 18/18, G1–G3, Spotless, migrations) registradas em [quality-gates §6](quality-gates.md).
6. **Execuções reais (evidências distintas):** duas do Validation Kit `--full` e um `./mvnw -pl app -am verify` (`BUILD SUCCESS`, seis módulos `SUCCESS`, 98,20%, 1202/1224), catalogadas em [validation-runs](../evidence/phase-5-6/validation-runs/README.md); as duas do Kit são **`INCOMPLETE`** (ShellCheck, Gitleaks, Trivy FS e Trivy image `NOTRUN` localmente; rodam no CI) e o `verify` **não** as transforma em `PASS`.

**Mostrar:** `.github/workflows/ci.yml`; [quality-gates](quality-gates.md); [ci-blocking-evidence](../evidence/phase-5-6/ci-blocking-evidence.md) §6; [validation-runs](../evidence/phase-5-6/validation-runs/README.md).
**Evidência:** runs [48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851) (PR #24 verde), [48685472492](https://github.com/silvars/itau-people-management-service/actions/runs/48685472492) (`main@3e164a7` verde), [48697013134](https://github.com/silvars/itau-people-management-service/actions/runs/48697013134) (`main@2558026`, pós-merge da PR #27, verde), [48677624093](https://github.com/silvars/itau-people-management-service/actions/runs/48677624093) e [48680979159](https://github.com/silvars/itau-people-management-service/actions/runs/48680979159) (falhas reais detectadas).
**Reconhecer (importante):** o ruleset `main-protect` **exige** `build-test`, `quality`, `clean-start`, `mutation` e `security` (consulta `gh api`, 2026-12-11), **mas** (a) o efeito de bloqueio **não foi demonstrado** (falta a PR descartável com check vermelho), (b) `dependency-review` não é obrigatório, (c) o ruleset foi atualizado **depois** do merge da PR #27, e (d) antes dele a PR #25 foi mergeada com `mutation` vermelho (falha de download do Maven Wrapper). Violation Injection **só local** (não prova bloqueio do merge; logs só na máquina do autor; `branch@commit` e `git status` por injeção não arquivados), e `PASS` completo do Kit: pendentes. A `main` ficou verde em `d8e7803` (merge da PR #28), e a PR #28 não teve check vermelho nos runs de CI listados (os runs cancelados foram substituídos por novos pushes) — isto **não** demonstra bloqueio.

## Cenário 5 — Engenharia assistida por IA, AI_USAGE, Golden Tasks, skills e intervenções humanas

**Pergunta provável:** "O que a IA fez, o que você decidiu, e como prova que outro agente consegue evoluir o projeto?"

**Resposta estruturada**
1. Divisão: o agente levantou, implementou e testou; o autor decidiu arquitetura (ex.: ADR-0015, não `@Transactional` em `application`), escopo, segurança/permissões (agente **não** faz `merge`, `commit`/`push`/PR só sob instrução explícita) e aceitou/rejeitou propostas. Registro factual: [AI_USAGE.md](../../AI_USAGE.md) (12 intervenções documentadas, §4; decisões não delegadas, §8).
2. Falhas reais viraram teste/regra antes de virar texto (ADR-0012): ex.: gap A2 (tentativa com `@Version` falhou por *rollback-only*, registrada na [ADR-0020](../adr/0020-phase-5-quality-hardening-fixes.md)); flaky de CI por `@Scheduled` (L22 em [clean-code-lessons](clean-code-lessons.md)).
3. Kit: 9 skills + `kit-lint` no CI; revisadas contra o código na 5.6 ([skills-review](../evidence/phase-5-6/skills-review.md)), com CHANGELOG e evidência por alteração.
4. Prova de evolução por terceiro: **Golden Tasks GT-1 (domínio), GT-2 (Outbox/Kafka), GT-3 (qualidade/arquitetura)** foram **executadas e registradas** ([golden-tasks](../evidence/phase-5-6/golden-tasks/GT-1/README.md)): GT-1 deu **diagnóstico negativo** (sem alteração), GT-2 produziu o teste do contrato de logs `event.*` (cobrindo `event.dead_letter_failed`, antes sem teste), GT-3 produziu a prova automática da regra `organizationDoesNotDependOnEmployee`. A skill `architecture-boundaries` apontava a lacuna da GT-3 e foi atualizada depois (v3).

**Mostrar:** `AGENTS.md`, `.claude/settings.json`, `docs/agent-kit/README.md`, [AI_USAGE.md](../../AI_USAGE.md) §4, §6.1 e §8, [golden-tasks](../evidence/phase-5-6/golden-tasks/GT-1/README.md), [skills-review](../evidence/phase-5-6/skills-review.md) §5.
**Evidência:** `kit-lint` no CI; CHANGELOG das skills; notas em `docs/ai-sessions/`; AI_USAGE §6.1 (2 sucessos — H2/`ON CONFLICT` e PIT — e 1 falha — correções da 5.2 sem poder executar —, com as conversas em [exports](../ai-sessions/exports/README.md)).
**Reconhecer:** os casos do §6.1 foram selecionados pelo agente entre candidatos e **aguardam a revisão do autor**; as Golden Tasks **não** têm independência estrita (mesma ferramenta/modelo), a validação de GT-2/GT-3 é **relato do autor** sem log bruto e GT-3 registra um desvio de processo (Git de escrita pontual, revertido); as skills **nunca foram carregadas/testadas no Claude Code** e o efeito das permissões é **não validado**.

## Perguntas-relâmpago (respostas curtas)

| Pergunta | Resposta honesta |
|---|---|
| Autenticação? | Fora de escopo por decisão documentada (PRD, ADR-0009); risco residual alto se exposto sem gateway — [security-review](../evidence/phase-5-6/security-review.md) |
| Por que H2 no modo local? | Demonstração sem Docker; **não** prova concorrência/Outbox/Kafka (ADR-0016) |
| As ADRs estão aceitas? | Só a ADR-0019 (aprovada pelo autor em 2026-12-10). As outras 19 seguem `Proposta`: parte delas registra decisões já tomadas pelo autor, mas o aceite formal não foi dado ([tabela](../adr/README.md)); os critérios de aceite da ADR-0020 estão na própria ADR |
| O CI está 100% verde? | `main@3e164a7`, `main@3f84798`, `main@2558026` (PR #27) e **`main@d8e7803`** (merge da PR #28, run 48720300161, 5 jobs `success`) verdes. Commits de fechamento posteriores ainda não passaram pelo CI; "verde" vale só para os SHAs citados |
| O CI impede o merge? | Configurado: o ruleset exige 5 checks; **bloqueio não demonstrado** por PR de teste; `dependency-review` não é obrigatório |
| O Validation Kit passa? | Nas duas execuções: todas as etapas executadas ficaram `OK` (exceto 1 não obrigatória na primeira), mas 4 obrigatórias ficaram `NOTRUN` (ShellCheck, Gitleaks, Trivy FS/imagem) ⇒ **`INCOMPLETE`**, não `PASS`. O `./mvnw -pl app -am verify` (`BUILD SUCCESS`, 98,20%) é outra evidência e não muda isso |
| Os gates realmente falham quando devem? | Localmente, nas três injeções do autor (ArchUnit, Spotless, teste unitário): falha com a violação e `BUILD SUCCESS` depois da restauração — [violation-injection](../evidence/phase-5-6/violation-injection/README.md). Isso **não** prova que o CI bloqueie o merge |
