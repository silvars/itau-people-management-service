# syntax=docker/dockerfile:1
# Build multi-stage: JDK 21 compila (sem testes; eles rodam no CI e com `make test`), JRE 21 executa.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q -DskipTests package \
 && java -Djarmode=tools -jar app/target/people-app-*[0-9T].jar extract --destination /extracted

FROM eclipse-temurin:21-jre
# Workaround TEMPORÁRIO (CVE-2026-136270, glibc): nenhuma tag/digest oficial do eclipse-temurin:21-jre
# publicado depois do aviso traz o pacote corrigido ainda (build Linux mais recente confirmada em
# 2026-12-02, antes do scan Trivy de 2026-12-10 que achou o CVE). Atualiza só os 4 pacotes afetados
# via os repositórios apt do Ubuntu (que já têm o patch, independente do rebuild da própria imagem);
# sem upgrade geral do sistema, sem fixar versão antiga (pega a versão corrigida disponível no
# momento do build). Remover este passo assim que a Eclipse Temurin publicar uma imagem-base com a
# correção já incorporada, voltando a depender só da imagem oficial.
RUN apt-get update \
 && apt-get install --only-upgrade --no-install-recommends -y libc-bin libc-gconv-modules-extra libc6 locales \
 && rm -rf /var/lib/apt/lists/*
RUN useradd --system --uid 10001 --no-create-home people
WORKDIR /app
# Camadas: dependências (mudam pouco) separadas da aplicação (muda sempre)
COPY --from=build /extracted/lib/ lib/
COPY --from=build /extracted/people-app-*.jar app.jar
USER people
EXPOSE 8080
# Liveness: indisponibilidade de banco ou Kafka não pode marcar o contêiner como não saudável (ADR-0019).
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=5 \
  CMD curl -fsS http://localhost:8080/actuator/health/liveness || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
