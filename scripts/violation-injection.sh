#!/usr/bin/env bash
# Violation Injection reproduzível (Fase 5.6, F56-05): prova que cada família de gate falha quando
# deve (VI-1 ArchUnit, VI-2 Spotless, VI-3 teste unitário) e volta a passar após a restauração.
#
# Uso: scripts/violation-injection.sh [--ref <git-ref>] [--out <diretório>] [--help]
#
# Isolamento: tudo roda num CLONE descartável (mktemp) do ref escolhido (padrão: HEAD). A working
# tree do repositório NÃO é tocada: nenhuma violação existe fora do clone, e o script confere que
# `git status --porcelain` do repositório original ficou idêntico antes e depois. Não faz commit,
# push, stash nem clean; não altera configuração (POM, workflow, regras, limiares).
#
# Saída (--out, padrão validation-logs/violation-injection/<timestamp>): metadata.txt (ref, commit,
# ambiente, comandos, exit codes, veredito), summary.tsv e, por injeção e fase, <ID>-<fase>.log com
# o clone, o HOME e códigos ANSI sanitizados. Exit 0 só se as 3 injeções falharam com a violação
# (exit != 0) e passaram após a restauração (exit 0).
set -uo pipefail

REF="HEAD"
OUT=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --ref)
      [[ $# -ge 2 ]] || { echo "--ref exige um valor" >&2; exit 2; }
      REF="$2"
      shift 2
      ;;
    --out)
      [[ $# -ge 2 ]] || { echo "--out exige um valor" >&2; exit 2; }
      OUT="$2"
      shift 2
      ;;
    -h | --help)
      sed -n '2,16p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *)
      echo "Argumento desconhecido: $1" >&2
      exit 2
      ;;
  esac
done

REPO="$(git rev-parse --show-toplevel)" || exit 2
cd "$REPO" || exit 2
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT="${OUT:-${REPO}/validation-logs/violation-injection/${STAMP}}"
mkdir -p "$OUT" || exit 2
OUT="$(cd "$OUT" && pwd)"

WORK="$(mktemp -d)"
cleanup() { rm -rf "${WORK:?}"; }
trap cleanup EXIT

status_before="$(git status --porcelain)"
git clone --quiet --no-hardlinks "$REPO" "$WORK/clone" || { echo "falha ao clonar" >&2; exit 2; }
cd "$WORK/clone" || exit 2
git checkout --quiet --detach "$(git -C "$REPO" rev-parse "$REF")" || { echo "ref inválido: $REF" >&2; exit 2; }
COMMIT="$(git rev-parse HEAD)"
BRANCH_OF_REF="$(git -C "$REPO" rev-parse --abbrev-ref "$REF" 2>/dev/null || echo "$REF")"

SUMMARY="$OUT/summary.tsv"
printf 'id\tphase\texit_code\texpected\tverdict\tgit_status_lines\tcommand\n' >"$SUMMARY"
overall=0

sanitize() {
  local file="$1" esc
  esc="$(printf '\033')"
  # BSD e GNU sed: sem -i; ANSI removido e caminhos locais mascarados.
  sed -E "s#${WORK}#<WORKDIR>#g; s#${HOME}#<HOME>#g; s#${esc}\[[0-9;]*[A-Za-z]##g" "$file" >"${file}.tmp" \
    && mv "${file}.tmp" "$file"
}

# gate <id> <phase: violation|restored> <expected: fail|pass> <comando...>
gate() {
  local id="$1" phase="$2" expected="$3"
  shift 3
  local log="$OUT/${id}-${phase}.log" rc verdict dirty
  dirty="$(git status --porcelain | wc -l | tr -d ' ')"
  echo "[${id}/${phase}] $*"
  "$@" >"$log" 2>&1
  rc=$?
  if [[ "$expected" == "fail" && $rc -ne 0 ]] || [[ "$expected" == "pass" && $rc -eq 0 ]]; then
    verdict="OK"
  else
    verdict="UNEXPECTED"
    overall=1
  fi
  sanitize "$log"
  printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$id" "$phase" "$rc" "$expected" "$verdict" "$dirty" "$*" >>"$SUMMARY"
  echo "[${id}/${phase}] exit=${rc} esperado=${expected} -> ${verdict}"
}

VI1_FILE="interfaces/src/main/java/br/com/itau/people/interfaces/rest/shared/ArchViolationProbe.java"
VI2_FILE="domain/src/test/java/br/com/itau/people/domain/employee/SpotlessViolationProbe.java"
VI3_FILE="domain/src/test/java/br/com/itau/people/domain/employee/PersonNameTest.java"
[[ -f "$VI3_FILE" ]] || VI3_FILE="$(git ls-files 'domain/src/test/**/PersonNameTest.java' | head -n 1)"

# VI-1 — ArchUnit: classe de `interfaces` com campo do tipo de `domain`.
printf '%s\n' \
  'package br.com.itau.people.interfaces.rest.shared;' \
  '' \
  'import br.com.itau.people.domain.organization.DepartmentId;' \
  '' \
  '/** Violation Injection VI-1: arquivo temporário (clone descartável). */' \
  'final class ArchViolationProbe {' \
  '' \
  '  DepartmentId id;' \
  '}' >"$VI1_FILE"
VI1_CMD=(./mvnw -B -pl app -am test -Dtest=LayerRulesTest -Dsurefire.failIfNoSpecifiedTests=false)
gate VI-1 violation fail "${VI1_CMD[@]}"
rm -f "$VI1_FILE"
gate VI-1 restored pass "${VI1_CMD[@]}"

# VI-2 — Spotless: arquivo de teste propositalmente mal formatado.
printf '%s\n' \
  'package br.com.itau.people.domain.employee;' \
  '' \
  'final class SpotlessViolationProbe{' \
  'int x=1;' \
  '}' >"$VI2_FILE"
VI2_CMD=(./mvnw -B spotless:check)
gate VI-2 violation fail "${VI2_CMD[@]}"
rm -f "$VI2_FILE"
gate VI-2 restored pass "${VI2_CMD[@]}"

# VI-3 — teste unitário: expectativa alterada em PersonNameTest (o código de produção não muda).
sed 's/PersonName\[\*\*\*\]/PersonName[VIOLACAO]/' "$VI3_FILE" >"${VI3_FILE}.tmp" && mv "${VI3_FILE}.tmp" "$VI3_FILE"
if git diff --quiet -- "$VI3_FILE"; then
  echo "VI-3: a alteração não foi aplicada (literal esperado não encontrado)" >&2
  overall=1
fi
VI3_CMD=(./mvnw -B -pl "domain,application" test)
gate VI-3 violation fail "${VI3_CMD[@]}"
git checkout --quiet -- "$VI3_FILE"
gate VI-3 restored pass "${VI3_CMD[@]}"

final_dirty="$(git status --porcelain | wc -l | tr -d ' ')"
cd "$REPO" || exit 2
status_after="$(git status --porcelain)"
if [[ "$status_before" != "$status_after" ]]; then
  echo "ERRO: a working tree original mudou durante a execução" >&2
  overall=1
fi

{
  echo "violation-injection (F56-05)"
  echo "executado_em_utc=${STAMP}"
  echo "ref=${REF} (${BRANCH_OF_REF})"
  echo "commit=${COMMIT}"
  echo "clone_limpo_no_inicio=sim (git clone --no-hardlinks + checkout --detach; working tree original intocada)"
  echo "git_status_do_clone_apos_restauracao_linhas=${final_dirty}"
  echo "working_tree_original_inalterada=$([[ "$status_before" == "$status_after" ]] && echo sim || echo NAO)"
  echo "os=$(uname -sm)"
  echo "java=$(./mvnw -v 2>/dev/null | sed -n 's/^Java version: //p' | head -n 1)"
  echo "maven=$(./mvnw -v 2>/dev/null | sed -n 's/^Apache Maven //p' | head -n 1)"
  echo "veredito=$([[ $overall -eq 0 ]] && echo "OK: 3 falhas com violação, 3 sucessos após restauração" || echo "FALHA: ver summary.tsv")"
} >"$OUT/metadata.txt"
sanitize "$OUT/metadata.txt"

cat "$SUMMARY"
echo "Evidências em: ${OUT}"
exit "$overall"
