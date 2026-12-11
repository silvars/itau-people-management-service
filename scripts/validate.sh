#!/usr/bin/env bash
# Validation Kit do projeto — um único comando que roda as validações locais
# (build, qualidade, mutation testing, infraestrutura/integração e segurança),
# grava evidências por execução e empacota tudo em um ZIP compartilhável.
#
# Uso: scripts/validate.sh [--quick|--full] [--help]
# Detalhe de cada etapa e a diferença entre os modos: print_help() abaixo.
#
# Desenho (aprovado pelo autor, 2026-12-10):
#   - Continua após falha não fatal: cada etapa roda isolada, o script não usa
#     `set -e` (precisaria abortar no primeiro erro); o controle de fluxo é
#     explícito em run_step()/record_not_run().
#   - "Obrigatória" (mandatory=yes) que falhar derruba o exit code final; uma
#     etapa NOT RUN (ferramenta ausente, ex.: gitleaks/Trivy/ShellCheck neste
#     ambiente) nunca é tratada como sucesso, mas também nunca derruba o exit
#     code sozinha — só avisa que aquela verificação não foi feita.
#   - O ZIP e o caminho dele são sempre impressos no final (trap EXIT), mesmo
#     com falha.
#   - Não derruba o Compose nem os volumes (os containers ficam de pé para
#     inspeção); só limpa recursos temporários criados por esta execução
#     (processo do modo local, diretório de evidências se nada foi gravado).
#   - Não faz git pull, não altera branches, não commita.
set -uo pipefail

print_help() {
  cat <<'EOF'
Uso: scripts/validate.sh [--quick|--full] [--help]

Validation Kit: roda as validações locais do projeto, grava evidências por
execução em validation-logs/<timestamp>-<modo>/ e empacota tudo num ZIP.

  --quick  Sem Docker. Ambiente/Git, Spotless (make format-check),
           migrations imutáveis (make check-migrations), ShellCheck (se
           instalado), testes unitários de domain+application (make
           test-fast), PIT do domain (score/test strength/sobreviventes),
           gitleaks/Trivy FS (se instalados).
           NÃO valida ArchUnit nem os gates de cobertura JaCoCo G1/G2/G3:
           eles vivem dentro de `./mvnw verify`, que depende de
           Testcontainers/Docker.

  --full   (padrão) Tudo do --quick, trocando test-fast por `./mvnw verify`
           (= make test: ArchUnit, ITs via Testcontainers, JaCoCo G1/G2/G3,
           Spotless, Enforcer — sem duplicar o que o build já faz).
           Acrescenta: Docker Compose build/up/health (make up), smoke
           completo — HTTP e o fluxo de eventos via Kafka (equivalente a
           make smoke, com --mode=compose explícito),
           varredura Trivy da imagem, regressão do modo local (H2) contra o
           defeito histórico de ON CONFLICT, e coleta de logs dos containers
           se algo falhar.

Nunca grava .env, segredos ou tokens no ZIP. Nunca executa `docker compose
down`: containers e volumes ficam preservados para inspeção manual. Nunca
sobrescreve uma execução anterior (cada chamada usa um diretório novo).
EOF
}

MODE=""
for arg in "$@"; do
  case "$arg" in
    --quick) MODE="quick" ;;
    --full) MODE="full" ;;
    -h|--help)
      print_help
      exit 0
      ;;
    *)
      echo "Argumento desconhecido: ${arg}" >&2
      echo "Uso: scripts/validate.sh [--quick|--full] [--help]" >&2
      exit 2
      ;;
  esac
done
MODE="${MODE:-full}"

# Ativa o Java do SDKMAN quando disponível (não falha se ausente: o `enforcer`
# do build já reprova Java != 21 com uma mensagem clara). O próprio SDKMAN usa
# recursos incompatíveis com o bash 3.2 do macOS (ex.: "$ZSH_VERSION" sem
# default sob `set -u`; "${var^^}" exige bash 4+) — suspende `set -u` e
# silencia a saída só para este trecho, sem afetar o funcionamento (`sdk env`
# continua trocando o Java corretamente, só o aviso cosmético é escondido).
if [[ -s "${HOME}/.sdkman/bin/sdkman-init.sh" ]]; then
  set +u
  # shellcheck disable=SC1091
  source "${HOME}/.sdkman/bin/sdkman-init.sh" >/dev/null 2>&1
  sdk env >/dev/null 2>&1 || true
  set -u
fi

ROOT_DIR="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"
cd "$ROOT_DIR" || exit 1

STAMP="$(date +%Y%m%d-%H%M%S)-$$"
LOG_DIR="validation-logs"
RUN_NAME="${STAMP}-${MODE}"
RUN_DIR="${LOG_DIR}/${RUN_NAME}"
ZIP_PATH="${LOG_DIR}/${RUN_NAME}.zip"
STEPS_FILE="${RUN_DIR}/00-steps.tsv"
export APP_PORT="${APP_PORT:-8080}"
LOCAL_PORT="${LOCAL_PORT:-18082}"
OVERALL_RC=0
COMPOSE_UP_OK="no"
LOCAL_PID=""

mkdir -p \
  "${RUN_DIR}/env" \
  "${RUN_DIR}/build/jacoco" \
  "${RUN_DIR}/mutation/pit-reports" \
  "${RUN_DIR}/integration/container-logs" \
  "${RUN_DIR}/integration/local-mode" \
  "${RUN_DIR}/security"
touch "$STEPS_FILE"

echo "=== Validation Kit — modo ${MODE} — ${RUN_DIR} ==="

# ---------------------------------------------------------------------------
# Registro de etapas (um por linha em 00-steps.tsv; vira manifesto/resumo no
# finalize(), via scripts/validate-report.py).
# ---------------------------------------------------------------------------

record_step() { # name status exit_code duration_s log mandatory reason
  printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$1" "$2" "$3" "$4" "$5" "$6" "$7" >> "$STEPS_FILE"
}

record_not_run() { # name mandatory(yes/no) reason
  local name="$1" mandatory="$2" reason="$3"
  echo "==> $name"
  echo "    NOT RUN — $reason"
  record_step "$name" "NOTRUN" "" "" "" "$mandatory" "$reason"
}

# Roda um comando, grava a saída completa só no log da etapa (não no
# terminal, para não poluir a saída) e devolve o exit code do comando.
run_step() { # name mandatory(yes/no) log_relpath -- comando...
  local name="$1" mandatory="$2" log_relpath="$3"
  shift 3
  local log_path="${RUN_DIR}/${log_relpath}"
  mkdir -p "$(dirname "$log_path")"
  echo "==> ${name}"
  local start end duration rc
  start="$(date +%s)"
  if "$@" > "$log_path" 2>&1; then
    rc=0
  else
    rc=$?
  fi
  end="$(date +%s)"
  duration=$((end - start))
  if [[ "$rc" -eq 0 ]]; then
    echo "    OK (${duration}s)"
    record_step "$name" "OK" "$rc" "$duration" "$log_relpath" "$mandatory" ""
  else
    echo "    FALHOU (${duration}s, exit ${rc}) — log: ${log_relpath}"
    if [[ -s "$log_path" ]]; then
      echo "    últimas linhas:"
      tail -n 15 "$log_path" | sed 's/^/    | /'
    fi
    record_step "$name" "FAIL" "$rc" "$duration" "$log_relpath" "$mandatory" ""
    if [[ "$mandatory" == "yes" && "$OVERALL_RC" -eq 0 ]]; then
      OVERALL_RC="$rc"
    fi
  fi
  return "$rc"
}

tool_available() { local cmd="$1"; command -v "$cmd" >/dev/null 2>&1; }

# ---------------------------------------------------------------------------
# Empacotamento final — SEMPRE roda (trap EXIT), mesmo com falha obrigatória.
# ---------------------------------------------------------------------------
finalize() {
  if [[ -n "$LOCAL_PID" ]]; then
    kill "$LOCAL_PID" 2>/dev/null || true
    wait "$LOCAL_PID" 2>/dev/null || true
  fi

  if [[ ! -d "$RUN_DIR" ]]; then
    echo "ERRO: diretório de evidências não existe; nada para empacotar." >&2
    return
  fi

  python3 scripts/validate-report.py manifest "$RUN_DIR" "$MODE" "$STAMP" "$OVERALL_RC" \
    || echo "AVISO: falha ao gerar 00-manifest.json/00-summary.md (python3 ausente ou erro no helper)." >&2

  # overall_status (PASS/INCOMPLETE/FAIL) vem do 00-manifest.json gerado acima
  # (scripts/validate-report.py já aplica a regra: só etapas obrigatórias
  # contam, FAIL prevalece sobre NOTRUN). Extração por sed evita depender de
  # um segundo processo Python só para ler um campo.
  OVERALL_STATUS="$(sed -n 's/.*"overall_status": *"\([A-Z]*\)".*/\1/p' "${RUN_DIR}/00-manifest.json" 2>/dev/null | head -1)"
  OVERALL_STATUS="${OVERALL_STATUS:-DESCONHECIDO}"

  if tool_available zip; then
    ( cd "$LOG_DIR" && zip -rq "${RUN_NAME}.zip" "${RUN_NAME}" -x '*.DS_Store' )
  else
    echo "AVISO: comando 'zip' ausente; evidências ficam só no diretório (sem .zip)." >&2
  fi

  echo ""
  echo "=== Índice da execução (${MODE}) ==="
  if [[ -f "${RUN_DIR}/00-summary.md" ]]; then
    sed -n '/^## Índice da execução/,$p' "${RUN_DIR}/00-summary.md"
  fi
  echo ""
  if [[ -f "$ZIP_PATH" ]]; then
    echo "Evidências (ZIP): $(pwd)/${ZIP_PATH}"
  fi
  echo "Evidências (diretório): $(pwd)/${RUN_DIR}"
  echo "Containers/volumes do Docker Compose (se subidos) foram preservados."
  case "$OVERALL_STATUS" in
    PASS)
      echo "Resultado: PASS — todas as etapas obrigatórias foram executadas e terminaram em OK."
      ;;
    INCOMPLETE)
      echo "Resultado: INCOMPLETE — nenhuma etapa obrigatória falhou, mas há etapa(s) obrigatória(s) NOT RUN (ver 00-summary.md). Não trate como aprovação completa."
      ;;
    FAIL)
      echo "Resultado: FAIL — pelo menos uma etapa obrigatória falhou (exit ${OVERALL_RC})."
      ;;
    *)
      echo "Resultado: indeterminado — não foi possível ler overall_status de 00-manifest.json (exit ${OVERALL_RC})." >&2
      ;;
  esac
}
trap finalize EXIT

# ---------------------------------------------------------------------------
# A. Ambiente e Git — captura pontual, nunca `env`/`printenv` nem conteúdo de
#    arquivo (só metadados: versões, branch, commit, status --porcelain,
#    diff --stat). Informativo: não derruba o exit code.
# ---------------------------------------------------------------------------
{
  echo "--- Data/hora e SO ---"
  date
  uname -a
  echo ""
  echo "--- Java ---"
  java -version 2>&1 || echo "java ausente"
  echo ""
  echo "--- Maven Wrapper ---"
  ./mvnw -version 2>&1 || echo "mvnw falhou"
  echo ""
  echo "--- Docker ---"
  docker --version 2>&1 || echo "docker ausente"
  docker compose version 2>&1 || echo "docker compose ausente"
  docker info >/dev/null 2>&1 && echo "docker daemon: acessível" || echo "docker daemon: inacessível"
} > "${RUN_DIR}/env/versions.txt" 2>&1
record_step "ambiente" "OK" "0" "0" "env/versions.txt" "no" ""
echo "==> ambiente"
echo "    OK — versões gravadas em env/versions.txt"

{
  echo "--- Branch e commit ---"
  git branch --show-current
  git rev-parse HEAD
  echo ""
  echo "--- Working tree (git status --porcelain) ---"
  git status --porcelain
  echo ""
  echo "--- Alterações pendentes (git diff --stat; sem conteúdo de arquivo) ---"
  git diff --stat
} > "${RUN_DIR}/env/git.txt" 2>&1
record_step "git" "OK" "0" "0" "env/git.txt" "no" ""
echo "==> git"
echo "    OK — contexto gravado em env/git.txt (branch/commit/status, sem gate de branch)"

# ---------------------------------------------------------------------------
# B. Build e qualidade
# ---------------------------------------------------------------------------
if [[ "$MODE" == "quick" ]]; then
  run_step "spotless-check" "yes" "build/spotless-check.log" make format-check
  run_step "migrations-imutaveis" "yes" "build/migrations.log" make check-migrations
  run_step "unit-tests-domain-application" "yes" "build/test-fast.log" make test-fast
  record_not_run "jacoco-gates" "no" "G1/G2/G3 só são verificados em ./mvnw verify (--full)"
else
  run_step "migrations-imutaveis" "yes" "build/migrations.log" make check-migrations
  run_step "maven-verify" "yes" "build/verify.log" make test
  for module in domain application infrastructure interfaces app; do
    if [[ -d "${module}/target/site/jacoco" ]]; then
      mkdir -p "${RUN_DIR}/build/jacoco/${module}"
      cp -r "${module}/target/site/jacoco/." "${RUN_DIR}/build/jacoco/${module}/" 2>/dev/null || true
    fi
  done
  if [[ -d "app/target/site/jacoco-aggregate" ]]; then
    mkdir -p "${RUN_DIR}/build/jacoco-aggregate"
    cp -r "app/target/site/jacoco-aggregate/." "${RUN_DIR}/build/jacoco-aggregate/" 2>/dev/null || true
  fi
  echo "==> copiar-relatorios-jacoco"
  echo "    OK — melhor esforço (não falha se algum módulo não tiver relatório)"
  record_step "copiar-relatorios-jacoco" "OK" "0" "0" "build/jacoco*" "no" ""
fi

if tool_available shellcheck; then
  run_step "shellcheck" "yes" "build/shellcheck.log" shellcheck --severity=warning scripts/*.sh .githooks/pre-commit
else
  record_not_run "shellcheck" "yes" "shellcheck não instalado neste ambiente"
fi

# ---------------------------------------------------------------------------
# C. Mutation Testing (PIT, só domain) — o goal já tem mutationThreshold=90
#    configurado (Etapa 5.3), então o próprio comando falha abaixo do limiar.
# ---------------------------------------------------------------------------
run_step "pit-domain" "yes" "mutation/pit.log" \
  ./mvnw -pl domain clean test-compile org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false

if [[ -d "domain/target/pit-reports" ]]; then
  cp -r domain/target/pit-reports/. "${RUN_DIR}/mutation/pit-reports/" 2>/dev/null || true
fi
if [[ -f "${RUN_DIR}/mutation/pit-reports/mutations.xml" ]]; then
  python3 scripts/validate-report.py mutations \
    "${RUN_DIR}/mutation/pit-reports/mutations.xml" "${RUN_DIR}/mutation/mutation-summary.txt" \
    || echo "AVISO: falha ao resumir mutations.xml." >&2
  echo "==> resumo-mutacoes"
  echo "    OK — mutation/mutation-summary.txt"
  record_step "resumo-mutacoes" "OK" "0" "0" "mutation/mutation-summary.txt" "no" ""
else
  record_not_run "resumo-mutacoes" "no" "mutations.xml não foi gerado (pit-domain não chegou a rodar os testes)"
fi

# ---------------------------------------------------------------------------
# D. Infraestrutura e integração — só no modo --full (precisa de Docker).
# ---------------------------------------------------------------------------
STEP_LOCAL_MODE_SMOKE="local-mode-smoke"
STEP_LOCAL_MODE_REGRESSAO="local-mode-regressao-historica"
REASON_FULL_MODE_ONLY="só roda no modo --full"

collect_container_logs() {
  local svc
  for svc in app postgres kafka; do
    docker compose logs --since=15m "$svc" > "${RUN_DIR}/integration/container-logs/${svc}.log" 2>&1 || true
  done
}

collect_kafka_outbox_evidence() {
  echo "--- outbox_events / employee_events ---"
  docker compose exec -T postgres sh -lc '
    psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "
      SELECT status, count(*) AS linhas, max(attempts) AS max_tentativas
      FROM outbox_events GROUP BY status ORDER BY status;
    " -c "
      SELECT event_type, count(*) AS linhas, count(DISTINCT event_id) AS event_ids_distintos
      FROM employee_events GROUP BY event_type ORDER BY event_type;
    "
  '
  echo "--- tópicos Kafka ---"
  docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --list
  docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --describe --topic people.employee-events.v1
  docker compose exec -T kafka /opt/kafka/bin/kafka-get-offsets.sh --bootstrap-server kafka:29092 --topic people.employee-events.v1.dlt
}

if [[ "$MODE" == "full" ]]; then
  if run_step "docker-compose-up" "yes" "integration/compose-up.log" make up; then
    COMPOSE_UP_OK="yes"
  else
    COMPOSE_UP_OK="no"
    collect_container_logs
  fi

  if [[ "$COMPOSE_UP_OK" == "yes" ]]; then
    if ! run_step "smoke" "yes" "integration/smoke.log" \
        scripts/smoke.sh "http://localhost:${APP_PORT:-8080}" --mode=compose; then
      collect_container_logs
    fi
    run_step "outbox-kafka-evidencia" "no" "integration/kafka-outbox-evidence.log" collect_kafka_outbox_evidence
  else
    record_not_run "smoke" "yes" "docker-compose-up falhou ou não rodou"
    record_not_run "outbox-kafka-evidencia" "no" "docker-compose-up falhou ou não rodou"
  fi

  # Regressão do modo local (H2): reproduz o cenário do defeito histórico
  # (correção pós-validação da 4.5): BadSqlGrammarException / ON CONFLICT
  # (event_id). Informativa (não derruba o exit code do kit).
  LOCAL_LOG="${RUN_DIR}/integration/local-mode/app.log"
  if run_step "local-mode-package" "no" "integration/local-mode/package.log" \
      ./mvnw -q -DskipTests package; then
    LOCAL_JAR="$(ls app/target/people-app-*[0-9T].jar 2>/dev/null | head -1)"
    if [[ -n "$LOCAL_JAR" ]]; then
      java -jar "$LOCAL_JAR" --spring.profiles.active=local --server.port="$LOCAL_PORT" \
        > "$LOCAL_LOG" 2>&1 &
      LOCAL_PID=$!
      LOCAL_HEALTH_OK="no"
      for _ in $(seq 1 60); do
        if curl -fsS "http://localhost:${LOCAL_PORT}/actuator/health" >/dev/null 2>&1; then
          LOCAL_HEALTH_OK="yes"
          break
        fi
        sleep 2
      done
      if [[ "$LOCAL_HEALTH_OK" == "yes" ]]; then
        run_step "$STEP_LOCAL_MODE_SMOKE" "no" "integration/local-mode/smoke.log" \
          scripts/smoke.sh "http://localhost:${LOCAL_PORT}" --mode=local
        if grep -q -E "BadSqlGrammarException|ON CONFLICT \(event_id\)|Syntax error in SQL statement" "$LOCAL_LOG" 2>/dev/null; then
          echo "==> ${STEP_LOCAL_MODE_REGRESSAO}"
          echo "    FALHOU — o log do modo local contém o erro original (H2 x ON CONFLICT com alvo)"
          record_step "$STEP_LOCAL_MODE_REGRESSAO" "FAIL" "1" "0" "integration/local-mode/app.log" "no" ""
        else
          echo "==> ${STEP_LOCAL_MODE_REGRESSAO}"
          echo "    OK — nenhum sinal do erro original no log do modo local"
          record_step "$STEP_LOCAL_MODE_REGRESSAO" "OK" "0" "0" "integration/local-mode/app.log" "no" ""
        fi
      else
        tail -n 40 "$LOCAL_LOG" 2>/dev/null | sed 's/^/    | /'
        record_not_run "$STEP_LOCAL_MODE_SMOKE" "no" "aplicação do modo local não ficou saudável em até 120s"
        record_not_run "$STEP_LOCAL_MODE_REGRESSAO" "no" "aplicação do modo local não ficou saudável em até 120s"
      fi
      kill "$LOCAL_PID" 2>/dev/null || true
      wait "$LOCAL_PID" 2>/dev/null || true
      LOCAL_PID=""
    else
      record_not_run "$STEP_LOCAL_MODE_SMOKE" "no" "JAR do modo local não encontrado após o package"
      record_not_run "$STEP_LOCAL_MODE_REGRESSAO" "no" "JAR do modo local não encontrado após o package"
    fi
  else
    record_not_run "$STEP_LOCAL_MODE_SMOKE" "no" "local-mode-package falhou"
    record_not_run "$STEP_LOCAL_MODE_REGRESSAO" "no" "local-mode-package falhou"
  fi
else
  record_not_run "docker-compose-up" "no" "$REASON_FULL_MODE_ONLY"
  record_not_run "smoke" "no" "$REASON_FULL_MODE_ONLY"
  record_not_run "outbox-kafka-evidencia" "no" "$REASON_FULL_MODE_ONLY"
  record_not_run "$STEP_LOCAL_MODE_SMOKE" "no" "$REASON_FULL_MODE_ONLY"
  record_not_run "$STEP_LOCAL_MODE_REGRESSAO" "no" "$REASON_FULL_MODE_ONLY"
fi

# ---------------------------------------------------------------------------
# E. Segurança
#    gitleaks/Trivy/ShellCheck ausentes aqui: ficam NOT RUN, nunca "sucesso".
#    Dependency Review nunca roda localmente (depende do GitHub Actions).
# ---------------------------------------------------------------------------
if tool_available gitleaks; then
  # --redact evita gravar o segredo em claro no relatório (a confirmar o nome
  # exato da flag na primeira execução real: gitleaks não está instalado
  # neste ambiente de implementação, então este passo não foi validado por
  # execução).
  run_step "gitleaks" "yes" "security/gitleaks.log" \
    gitleaks detect --redact --report-format json --report-path "${RUN_DIR}/security/gitleaks.json"
else
  record_not_run "gitleaks" "yes" "gitleaks não instalado neste ambiente"
fi

if tool_available trivy; then
  run_step "trivy-fs" "yes" "security/trivy-fs.log" \
    trivy fs --severity HIGH,CRITICAL --exit-code 1 --skip-dirs target,validation-logs \
      --format json --output "${RUN_DIR}/security/trivy-fs.json" .
else
  record_not_run "trivy-fs" "yes" "trivy não instalado neste ambiente"
fi

if [[ "$MODE" == "full" && "$COMPOSE_UP_OK" == "yes" ]] && tool_available trivy; then
  IMAGE_ID="$(docker compose images -q app 2>/dev/null || true)"
  if [[ -n "$IMAGE_ID" ]]; then
    run_step "trivy-imagem" "yes" "security/trivy-image.log" \
      trivy image --severity HIGH,CRITICAL --exit-code 1 \
        --format json --output "${RUN_DIR}/security/trivy-image.json" "$IMAGE_ID"
  else
    record_not_run "trivy-imagem" "yes" "não foi possível identificar a imagem construída pelo Compose"
  fi
elif [[ "$MODE" == "full" ]]; then
  record_not_run "trivy-imagem" "yes" "trivy não instalado neste ambiente, ou docker-compose-up não rodou"
else
  record_not_run "trivy-imagem" "no" "só roda no modo --full (precisa da imagem construída)"
fi

record_not_run "dependency-review" "no" \
  "só roda no GitHub Actions (dependency-review-action); sem equivalente local, por decisão de design"

exit "$OVERALL_RC"
