# ADR-0004 — Java 21 e Spring Boot 4.2

- Status: Proposta (validada por spike em 2026-12-08)
- Data: 2026-12-08
- Requisitos: RNF-01
- Evidência: [spike Boot 4.2](../engineering/spikes/boot-4.2-spike.md)

## Contexto
AGENT_EXECUTION §3 fixa Java 21 e "Spring Boot" sem versão. Verificação em 2026-12-08 no start.spring.io: **3.5 não é mais oferecido**; disponíveis 4.0.x, 4.1.x e **4.2.0 (padrão)**. O ajuste D-10 exigiu um spike curto com Java 21 + Boot 4.2.0 antes de fixar a versão.

## Decisão
- **Java 21 (LTS)**, fixado por `.sdkmanrc` e `maven-enforcer` (`[21,22)`). Temurin 21.0.13.1 já instalado via SDKMAN (padrão da máquina segue 17).
- **Spring Boot 4.2.0** como parent, **confirmado pelo spike**. BOM 4.2.0: Spring Framework 7.1.0, Hibernate 7.4.15, Flyway 12.11.0, Spring Kafka 4.2.0 / Kafka 4.4.0, Testcontainers 2.0.5, Jackson 3.1.8, JUnit 6.1.3, H2 2.5.
- Versões fora do BOM, **validadas no spike** e a fixar no `pom.xml` do projeto: springdoc 3.2.1, ArchUnit 1.5.1, JaCoCo 0.8.16, PIT 1.30.2 + `pitest-junit5-plugin` 1.2.3, Spotless 3.12.0, maven-enforcer 3.7.0.
- Maven Wrapper (`./mvnw`) versionado.
- Usa o **versionamento de API nativo** (ADR-0009) e o logging estruturado nativo (ADR-0014).

## Alternativas consideradas
- Boot 4.1.3: mais antigo; **permanece como retorno reversível** (troca de versão do parent) apenas se surgir regressão no projeto real.
- Java 25: AGENT_EXECUTION fixa 21.
- Gradle: fora do baseline.

## Consequências
- (+) Plataforma suportada; recursos nativos (versionamento, logs estruturados, `JdbcClient`) reduzem código custom.
- (−) Starters modulares, Jackson 3 (`tools.jackson`), pacotes de teste novos, Testcontainers 2.x — menos exemplos públicos; mitigado pelo spike e por este registro.
- Skills **não fixam versões** em texto: apontam para o `pom.xml` (fonte única).

## Proteção e skills
Enforcer (Java e convergência); Dependabot; skill `testing-and-verification` (comando canônico de build).

