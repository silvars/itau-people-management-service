#!/usr/bin/env bash
# Testes de scripts/validate-report.py (subcomando "manifest") num diretório
# temporário — não toca validation-logs/ real.
#   scripts/test-validate-report.sh
#
# Cobre a classificação de overall_status em 00-manifest.json, considerando
# só as etapas obrigatórias (mandatory=yes):
#   PASS       — todas as obrigatórias terminaram em OK.
#   INCOMPLETE — nenhuma obrigatória em FAIL, mas pelo menos uma em NOTRUN.
#   FAIL       — pelo menos uma obrigatória em FAIL (prevalece sobre NOTRUN).
# Etapas opcionais (mandatory=no) nunca alteram o resultado.
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SCRIPT="$HERE/validate-report.py"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

passed=0
failed=0

new_run_dir() {
  rm -rf "${WORK:?}/run"
  mkdir -p "$WORK/run"
  : >"$WORK/run/00-steps.tsv"
}

# add_step <name> <status> <exit_code> <duration_s> <log> <mandatory yes/no> <reason>
# Monta a linha de 00-steps.tsv por printf (campos separados por tab), em vez
# de embutir caracteres de tab literais em strings — evita contagem manual de
# tabs/campos vazios, que é frágil e já causou falso-negativo neste arquivo.
add_step() {
  printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$1" "$2" "$3" "$4" "$5" "$6" "$7" >>"$WORK/run/00-steps.tsv"
}

# build_manifest <stamp> <overall_rc>
build_manifest() {
  python3 "$SCRIPT" manifest "$WORK/run" quick "$1" "$2" >"$WORK/build.out" 2>&1
}

# expect_status <descricao> <overall_status-esperado>
expect_status() {
  local description="$1" expected="$2"
  local actual
  actual="$(sed -n 's/.*"overall_status": *"\([A-Z]*\)".*/\1/p' "$WORK/run/00-manifest.json" | head -1)"
  if [[ "$actual" == "$expected" ]]; then
    passed=$((passed + 1))
    echo "  ok    $description (overall_status=$actual)"
  else
    failed=$((failed + 1))
    echo "  FALHA $description: esperado overall_status=$expected, obtido '$actual'"
    sed 's/^/        | /' "$WORK/build.out"
  fi
}

# expect_summary_contains <descricao> <trecho-esperado>
expect_summary_contains() {
  local description="$1" expected="$2"
  if grep -qF "$expected" "$WORK/run/00-summary.md"; then
    passed=$((passed + 1))
    echo "  ok    $description"
  else
    failed=$((failed + 1))
    echo "  FALHA $description: '$expected' não encontrado em 00-summary.md"
    sed 's/^/        | /' "$WORK/run/00-summary.md"
  fi
}

# expect_summary_not_contains <descricao> <trecho-inesperado>
expect_summary_not_contains() {
  local description="$1" unexpected="$2"
  if grep -qF "$unexpected" "$WORK/run/00-summary.md"; then
    failed=$((failed + 1))
    echo "  FALHA $description: '$unexpected' não deveria aparecer em 00-summary.md"
    sed 's/^/        | /' "$WORK/run/00-summary.md"
  else
    passed=$((passed + 1))
    echo "  ok    $description"
  fi
}

echo "== todas as etapas obrigatórias OK"
new_run_dir
add_step "unit-tests" "OK" "0" "5" "build/test.log" "yes" ""
add_step "spotless-check" "OK" "0" "2" "build/spotless.log" "yes" ""
add_step "resumo-mutacoes" "OK" "0" "1" "mutation/summary.log" "no" ""
build_manifest "20261211-000000-1" 0
expect_status "todas obrigatórias OK -> PASS" "PASS"
expect_summary_contains "resumo mostra PASS" "Resultado geral: **PASS**"
expect_summary_not_contains "resumo não lista NOT RUN obrigatório" "Etapas obrigatórias não executadas"

echo "== uma etapa obrigatória NOTRUN, sem FAIL"
new_run_dir
add_step "unit-tests" "OK" "0" "5" "build/test.log" "yes" ""
add_step "shellcheck" "NOTRUN" "" "" "" "yes" "shellcheck não instalado neste ambiente"
add_step "resumo-mutacoes" "OK" "0" "1" "mutation/summary.log" "no" ""
build_manifest "20261211-000000-2" 0
expect_status "obrigatória NOTRUN sem FAIL -> INCOMPLETE" "INCOMPLETE"
expect_summary_contains "resumo mostra INCOMPLETE" "Resultado geral: **INCOMPLETE**"
expect_summary_contains "resumo lista a etapa obrigatória NOT RUN" "Etapas obrigatórias não executadas (NOT RUN): shellcheck"

echo "== múltiplas etapas obrigatórias NOTRUN, sem FAIL"
new_run_dir
add_step "unit-tests" "OK" "0" "5" "build/test.log" "yes" ""
add_step "shellcheck" "NOTRUN" "" "" "" "yes" "shellcheck não instalado neste ambiente"
add_step "gitleaks" "NOTRUN" "" "" "" "yes" "gitleaks não instalado neste ambiente"
build_manifest "20261211-000000-3" 0
expect_status "múltiplas obrigatórias NOTRUN -> INCOMPLETE" "INCOMPLETE"
expect_summary_contains "resumo lista as duas etapas obrigatórias NOT RUN" "Etapas obrigatórias não executadas (NOT RUN): shellcheck, gitleaks"

echo "== uma etapa obrigatória FAIL"
new_run_dir
add_step "unit-tests" "FAIL" "1" "5" "build/test.log" "yes" ""
add_step "spotless-check" "OK" "0" "2" "build/spotless.log" "yes" ""
build_manifest "20261211-000000-4" 1
expect_status "obrigatória FAIL -> FAIL" "FAIL"
expect_summary_contains "resumo mostra FAIL" "Resultado geral: **FAIL**"

echo "== etapas opcionais NOTRUN/FAIL não alteram o status geral"
new_run_dir
add_step "unit-tests" "OK" "0" "5" "build/test.log" "yes" ""
add_step "spotless-check" "OK" "0" "2" "build/spotless.log" "yes" ""
add_step "trivy-fs" "NOTRUN" "" "" "" "no" "trivy não instalado neste ambiente"
add_step "resumo-mutacoes" "FAIL" "1" "1" "mutation/summary.log" "no" ""
build_manifest "20261211-000000-5" 0
expect_status "opcional NOTRUN e opcional FAIL, obrigatórias OK -> PASS" "PASS"
expect_summary_not_contains "resumo não lista etapa opcional como NOT RUN obrigatório" "Etapas obrigatórias não executadas"

echo "== nenhuma etapa obrigatória registrada"
new_run_dir
add_step "resumo-mutacoes" "OK" "0" "1" "mutation/summary.log" "no" ""
add_step "trivy-fs" "NOTRUN" "" "" "" "no" "trivy não instalado neste ambiente"
build_manifest "20261211-000000-7" 0
expect_status "sem etapas obrigatórias -> INCOMPLETE (não é evidência de PASS)" "INCOMPLETE"

echo "== FAIL obrigatório prevalece sobre NOTRUN obrigatório"
new_run_dir
add_step "unit-tests" "FAIL" "1" "5" "build/test.log" "yes" ""
add_step "shellcheck" "NOTRUN" "" "" "" "yes" "shellcheck não instalado neste ambiente"
build_manifest "20261211-000000-6" 1
expect_status "FAIL e NOTRUN obrigatórios juntos -> FAIL prevalece" "FAIL"

echo "== status obrigatório desconhecido falha de forma segura"
new_run_dir
add_step "unit-tests" "OK" "0" "5" "build/test.log" "yes" ""
add_step "shellcheck" "UNKNOWN" "" "" "" "yes" "status inválido no manifesto"
build_manifest "20261211-000000-8" 0
expect_status "status obrigatório desconhecido -> FAIL (fail closed)" "FAIL"
expect_summary_contains "resumo mostra FAIL para status desconhecido" "Resultado geral: **FAIL**"

echo
echo "$passed passaram, $failed falharam"
[[ "$failed" -eq 0 ]]
