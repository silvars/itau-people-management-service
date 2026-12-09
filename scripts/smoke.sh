#!/usr/bin/env bash
# Fluxos básicos contra uma API em execução. Uso: scripts/smoke.sh [BASE_URL]  (padrão http://localhost:8080)
# Pré-requisito: perfil `local` ou `docker` (usa o seed sintético "Recursos Humanos").
# Portável para bash 3.2 (macOS): sem aspas aninhadas dentro de $( ).
set -euo pipefail
BASE="${1:-http://localhost:8080}"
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
s=$(get_status -L "$BASE/swagger-ui.html");     check "Swagger UI acessível" 200 "$s"
s=$(get_status "$BASE/v3/api-docs");            check "OpenAPI JSON acessível" 200 "$s"
s=$(post_department "$body_seed");              check "seed carregado (nome já existe)" 409 "$s"
s=$(post_department "$body_new");               check "criar departamento" 201 "$s"
s=$(post_department "$body_dup");               check "nome duplicado" 409 "$s"
s=$(post_department "$body_invalid");           check "campos inválidos" 400 "$s"
s=$(post_department '{}' -H 'API-Version: 2');  check "versão de API não suportada" 400 "$s"

if [[ "$fail" -eq 0 ]]; then echo "SMOKE OK"; else echo "SMOKE FALHOU"; exit 1; fi
