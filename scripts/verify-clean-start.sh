#!/usr/bin/env bash
# Valida o "clean start": clona o repositório, constrói e executa os DOIS modos documentados no README.
#   scripts/verify-clean-start.sh <url-ou-caminho-git> [--fresh-m2] [--with-tests] [--skip-local] [--skip-compose]
#
#   --fresh-m2     usa um repositório Maven local vazio (simula máquina sem cache)
#   --with-tests   roda também `./mvnw verify` (exige Docker, Testcontainers)
# Modo local roda com DOCKER_HOST inválido, provando que NÃO depende de Docker.
# Usa portas altas (LOCAL_PORT=18090, APP_PORT=18091, POSTGRES_PORT=15433, KAFKA_PORT=19092) para não colidir com o seu ambiente.
# Isolamento do Compose (sem flag nova, interno): cada execução usa um nome de projeto único
# (PID + timestamp), confere antes de subir que não há contêiner/volume com esse nome (nunca deveria
# haver; aborta em vez de reaproveitar algo de outra execução) e, ao final, remove só os contêineres
# e volumes NOMEADOS desse projeto — nunca `docker compose down -v` genérico nem `docker system prune`,
# para não apagar volumes preexistentes ou compartilhados do desenvolvedor.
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
# Nome de projeto único por execução (L23/isolamento): evita colidir com um Compose de outra
# execução concorrente ou remanescente, e garante que a limpeza no fim só afete o que esta
# execução criou.
COMPOSE_PROJECT_NAME="people-verify-$$-$(date +%s)"
export APP_PORT=18091 POSTGRES_PORT=15433 KAFKA_PORT=19092 COMPOSE_PROJECT_NAME
WORK="$(mktemp -d)"
CLONE="$WORK/clone"
APP_PID=""
results=""
failed=0
COMPOSE_UP_DONE=0

compose_project_resources_exist() { # 0 = já existe contêiner ou volume com este nome de projeto
  local filter="label=com.docker.compose.project=$COMPOSE_PROJECT_NAME"
  local containers
  local volumes
  containers=$(docker ps -aq --filter "$filter" 2>/dev/null)
  volumes=$(docker volume ls -q --filter "$filter" 2>/dev/null)
  [[ -n "$containers" || -n "$volumes" ]]
}

teardown_compose() { # remove só contêineres/volumes deste projeto; sem -v genérico, sem prune
  docker compose down --remove-orphans >/dev/null 2>&1 || true
  local filter="label=com.docker.compose.project=$COMPOSE_PROJECT_NAME"
  local vol
  for vol in $(docker volume ls -q --filter "$filter" 2>/dev/null); do
    docker volume rm "$vol" >/dev/null 2>&1 || true
  done
}

cleanup() {
  if [[ -n "$APP_PID" ]]; then kill "$APP_PID" 2>/dev/null || true; fi
  if [[ "$COMPOSE_UP_DONE" -eq 1 && -d "$CLONE" ]]; then (cd "$CLONE" && teardown_compose) || true; fi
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
    scripts/smoke.sh "http://localhost:$LOCAL_PORT" --mode=local; record "local: sobe e smoke" $?
    grep -q "PERFIL LOCAL" "$WORK/local.log"; record "local: aviso 'não prova Outbox/Kafka' no log" $?
  else
    echo "API local não ficou saudável; últimas linhas do log:"; tail -20 "$WORK/local.log"; record "local: sobe e smoke" 1
  fi
  kill "$APP_PID" 2>/dev/null || true; wait "$APP_PID" 2>/dev/null || true; APP_PID=""
fi

if [[ "$DO_COMPOSE" -eq 1 ]]; then
  echo "== MODO COMPLETO (docker compose: API + PostgreSQL + Kafka; projeto $COMPOSE_PROJECT_NAME)"
  if compose_project_resources_exist; then
    echo "já existem recursos Docker com o identificador $COMPOSE_PROJECT_NAME (não deveria); abortando o modo Compose para não reutilizar nem limpar algo que esta execução não criou"
    record "compose: projeto isolado (sem colisão prévia)" 1
  else
    docker compose up -d --build --wait; up_status=$?
    # `up -d` pode criar contêineres mesmo retornando != 0 (--wait expira num healthcheck); a
    # limpeza abaixo roda sempre que a tentativa aconteceu, nunca só no caminho feliz.
    COMPOSE_UP_DONE=1
    record "compose: up --wait (healthchecks)" "$up_status"
    smoke_status=0
    if [[ "$up_status" -eq 0 ]]; then
      scripts/smoke.sh "http://localhost:$APP_PORT" --mode=compose; smoke_status=$?
      record "compose: smoke" "$smoke_status"
    else
      record "compose: smoke" 1
    fi
    if [[ "$up_status" -ne 0 || "$smoke_status" -ne 0 ]]; then
      echo "== Logs dos containers (diagnóstico; up ou smoke falhou) =="
      docker compose logs --since=30m 2>&1 | tail -200
    fi
    teardown_compose; record "compose: limpeza isolada (sem -v genérico, sem prune)" $?
    COMPOSE_UP_DONE=0
    project_filter="label=com.docker.compose.project=$COMPOSE_PROJECT_NAME"
    left="$(docker ps -a --filter "$project_filter" -q | wc -l | tr -d ' ')"
    [[ "$left" == "0" ]]; record "compose: nenhum contêiner remanescente" $?
  fi
fi

if [[ "$WITH_TESTS" -eq 1 ]]; then
  echo "== Build completo com testes (Testcontainers)"
  ./mvnw -B verify; record "mvnw verify (make test)" $?
fi

echo; echo "== RESUMO (clone: $SRC)"; printf "%b\n" "$results"
if [[ "$failed" -eq 0 ]]; then echo "CLEAN START OK"; else echo "CLEAN START FALHOU"; exit 1; fi
