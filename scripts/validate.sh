#!/usr/bin/env bash
set -Eeuo pipefail

# Fase 4.5 — validação local (Kafka, consumidores, idempotência e DLT).
# Não faz git pull, não altera branches, não commita e não derruba volumes.

EXPECTED_BRANCH="${EXPECTED_BRANCH:-feat/phase-4-5-kafka-consumers}"
APP_URL="${APP_URL:-http://localhost:8080}"
LOG_DIR="validation-logs"
STAMP="$(date +%Y%m%d-%H%M%S)"
LOG_FILE="${LOG_DIR}/phase-4-5-${STAMP}.log"
CURRENT_STEP="Inicialização"
COMPOSE_STARTED=0
LOCAL_PID=""

mkdir -p "$LOG_DIR"
touch "$LOG_FILE"

# Registra no terminal e no arquivo de log.
log() {
  printf '\n[%s] %s\n' "$(date '+%H:%M:%S')" "$*" | tee -a "$LOG_FILE"
}

run_step() {
  local description="$1"
  shift
  CURRENT_STEP="$description"
  log "INICIANDO: ${description}"
  "$@" 2>&1 | tee -a "$LOG_FILE"
  log "OK: ${description}"
}

on_error() {
  local exit_code=$?
  trap - ERR
  log "FALHA: Etapa '${CURRENT_STEP}' | código: ${exit_code}"
  if [[ -n "$LOCAL_PID" ]]; then
    log "Encerrando o processo do modo local (PID ${LOCAL_PID})."
    kill "$LOCAL_PID" 2>/dev/null || true
  fi
  if [[ "$COMPOSE_STARTED" -eq 1 ]]; then
    log "Últimos logs do serviço app:"
    docker compose logs --tail=80 app 2>&1 | tee -a "$LOG_FILE" || true
    log "Últimos logs do serviço postgres:"
    docker compose logs --tail=80 postgres 2>&1 | tee -a "$LOG_FILE" || true
    log "Últimos logs do serviço kafka:"
    docker compose logs --tail=80 kafka 2>&1 | tee -a "$LOG_FILE" || true
  fi
  log "Execução interrompida. Log: ${LOG_FILE}"
  log "Os containers/volumes não serão derrubados."
  exit "$exit_code"
}
trap on_error ERR

echo "=== FASE 4.5 — VALIDAÇÃO AUTOMATIZADA ===" | tee -a "$LOG_FILE"

# 1. Contexto Git — somente leitura.
CURRENT_BRANCH="$(git branch --show-current)"
if [[ "$CURRENT_BRANCH" != "$EXPECTED_BRANCH" ]]; then
  log "ERRO: branch atual '${CURRENT_BRANCH}', esperada '${EXPECTED_BRANCH}'."
  exit 2
fi
log "Branch confirmada: ${CURRENT_BRANCH}"
if [[ -n "$(git status --porcelain)" ]]; then
  log "ATENÇÃO: existem alterações locais (não serão descartadas):"
  git status --short | tee -a "$LOG_FILE"
else
  log "Working tree sem alterações locais."
fi

# 2. Pré-requisitos — não depende de SDKMAN.
run_step "Verificar Java 21" bash -c '
  java -version
  java -version 2>&1 | grep -Eq "\"21([. +\"]|$)" || {
    echo "ERRO: Java 21 é obrigatório. Selecione Java 21 e execute novamente."
    exit 1
  }
'
run_step "Verificar Maven Wrapper" ./mvnw -version
run_step "Verificar Docker" docker info

# 2.5. Modo local (H2, sem Docker) — reproduz o cenário exato do defeito relatado (correção
# pós-validação, 2026-12-09): perfil `local`, adaptador em processo, evento -> employee_events.
# Em memória: não há `psql` externo para o H2; a prova de que a linha foi gravada é o teste
# `LocalModeSmokeTest` (roda dentro do passo 3, `make test`). Aqui provamos que o processo sobe,
# o fluxo básico passa, e que o erro original (`BadSqlGrammarException` / `ON CONFLICT (event_id)`)
# não aparece no log de subida.
CURRENT_STEP="Modo local (H2): build, subir e validar ausência do erro original"
log "INICIANDO: ${CURRENT_STEP}"
LOCAL_PORT="${LOCAL_PORT:-18082}"
LOCAL_LOG="${LOG_DIR}/phase-4-5-local-${STAMP}.log"
run_step "Empacotar o JAR (sem testes, para o modo local)" ./mvnw -q -DskipTests package
LOCAL_JAR="$(ls app/target/people-app-*[0-9T].jar 2>/dev/null | head -1)"
java -jar "$LOCAL_JAR" --spring.profiles.active=local --server.port="$LOCAL_PORT" > "$LOCAL_LOG" 2>&1 &
LOCAL_PID=$!
LOCAL_HEALTH_OK=0
for attempt in $(seq 1 60); do
  if curl -fsS "http://localhost:${LOCAL_PORT}/actuator/health" >/dev/null 2>&1; then
    LOCAL_HEALTH_OK=1
    break
  fi
  sleep 2
done
if [[ "$LOCAL_HEALTH_OK" -ne 1 ]]; then
  log "Modo local não ficou saudável em até 120 segundos; últimas linhas do log:"
  tail -40 "$LOCAL_LOG" | tee -a "$LOG_FILE"
  kill "$LOCAL_PID" 2>/dev/null || true
  LOCAL_PID=""
  false
fi
log "OK: modo local saudável (porta ${LOCAL_PORT})."
run_step "Smoke do modo local" scripts/smoke.sh "http://localhost:${LOCAL_PORT}"
kill "$LOCAL_PID" 2>/dev/null || true
wait "$LOCAL_PID" 2>/dev/null || true
LOCAL_PID=""
if grep -q -E "BadSqlGrammarException|ON CONFLICT \(event_id\)|Syntax error in SQL statement" "$LOCAL_LOG"; then
  log "FALHA: o log do modo local contém o erro original (H2 x ON CONFLICT com alvo de colunas)."
  tail -60 "$LOCAL_LOG" | tee -a "$LOG_FILE"
  false
fi
log "OK: nenhum sinal do erro original (BadSqlGrammarException/ON CONFLICT com alvo) no log do modo local."
cat "$LOCAL_LOG" >> "$LOG_FILE"

# 3. Migrações e suíte completa.
run_step "Verificar imutabilidade das migrations" make check-migrations
run_step "Executar validação Maven completa (verify)" make test

# 4. Subir ambiente e aguardar health.
CURRENT_STEP="Subir ambiente Docker"
log "INICIANDO: ${CURRENT_STEP}"
docker compose up -d --build --wait 2>&1 | tee -a "$LOG_FILE"
COMPOSE_STARTED=1
log "OK: Ambiente Docker iniciado."

CURRENT_STEP="Aguardar health da aplicação"
log "INICIANDO: ${CURRENT_STEP}"
HEALTH_OK=0
for attempt in $(seq 1 90); do
  if curl -fsS "${APP_URL}/actuator/health" 2>&1 | tee -a "$LOG_FILE"; then
    HEALTH_OK=1
    break
  fi
  sleep 2
done
if [[ "$HEALTH_OK" -ne 1 ]]; then
  echo "Aplicação não ficou saudável em até 180 segundos." | tee -a "$LOG_FILE"
  false
fi
log "OK: Aplicação saudável."

# 5. Smoke test.
run_step "Executar smoke test" make smoke

# 6. Evidências úteis.
CURRENT_STEP="Coletar evidências do Outbox, do histórico e do Kafka"
log "INICIANDO: ${CURRENT_STEP}"
docker compose exec -T postgres sh -lc '
  psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "
    SELECT status, count(*) AS linhas, max(attempts) AS max_tentativas
    FROM outbox_events GROUP BY status ORDER BY status;
  " -c "
    SELECT event_type, count(*) AS linhas, count(DISTINCT event_id) AS event_ids_distintos
    FROM employee_events GROUP BY event_type ORDER BY event_type;
  "
' 2>&1 | tee -a "$LOG_FILE"
docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --list 2>&1 | tee -a "$LOG_FILE"
docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --describe --topic people.employee-events.v1 2>&1 | tee -a "$LOG_FILE"
docker compose exec -T kafka /opt/kafka/bin/kafka-get-offsets.sh --bootstrap-server kafka:29092 --topic people.employee-events.v1.dlt 2>&1 | tee -a "$LOG_FILE" || true
docker compose logs --since=10m app 2>&1 | tee -a "$LOG_FILE"
docker compose logs --since=10m postgres 2>&1 | tee -a "$LOG_FILE"
docker compose logs --since=10m kafka 2>&1 | tee -a "$LOG_FILE"
log "OK: Evidências coletadas."

log "VALIDAÇÃO CONCLUÍDA. Log completo: ${LOG_FILE}"
log "Containers e volumes foram preservados."
trap - ERR
