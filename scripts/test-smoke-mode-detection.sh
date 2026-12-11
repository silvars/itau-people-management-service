#!/usr/bin/env bash
# Testes da detecção de modo (--mode) de scripts/smoke.sh (L23, clean-code-lessons.md).
#   scripts/test-smoke-mode-detection.sh
#
# Bug real corrigido: compose_running() decidia se o alvo era "modo Compose" checando se
# QUALQUER contêiner `kafka` estava de pé no diretório atual, em vez de perguntar qual modo
# o chamador pretendia testar. Quando um Compose de OUTRA execução ficava de pé no mesmo
# diretório (ex.: scripts/validate.sh --full, que não derruba o Compose de propósito), o smoke
# do modo local (H2, sem Kafka) era tratado como se fosse o modo Compose e tentava validar
# employee_events no Postgres do Compose — que nunca recebeu o evento do app local. Resultado:
# "esperado 2, obtido 0" (ver validation-logs/20261210-185935-91813-full/integration/local-mode).
#
# Este teste prova, sem subir nenhum servidor real:
#   (A) --mode inválido é rejeitado (exit 2) antes de qualquer chamada de rede.
#   (B) --mode=local / --mode=compose são aceitos mesmo contra um BASE inalcançável (a validação
#       de modo não é o que falha nesse caso).
#   (C) a função compose_running() REAL (extraída do próprio scripts/smoke.sh, não reimplementada
#       aqui) respeita o modo explícito e ignora o estado do Docker; sem --mode, cai no autodetect
#       anterior (compatibilidade com uso manual, ex. `make smoke`).
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SMOKE="$HERE/smoke.sh"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

passed=0
failed=0

expect_exit() { # descricao, codigo-esperado, [argumentos do smoke.sh]
  local description="$1"
  local expected="$2"
  shift 2
  "$SMOKE" "$@" >"$WORK/out" 2>&1
  local actual=$?
  if [[ "$actual" -eq "$expected" ]]; then
    passed=$((passed + 1))
    echo "  ok    $description (exit $actual)"
  else
    failed=$((failed + 1))
    echo "  FALHA $description: esperado exit $expected, obtido $actual"
    sed 's/^/        | /' "$WORK/out"
  fi
}

expect_exit_is_not() { # descricao, codigo-proibido, [argumentos do smoke.sh]
  local description="$1"
  local forbidden="$2"
  shift 2
  "$SMOKE" "$@" >"$WORK/out" 2>&1
  local actual=$?
  if [[ "$actual" -ne "$forbidden" ]]; then
    passed=$((passed + 1))
    echo "  ok    $description (exit $actual, != $forbidden)"
  else
    failed=$((failed + 1))
    echo "  FALHA $description: exit $actual não deveria acontecer"
    sed 's/^/        | /' "$WORK/out"
  fi
}

echo "== (A) e (B) validação do argumento --mode, sem rede real"
expect_exit "modo inválido é rejeitado (exit 2) antes de qualquer curl" 2 \
  "http://127.0.0.1:1" --mode=bogus
# BASE inalcançável: com `set -e`, a falha do curl (ex. exit 7, "couldn't connect") propaga antes
# da checagem de negócio do script — o que importa aqui é que NÃO é o exit 2 da validação de modo,
# ou seja, o modo foi aceito.
expect_exit_is_not "--mode=local é aceito (não é rejeitado como modo inválido)" 2 \
  "http://127.0.0.1:1" --mode=local
expect_exit_is_not "--mode=compose é aceito (não é rejeitado como modo inválido)" 2 \
  "http://127.0.0.1:1" --mode=compose

# ---------------------------------------------------------------------------
# (C) compose_running() real, extraída do próprio scripts/smoke.sh (não reimplementada): prova
# que o modo explícito manda, e que sem --mode o autodetect antigo continua valendo.
# ---------------------------------------------------------------------------
FN_FILE="$WORK/compose_running.sh"
sed -n '/^compose_running() {/,/^}/p' "$SMOKE" >"$FN_FILE"
if [[ ! -s "$FN_FILE" ]]; then
  echo "FALHA ao extrair compose_running() de $SMOKE — verifique se a assinatura mudou"
  failed=$((failed + 1))
else
  FAKE_BIN="$WORK/bin"
  mkdir -p "$FAKE_BIN"

  fake_docker_kafka_running() { # simula um Compose de OUTRA execução de pé no diretório
    cat >"$FAKE_BIN/docker" <<'EOF'
#!/usr/bin/env bash
if [[ "$1" == "compose" && "$2" == "ps" ]]; then echo "fake-kafka-container-id"; exit 0; fi
exit 0
EOF
    chmod +x "$FAKE_BIN/docker"
  }
  fake_docker_no_kafka() { # nenhum Compose de pé no diretório
    cat >"$FAKE_BIN/docker" <<'EOF'
#!/usr/bin/env bash
if [[ "$1" == "compose" && "$2" == "ps" ]]; then exit 0; fi
exit 0
EOF
    chmod +x "$FAKE_BIN/docker"
  }

  expect_compose_running() { # descricao, MODE, docker-tem-kafka(0/1), esperado(0=roda,1=nao)
    local description="$1"
    local mode="$2"
    local docker_has_kafka="$3"
    local expected="$4"
    if [[ "$docker_has_kafka" -eq 1 ]]; then fake_docker_kafka_running; else fake_docker_no_kafka; fi
    local actual
    actual=$(PATH="$FAKE_BIN:$PATH" MODE="$mode" bash -c "source '$FN_FILE'; compose_running"; echo $?)
    actual="${actual##*$'\n'}"
    if [[ "$actual" -eq "$expected" ]]; then
      passed=$((passed + 1))
      echo "  ok    $description (compose_running -> $actual)"
    else
      failed=$((failed + 1))
      echo "  FALHA $description: esperado $expected, obtido $actual"
    fi
  }

  echo "== (C) compose_running() real: modo explícito ignora o Docker"
  expect_compose_running "--mode=local com Kafka de outra execução de pé: NÃO é modo Compose" \
    local 1 1
  expect_compose_running "--mode=local sem Kafka de pé: continua NÃO sendo modo Compose" \
    local 0 1
  expect_compose_running "--mode=compose sem Kafka de pé: AINDA é modo Compose" \
    compose 0 0
  expect_compose_running "--mode=compose com Kafka de pé: é modo Compose" \
    compose 1 0

  echo "== sem --mode: autodetect anterior preservado (compatibilidade com uso manual)"
  expect_compose_running "sem --mode e sem Kafka de pé: autodetect diz que NÃO é Compose" \
    "" 0 1
  expect_compose_running "sem --mode e com Kafka de pé: autodetect diz que É Compose (igual ao comportamento antigo)" \
    "" 1 0
fi

echo
echo "$passed passaram, $failed falharam"
[[ "$failed" -eq 0 ]]
