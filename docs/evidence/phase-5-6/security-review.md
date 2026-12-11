# B-07 — Revisão de segurança e limitações

> Revisão **só de leitura**; nenhum scanner, teste ou script foi executado por mim. **[F]** fato (com arquivo), **[I]** inferência, **[R]** recomendação. **Ausência de alertas de scanner não prova segurança**: Gitleaks, Trivy e Dependency Review cobrem classes específicas de problema (segredo em histórico/arquivos, CVE conhecido em dependência/imagem, dependência nova vulnerável), não autenticação, autorização, lógica de negócio nem configuração em produção.
> **Revalidação de 2026-12-11 (`HEAD` `6922f6e`):** reli os pontos de maior risco contra o código atual — nenhuma ocorrência de Spring Security, CORS, headers de segurança ou `server.ssl` em `*.java`/`*.xml`/`*.yml` (`grep`); exposição do Actuator (`health,info`; `info.env.enabled=false`) e `springdoc` sem condição de perfil em `application.yml` (os perfis `local`/`docker` não o alteram); `USER people` no `Dockerfile`; contagem de permissões de `.claude/settings.json` (allow 20 / ask 40 / deny 51, lida do JSON); e o estado do ruleset da `main` por consulta `gh api` somente leitura (§2.10). O resto da revisão da rodada 1 foi **mantido**; as mudanças desta rodada estão marcadas "(2026-12-11)".
> Classificação conforme a spec: **implementado e evidenciado** · **parcial** · **não implementado** · **fora de escopo** (só quando o repositório documenta a decisão).

## 1. Resumo

| # | Tema | Classificação | Evidência principal |
|---|---|---|---|
| 1 | Autenticação e autorização | **Fora de escopo (decisão documentada)** — não implementado | PRD, "Não-objetivos" (`docs/prd.md:27`) e ADR-0009 item 7 (`docs/adr/0009-rest-api-contract-and-versioning.md:21`) |
| 2 | Proteção/exposição de endpoints | **Parcial** | `application.yml` `management.endpoints.web.exposure.include: health,info`; `info.env` desligado; sem autenticação (comentário assume o risco) |
| 3 | Validação e limite de payload | **Parcial** | `RequestBodySizeLimitInterceptor` (1 MiB por `Content-Length`); `RequestBodyLimitIT`; validação no domínio/`PageQuery`; sem Bean Validation nos DTOs (decisão do `api-contract`) |
| 4 | Dados sensíveis e logs | **Implementado e evidenciado** (escopo delimitado) | `Email`/`PersonName.toString` mascarados; `ApiExceptionHandler` sanitiza; `logServerErrorDetail=false`; `SensitiveDataInLogsIT`, `StructuredLoggingIT` |
| 5 | Gestão de segredos | **Parcial** | `${VAR:-padrão-sintético}` em compose/config; `.gitignore` de `.env*`; Gitleaks no CI; senhas literais **sintéticas** de desenvolvimento |
| 6 | Dependências e imagem | **Parcial** | Trivy FS/imagem, Dependency Review, Dependabot, overrides `lz4-java`/`snappy-java`; imagem não-root; base sem digest e workaround temporário de glibc |
| 7 | CORS e headers de segurança | **Não implementado** | Nenhuma configuração encontrada (CORS, `X-Content-Type-Options`, HSTS etc.) |
| 8 | TLS | **Não implementado** (nem no serviço nem no Compose) | `docker-compose.yml`: listeners Kafka `PLAINTEXT`; sem `server.ssl` |
| 9 | Swagger/OpenAPI por ambiente | **Parcial** | springdoc ativo em todos os perfis (`application.yml` `springdoc.swagger-ui.path`); `README` admite "desabilitar em produção é decisão futura" |
| 10 | Exposição de Kafka/PostgreSQL no Compose | **Parcial** (adequado só a desenvolvimento local) | Portas publicadas no host; PostgreSQL com senha sintética padrão; Kafka sem autenticação/TLS |
| 11 | Permissões do agente (processo, não produto) | **Parcial** | `.claude/settings.json`: allow 20 / ask 40 / deny 51 (contagem conferida com JSON em 2026-12-10 e 2026-12-11); efeito real no Claude Code **pendente** de validação (`AGENTS.md`, `docs/agent-kit/data-and-permissions.md` §5.3) |
| 12 | Controle de merge e do pipeline (processo) *(2026-12-11)* | **Parcial** | Ruleset `main-protect` ativo, sem *bypass*, com `deletion`, `non_fast_forward`, `pull_request` (0 aprovações exigidas) e `required_status_checks` (`build-test`, `quality`, `clean-start`, `mutation`, `security`; *strict*); **`dependency-review` não é check obrigatório**; efeito de bloqueio **não demonstrado** por PR de teste. Detalhe em [ci-blocking-evidence §6](ci-blocking-evidence.md) |
| 13 | Minimização de dados nos eventos *(2026-12-11)* | **Implementado e evidenciado** (escopo delimitado) | `EmployeeCreatedEvent` e `EmployeeStatusChangedEvent` carregam só ids, status e timestamps — "sem nome nem e-mail, por minimização de dados pessoais (RN-11)" (`domain/.../employee/EmployeeCreatedEvent.java`) |

## 2. Detalhe por tema

### 2.1 Autenticação e autorização — fora de escopo (documentado), risco alto se exposto
- **[F]** Nenhuma dependência de Spring Security nem filtro de autenticação nos `pom.xml`; todos os endpoints REST (`DepartmentController`, `PositionController`, `EmployeeController`) e `/actuator/health|info` respondem sem credencial.
- **[F]** A ausência é **decisão registrada**: `docs/prd.md:27` ("Autenticação/autorização de usuários da API (registrado como risco e extensão)") e ADR-0009 item 7 ("fora do escopo — risco registrado; extensão natural: Spring Security + OIDC (nova ADR)"). O comentário de `application.yml` também o declara para o Actuator.
- **[I]** O serviço manipula dados de pessoas (mesmo sintéticos aqui); implantado sem um gateway/camada externa com autenticação, qualquer cliente de rede pode criar e inativar colaboradores.
- **[R]** Manter como **risco residual explícito** na defesa técnica; se houver requisito, abrir ADR (Spring Security + OIDC) — **não** implementar nesta fase (fora do escopo da 5.6).

### 2.2 Exposição de endpoints
- **[F]** REST v1: `POST /departments`, `POST /positions`, `POST /employees`, `GET /employees`, `GET /employees/search`, `DELETE /employees/{id}`. Actuator: apenas `health` e `info`; `show-details: never`; liveness/readiness como probes; `info.env.enabled=false` (decisão da fatia 3.4, para não vazar variáveis `INFO_*`).
- **[F]** Testes: `HealthEndpointsIT`, `HealthProbeSemanticsIT`. **Não encontrei** teste que prove que `env`, `beans`, `heapdump` etc. respondem 404 (a auditoria da 3.4 verificou isso manualmente — `AI_USAGE.md` §7, rodada 10:28–10:55 — sem teste automatizado versionado).
- **[R]** Considerar um IT que garanta a lista de endpoints do Actuator (barato; protege contra regressão de configuração).

### 2.3 Validação e limite de payload
- **[F]** `RequestBodySizeLimitInterceptor` rejeita `Content-Length` > 1 MiB com 413 (`PAYLOAD_TOO_LARGE`) antes de ler o corpo; `RequestBodyLimitIT` cobre o caso de ~1 MB e o de 8 KiB.
- **[F]** Risco residual **já documentado** (ADR-0020 §6): `Content-Length` subdeclarado ou `Transfer-Encoding: chunked` não é barrado.
- **[F]** Validação de campos no domínio (VOs) e em `PageQuery` (`size` 1–100); erro de requisição inválida → 400 `VALIDATION_ERROR` (RFC 9457); `API-Version` estrito. DTOs sem Bean Validation (convenção do `api-contract`).
- **[I]** Sem limite de taxa (rate limiting) nem de tamanho de resposta além da paginação.

### 2.4 Dados sensíveis e logs
- **[F]** `Email.toString` → `Email[***]`, `PersonName.toString` → `PersonName[***]` (fortalecidos na 5.3: `EmailTest`, `PersonNameTest`). `ApiExceptionHandler` registra só a classe, a pilha e o `correlationId`, nunca a mensagem da exceção (ADR-0020 §4). `spring.datasource.hikari.data-source-properties.logServerErrorDetail=false` nos perfis com PostgreSQL (ADR-0020 §3).
- **[F]** Testes: `SensitiveDataInLogsIT` (3 cenários), `StructuredLoggingIT`, `UnexpectedErrorIT`.
- **[F]** Dados de demonstração sintéticos (domínio `example.test`; seed `R__seed_departments.sql` só em `local`/`docker`) — ADR-0013, regra 1 do `AGENTS.md`.
- **Limite [I]:** os testes provam cenários delimitados; não provam ausência universal de PII em log.
- **(2026-12-11) [F]** `OutboxRelay.markFailedAttempt` grava `last_error` (`varchar(500)`, V4) com a mensagem da exceção de publicação truncada em 500 caracteres e a registra em log com a pilha (`log.warn(..., error)`). **[I]** Como o payload dos eventos não leva nome nem e-mail, o risco de PII ali é baixo, mas **não há teste** que prove que uma mensagem de exceção do cliente Kafka nunca ecoa conteúdo sensível; o saneamento universal da 5.2 vale para `ApiExceptionHandler`, não para o relay. **[R]** só se for requisito: teste que injeta uma exceção com valor sensível no `MessagePublisher` e confere `last_error`/log.

### 2.5 Gestão de segredos
- **[F]** `application.yml` usa `${DB_URL:…}`, `${DB_USER:…}`, `${DB_PASSWORD:people}`; `docker-compose.yml` usa `${POSTGRES_PASSWORD:-people}` ("padrão sintético de desenvolvimento"). `.gitignore` cobre `.env`, `.env.*`, `*.env` (exceto `.env.example`).
- **[F]** CI: Gitleaks `v8.30.1` (PR: commits do PR; `main`: histórico completo), Trivy FS `secret,misconfig` bloqueante. Última execução verde conhecida: PR #24 (`gitleaks-report.json` com 0 achados — `docs/engineering/execution-plan.md`, 5.4/5.5).
- **[F]** Não há `.gitleaks.toml` nem `.trivyignore` (nenhuma exceção silenciosa).
- **Limite [I]:** existe senha literal de desenvolvimento (`people`) como **padrão**; é sintética, mas em qualquer implantação real a variável deve ser sobrescrita. Não há secret manager nem rotação.

### 2.6 Dependências e imagem
- **[F]** `Dockerfile`: build multi-stage (`eclipse-temurin:21-jdk` → `21-jre`), usuário não-root `people` (UID 10001, `USER people`), `HEALTHCHECK`. Workaround **temporário** de `apt-get install --only-upgrade` para `libc*` (CVEs HIGH sem imagem base corrigida na data); overrides de `lz4-java` 1.15.0 e `snappy-java` 1.1.10.12 em `pom.xml` (propriedades `lz4-java.version`/`snappy-java.version`, linhas 57–58; o comentário do próprio POM cita 1.11.4 e 1.1.10.9 como as primeiras versões corrigidas — versões conferidas por leitura em 2026-12-11, sem scanner executado). `dependabot.yml` (Maven e Actions, semanal) e `dependency-review.yml` (`fail-on-severity: high`, só em PR).
- **[F]** Evidência: PR #24 — Trivy FS/imagem 0 vulnerabilidades HIGH/CRITICAL **com correção disponível**; Dependency Review sem vulneráveis.
- **Limites [F/I]:** o Trivy roda com `--ignore-unfixed` (vulnerabilidades sem correção ficam só em relatório informativo, `trivy-fs-vuln-unfixed.json`); a imagem base não usa digest fixo; Actions de terceiros do Trivy estão fixadas por SHA, mas `actions/checkout`, `setup-java` etc. usam tags (`@v7`); um achado de licença "não detectada" para `actions/checkout@7.*.*` foi tratado como falso negativo (registrado em `docs/engineering/execution-plan.md`).

### 2.7 CORS, headers e TLS
- **[F]** Nenhuma configuração de CORS, de headers de segurança (`X-Content-Type-Options`, `Cache-Control`, `Strict-Transport-Security`) nem de TLS (`server.ssl`) no código ou nos YAMLs; Kafka no Compose usa `PLAINTEXT`.
- **[I]** Por ser API de servidor-a-servidor sem browser definido no PRD, CORS pode ser irrelevante; ainda assim, a **decisão não está registrada**. **[R]** Registrar em ADR/README como "não implementado; assume terminação TLS e headers em gateway".

### 2.8 Swagger/OpenAPI por ambiente
- **[F]** springdoc (`springdoc-openapi-starter-webmvc-ui`, `app/pom.xml`) ativo sem condição de perfil; Swagger UI em `/swagger-ui.html`, `/v3/api-docs` (ADR-0016 item 6: "nos dois modos"). O README registra o aviso do springdoc como "esperado nesta fase".
- **[R]** Decisão pendente do autor: desabilitar em perfil de produção (`springdoc.api-docs.enabled=false`) — mudança de configuração fora do escopo desta rodada.

### 2.9 Compose (Kafka/PostgreSQL)
- **[F]** Portas publicadas no host (PostgreSQL `POSTGRES_PORT`, Kafka `KAFKA_PORT`, API `APP_PORT`); credenciais sintéticas; Kafka sem autenticação/TLS. O README descreve a porta do Kafka como "só para depurar a partir do host".
- **[R]** Manter o aviso "Compose = desenvolvimento local" no README executivo.

### 2.10 Controle de merge (2026-12-11)
- **[F]** `gh api repos/silvars/itau-people-management-service/rulesets` → 1 ruleset `main-protect`, `enforcement: active`, `bypass_actors: []`; regras `deletion`, `non_fast_forward`, `pull_request` (`required_approving_review_count: 0`) e `required_status_checks` com `build-test`, `quality`, `clean-start`, `mutation`, `security` e `strict_required_status_checks_policy: true`; `updated_at` 2026-12-10T23:28:05-03:00 (consulta somente leitura).
- **[F]** `dependency-review` **não** está entre os checks obrigatórios (o workflow só roda em PR).
- **[I]** Nenhuma PR de teste com check vermelho foi tentada, então "o GitHub recusa o merge" **não está demonstrado**; a PR #27 foi mergeada às 23:17 (-03), **antes** do `updated_at` acima, logo não prova o bloqueio.
- **[R]** Decisão do autor: incluir `dependency-review` e/ou SonarCloud; anexar a prova de bloqueio (ver [ci-blocking-evidence §6](ci-blocking-evidence.md)).

## 3. Riscos residuais (para a defesa técnica)

1. API e Actuator **sem autenticação/autorização** (decisão documentada; exige gateway/IdP em qualquer exposição real).
2. Limite de corpo contornável por `Content-Length` falso/`chunked` (ADR-0020 §6).
3. Sem TLS, CORS e headers de segurança.
4. Swagger/OpenAPI exposto em todos os perfis.
5. Credencial padrão de desenvolvimento (`people`) e Kafka em `PLAINTEXT` no Compose.
6. Scanners com `--ignore-unfixed`; workaround de glibc e imagem sem digest fixo.
7. Efeito real das permissões do agente (`.claude/settings.json`) **não validado** no Claude Code; regras `deny` de Bash não são fronteira de segurança (`docs/agent-kit/data-and-permissions.md`).
8. Sem rate limiting; sem auditoria de acesso; sem rotação de segredos.
9. *(2026-12-11)* Bloqueio de merge pelos checks **configurado, não demonstrado**; `dependency-review` não é obrigatório; sem aprovação humana obrigatória (0 revisões).
10. *(2026-12-11)* `last_error` do Outbox e log do relay guardam mensagens de exceção sem teste de ausência de dado sensível (risco baixo, payload minimizado).

## 4. Limites desta revisão
Revisão estática; não fiz teste de intrusão, análise de bytecode nem verifiquei configuração de produção (inexistente no repositório). Nenhum scanner foi executado por mim nesta rodada: os resultados de Gitleaks/Trivy citados vêm do CI (PR #24, runs listados em [validation-runs §5](validation-runs/README.md)) e **não** foram reinspecionados; localmente `gitleaks`, `trivy-fs` e `trivy-imagem` ficaram `NOTRUN` nas duas execuções do Validation Kit ([validation-runs](validation-runs/README.md)). A frase "segurança completa" **não** é sustentada; o que o repositório sustenta é a lista da §1 com os limites da §3.
