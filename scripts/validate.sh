#!/usr/bin/env bash
set -Eeuo pipefail

# Fase 4.4 — validação local.
# Não faz git pull, não altera branches, não commita e não derruba volumes.

EXPECTED_BRANCH="feat/phase-4-4-transactional-outbox"
APP_URL="${APP_URL:-http://localhost:8080}"
LOG_DIR="validation-logs"
STAMP="$(date +%Y%m%d-%H%M%S)"
LOG_FILE="${LOG_DIR}/phase-4-4-${STAMP}.log"
CURRENT_STEP="Inicialização"
COMPOSE_STARTED=0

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
  if [[ "$COMPOSE_STARTED" -eq 1 ]]; then
    log "Últimos logs do serviço app:"
    docker compose logs --tail=80 app 2>&1 | tee -a "$LOG_FILE" || true
    log "Últimos logs do serviço postgres:"
    docker compose logs --tail=80 postgres 2>&1 | tee -a "$LOG_FILE" || true
  fi
  log "Execução interrompida. Log: ${LOG_FILE}"
  log "Os containers/volumes não serão derrubados."
  exit "$exit_code"
}
trap on_error ERR

echo "=== FASE 4.4 — VALIDAÇÃO AUTOMATIZADA ===" | tee -a "$LOG_FILE"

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
CURRENT_STEP="Coletar evidências do Outbox"
log "INICIANDO: ${CURRENT_STEP}"
docker compose exec -T postgres sh -lc '
  psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "
    SELECT table_schema, table_name
    FROM information_schema.tables
    WHERE table_schema = '\''public'\''
      AND table_name ILIKE '\''%outbox%'\''
    ORDER BY table_name;
  "
' 2>&1 | tee -a "$LOG_FILE"
docker compose logs --since=10m app 2>&1 | tee -a "$LOG_FILE"
docker compose logs --since=10m postgres 2>&1 | tee -a "$LOG_FILE"
log "OK: Evidências coletadas."

log "VALIDAÇÃO CONCLUÍDA. Log completo: ${LOG_FILE}"
log "Containers e volumes foram preservados."
trap - ERR
