#!/usr/bin/env bash
# Fluxos básicos contra uma API em execução.
# Uso: scripts/smoke.sh [BASE_URL] [--mode=compose|local]  (BASE_URL padrão http://localhost:8080)
# Pré-requisito: perfil `local` ou `docker` (usa o seed sintético "Recursos Humanos").
# --mode força a verificação de eventos (Outbox/Kafka/employee_events) a tratar o alvo como modo
# Compose (--mode=compose) ou a pulá-la (--mode=local), em vez de adivinhar pela existência de
# QUALQUER contêiner `kafka` no diretório atual (L23, clean-code-lessons.md): sem a flag, mantém o
# autodetect anterior, para não quebrar chamadas manuais existentes (`make smoke`).
# Portável para bash 3.2 (macOS): sem aspas aninhadas dentro de $( ).
set -euo pipefail
BASE="http://localhost:8080"
MODE=""
for arg in "$@"; do
  case "$arg" in
    --mode=*) MODE="${arg#--mode=}" ;;
    --mode) echo "uso: $0 [BASE_URL] [--mode=compose|local]" >&2; exit 2 ;;
    -*) echo "argumento desconhecido: $arg" >&2; exit 2 ;;
    *) BASE="$arg" ;;
  esac
done
case "$MODE" in
  ""|compose|local) ;;
  *) echo "modo inválido: $MODE (use compose ou local)" >&2; exit 2 ;;
esac
fail=0

check() { # descrição, esperado, obtido
  local description="$1"
  local expected="$2"
  local actual="$3"
  if [[ "$actual" == "$expected" ]]; then echo "  ok   $description ($actual)"; else echo "  FAIL $description: esperado $expected, obtido $actual"; fail=1; fi
}
get_status() { curl -s -o /dev/null -w '%{http_code}' "$@"; }
post_department() { # corpo JSON [cabeçalhos extras...]
  local body="$1"; shift
  curl -s -o /dev/null -w '%{http_code}' -X POST "$BASE/departments" -H 'Content-Type: application/json' "$@" -d "$body"
}

stamp="$(date +%s)"
new_name="Depto Smoke ${stamp}"
new_code="SMK${stamp: -5}"
body_new="{\"name\":\"${new_name}\",\"costCenterCode\":\"${new_code}\"}"
body_dup="{\"name\":\"${new_name}\",\"costCenterCode\":\"SMKDUP1\"}"
body_seed='{"name":"Recursos Humanos","costCenterCode":"SMK999"}'
body_invalid='{"name":"","costCenterCode":"x"}'

echo "Smoke em $BASE"
s=$(get_status "$BASE/actuator/health");        check "health UP" 200 "$s"
s=$(get_status "$BASE/actuator/health/liveness");  check "liveness UP" 200 "$s"
s=$(get_status "$BASE/actuator/health/readiness"); check "readiness UP" 200 "$s"
corr=$(curl -s -o /dev/null -D - "$BASE/employees?size=1" -H 'X-Correlation-ID: smoke-corr-1' | tr -d '\r' | grep -i '^x-correlation-id:' | cut -d' ' -f2 || true)
check "X-Correlation-ID devolvido na resposta" smoke-corr-1 "$corr"
s=$(get_status -L "$BASE/swagger-ui.html");     check "Swagger UI acessível" 200 "$s"
s=$(get_status "$BASE/v3/api-docs");            check "OpenAPI JSON acessível" 200 "$s"
s=$(post_department "$body_seed");              check "seed carregado (nome já existe)" 409 "$s"
s=$(post_department "$body_new");               check "criar departamento" 201 "$s"
s=$(post_department "$body_dup");               check "nome duplicado" 409 "$s"
s=$(post_department "$body_invalid");           check "campos inválidos" 400 "$s"
s=$(post_department '{}' -H 'API-Version: 2');  check "versão de API não suportada" 400 "$s"
s=$(post_department '{}' -H 'API-Version: v1'); check "versão de API em formato inválido" 400 "$s"

# --- Fluxo de eventos (EXE-11): colaborador -> Outbox -> Kafka -> consumidor -> employee_events ---
tmp_body=$(mktemp)
trap 'rm -f "$tmp_body"' EXIT
last_status=""
last_body=""
send_json() { # método, caminho, corpo (opcional) -> define last_status e last_body
  local method="$1"
  local path="$2"
  local body="${3:-}"
  if [[ -n "$body" ]]; then
    last_status=$(curl -s -o "$tmp_body" -w '%{http_code}' -X "$method" "$BASE$path" -H 'Content-Type: application/json' -d "$body")
  else
    last_status=$(curl -s -o "$tmp_body" -w '%{http_code}' -X "$method" "$BASE$path")
  fi
  last_body=$(cat "$tmp_body")
}
json_field() { # JSON, campo -> valor de "campo":"valor" (sem jq; resposta plana)
  local json="$1"
  local field="$2"
  printf '%s' "$json" | grep -o "\"${field}\":\"[^\"]*\"" | head -1 | cut -d'"' -f4
}
compose_running() { # modo completo: a chamada define isso explicitamente com --mode; sem a flag,
                     # cai no autodetect antigo (há contêiner do Kafka neste projeto Compose), que
                     # dá falso positivo se um Compose de outra execução ficou de pé no diretório
  case "$MODE" in
    compose) return 0 ;;
    local) return 1 ;;
    *) ;; # "" (sem --mode) cai no autodetect abaixo; $MODE já foi validado na linha de comando
           # (só aceita "", "compose" ou "local"), então outro valor aqui não deveria acontecer
  esac
  command -v docker >/dev/null 2>&1 && [[ -n $(docker compose ps -q kafka 2>/dev/null) ]]
}
history_count() { # employeeId -> linhas em employee_events (só modo Compose, via psql)
  local id="$1"
  docker compose exec -T postgres psql -U people -d people -tAc "select count(*) from employee_events where employee_id = '${id}'" 2>/dev/null | tr -d '[:space:]' || true
}
wait_history() { # employeeId, esperado, segundos -> imprime a última contagem lida
  local id="$1"
  local expected="$2"
  local seconds="$3"
  local waited=0
  local count=""
  while [[ "$waited" -lt "$seconds" ]]; do
    count=$(history_count "$id")
    if [[ "$count" == "$expected" ]]; then echo "$count"; return 0; fi
    sleep 1
    waited=$((waited + 1))
  done
  echo "$count"
  return 1
}

send_json POST /departments "{\"name\":\"Depto Eventos ${stamp}\",\"costCenterCode\":\"EVT${stamp: -5}\"}"
check "eventos: criar departamento" 201 "$last_status"
department_id=$(json_field "$last_body" id)
send_json POST /positions "{\"title\":\"Analista Eventos ${stamp}\",\"level\":\"PLENO\"}"
check "eventos: criar cargo" 201 "$last_status"
position_id=$(json_field "$last_body" id)
send_json POST /employees "{\"name\":\"Ana Smoke (sintético)\",\"email\":\"smoke.${stamp}@example.test\",\"departmentId\":\"${department_id}\",\"positionId\":\"${position_id}\"}"
check "eventos: criar colaborador" 201 "$last_status"
employee_id=$(json_field "$last_body" id)
send_json DELETE "/employees/${employee_id}"
check "eventos: inativar colaborador" 204 "$last_status"

if compose_running; then
  count=$(wait_history "$employee_id" 2 60) || true
  check "eventos: 2 registros em employee_events (criado + inativado) via Kafka" 2 "$count"
  topic_info=$(docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --describe --topic people.employee-events.v1 2>/dev/null || true)
  [[ "$topic_info" == *"PartitionCount: 3"* && "$topic_info" == *"retention.ms=604800000"* ]] && topic_ok=ok || topic_ok=ausente
  check "eventos: tópico people.employee-events.v1 (3 partições, retenção 7 dias)" ok "$topic_ok"
  dlt_info=$(docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --describe --topic people.employee-events.v1.dlt 2>/dev/null || true)
  [[ "$dlt_info" == *"PartitionCount: 3"* ]] && dlt_ok=ok || dlt_ok=ausente
  check "eventos: DLT people.employee-events.v1.dlt declarado" ok "$dlt_ok"
else
  echo "  skip eventos: histórico e tópicos só são verificados no modo Compose (psql/kafka-topics); o modo local é coberto por LocalModeSmokeTest"
fi

if [[ "$fail" -eq 0 ]]; then echo "SMOKE OK"; else echo "SMOKE FALHOU"; exit 1; fi
