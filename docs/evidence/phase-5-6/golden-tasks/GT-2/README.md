# GT-2 — Outbox / Kafka: contrato e observabilidade `event.*`

> Evidência da Golden Task GT-2 (Fase 5.6, A-02 / F56-03). **Resultado desta rodada: lacuna real comprovada → implementado um teste unitário focado; nenhuma validação foi executada pelo agente. As validações listadas na seção 10 foram executadas pelo usuário e relatadas ao agente (resultados resumidos, sem logs anexados).** O que não foi executado permanece marcado **NÃO EXECUTADO**.
> Rótulos: **[F]** fato observado (arquivo:linha), **[I]** inferência, **[R]** recomendação.

## 1. ID, objetivo e prompt recebido

- **ID:** GT-2 · **Objetivo:** demonstrar que um agente compreende e avalia o fluxo Outbox → relay → Kafka → consumer, respeitando contratos, limites transacionais, retry/DLT e idempotência; candidata preferida **(c)**: teste de contrato/observabilidade `event.*`, **desde que** haja lacuna real e atual.
- **Prompt efetivamente recebido:** a mensagem do usuário continha apenas o anexo `/Users/rodrigo/Downloads/claude-fase-5-6-ordem-gt2.md` (541 linhas, fora do repositório), sem texto adicional. O anexo é a ordem de execução (regras operacionais, leitura/evidência obrigatórias, "Tarefa autorizada — GT-2", método, escopo, aceite e a especificação normativa da Fase 5.6). O trecho operativo, literal:
  - "**Objetivo** — Demonstrar que um agente consegue compreender e avaliar o fluxo Outbox → relay → Kafka → consumer, respeitando os contratos existentes, limites transacionais, retry/DLT e idempotência. A preferência previamente definida é a candidata (c): um teste de contrato/observabilidade relacionado a `event.*`. Primeiro prove que existe uma lacuna real e atual."
  - "Se houver lacuna pequena, objetiva e comprovável, implemente somente o teste de contrato/observabilidade mais restrito necessário, sem mudar semântica de produção. Alteração de produção não está autorizada nesta GT."
  - "Se a candidata (c) não for uma lacuna real, não escolha automaticamente outra candidata. Pare e documente o diagnóstico."
  - "Pare após produzir a evidência. Não inicie GT-3 nem Violation Injection."

## 2. Worktree, branch, baseline e estado inicial

| Item | Valor (observado antes de qualquer alteração) |
|---|---|
| Worktree | `/Users/rodrigo/Development/Workspace/itau-people-management-service-gt2` |
| Branch | `eval/gt-2` (esperada: `eval/gt-2`) |
| HEAD | `2558026847fb0b054c6a4c9f465f9529e71df759` (= baseline imutável) |
| `git status --porcelain -uall` | vazio (nenhuma alteração nem arquivo não rastreado preexistente) |
| `git worktree list` | `main`, `eval/gt-1`, `eval/gt-2`, `eval/gt-3`, todas em `2558026` |

Comandos Git usados pelo agente: somente leitura (`rev-parse`, `branch --show-current`, `status`, `worktree list`).

## 3. Contexto, arquivos e skills consultados (e como influenciaram)

| Fonte | Influência |
|---|---|
| `AGENTS.md` | Regras 3 (afirmar exige evidência), 4 (não enfraquecer gates), 7 (ADRs `Proposta`); mapa de módulos: teste em `infrastructure` fica no módulo certo |
| `AGENT_EXECUTION.md` §2, §8, §14 | Fonte de verdade e salvaguardas ("testes de publicação, consumo e idempotência"); regra de trabalho (objetivo, arquivos, aceite antes de executar) |
| Skill `event-driven-outbox` | Mapa do fluxo real (itens 1–9), proibições, e que métricas Micrometer estão fora; usada para validar o fluxo contra o código |
| Skill `testing-and-verification` | Camada do teste (unitário em `infrastructure`; mensageria "só se prova em Kafka + PostgreSQL reais" — por isso o teste novo **não** alega provar mensageria, só o formato do log); regra 9 (relatar o que não foi executado) |
| Skill `persistence-and-migrations` | Confirma que **nenhuma** migration/persistência é tocada e que `check-migrations-immutable.sh` deve seguir verde |
| `docs/architecture/event-flow.md` §3–§4, `observability.md` §4, ADR-0006/0007/0008/0018/0019, `docs/spec.md` §7.3/§8 | Fonte do contrato `event.*` (níveis, campos, "nunca o corpo", RN-11) |
| `docs/evidence/phase-5-6/outbox-kafka-review.md` (B-06) | Evidência anterior: evitou duplicar a revisão de garantias; o cenário 8 cita `event.*` mas só testes que procuram o prefixo |
| Código e testes (seção 4) | Base da lacuna |

## 4. Fluxo real mapeado (código, linhas no baseline)

| Etapa | Onde |
|---|---|
| Captura e escrita do Outbox, mesma transação | `application/.../usecase/CreateEmployee.java:78-80` (`pullDomainEvents().forEach(eventPublisher::publish)` uma vez, depois do `save`); `infrastructure/.../outbox/OutboxDomainEventPublisher.java:36-38` (`publish` → `saveAndFlush`, sem `@Transactional` nem `try/catch`) |
| Relay (transação própria, lote com `FOR UPDATE SKIP LOCKED`) | `infrastructure/.../outbox/OutboxRelay.java:72` (`TransactionTemplate`), `:79` (`@Scheduled`), `:95` (`CorrelationScope`), `:116-121` (`PUBLISHED` + `outbox.relay.published`), `:123` (`BrokerUnavailableException`: não consome tentativa), `:170-171` (`attempts`/`FAILED` em `max-attempts`) |
| Publicação Kafka | `.../messaging/KafkaMessagePublisher.java:33-36` (headers), `:52-64` (`ProducerRecord` com chave = `partitionKey`, `send().get(timeout)` síncrono; `acks=all`/idempotente vêm de `application.yml`), `:86,:102` (`isTransient`) |
| Consumo | `.../messaging/EmployeeEventsKafkaListener.java:37-41` (`CorrelationScope` → `consumer.consume` → `acknowledge()` só depois) → `EmployeeEventConsumer.java:39-56` (`RecordEmployeeHistory`; logs `event.recorded` / `event.duplicate_ignored`) |
| Idempotência | `employee_events.event_id UNIQUE` (`V5`) + `JdbcEmployeeHistoryRepository.appendIfAbsent` (`ON CONFLICT DO NOTHING`) |
| Retry e DLT | `.../messaging/KafkaMessagingConfiguration.java:64-86` (`DefaultErrorHandler`, `ExponentialBackOffWithMaxRetries`, `DeadLetterPublishingRecoverer` → `<tópico>.dlt` mesma partição, `commitRecovered`, `setRetryListeners(new EmployeeEventsRetryLogger(...))` em `:85`) |
| Observabilidade de retry/DLT | `.../messaging/EmployeeEventsRetryLogger.java:35` (`event.consume_failed`, WARN), `:51` (`event.dead_lettered`, ERROR), `:67` (`event.dead_letter_failed`, ERROR) |

Garantia sustentada (inalterada, **[F]** `event-flow.md` §3, ADR-0006): **entrega pelo menos uma vez do relay ao Kafka + consumidor idempotente por `eventId`**. Não há exactly-once nem ordenação global; a ordem é só por agregado (chave de partição), com os limites já registrados em B-06.

## 5. Hipótese investigada e evidência antes da alteração

**Hipótese (c):** o contrato `event.*` documentado não está inteiramente protegido por teste.

**Contrato documentado [F]:**
- `event-flow.md` §4 (tabela "Observabilidade", linha 112): logs `event.consume_failed` (WARN, por tentativa), `event.dead_lettered` (ERROR) e `event.dead_letter_failed` (ERROR), "com id, tipo, tópico, partição, *offset* e classe do erro — **nunca o corpo** (RN-11)".
- `event-flow.md:101` (fluxograma): falha ao publicar no DLT ⇒ "NÃO confirma … log ERROR `event.dead_letter_failed`".
- ADR-0018 item 6: `event.dead_lettered` "é o ponto de alerta"; `EmployeeEventsRetryLogger.java:11-19` (Javadoc): "o DLT nunca é um descarte silencioso: este log ERROR é o ponto de alerta"; "só nomes de classe de exceção são registrados aqui".

**Cobertura atual [F]** (busca por `dead_letter_failed|recoveryFailed|RetryLogger` em todo o repositório, excluindo `target/`; resultado: nenhum arquivo em `src/test/**` referencia `event.dead_letter_failed` nem `recoveryFailed`):

| Elemento do contrato | Teste atual | Lacuna |
|---|---|---|
| `event.dead_letter_failed` (existência, nível ERROR, campos, só classes) | **nenhum** | **Total.** Sem teste, o único log que sinaliza "o DLT também falhou, a mensagem vai ser reentregue" pode mudar de nome/nível/campos ou vazar mensagem de exceção sem que nada falhe |
| `event.dead_lettered` | `EmployeeEventsConsumerIT:299,370` — procuram só o prefixo `event.dead_lettered eventId=<id>` e o MDC `correlationId` | Campos `eventType`, `topic`, `partition`, `offset`, `dlt`, `error` e "nunca o corpo/mensagem" **não** são verificados |
| `event.consume_failed` | `EmployeeEventsConsumerIT:272,302` — só o prefixo (`contains`) | Nível WARN, `attempt=` e `error=` não verificados |
| `event.recorded` / `event.duplicate_ignored` | ITs (`EmployeeEventsConsumerIT:151,196`, `CorrelationFlowIT`, `OutboxToKafkaFlowIT:171`, `LocalModeSmokeTest:126`) | Sem lacuna relevante: prefixo + MDC + efeito (linha única) já provados |
| Ausência de PII nos logs | `SensitiveDataInLogsIT` (cobre o write-path/HTTP/driver) | Não exercita o `EmployeeEventsRetryLogger` com uma exceção cuja mensagem contenha dado pessoal |

**Por que não é um IT [I]:** provocar `event.dead_letter_failed` num IT exigiria que a publicação no DLT falhasse com um Kafka real (derrubar o broker/DLT no meio do processamento): caro, intermitente e fora do "mais restrito necessário". O `EmployeeEventsRetryLogger` é uma classe pequena que implementa a interface `RetryListener` (`failedDelivery`/`recovered`/`recoveryFailed`) e pode ser exercitada diretamente, de forma determinística.

**Observações fora do escopo (não alteradas, para decisão humana):**
- `docs/spec.md:468` lista os logs de evento **sem** `event.dead_letter_failed` (diverge de `event-flow.md` §4). → B-09.
- `InProcessEmployeeEventsListener.java:36` emite `event.in_process_consume_failed` (ERROR, com pilha de exceção), não listado em nenhum documento nem testado; é o adaptador do perfil `local` (at-most-once, "não é evidência de nada", ADR-0018 item 10). Não tratei: não é contrato do fluxo Kafka e a pilha ali é deliberada.
- `docs/architecture/observability.md` §4 e `event-flow.md` citam o contrato; nenhuma doc foi alterada (a GT autoriza só o teste e este README).

## 6. Decisão

**Implementar** (lacuna (c) comprovada, pequena e objetiva). Alternativas **não** escolhidas nem implementadas: nenhuma outra candidata foi avaliada para implementação; esta rodada não decidiu sobre ordenação multi-instância do relay, limpeza do Outbox nem replay de `FAILED` (já apontados em B-06 como hipóteses **[I]** a confirmar por teste — decisão humana).

## 7. Escopo e arquivos alterados

**Permitido e usado:** criar teste focado em módulo/pasta de teste existente; criar este README.
**Proibido e respeitado:** produção, migrations, POMs, configuração Kafka, infraestrutura, retry/DLT/idempotência, contratos públicos, `AI_USAGE.md`, índice geral da Fase 5.6, outros relatórios.

| Arquivo | Ação |
|---|---|
| `infrastructure/src/test/java/br/com/itau/people/infrastructure/messaging/EmployeeEventsRetryLoggerTest.java` | **criado** (4 testes) |
| `docs/evidence/phase-5-6/golden-tasks/GT-2/README.md` | **criado** (este arquivo) |

Nenhum arquivo rastreado foi modificado. Dependências usadas pelo teste já estão no `infrastructure` (`junit-jupiter`, `assertj-core` em `infrastructure/pom.xml`; `logback-classic` e `kafka-clients` transitivos, já usados por `UseCaseLoggingInterceptorTest` e `KafkaMessagePublisherTest`).

### O teste (`EmployeeEventsRetryLoggerTest`)

Chama diretamente `failedDelivery`, `recovered` e `recoveryFailed` com um `ConsumerRecord` sintético (headers `event-id`, `event-type`, `correlation-id`; corpo com `ana.souza@example.test`, domínio sintético) e exceções cuja **mensagem** contém esse e-mail, capturando o logger com um appender do Logback que materializa o MDC na thread do log.

| Teste | Protege |
|---|---|
| `aFailedDeliveryIsAWarnWithTheMetadataTheAttemptAndOnlyTheRootCauseClass` | `event.consume_failed`: WARN; mensagem exata `eventId eventType topic partition offset attempt error=<classe da causa raiz>`; sem e-mail, sem pilha |
| `aDeadLetteredRecordIsAnErrorNamingTheDeadLetterTopicAndNeverTheBody` | `event.dead_lettered`: ERROR; campos exatos incl. `dlt=<tópico DLT>`; sem corpo/mensagem/pilha |
| `aFailureToWriteToTheDeadLetterTopicIsAnErrorWithBothRootCauseClassesAndNoBody` | **`event.dead_letter_failed`** (lacuna total): ERROR; `error=` e `recoveryError=` com a classe da causa raiz; sem corpo/mensagem/pilha |
| `theCorrelationOfTheRecordIsOnlyInTheMdcWhileTheFailureIsLogged` | correlação do header só no MDC durante o log; mensagem sem header não herda a de outro trabalho; MDC anterior restaurado |

Não duplica os ITs: eles provam o **efeito** (DLT, retry, correlação ponta a ponta) com Kafka real; este fixa o **formato** (campos exatos, nível, não-vazamento) e cobre o único log que eles não alcançam. Nenhuma semântica de produção foi tocada e nenhuma asserção existente foi relaxada.

## 8. Critérios objetivos de aceite

| # | Critério | Estado |
|---|---|---|
| 1 | Lacuna específica, sustentada por código e testes atuais (seção 5) | Atendido (evidência por leitura/busca) |
| 2 | Teste protege contrato observável documentado e não duplica cobertura | Atendido por análise (seção 5/7) |
| 3 | Nenhum arquivo de produção, migration, POM, config alterado | Atendido: ver `git status` (seção 12) |
| 4 | Nenhum teste/controle enfraquecido | Atendido: nenhum teste existente editado |
| 5 | O novo teste compila e passa | **Atendido, executado pelo usuário** (relatado): 4 testes, 0 falhas, 0 erros; `./mvnw -pl app -am verify` BUILD SUCCESS |
| 6 | `spotless:check` aceita o novo arquivo | **Atendido, executado pelo usuário** (relatado): `./mvnw spotless:check` BUILD SUCCESS |
| 7 | `scripts/check-migrations-immutable.sh` segue verde | **Atendido, executado pelo usuário** (relatado): OK |
| 8 | Evidência separa diagnóstico, implementação e validação | Este documento (seção 10 distingue o que o usuário executou do que segue não executado) |

## 9. Comandos exatos para validação do usuário (na worktree GT-2)

```bash
export JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"
./mvnw -v | head -3                                   # confirmar Java 21
./mvnw -pl infrastructure -am test -Dtest=EmployeeEventsRetryLoggerTest -Dsurefire.failIfNoSpecifiedTests=false   # teste novo (rápido, sem Docker)
./mvnw -pl app -am verify                             # exige Docker/Testcontainers
scripts/check-migrations-immutable.sh
./mvnw spotless:check                                 # formatação (executado pelo usuário; ver seção 10)
```

Os resultados correspondentes a estes comandos foram relatados pelo usuário (seção 10). O usuário não informou ao agente a linha de comando exata usada para o teste específico nem se `./mvnw -v` foi executado; os demais comandos coincidem com os resultados relatados. Inspeção pedida (contrato `event.*`): no log/relatório Surefire de `EmployeeEventsRetryLoggerTest`, confirmar 4 testes executados, 0 falhas — relatado pelo usuário; os logs/relatórios em si não foram anexados a este documento nem vistos pelo agente. A conferência de que `event.consume_failed`/`event.dead_lettered` seguem aparecendo em `EmployeeEventsConsumerIT` não foi relatada separadamente (o `verify` passou, o que inclui esse IT, mas não há inspeção de log registrada). Escrevi o arquivo em google-java-format por inspeção; a conformidade foi confirmada pelo `spotless:check` do usuário, não pelo agente.

## 10. Resultados reais

| Item | Resultado |
|---|---|
| Inspeção do estado inicial, leitura de skills/docs/código, buscas por texto (`grep`) | Executado pelo agente (somente leitura); resultados nas seções 2, 4 e 5 |
| Verificação de que `ConsumerRecord(String,int,long,K,V)` existe no `kafka-clients` do `~/.m2` (`javap`) | Executado (existe em `kafka-clients-4.4.0.jar`); **não** confirma que é a versão resolvida pelo build |
| Compilação e execução do teste novo (`EmployeeEventsRetryLoggerTest`) | **Executado pelo usuário** (relatado ao agente): 4 testes, 0 falhas, 0 erros (a compilação ocorreu como parte da execução) |
| `./mvnw -pl app -am verify` | **Executado pelo usuário** (relatado): BUILD SUCCESS |
| Cobertura agregada (relatório do `verify`) | **Relatada pelo usuário:** 98,20% (1.202/1.224 linhas); o agente não viu o relatório |
| `scripts/check-migrations-immutable.sh` | **Executado pelo usuário** (relatado): OK |
| `./mvnw spotless:check` | **Executado pelo usuário** (relatado): BUILD SUCCESS |
| Gates G1–G3 individualmente | **NÃO EXECUTADO / não evidenciado isoladamente.** [I] Fazem parte do `verify` segundo `AGENTS.md` e a skill `testing-and-verification`, logo o BUILD SUCCESS é compatível com a aprovação deles, mas nenhuma saída por gate foi fornecida; a cobertura de 98,20% é a agregada |
| ArchUnit isoladamente | **NÃO EXECUTADO** como execução separada. [I] Os testes ArchUnit ficam em `app/src/test/.../architecture` e, segundo `AGENTS.md`, rodam na suíte do `app` incluída no `verify`; não há saída ou relatório isolado deles |
| Revisão de logs de `EmployeeEventsConsumerIT` (`event.*`) | **NÃO EXECUTADO** como inspeção registrada |

Origem das informações: os resultados de execução vêm do relato do usuário; o agente não executou comandos de validação e não recebeu logs, relatórios Surefire/JaCoCo nem saídas brutas. Para rastreabilidade futura, o usuário pode anexar ou referenciar essas saídas; nada foi inventado além do que foi relatado.

## 11. Intervenções humanas, limitações e independência

- **Intervenção humana nesta rodada:** a ordem de execução (escopo, candidata (c), proibições) veio do autor; nenhuma pergunta foi feita durante a execução. O usuário executou as validações da seção 10 e relatou os resultados ao agente; a decisão final de aceitar/rejeitar o teste e a revisão da evidência seguem com o usuário.
- **Limitações:** (1) o agente nunca compilou nem executou o teste; a compilação, a execução e o Spotless foram confirmados apenas pelo relato do usuário (seção 10), sem logs anexados; (2) não prova comportamento com Kafka real (cobertura de efeito segue nos ITs); (3) fixa a **mensagem exata** dos logs: se o formato mudar deliberadamente, o teste deve ser atualizado junto com a documentação (isso é o objetivo do contrato); (4) o teste unitário **não prova** que o Spring dispara o callback `recoveryFailed` (e, portanto, o log `event.dead_letter_failed`) quando a publicação no DLT falha de verdade: ele só prova o formato do log quando o método é chamado diretamente (a premissa de que o `DefaultErrorHandler` invoca o `RetryListener` está documentada no Javadoc de `KafkaMessagingConfiguration`, sem IT); o 98,20% de cobertura agregada e o `verify` verde não alteram isso; (5) as observações de documentação (`spec.md:468`, `event.in_process_consume_failed`) ficam para B-09/decisão humana.
- **Avaliação de independência:** o agente recebeu a ordem e o repositório; usou as skills e a documentação sem ajuda adicional do autor. Os critérios 5–7 da seção 8 foram atendidos segundo o relato do usuário; ainda assim, a avaliação de que "um agente independente conseguiu realizar a GT" depende da revisão humana final — **o agente não declara aprovação**. O agente é o mesmo modelo/ferramenta (GitHub Copilot no VS Code; modelo não identificável pela sessão) que produziu outras evidências do repositório, logo não é independente do autor das skills em sentido estrito.

## 12. Declarações

- **Nenhuma operação Git de escrita** foi executada pelo agente (sem branch, checkout/switch, worktree, add, commit, push, PR, merge, rebase, reset, clean, stash, cherry-pick ou tag). Estado esperado para o usuário conferir: `git status --short` mostra apenas dois arquivos não rastreados (o teste e este README).
- **O agente não executou** Maven/`mvnw`, Gradle, testes, builds, PIT, Spotless, ArchUnit, Docker/Compose nem scripts do projeto, e não instalou ferramentas ou dependências. (Foram usados apenas leitura de arquivos, `grep`, `awk` para medir largura de linha, `javap` sobre um JAR já presente em `~/.m2` e `mkdir` do diretório de evidência.)
- **Desvio de procedimento (mantido registrado, não corrigido):** para reescrever o cabeçalho (Javadoc da classe e o appender) do arquivo de teste recém-criado, o agente usou um **script `python3` de várias linhas, passado por heredoc no shell**, em vez da ferramenta `edit`. Isso contraria a regra de alterar arquivos apenas com as ferramentas `create`/`edit`. Não é um *one-liner*, como uma versão anterior deste documento afirmava incorretamente. O script alterou somente o arquivo `EmployeeEventsRetryLoggerTest.java`, criado pelo próprio agente nesta tarefa; o conteúdo final do arquivo foi relido depois e submetido às validações do usuário da seção 10.
- **`diff.patch` não foi criado:** os dois arquivos são novos e não rastreados; um diff fiel exigiria `git add -N`/`git diff --no-index`, que não foi usado para não correr risco de operação Git de escrita. Para gerar: `git add -N <arquivos> && git diff > docs/evidence/phase-5-6/golden-tasks/GT-2/diff.patch` (decisão do usuário).
- Não foi afirmado exactly-once nem ordenação global; a garantia documentada (at-least-once + consumidor idempotente) foi preservada. Não houve alteração de `AI_USAGE.md` nem do índice geral da Fase 5.6.
- Não avancei para GT-3 nem Violation Injection.

## 12. Complemento da rodada de fechamento (2026-12-11): comportamento real do `DefaultErrorHandler` com falha no DLT

A limitação registrada na §5 ("não prova falha real de publicação no DLT com callback invocado pelo Spring") foi **tratada** sem substituir o teste unitário (que segue válido para o contrato do formato dos logs). Novo IT: `app/src/test/java/br/com/itau/people/integration/EmployeeEventsDeadLetterFailureIT.java` (Kafka e PostgreSQL reais).

- **Mecanismo:** o repositório do histórico falha sempre (transitório) e prende a **última** tentativa; o teste **congela o broker real** (`KafkaTestContainer.pause()`) e libera a tentativa; o `DeadLetterPublishingRecoverer` do Spring tenta publicar no DLT, falha por timeout e o **Spring** chama `RetryListener.recoveryFailed`. Só depois de observar `event.dead_letter_failed` o broker é liberado. Sincronização por latches e `await`, sem `sleep`.
- **Provado (execução 2026-12-11, `./mvnw -B -pl app -am test -Dtest=EmployeeEventsDeadLetterFailureIT`, 1 teste, 0 falhas):** (1) callback invocado pelo Spring; (2) `event.dead_letter_failed` em ERROR com `eventId`, `topic`, `partition`, `offset`, `error=TransientDataAccessResourceException`, `recoveryError=KafkaException`, MDC `correlationId` e **sem pilha**; (3) **nenhum** log do processo contém o corpo da mensagem (e-mail sintético no payload), nem a mensagem da exceção no log do callback; (4) a mensagem **não é confirmada nem descartada**: é reentregue e o ciclo completo de retries recomeça (`attempt=1..3` de novo); (5) `event.dead_lettered` **não** aparece enquanto o DLT falha e aparece quando o broker volta; o DLT recebe o corpo original; (6) nada é gravado em `employee_events`.
- **Achado de comportamento (não é defeito):** cada falha de recuperação repete todos os retries; com o DLT indisponível por muito tempo isso gera carga repetida na partição (que permanece bloqueada, preservando a ordem).
- **Limites:** a falha do DLT é provocada por **broker congelado**, não por tópico inexistente/mensagem grande; `event.in_process_consume_failed` (perfil `local`) segue fora do escopo (decisão humana, §5).

