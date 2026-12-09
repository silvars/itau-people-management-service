#!/usr/bin/env bash
# Valida o "clean start": clona o repositório, constrói e executa os DOIS modos documentados no README.
#   scripts/verify-clean-start.sh <url-ou-caminho-git> [--fresh-m2] [--with-tests] [--skip-local] [--skip-compose]
#
#   --fresh-m2     usa um repositório Maven local vazio (simula máquina sem cache)
#   --with-tests   roda também `./mvnw verify` (exige Docker, Testcontainers)
# Modo local roda com DOCKER_HOST inválido, provando que NÃO depende de Docker.
# Usa portas altas (LOCAL_PORT=18090, APP_PORT=18091, POSTGRES_PORT=15433, KAFKA_PORT=19092) para não colidir com o seu ambiente.
# Requer JDK 21 ativo (veja docs/engineering/development-environment.md). Portável para bash 3.2.
set -uo pipefail

SRC="${1:-}"; shift || true
FRESH_M2=0; WITH_TESTS=0; DO_LOCAL=1; DO_COMPOSE=1
for arg in "$@"; do
  case "$arg" in
    --fresh-m2) FRESH_M2=1 ;;
    --with-tests) WITH_TESTS=1 ;;
    --skip-local) DO_LOCAL=0 ;;
    --skip-compose) DO_COMPOSE=0 ;;
    *) echo "argumento desconhecido: $arg"; exit 2 ;;
  esac
done
[[ -n "$SRC" ]] || { echo "uso: $0 <url-ou-caminho-git> [opções]"; exit 2; }

LOCAL_PORT=18090
export APP_PORT=18091 POSTGRES_PORT=15433 KAFKA_PORT=19092 COMPOSE_PROJECT_NAME=people-verify
WORK="$(mktemp -d)"
CLONE="$WORK/clone"
APP_PID=""
results=""
failed=0

cleanup() {
  if [[ -n "$APP_PID" ]]; then kill "$APP_PID" 2>/dev/null || true; fi
  if [[ -d "$CLONE" ]]; then (cd "$CLONE" && docker compose down -v >/dev/null 2>&1) || true; fi
  rm -rf "$WORK"
}
trap cleanup EXIT

record() { # nome, status(0=ok)
  local name="$1"
  local status="$2"
  if [[ "$status" -eq 0 ]]; then results="$results\n  OK    $name"; else results="$results\n  FALHA $name"; failed=1; fi
}
wait_health() { # url, segundos
  local url="$1"
  local seconds="$2"
  local i=0
  while [[ "$i" -lt "$seconds" ]]; do
    if curl -fs "$url/actuator/health" >/dev/null 2>&1; then return 0; fi
    sleep 1; i=$((i + 1))
  done
  return 1
}

echo "== Clonando $SRC"
git clone --quiet "$SRC" "$CLONE" || { echo "clone falhou"; exit 1; }
cd "$CLONE" || exit 1
if [[ "$FRESH_M2" -eq 1 ]]; then
  export MAVEN_ARGS="-Dmaven.repo.local=$WORK/m2"
  echo "== Maven local vazio: $WORK/m2"
fi

echo "== Java / Maven (precisa ser 21)"
./mvnw -v | grep -E "Apache Maven|Java version" ; record "mvnw -v" "${PIPESTATUS[0]}"

echo "== Testes rápidos (sem Docker): domain + application"
./mvnw -B -q -pl domain,application test; record "testes unitários (make test-fast)" $?

if [[ "$DO_LOCAL" -eq 1 ]]; then
  echo "== MODO LOCAL (H2, sem Docker; DOCKER_HOST inválido de propósito)"
  ( export DOCKER_HOST=unix:///nonexistent/docker.sock
    ./mvnw -B -q -DskipTests package ) ; record "local: build" $?
  JAR="$(ls app/target/people-app-*[0-9T].jar 2>/dev/null | head -1)"
  DOCKER_HOST=unix:///nonexistent/docker.sock java -jar "$JAR" --spring.profiles.active=local --server.port="$LOCAL_PORT" > "$WORK/local.log" 2>&1 &
  APP_PID=$!
  if wait_health "http://localhost:$LOCAL_PORT" 120; then
    scripts/smoke.sh "http://localhost:$LOCAL_PORT"; record "local: sobe e smoke" $?
    grep -q "PERFIL LOCAL" "$WORK/local.log"; record "local: aviso 'não prova Outbox/Kafka' no log" $?
  else
    echo "API local não ficou saudável; últimas linhas do log:"; tail -20 "$WORK/local.log"; record "local: sobe e smoke" 1
  fi
  kill "$APP_PID" 2>/dev/null || true; wait "$APP_PID" 2>/dev/null || true; APP_PID=""
fi

if [[ "$DO_COMPOSE" -eq 1 ]]; then
  echo "== MODO COMPLETO (docker compose: API + PostgreSQL + Kafka)"
  docker compose up -d --build --wait; record "compose: up --wait (healthchecks)" $?
  scripts/smoke.sh "http://localhost:$APP_PORT"; record "compose: smoke" $?
  docker compose down -v >/dev/null 2>&1; record "compose: down -v (limpeza)" $?
  left="$(docker ps -a --filter "label=com.docker.compose.project=$COMPOSE_PROJECT_NAME" -q | wc -l | tr -d ' ')"
  [[ "$left" == "0" ]]; record "compose: nenhum contêiner remanescente" $?
fi

if [[ "$WITH_TESTS" -eq 1 ]]; then
  echo "== Build completo com testes (Testcontainers)"
  ./mvnw -B verify; record "mvnw verify (make test)" $?
fi

echo; echo "== RESUMO (clone: $SRC)"; printf "%b\n" "$results"
if [[ "$failed" -eq 0 ]]; then echo "CLEAN START OK"; else echo "CLEAN START FALHOU"; exit 1; fi
