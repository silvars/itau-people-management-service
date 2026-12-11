# Ambiente de desenvolvimento (Java 21)

> O projeto **exige Java 21**. O Java padrão da sua máquina pode ser outro (nesta máquina é o 17) e isso é detectado e bloqueado pelo build, não por convenção.

## 1. Como o build garante o Java 21

| Mecanismo | Onde | O que faz |
|---|---|---|
| `maven.compiler.release=21` (via `java.version=21`) | `pom.xml` | O bytecode e a API usados são os do Java 21. |
| **`maven-enforcer` `requireJavaVersion [21,22)`** | `pom.xml`, fase `validate` | Falha **antes de compilar** se o JDK que roda o Maven não for 21.x. Só aceita 21 (nem 22+, para evitar divergência silenciosa com o CI). |
| `requireMavenVersion [3.9.0,)` e `dependencyConvergence` | `pom.xml` | Maven mínimo e versões de dependências convergentes. |
| `.sdkmanrc` | raiz | Fixa `java=21.0.13.1+2-tem` e `maven=3.9.9` para o `sdk env`. |
| Maven Wrapper (`./mvnw`) | raiz, `.mvn/wrapper` | Usa Maven 3.9.9 sem exigir instalação; o **JDK** continua sendo o do seu `JAVA_HOME`. |

Verificado em 2026-12-08: com JDK 17 o build falha na fase `validate` com
`Este projeto exige Java 21 (LTS). Use sdk env ...` e com JDK 21 passa.

## 2. Selecionar o Java 21 (escolha uma)

O Java padrão não muda; você só seleciona o 21 onde for trabalhar neste projeto.

**A. `sdk env` (recomendado).** Na raiz do repositório:

```bash
sdk env install   # só na 1ª vez, se o 21.0.13.1+2-tem não estiver instalado
sdk env           # ativa java 21 e maven 3.9.9 NESTE terminal
./mvnw -v         # confirme: "Java version: 21.0.13.1"
```

> Não use `sdk env | …` (pipe): o comando roda em *subshell* e **as variáveis não chegam ao seu terminal** — o `java` pode até parecer certo pelo `PATH`, mas o `JAVA_HOME` usado pelo Maven continua apontando para o padrão. Verifique sempre com `./mvnw -v`.
> Opcional: `sdkman_auto_env=true` em `~/.sdkman/etc/config` ativa o `sdk env` ao entrar na pasta.

**B. `sdk use`** (somente esta sessão de terminal):

```bash
sdk use java 21.0.13.1+2-tem
```

**C. Variável de ambiente pontual** (útil em scripts e agentes, que iniciam um shell novo a cada comando):

```bash
JAVA_HOME="$HOME/.sdkman/candidates/java/21.0.13.1+2-tem" ./mvnw verify
```

**D. IDE.** Configure o *Project SDK* e o *Maven runner JRE* para o JDK 21 (IntelliJ: Project Structure e Maven → Runner; VS Code: `java.configuration.runtimes`).

Se esquecer, o build avisa e para:

```
[ERROR] Rule 0: ...RequireJavaVersion failed with message:
[ERROR] Este projeto exige Java 21 (LTS). Use `sdk env` ...
```

## 3. Pré-requisitos e comandos

| Pré-requisito | Para quê |
|---|---|
| JDK 21 (acima) | Compilar e executar |
| Docker em execução (`docker info` responde) | Testes de integração (PostgreSQL via Testcontainers) e `docker compose` |

```bash
./mvnw verify                       # tudo: unitários + integração (exige Docker) + Spotless + JaCoCo (gates G1–G3)
./mvnw spotless:apply               # aplica a formatação (google-java-format); `spotless:check` só verifica
./mvnw -pl domain,application test  # rápido, sem Docker (unitários do núcleo)
./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false   # relatório PIT do domínio; falha abaixo de mutationThreshold=90 (bloqueante no job `mutation` do CI)
```

Relatórios: `*/target/site/jacoco/index.html` (por módulo, unitários) e `app/target/site/jacoco-aggregate/index.html` (agregado unit + integração); PIT em `domain/target/pit-reports/index.html` e `domain/target/pit-reports/mutations.xml` (use `clean test-compile` antes e `-DtimestampedReports=false`, senão o PIT analisa classes antigas e cria uma subpasta com timestamp a cada execução).

### Validation Kit (`scripts/validate.sh`)

Um único comando roda as validações locais acima (build, PIT, segurança local e, no modo completo, Docker Compose/smoke/Kafka) e empacota a evidência:

```bash
scripts/validate.sh --quick   # sem Docker — build rápido, PIT, gitleaks/Trivy/ShellCheck (se instalados)
scripts/validate.sh --full    # padrão (sem flag, equivale a --full) — tudo do --quick + ./mvnw verify (ArchUnit, ITs, JaCoCo G1–G3) + Compose/smoke/Kafka + Trivy de imagem
scripts/validate.sh --help    # detalha cada etapa e a diferença exata entre os modos
```

Evidências em `validation-logs/<timestamp>-<modo>/` (não versionado) e no ZIP `validation-logs/<timestamp>-<modo>.zip`, sempre gerado — mesmo se uma etapa obrigatória falhar. O caminho do ZIP e um índice da execução (etapa, status, obrigatória, log) são impressos ao final. Ferramentas ausentes no ambiente (gitleaks, Trivy, ShellCheck) aparecem como `NOT RUN`, nunca como sucesso; Dependency Review nunca roda localmente (só no GitHub Actions). Não derruba o Compose nem os volumes ao final.

### Executar a aplicação (Fase 2: PostgreSQL do compose)

```bash
docker compose up -d postgres                         # só o PostgreSQL 17 em localhost:5432 (valores sintéticos de dev)
./mvnw -DskipTests package
java -jar app/target/people-app-0.1.0-SNAPSHOT.jar    # porta 8080, perfil padrão (PostgreSQL, sem seed)
curl -s -X POST localhost:8080/departments -H 'Content-Type: application/json' \
     -d '{"name":"Recursos Humanos","costCenterCode":"rh01"}'
docker compose down -v                                # remove contêiner e volume
```

A configuração vem de variáveis (`DB_URL`, `DB_USER`, `DB_PASSWORD`); os padrões em `app/src/main/resources/application.yml` casam com o compose. **Nunca** coloque credenciais reais no repositório (ADR-0013).

> Os dois modos de execução (local com H2 e Docker Compose completo), os atalhos `make` e a validação de clone novo estão no [README](../../README.md) e na [ADR-0016](../adr/0016-execution-modes-local-and-compose.md). O Compose inclui o Kafka desde a fatia 4.5 (implementado, ainda não validado por execução); fluxo de eventos em [event-flow](../architecture/event-flow.md).

## 4. Armadilhas conhecidas

- **`mvn install` grava no `~/.m2`** artefatos `br.com.itau.people:*`. Use `verify`; `install` não é necessário neste projeto.
- Executores que abrem um shell novo por comando (agentes, CI) **não herdam** o `sdk env`: use a opção C ou configure o `JAVA_HOME` no passo.
- Sem Docker ligado, `./mvnw verify` falha nos ITs (Testcontainers) — use `-pl domain,application test` para o ciclo rápido.
- CI usa `actions/setup-java` com Temurin 21 e os **mesmos** comandos ([quality-gates](quality-gates.md)).
