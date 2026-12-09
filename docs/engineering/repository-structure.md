# Estrutura proposta do repositório

> Proposta consolidada v0.2. **Fases 2 e 2b já criaram** (incluindo `Dockerfile`, `Makefile`, `README.md`, `scripts/smoke.sh`, `scripts/verify-clean-start.sh`, perfis `local`/`docker`, seed): `pom.xml` (pai), os 5 módulos com a fatia `Department`, `mvnw`/`.mvn`, `.sdkmanrc`, `.gitignore`, `.editorconfig`, `docker-compose.yml` (só PostgreSQL). Demais itens nascem na fase indicada (F3…F6).

```
itau-people-management-service/
├── AGENTS.md                      # F3 instruções sempre-carregadas (curtas); lido por Claude Code e Copilot
├── CLAUDE.md                      # F3 apenas `@AGENTS.md`
├── AI_USAGE.md                    # F1 esqueleto (fatos reais apenas) → atualizado a cada fase
├── README.md                      # F6 (rascunho cedo, completo no fim)
├── AGENT_EXECUTION.md             # plano mestre do autor (permanece na raiz — decisão D-13)
├── pom.xml                        # F2 parent: BOM Spring Boot 4.2, enforcer, JaCoCo, Spotless
├── mvnw, .mvn/                    # F2 Maven Wrapper
├── .sdkmanrc                      # F2 java=21.x-tem
├── .gitignore, .editorconfig      # F2
├── Dockerfile                     # ✅ F2b multi-stage (JDK 21 → JRE 21, não-root, HEALTHCHECK)
├── .dockerignore                  # ✅ F2b
├── Makefile                       # ✅ F2b atalhos: local, up, down, test, test-fast, smoke, clean
├── docker-compose.yml             # ✅ postgres + kafka (KRaft) + app (healthchecks, depends_on); Kafka desde a 4.5
│
├── domain/                        # módulo Maven — puro Java
│   └── src/{main,test}/java/br/com/itau/people/domain/
│       ├── shared/                #   AggregateRoot, DomainEvent
│       ├── organization/          #   Department, Position, VOs, repositórios (interfaces)
│       └── employee/              #   Employee, VOs, eventos, EmployeeHiringService, EmployeeRepository
├── application/                   # módulo Maven — casos de uso e portas
│   └── .../application/{organization,employee,history,shared}/
├── infrastructure/                # módulo Maven — adaptadores
│   └── src/main/
│       ├── java/.../infrastructure/
│       │   ├── persistence/{organization,employee,history}/   # entidades JPA + mapeadores + repos
│       │   ├── outbox/                                         # OutboxDomainEventPublisher, relay
│       │   ├── messaging/                                      # 4.5: MessagePublisher (porta), KafkaMessagePublisher, InProcessMessagePublisher (só `local`), listeners, EmployeeEventConsumer, config Kafka (pacote único; classes pacote-privadas)
│       │   └── observability/
│       └── resources/db/{migration,seed}/                      # V1…V5 (Flyway; V1 já existe), seeds sintéticos
├── interfaces/                    # módulo Maven — REST
│   └── .../interfaces/rest/{organization,employee,shared}/     # controllers, DTOs, erros (ProblemDetail)
├── app/                           # módulo Maven — composição e testes de ponta a ponta
│   ├── src/main/java/.../PeopleApplication.java, config/
│   ├── src/main/resources/application*.yml                     # default (grupos de perfil), local, docker
│   └── src/test/java/.../{architecture,integration,contract}/  # ArchUnit, ITs Testcontainers, OpenAPI
│
├── .claude/
│   ├── settings.json              # F3 permissões (allow/ask/deny) e hooks mínimos
│   └── skills/<skill>/SKILL.md    # F3–F5 (ver agent-kit-plan.md)
├── .github/
│   ├── workflows/{ci.yml,quality.yml,security.yml}             # F3/F5
│   ├── PULL_REQUEST_TEMPLATE.md   # F3 (skills usadas, evidências, checklist ADR)
│   └── dependabot.yml             # F5
├── .githooks/pre-commit           # F3 (Spotless, gitleaks, ArchUnit rápido); `scripts/install-hooks.sh`
├── scripts/                       # comandos canônicos usados por local e CI
│   ├── smoke.sh                   # ✅ F2b fluxos básicos contra uma API em execução
│   ├── verify-clean-start.sh      # ✅ F2b clone novo: modo local (sem Docker) + compose + testes
│   ├── check-migrations-immutable.sh
│   ├── kit-lint.sh (ou .py)
│   ├── sanitize-session.sh
│   └── smoke-compose.sh
├── kit-evals/                     # F5 golden tasks (prompt + critérios automáticos)
│
└── docs/
    ├── prd.md, spec.md            # F1
    ├── adr/                       # F1 (0001…0015) e novas ADRs
    ├── architecture/              # F6 diagramas (Mermaid/PlantUML) + fluxos
    ├── api/openapi.json           # F4 contrato versionado
    ├── engineering/               # F1 planos (este arquivo, matriz, salvaguardas…) e `spikes/` (evidência de spikes)
    ├── agent-kit/                 # F3 README do kit + um doc por skill (14 itens) + CHANGELOGs
    └── ai-sessions/               # F1 protocolo; sessões sanitizadas a partir da F2
```

## Convenções

- **Nomes de módulo Maven = nomes das camadas do desafio** (`domain`, `application`, `infrastructure`, `interfaces`) + `app` (composição). ArtifactIds: `people-<módulo>`.
- Pacote base `br.com.itau.people`; dentro de cada camada, subpacote por **módulo de negócio** (`organization`, `employee`, `shared`).
- Código e identificadores em **inglês**; documentação em **português**.
- Um caso de uso por classe; um controller por agregado; um adaptador por porta.
- Onde cada coisa vive é regra da skill `architecture-boundaries`, e **imposta** por Maven + ArchUnit (ADR-0003).
