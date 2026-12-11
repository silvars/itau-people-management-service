# Estratégia de salvaguardas automáticas

> Status: **Consolidada v0.2** (Fase 1). Decisão: [ADR-0012](../adr/0012-automated-safeguards.md). Todas devem rodar **local e no CI com os mesmos comandos**. Para cada uma: padrão protegido · violação detectada · por que foi escolhida · **o que não garante** · evolução.

## 1. Camadas de defesa

```
Prevenir (não compila)  →  Detectar no build (testes/gates)  →  Bloquear merge (CI + branch protection)  →  Orientar (skills/AGENTS.md)
```

## 2. Catálogo

| # | Salvaguarda | Padrão que protege | Violação que detecta | Por que | **Não garante** | Evolução |
|---|---|---|---|---|---|---|
| S1 | **Módulos Maven + enforcer** (`bannedDependencies`, Java `[21,22)`, convergência) | Domínio sem framework; direção das dependências | `import` de Spring/JPA/Kafka no `domain`; ciclo entre módulos; Java errado | Impede em vez de detectar; erro de compilação | Lógica de negócio vazada para camadas externas sem import proibido | Novas regras só com ADR |
| S2 | **ArchUnit** (módulo `app`) | Hexagonal; módulos de negócio; convenções; **fronteira transacional (ADR-0015)** | `application` importando `org.springframework`/`jakarta`/`kafka`; caso de uso sem marcador `CommandUseCase`/`QueryUseCase` ou `final`; caso de uso dependendo de outro; `@Transactional` fora de `infrastructure`; entidade JPA fora de `infrastructure`; controller → repositório; `employee` ↔ `organization` cíclico; portas que não são interfaces; **`interfaces` importando `domain`** e exceções de aplicação lançadas fora de `application` (ADR-0017) | O classpath não impede essas | Qualidade do modelo; nomes semânticos corretos; **que a transação seja a desejada** (isso é o IT de atomicidade, S9) | Cada erro real vira regra **antes** de virar texto de skill |
| S3 | **Testes unitários de domínio/aplicação** | Invariantes e casos de uso | Regressão de regra de negócio | Base da pirâmide | Que a regra especificada esteja certa | Builders sintéticos reutilizáveis |
| S4 | **PIT (mutation) — somente `domain`** | Qualidade real dos testes (escritos por agente) | Testes que passam sem afirmar nada (no spike, achou um mutante real: limite `> 100` sem teste de fronteira) | Cobertura de linha é enganável | Equivalência de mutantes; custo de tempo. **Não cobre** `application`/`infrastructure` | **Não bloqueante** nas Fases 2–4 (relatório); limiar bloqueante só para o `domain`, definido na Fase 5 com dados reais (alvo 70%); ampliar escopo exige ADR. **Etapa 5.3 (2026-12-10, execução real do autor)**: 129 mutações, 122 `KILLED`, 7 `SURVIVED`, 0 `NO_COVERAGE`/`TIMED_OUT`/`RUN_ERROR` → *mutation score* 94,57% (122/129), *test strength* 94,57%. Dos 7 sobreviventes, 4 são lacunas reais (fronteiras de dígito `'0'`/`'9'` em `Email.isLetterOrDigit`; mascaramento de PII não verificado em `Email.toString`/`PersonName.toString`) e 3 são equivalentes/sem relevância comportamental (`hashCode()` de `Employee`/`Position`/`Department` retornando constante ainda satisfaz o contrato `equals`/`hashCode`, que só exige hash igual para objetos iguais — ver [nota da sessão](../ai-sessions/2026-12-10-phase-5-3-mutation-testing-diagnosis.md)). **Correção aplicada (2026-12-10, aprovada pelo autor)**: as 4 lacunas reais ganharam teste pontual (`EmailTest`/`PersonNameTest`); `mutationThreshold=90` configurado em `domain/pom.xml` (sem `<execution>` vinculada ao build; só se aplica quando o goal é invocado explicitamente). **Etapa 5.4 (2026-12-10)**: job `mutation` **bloqueante** adicionado ao `ci.yml` (paralelo ao `build-test`, mesmo comando validado na 5.3), **validado na CI** ([run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851/job/149633972014), PR #24): `mutations.xml` real baixado e inspecionado — **novo score 97,67% (126/129 `KILLED`, 3 `SURVIVED`)**, confirmando que as 4 lacunas reais foram corrigidas e só os 3 sobreviventes equivalentes de `hashCode` permanecem, exatamente como previsto na análise da 5.3; threshold 90% atendido com folga. |
| S5 | **JaCoCo** com gates separados: **G1** `domain` ≥90% linhas/≥80% ramos e **G2** `application` ≥90%/≥80% (somente testes unitários do módulo); **G3** agregado ≥80% linhas | Piso de cobertura exigido pelo desafio + núcleo mais rígido | Queda de cobertura; núcleo "coberto" por IT | Requisito explícito; separa núcleo de adaptadores | Qualidade dos asserts (ver S4); `infrastructure`/`interfaces` não têm gate próprio (contam em G3) | Exclusões em lista fechada na ADR-0010 (nenhuma em `domain`/`application`); gates bloqueiam a partir do fim da Fase 3 |
| S6 | **Testcontainers PostgreSQL** (ITs de persistência) | Mapeamento, constraints, queries reais | Divergência JPA↔schema; `SKIP LOCKED`; unicidade | H2 não prova PG | Desempenho em volume | Dados de carga sintéticos (opcional) |
| S7 | **Flyway: migrate em banco vazio + `ddl-auto=validate`** | Schema ↔ entidades | Entidade sem coluna; migration quebrada | Fonte única do schema | Dados migrados em produção real | Teste de upgrade N-1→N quando houver release |
| S8 | **`check-migrations-immutable.sh`** (CI, diff vs `main`) | Migrations imutáveis | Edição/remoção de `V*.sql` já em `main` | Flyway só acusa checksum tarde (em runtime) | Migration nova ruim (revisão) | — |
| S9 | **ITs de outbox/eventos contra PostgreSQL e Kafka reais** (atomicidade, broker fora, crash pós-publish, concorrência, duplicata, DLT) | Consistência e idempotência | Evento perdido/duplicado ou publicado sem commit | Modos de falha só aparecem sob falha | Ordem global entre instâncias. **Nunca** executados em H2/in-process como evidência (ADR-0007) | Chaos leve (parar Kafka no smoke) |
| S10 | **Teste de contrato do envelope** (JSON de referência) | Contrato externo de eventos | Mudança incompatível de campo/versão; **PII no payload** | Consumidores externos dependem | Semântica de negócio dos campos | Schema registry (extensão) |
| S11 | **Teste de contrato OpenAPI** (`docs/api/openapi.json`) | Contrato REST | Quebra acidental de endpoint/DTO | Mudança de contrato deve ser intencional | Compatibilidade de clientes reais | Verificador de *breaking changes* (ex.: oasdiff) |
| S12 | **Spotless** (format/imports) no pre-commit e CI | Estilo uniforme | Diff ruidoso, estilos mistos de agente | Remove debate; automático | Design | — |
| S13 | **gitleaks** (job `security` do CI; `ghcr.io/gitleaks/gitleaks:v8.30.1`) | Sem segredos | Tokens/chaves/senhas commitados | Requisito RNF-09 | Segredos em formatos exóticos | Regras customizadas (`.gitleaks.toml`, só se um falso positivo real aparecer); **não está no pre-commit hoje** (só CI) |
| S14 | **Teste de ausência de PII** em eventos/logs/erros | RN-11 / ADR-0013 | E-mail/nome em log/evento/`ProblemDetail` | PII é o risco típico de agente | Campos futuros não previstos | Lista de campos sensíveis derivada do modelo |
| S15 | **Trivy (FS + imagem) e `dependency-review-action`** + Dependabot | Cadeia de suprimentos | Dependência vulnerável; imagem vulnerável | Leve e sem chave NVD | Vulnerabilidades 0-day; vulnerabilidades HIGH/CRITICAL sem correção disponível (reportadas, não bloqueiam) | Reavaliar OWASP DC; exceções Trivy só com justificativa/escopo/prazo (`.trivyignore`, ainda não criado) |
| S16 | **`kit-lint`** | Integridade do kit | Skill inválida, link/ADR/comando inexistente, `deny` ausente em `settings.json` | Skills envelhecem | Qualidade/efetividade da instrução | Novas checagens por incidente |
| S17 | **Golden tasks** | Skills produzem resultado correto ao longo do tempo | Regressão de qualidade do kit | Diferencial pedido pelo desafio | Subjetividade de design; não-determinismo | pass@k, mais tarefas |
| S18 | **Pre-commit git hook** (tool-neutral) | Feedback rápido | S12, S13, ArchUnit rápido, `kit-lint` | Vale para humanos e qualquer agente | Pode ser pulado (`--no-verify`) ⇒ **CI é a verdade** | — |
| S19 | **GitHub Actions + branch protection** | Nada quebra `main` | Qualquer check vermelho; merge sem revisão humana | Último portão; agente não faz merge | Admin pode burlar | CODEOWNERS |
| S20 | **PR template** | Processo | PR sem skills/evidência/ADR | Disciplina, rastreabilidade | Honestidade do autor | — |
| S21 | **`.claude/settings.json`** (`deny`/`ask`) | Menor privilégio do agente | Leitura de segredos, push forçado, rede externa, merge | ADR-0013 | **Não é fronteira de segurança** (documentação Claude Code) | Sandbox/devcontainer |
| S22 | **Smoke e clean start** (`scripts/smoke.sh`, `scripts/verify-clean-start.sh`, `LocalModeSmokeTest`) | Executabilidade dos dois modos (EXE-01…EXE-12) | Compose/perfil/seed/Swagger/migrations quebrados; comandos do README que não funcionam; seed vazando para o perfil padrão; modo local dependendo de Docker | Documentação de execução envelhece sem teste | Comportamento sob carga/produção; **não substitui** provas de concorrência/Outbox/Kafka (só Testcontainers/Compose reais) | CI `clean-start` (Fase 5.4, **validado na CI**, [run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851/job/149633970286), PR #24); smoke com evento Kafka (4.5); **L23** (`smoke.sh --mode=compose\|local` explícito, corrige falso positivo de `compose_running()` quando um Compose de outra execução fica de pé no mesmo diretório) |

## 2.1 Critérios explícitos de segurança no CI (decisão do autor, 2026-12-08; implementação Fase 5.4/5.5)

A segurança não depende de análise informativa. **Bloqueantes**: gitleaks (qualquer achado; PR = commits do PR, `main` = histórico), dependency-review (severidade alta/crítica em dependência nova ou alterada), Trivy FS (HIGH/CRITICAL com correção disponível; segredo e *misconfiguration* sempre). Exceções só com arquivo de exceção + justificativa + issue + revisão humana. **Informativos**: SonarCloud (falsos positivos marcados pelo autor na UI), PIT até a Fase 5, Dependabot, vulnerabilidades HIGH/CRITICAL sem correção disponível (relatório Trivy separado, `--ignore-unfixed=false`, sem bloquear). Detalhe: [phase-3-plan §0.4](../archive/phase-3-plan.md). **Verificabilidade do Trivy e demais gates de segurança:** exige validar escopo, scanners, aplicação real do critério, exceções rastreáveis e execução real do comando ([phase-3-plan §0.11](../archive/phase-3-plan.md)); **estado atual (2026-12-10): implementado e validado na CI** ([run 48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851/job/149633969904), PR #24 — artefatos `gitleaks-report.json`/`trivy-fs-vuln.json`/`trivy-image.json` baixados e inspecionados, 0 achados bloqueantes; [run 48681702897](https://github.com/silvars/itau-people-management-service/actions/runs/48681702897/job/149633970305) para `dependency-review`). **Proteção da `main`**: configurada **pelo autor pela UI** do GitHub (o agente não a altera por API). O S16 (`kit-lint`) valida **conteúdo, referências e consistência** das skills, não só a existência de arquivos ([phase-3-plan §0.7](../archive/phase-3-plan.md)).

## 3. Pipeline CI (mesmos comandos do local)

| Job | Conteúdo | Obrigatório |
|---|---|---|
| `build-test` | `./mvnw verify` (unit + ArchUnit + ITs Testcontainers + JaCoCo) | Sim |
| `quality` | Spotless check, migrations-immutable, ShellCheck, testes de `smoke.sh --mode` (L23), kit-lint | Sim |
| `mutation` | PIT **somente** no `domain`, `mutationThreshold=90` | **Sim**, a partir da Fase 5.4 (job próprio, paralelo ao `build-test`) — validado na CI (PR #24): 97,67% (126/129), threshold 90% atendido |
| `clean-start` | `scripts/verify-clean-start.sh` em checkout limpo (modo local sem Docker + Compose), sem `--with-tests` | Sim, a partir da Fase 5.4 — validado na CI (PR #24) |
| `security` | Gitleaks (PR: commits do PR; `main`: histórico completo), Trivy FS (vulnerabilidades + secret/misconfig) e Trivy imagem | Sim, a partir da Fase 5.5 — validado na CI (PR #24): 0 segredos, 0 vulnerabilidades HIGH/CRITICAL com correção (FS e imagem) |
| `dependency-review` (workflow separado) | `dependency-review-action`, `fail-on-severity: high`, só em PR (precisa do contexto base↔head) | Sim, a partir da Fase 5.5 — validado na CI (PR #24): 0 vulneráveis, 0 licenças incompatíveis |
| `docker-smoke` | `docker compose up --build`, criar departamento→colaborador→inativar, verificar evento/histórico | Sim (Fase 6) — coberto hoje pelo `clean-start` e pelo smoke do modo Compose; avaliar se ainda é item distinto na Fase 6 |
| `kit-eval` | Golden tasks | Manual / em PRs que alteram skills |

## 4. Provando que as salvaguardas funcionam (*violation injection*, Fase 5)

> **Esclarecimento (22:25):** esta seção é a validação **sistemática** da Fase 5 (reproduzível no CI). A fatia 3.1 tem validação **local obrigatória** própria, por violação controlada no working tree, revertida e registrada ([phase-3-plan §0.10](../archive/phase-3-plan.md)); as violações da 3.1 não são commitadas nem usam as branches `violation/…`. Nenhuma das duas foi executada.

Para cada regra relevante, um commit descartável (em branch `violation/…`, **mantida** como evidência) introduz a violação e o CI falha:

| Violação injetada | Salvaguarda que deve falhar |
|---|---|
| `import org.springframework…` em `domain` | S1 (compilação) |
| `@Transactional` em controller ou import de `org.springframework` em `application` | S2 |
| Editar `V1__…sql` | S8 |
| E-mail no payload do evento | S10/S14 |
| Remover teste e baixar cobertura | S5 |
| Chave fake em arquivo | S13 |
| Skill com link quebrado | S16 |

Resultado de cada tentativa registrado (link da execução do CI) em `docs/ai-sessions/evals/`. **Só afirmar que a regra funciona depois disso.**

> **Atualização (Fase 5.6, 2026-12-11):** a especificação da 5.6 define a evidência da *violation injection* em `docs/evidence/phase-5-6/violation-injection/` (por violação: objetivo, alteração temporária, gate, trecho do log, exit code, restauração e validação posterior), com **≥3 violações** em ambiente isolado, **executadas pelo autor**; o local `docs/ai-sessions/evals/` acima não foi criado. Violações pontuais anteriores (ArchUnit, G1–G3, Spotless, migrations) estão em [quality-gates §6](quality-gates.md) e **complementam** esta prova. **As três injeções (VI-1 ArchUnit, VI-2 Spotless, VI-3 teste unitário) foram executadas pelo autor, cada uma com falha e recuperação locais**, registradas em [violation-injection](../evidence/phase-5-6/violation-injection/README.md); isso **não** prova que o CI bloqueie o merge (ver [ci-blocking-evidence](../evidence/phase-5-6/ci-blocking-evidence.md)) e a execução **no CI** (a "branch `violation/…`" descrita acima) **não** foi feita.

## 5. Quando uma salvaguarda gera falso positivo

Exceção exige: comentário justificando + issue/ADR + revisão humana. Exceções silenciosas (`@SuppressWarnings` genérico, `excludes` amplos) são proibidas e tratadas como violação na revisão.
