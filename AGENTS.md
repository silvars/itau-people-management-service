# AGENTS.md

Instruções sempre carregadas para qualquer agente (Claude Code, GitHub Copilot, outros). Curto de propósito: procedimentos longos ficam nos docs apontados. **Em caso de conflito, valem as ADRs e o código.**

## Projeto
Serviço de gestão de pessoas (Java 21, Spring Boot 4.2, Maven multi-módulo, hexagonal/DDD). Módulos de negócio: `organization` (departamentos e cargos) e `employee` (colaboradores), com eventos de domínio via Transactional Outbox → Kafka. Visão: [README](README.md), [spec](docs/spec.md), [ADRs](docs/adr/README.md).

## Mapa de módulos (pacote base `br.com.itau.people.<camada>.<módulo>`)
| Módulo | Contém | Pode depender de |
|---|---|---|
| `domain` | Java puro: agregados, VOs, regras (lançam exceção) | nada |
| `application` | casos de uso (`..usecase..`), portas, tradução de erros; **sem Spring** | `domain` |
| `infrastructure` | JPA, Flyway, transação (ADR-0015) | `application`, `domain` |
| `interfaces` | REST, Problem Details; **não importa `domain`** (ADR-0017) | `application` |
| `app` | composição (`config`), ITs, **testes ArchUnit** | todos |

Direção das dependências e convenções são **impostas** por Maven (enforcer) e ArchUnit (`app/src/test/.../architecture`). Não contorne um teste vermelho: corrija o código ou proponha ADR.

## Comandos
```bash
make test-fast     # unitários de domain + application, sem Docker (não roda os gates)
make test          # = ./mvnw verify: testes + ITs (Docker) + Spotless + gates de cobertura G1–G3
make format        # aplica Spotless (google-java-format)
./mvnw -pl app -am test    # testes + ArchUnit do app (-am é obrigatório: evita jars velhos do ~/.m2)
make local | make up | make smoke | make down   # execução (H2 local; Compose = API + PostgreSQL)
```
Detalhes e critérios: [quality-gates](docs/engineering/quality-gates.md), [development-environment](docs/engineering/development-environment.md).

## Ambiente
- **Java 21 obrigatório** (enforcer). O padrão da máquina pode ser 17. Em shell novo: `JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem" ./mvnw …` e confira com `./mvnw -v`.
- ITs usam Testcontainers (Docker ligado). Scripts devem rodar no bash 3.2 do macOS.

## Regras absolutas
1. **Dados**: só sintéticos (domínio `example.test`). Nunca dados reais, PII, segredos, `.env`, dumps ([ADR-0013](docs/adr/0013-data-handling-and-agent-permissions.md), [permissões](docs/agent-kit/data-and-permissions.md)).
2. **Git/GitHub**: `commit`, `push`, `tag` e criação de PR **só sob instrução explícita do autor para aquela operação**; aprovar um plano não autoriza. **O agente não executa `merge`, nem de PR nem local (negado em `.claude/settings.json`): só o autor.** Nunca force push nem `git add -f`. A proteção da `main` é do autor (UI).
3. **Afirmar exige evidência**: "não usado", "passa", "funciona" só após busca de referências ou execução real, com comando e saída. Afirmação sobre biblioteca ou banco exige teste executável. Versões só entram em arquivos depois de verificadas na fonte.
4. **Não enfraqueça gates**: não baixe limites de cobertura, não use `-DskipTests` como evidência, não suprima regra ArchUnit/Spotless sem exceção justificada + revisão humana. Se a cobertura cair, corrija os testes.
5. **Erro real vira teste/regra automática antes de virar texto** (ADR-0012).
6. **Registre a ferramenta realmente usada** em cada sessão; não declare validação em ferramenta sem evidência de execução.
7. ADR-0019 está `Aceita`; ADRs 0001–0018 e 0020 estão `Proposta`. Cite-as conforme o status; o agente não promove ADR, só o autor concede o aceite formal.

## Lições já corrigidas (não repetir; evidências em [clean-code-lessons](docs/engineering/clean-code-lessons.md))
- **Migrations aplicadas são imutáveis** (V1…): nova `V<n+1>` para corrigir; o aviso Sonar `plsql` na V1 é falso positivo (L4). Checagem: `scripts/check-migrations-immutable.sh`.
- **Erros por camada** (L5): domínio lança, aplicação traduz (`ConflictException` + `ErrorCode`), interface mapeia para `ProblemCode`; inesperado → 500 genérico.
- **Shell** (L1–L2): `[[ ]]`, parâmetros em variáveis `local`, sem aspas duplas aninhadas em `$( )`; testar com `/bin/bash`.
- **Sem senha literal** em compose/config/workflows: `${VAR:-padrão-sintético}` (L3).
- **Sem código especulativo** (L7); busque referências antes de apagar ou afirmar (L6).
- **Verifique o log de subida**, não só os testes (L8). Antes de pedir merge: `gh pr checks <n>` e o gate do Sonar (L9).
