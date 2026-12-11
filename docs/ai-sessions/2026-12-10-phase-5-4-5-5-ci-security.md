# Fases 5.4/5.5 — CI & Clean Start e Security Hardening (2026-12-10)

Agente assistente usando Copilot SDK no VS Code (modelo trocado de `claude-sonnet-5.5` para `claude-sonnet-5` durante a sessão, conforme aviso da ferramenta). Branch de trabalho não criada nesta sessão (working tree da `main`, `bb4ba2c`); nenhum commit, push, tag, PR ou merge foi realizado.

## Escopo autorizado e restrições

Diagnóstico (Etapa A) seguido de implementação das Etapas B (CI & Clean Start) e C (Security Hardening) da especificação técnica das Fases 5.4/5.5, com decisões e ajustes aprovados explicitamente pelo autor. **Nenhum Maven, Docker, teste ou script foi executado pelo agente** (só `bash -n` para checagem de sintaxe e `python3 -c "import yaml"` para validar os YAML novos — nenhuma delas executa lógica de negócio do projeto); nenhum commit/push/PR/merge; nenhuma regra de negócio ou contrato de API alterado; nenhuma ADR nova (configuração de CI/segurança, não decisão arquitetural).

## Diagnóstico (Etapa A)

Leitura de `.github/workflows/ci.yml`, `docker-compose.yml`, `Dockerfile`, `scripts/verify-clean-start.sh`, `scripts/smoke.sh`, `scripts/validate.sh`, `domain/pom.xml` (PIT), `docs/engineering/safeguards-strategy.md`/`quality-gates.md`/`execution-plan.md`. Achados principais: PIT configurado mas não rodava na CI; Clean Start (`verify-clean-start.sh`) existia mas não rodava na CI e usava `docker compose down -v` genérico com nome de projeto fixo (`people-verify`); nenhum controle de segurança (Gitleaks/Trivy/Dependency Review/Dependabot) existia no CI, apesar de já descritos em `safeguards-strategy.md` §2.1 como "especificado, não executado"; `scripts/validate.sh` já chamava gitleaks/Trivy **localmente**, quando instalados.

## Causa raiz investigada: falha real no `local-mode-smoke`

O autor relatou uma falha recente nesse passo e pediu identificação da causa (não apenas correção superficial). Achada por evidência real, sem reexecutar nada: `validation-logs/20261210-185935-91813-full/` (execução local do autor, **não versionada**, preservada no disco) mostra `integration/local-mode/smoke.log` com `FAIL eventos: 2 registros em employee_events ... esperado 2, obtido 0`, enquanto `integration/smoke.log` (modo Compose, mesma execução, passo anterior) passou com `(2)`. `compose_running()` em `scripts/smoke.sh` decidia "é modo Compose?" checando se **qualquer** contêiner `kafka` estava de pé no diretório atual — sem relação com o `BASE_URL` sendo testado. Como `scripts/validate.sh --full` deixa o Compose de pé de propósito (para inspeção) entre os passos `smoke` e `local-mode-smoke`, o smoke do app local (H2, perfil `local`, sem Kafka) foi tratado como se fosse o modo Compose e tentou validar `employee_events` no Postgres do Compose — que nunca recebeu o evento do app local. Os checks de tópico/DLT "passaram" só porque consultaram o Kafka do Compose (da execução anterior), não provando nada sobre o app local.

## Arquivos criados

| Arquivo | Conteúdo |
|---|---|
| `scripts/test-smoke-mode-detection.sh` | Regressão do bug acima: valida a rejeição de `--mode` inválido, a aceitação de `--mode=local`/`--mode=compose`, e testa a função `compose_running()` **real** (extraída do próprio `smoke.sh`, não reimplementada) contra um `docker` falso, provando que o modo explícito manda e que o autodetect antigo continua valendo sem a flag |
| `.github/workflows/dependency-review.yml` | `actions/dependency-review-action@v5.0.1`, `fail-on-severity: high`, só em `pull_request` (contexto base↔head) |
| `.github/dependabot.yml` | Ecossistemas `maven` e `github-actions`, semanal, `open-pull-requests-limit: 5`, agrupando `minor`/`patch`; major sempre individual |
| `docs/ai-sessions/2026-12-10-phase-5-4-5-5-ci-security.md` | Este registro |

## Arquivos modificados

| Arquivo | Alteração |
|---|---|
| `scripts/smoke.sh` | `--mode=compose\|local` explícito (opcional); `compose_running()` respeita o modo quando informado, cai no autodetect antigo (checagem via `docker compose ps`) quando não informado (compatibilidade com uso manual, ex. `make smoke`) |
| `scripts/validate.sh` | Passa `--mode=local` no passo `local-mode-smoke`; passo `smoke` chama `scripts/smoke.sh ... --mode=compose` diretamente (em vez de `make smoke`, que não tem como propagar o modo) |
| `scripts/verify-clean-start.sh` | (1) `--mode=local`/`--mode=compose` nas duas chamadas a `smoke.sh`; (2) nome de projeto Compose único por execução (`people-verify-$$-$(date +%s)`, não mais fixo); (3) `compose_project_resources_exist()` nova: aborta o modo Compose se já existir contêiner/volume com esse nome (não deveria, mas não reaproveita/limpa o que não criou); (4) `teardown_compose()` nova: `docker compose down --remove-orphans` (sem `-v`) + remoção só dos volumes **nomeados e rotulados com o projeto desta execução** — nunca `docker system prune`, nunca `-v` genérico; (5) dump de `docker compose logs` em caso de falha do `up`/`smoke`, para investigação no log da CI |
| `.github/workflows/ci.yml` | Job `quality` ganhou o passo de teste do item acima; 3 jobs novos: `mutation` (PIT no `domain`, comando exato aprovado, artefato `pit-reports`), `clean-start` (`scripts/verify-clean-start.sh`, modo local + Compose, sem `--with-tests`), `security` (Gitleaks `ghcr.io/gitleaks/gitleaks:v8.30.1`, Trivy FS vulnerabilidades + secret/misconfig, Trivy imagem; artefatos de cada relatório) |
| `docs/engineering/clean-code-lessons.md` | Lição **L23**: a causa raiz, a evidência (execução real, não suposição) e a correção |
| `docs/engineering/execution-plan.md` | Nova entrada "Etapas 5.4/5.5" na Fase 5, com status implementado/pendente por item |
| `docs/engineering/safeguards-strategy.md` | §2.1 e tabela do §3 atualizadas (jobs novos, status real); S4/S13/S15/S22 do catálogo atualizados para refletir o que existe hoje |
| `docs/engineering/quality-gates.md` | Tabela do pipeline (§2) com os 4 checks novos e seu status |
| `docs/ai-sessions/README.md` | Nova linha no índice de sessões (abaixo) |
| `.github/workflows/ci.yml` (commit `bd14d34`) | 4× `aquasecurity/trivy-action@v0.36.0` pinado por SHA completo (`ed142fd0673e97e23eac54620cfb913e5ce36c25`), achado real do SonarCloud |
| `scripts/smoke.sh` (commit `bd14d34`) | `*)` adicionado ao `case "$MODE"` de `compose_running()`, achado real do SonarCloud (sem efeito funcional) |
| `pom.xml` (commit `b14b064`) | Override em `dependencyManagement`: `at.yawk.lz4:lz4-java` → `1.11.4`, `org.xerial.snappy:snappy-java` → `1.1.10.9` — CVEs HIGH reais achados pelo Trivy image na 1ª execução da CI (run 48677624093), origem rastreada sem executar Maven (jars em cache local) até `org.apache.kafka:kafka-clients:4.4.0` (BOM do Spring Boot 4.2.0) |
| `Dockerfile` (commits `b14b064`, `d9e58af`) | Workaround temporário e documentado: `apt-get install --only-upgrade --no-install-recommends` escopado a `libc-bin`/`libc-gconv-modules-extra`/`libc6`/`locales` (CVE-2026-136270, glibc; nenhuma tag/digest oficial do `eclipse-temurin:21-jre` publicada ainda com a correção); `--no-install-recommends` acrescentado depois (achado real de misconfiguration do próprio Trivy, `DS-0029`) |

## Decisões técnicas e por quê

- **Gitleaks via CLI oficial (`ghcr.io/gitleaks/gitleaks:v8.30.1`), não `gitleaks-action`**: a action tem EULA comercial própria (`GITLEAKS-ACTION END-USER LICENSE AGREEMENT`, confirmado no `action.yml` oficial) e esconde o escopo exato do `git log` por trás do seu próprio código; o CLI puro dá controle direto do `--log-opts` (PR = diff do PR; `main` = histórico completo) e é a mesma ferramenta que `scripts/validate.sh` já chama localmente — decisão aprovada pelo autor.
- **Trivy com dois scans de vulnerabilidade** (um com `--ignore-unfixed` bloqueante, outro sem, informativo): a política aprovada exige **ambos** os comportamentos ao mesmo tempo (bloquear o que tem correção, mas preservar visibilidade do que não tem); um único scan não atende as duas exigências simultaneamente.
- **Secret/misconfig do Trivy em scan separado, sempre bloqueante**: a política de severidade (`--ignore-unfixed`) só se aplica a vulnerabilidades; segredo/misconfiguration bloqueiam sempre, por decisão já registrada em `safeguards-strategy.md` §2.1.
- **Dependency Review em workflow separado**: a action precisa do contexto `pull_request` (compara base↔head); colocá-la no `ci.yml` (que também dispara em `push`) exigiria um `if` por evento sem necessidade, já que o workflow inteiro só roda em PR.
- **Sem `.gitleaks.toml`/`.trivyignore` nesta etapa**: nenhum falso positivo real apareceu ainda (não executei as ferramentas); criar allowlist/exceção especulativa seria código sem evidência (regra do projeto).
- **Sem flag pública nova em `verify-clean-start.sh`**: a assinatura do script foi preservada por instrução explícita; o isolamento do projeto Compose é interno (nome único, verificação de pré-existência, limpeza escopada).
- **Versões das actions/imagens, verificadas na fonte antes de fixar** (releases oficiais em 2026-12-10): `gitleaks/gitleaks` CLI `v8.30.1`; `aquasecurity/trivy-action` `v0.36.0`; `actions/dependency-review-action` `v5.0.1`. As actions já existentes (`actions/checkout@v7`, `actions/setup-java@v6`, `actions/upload-artifact@v7`) foram preservadas sem mudança.

## Confirmações explícitas pedidas pelo autor

1. **Nenhuma execução de Maven, Docker, teste ou script do projeto foi realizada em nenhum momento desta sessão** (incluindo as rodadas de correção pós-CI relatadas acima). As verificações feitas pelo agente foram: estáticas (`bash -n`, parse YAML/XML — sem executar lógica do projeto), consultas de leitura à API pública do GitHub/Maven Central/Docker Hub (resolução de SHA de tags, versões disponíveis, licença de repositório), inspeção de `.pom`/jars já em cache local de builds anteriores do autor (sem invocar `mvn`), e `gh run download`/`gh run view` para baixar e ler artefatos (JSON) de execuções reais da CI feitas pelo próprio GitHub Actions — não pelo agente.
2. **Commit e push foram feitos nesta sessão, cada um sob instrução explícita do autor para aquela operação** (`bd14d34`, `b14b064`, `d9e58af`, na branch `feat/phase-5-4-5-5-ci-security-hardening`). **Nenhum merge foi realizado** — PR #24 segue aberta, aguardando revisão e autorização do autor.

## Comandos exatos para validação local (a cargo do autor)

```bash
cd /Users/rodrigo/Development/Workspace/itau-people-management-service
JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem"; export JAVA_HOME   # Java 21 obrigatório

# 1. Testes dos scripts alterados (rápido, sem Docker)
scripts/test-smoke-mode-detection.sh
shellcheck --severity=warning scripts/*.sh .githooks/pre-commit

# 2. Clean Start completo (local + Compose, isolamento de projeto)
scripts/verify-clean-start.sh "$(pwd)"

# 3. PIT (comando já validado na Fase 5.3)
./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false

# 4. Segurança, se as ferramentas estiverem instaladas localmente
gitleaks detect --redact --report-format json --report-path /tmp/gitleaks.json
trivy fs --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 --skip-dirs target,validation-logs .
trivy fs --scanners secret,misconfig --exit-code 1 --skip-dirs target,validation-logs .

# 5. Validation Kit completo (cobre 1-4 e mais)
scripts/validate.sh --full
```

## Critérios e evidências esperadas no GitHub Actions

- Abrir um PR de teste (ou usar o PR real desta entrega) e conferir, via `gh pr checks <n>`: os checks `build-test`, `quality`, `mutation`, `clean-start`, `security` e `Dependency Review` aparecem e concluem (vermelho ou verde — o objetivo da 1ª execução é **ver que rodam**, não necessariamente verde de cara).
- Nos logs do job `mutation`: confirmar que o score medido aparece e que o artefato `pit-reports` foi publicado.
- Nos logs do job `clean-start`: confirmar que os dois modos (local e Compose) aparecem no `RESUMO`, e que nenhum contêiner/volume ficou remanescente ao final.
- Nos logs do job `security`: confirmar que o Gitleaks rodou com o escopo certo (diff do PR ou histórico completo, conforme o evento) e que os 3 relatórios Trivy foram publicados como artefato.
- No PR: confirmar o comentário do Dependency Review (se houver dependência nova/alterada no diff).

## 1ª execução real no GitHub Actions (2026-12-10, PR #24) — todos os 7 checks passaram

Depois de duas rodadas de correção real (ver abaixo), todos os checks da PR #24 passaram ([`gh pr checks 24`](https://github.com/silvars/itau-people-management-service/pull/24)). Evidência verificada pelo agente (artefatos baixados via `gh run download` e inspecionados com Python, não só o rótulo verde do check):

| Job | Run | Evidência real inspecionada |
|---|---|---|
| `build-test`, `quality` | [48681702851](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851) | sem mudança nesta etapa; passaram como já esperado |
| `mutation` | [job](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851/job/149633972014), 41s | `mutations.xml` baixado: **97,67% (126/129 `KILLED`, 3 `SURVIVED`)** — os 3 sobreviventes são exatamente os equivalentes de `hashCode` já previstos na análise da 5.3; as 4 lacunas reais corrigidas na 5.3 foram mortas. Threshold 90% atendido com folga |
| `clean-start` | [job](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851/job/149633970286), passou | modo local + Compose, sem contêiner remanescente |
| `security` | [job](https://github.com/silvars/itau-people-management-service/actions/runs/48681702851/job/149633969904), 2m30s | `gitleaks-report.json` baixado: **0 achados**. `trivy-fs-vuln.json` baixado: **0 vulnerabilidades** HIGH/CRITICAL com correção disponível. `trivy-image.json` baixado: **0 vulnerabilidades** HIGH/CRITICAL com correção disponível na imagem reconstruída |
| `dependency-review` | [job](https://github.com/silvars/itau-people-management-service/actions/runs/48681702897/job/149633970305), 6s | log real: 0 pacotes vulneráveis, 0 licenças incompatíveis, 0 SPDX inválido; 1 licença "não detectada" — `.github/workflows/dependency-review.yml » actions/checkout@7.*.*` — investigada: `api.github.com/repos/actions/checkout/license` confirma **MIT**; falso negativo do scanner para range de versão de Action (`7.*.*`), não uma licença de fato incompatível ou desconhecida. Nenhuma allowlist criada |
| SonarCloud Code Analysis | — | passou (Quality Gate aprovado) |

### Correções reais feitas até chegar ao verde (3 rodadas de CI)

1. **SonarCloud (commit `bd14d34`)**: 5 issues reais na 1ª análise — 4× `aquasecurity/trivy-action@v0.36.0` referenciado por tag mutável em vez de SHA completo (hotspot de segurança para dependência de terceiro); 1× `case "$MODE"` em `compose_running()` (`smoke.sh`) sem ramo `*)` (manutenibilidade). Corrigido: SHA resolvido via API do GitHub (`ed142fd0673e97e23eac54620cfb913e5ce36c25`, tag anotada `v0.36.0`, assinatura verificada); `*)` adicionado como no-op documentado.
2. **Trivy image (commit `b14b064`)**: 1ª execução real do job `security` (run 48677624093) achou **7 ocorrências HIGH em 3 CVEs reais** na imagem `people-app:ci` — `CVE-2026-106451` (`at.yawk.lz4:lz4-java` 1.11.2) e `CVE-2026-108106`/`CVE-2026-93451` (`org.xerial.snappy:snappy-java` 1.1.10.7), ambos dependências diretas de `org.apache.kafka:kafka-clients:4.4.0` (versão gerenciada pelo BOM do Spring Boot 4.2.0; confirmado no Maven Central que não há release mais novo do `kafka-clients` para herdar a correção via BOM) — e `CVE-2026-136270` (glibc: `libc-bin`/`libc-gconv-modules-extra`/`libc6`/`locales`) na imagem base `eclipse-temurin:21-jre` (confirmado via Docker Hub API que nenhuma tag/digest oficial publicada depois do aviso traz o pacote corrigido ainda). Origem dos dois CVEs Java rastreada **sem executar Maven**: os jars já estavam em cache local (`~/.m2`) de um build anterior do autor; o `.pom` do `kafka-clients` foi lido diretamente. Corrigido: override em `dependencyManagement` do `pom.xml` (`lz4-java` → `1.11.4`, `snappy-java` → `1.1.10.9`); workaround temporário e documentado no `Dockerfile` (`apt-get install --only-upgrade` escopado aos 4 pacotes, sem upgrade geral do sistema, limpeza na mesma camada, com nota para remover quando a Eclipse Temurin publicar imagem corrigida).
3. **Misconfiguration do Trivy no próprio workaround (commit `d9e58af`)**: a correção acima introduziu um achado novo — `DS-0029` (HIGH), `apt-get` sem `--no-install-recommends`, no `RUN` do item 2. Corrigido adicionando a flag (sem efeito funcional: `--only-upgrade` nunca instala pacote novo, então não há "recomendado" a puxar).

Depois dessas 3 correções, a execução seguinte (`48681702851`/`48681702897`) passou em todos os 7 checks, com os números reais na tabela acima.

## Pendências conhecidas e riscos residuais

1. ~~Nenhum dos jobs novos rodou de verdade ainda~~ — **resolvido**: 1ª execução real confirmada acima, com evidência inspecionada (não só o rótulo verde).
2. **Validação local do autor** (rebuild sem cache + `dpkg-query` dos 4 pacotes da glibc + Trivy image) segue como dupla confirmação opcional — a CI já comprovou a imagem construída no runner do GitHub Actions, mas não a reprodutibilidade local do autor.
3. **Tempo de CI**: `clean-start` e `mutation` rodaram em bem menos que o `timeout-minutes` estimado (41s e tempo não isolado dentro de `security`/`clean-start`); os limites configurados (25 e 15 min) têm folga, não precisam de ajuste por ora.
4. **Permissão do Dependabot**: nenhum merge automático configurado (por decisão), então os PRs de dependência exigem revisão humana — volume de PRs real só se conhece após a 1ª execução semanal.
5. **`docker-smoke` (tabela de `safeguards-strategy.md`)**: hoje coberto pelo `clean-start` e pelo smoke do modo Compose; decisão se ainda é um job distinto fica para a Fase 6.
6. **Allowlist/exceções**: nenhuma criada — o único achado de licença (item `dependency-review` acima) foi investigado e resolvido como falso negativo do scanner, não como exceção a documentar.
7. **CI verde na `main` após merge**: a evidência acima vale para a branch do PR #24 (commit `d9e58af`); só se comprova depois do merge autorizado, verificando os checks do commit resultante na `main`.
