#!/usr/bin/env bash
# Prova controlada de bloqueio de merge pelo CI (Fase 5.6, F56-06) num REPOSITÓRIO DESCARTÁVEL.
#
# Uso: scripts/ci-blocking-proof.sh --owner <conta> [--source <owner/repo>] [--ruleset-id <id>]
#                                    [--out <arquivo>] [--help]
#
# O que faz: cria um repositório público descartável (rulesets só valem em repositório privado
# nos planos pagos), copia o ruleset da `main` real (`--source`, só leitura) com as MESMAS regras
# (checks obrigatórios `build-test`, `quality`, `mutation`, `clean-start`, `security`, strict, PR
# obrigatória, sem bypass, sem force push e sem deleção), publica um workflow com esses 5 jobs em
# que `quality` falha se existir o arquivo FAIL_QUALITY e então:
#   1. abre uma PR com `quality` vermelho e tenta mergeá-la (esperado: recusado);
#   2. tenta push direto, force push e deleção da `main` (esperado: recusados);
#   3. abre uma PR com tudo verde e só LÊ o estado de merge (esperado: CLEAN) — não mergeia.
# Nunca toca o repositório real além da leitura do ruleset. Dados sintéticos apenas. Ao final fecha
# as PRs e arquiva o repositório; apagá-lo exige o escopo `delete_repo` (ação do dono):
#   gh repo delete <owner>/<repo> --yes
set -uo pipefail

OWNER=""
SOURCE="silvars/itau-people-management-service"
RULESET_ID="29246477"
OUT="ci-blocking-proof.md"
while [[ $# -gt 0 ]]; do
  case "$1" in
    --owner) OWNER="${2:-}"; shift 2 ;;
    --source) SOURCE="${2:-}"; shift 2 ;;
    --ruleset-id) RULESET_ID="${2:-}"; shift 2 ;;
    --out) OUT="${2:-}"; shift 2 ;;
    -h | --help) sed -n '2,19p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) echo "Argumento desconhecido: $1" >&2; exit 2 ;;
  esac
done
[[ -n "$OWNER" ]] || { echo "--owner é obrigatório" >&2; exit 2; }
command -v gh >/dev/null && command -v jq >/dev/null || { echo "requer gh e jq" >&2; exit 2; }

REPO="${OWNER}/people-ruleset-proof-$(date -u +%Y%m%d%H%M%S)"
WORK="$(mktemp -d)"
trap 'rm -rf "${WORK:?}"' EXIT
touch "$OUT" && OUT="$(cd "$(dirname "$OUT")" && pwd)/$(basename "$OUT")"
: >"$OUT"

say() { printf '%s\n' "$*" | tee -a "$OUT"; }
# run <descrição> <comando...>: registra comando, saída e exit code.
run() {
  local desc="$1" rc
  shift
  say ""
  say "### ${desc}"
  say '```'
  say "\$ $*"
  "$@" >"$WORK/out" 2>&1
  rc=$?
  tee -a "$OUT" <"$WORK/out"
  say "(exit ${rc})"
  say '```'
  return $rc
}

wait_checks() { # <pr> : espera os checks terminarem (máx. ~10 min)
  local pr="$1" attempt listing
  for attempt in $(seq 1 60); do
    listing="$(gh pr checks "$pr" -R "$REPO" 2>/dev/null)"
    if [[ -n "$listing" && ! "$listing" =~ (pending|queued|in_progress|no\ checks) ]]; then
      return 0
    fi
    echo "aguardando checks da PR #${pr} (tentativa ${attempt})" >&2
    sleep 10
  done
  return 1
}

say "# Prova de bloqueio de merge — repositório descartável"
say ""
say "- Executado em (UTC): $(date -u +%FT%TZ)"
say "- Repositório descartável: \`${REPO}\`"
say "- Ruleset de origem (somente leitura): \`${SOURCE}\` id \`${RULESET_ID}\`"

run "Cria o repositório descartável (público)" \
  gh repo create "$REPO" --public --description "Descartável: prova de bloqueio de merge (F56-06). Pode apagar." --add-readme || exit 1
git clone --quiet "https://github.com/${REPO}.git" "$WORK/repo" || exit 1
cd "$WORK/repo" || exit 1
git config user.name "proof-bot"
git config user.email "proof-bot@example.test"
mkdir -p .github/workflows
cat >.github/workflows/ci.yml <<'YML'
name: CI
on:
  push:
    branches: [main]
  pull_request:
permissions:
  contents: read
jobs:
  build-test:
    runs-on: ubuntu-latest
    steps: [{run: "echo build-test ok"}]
  quality:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - run: |
          if [ -f FAIL_QUALITY ]; then echo "quality vermelho de propósito"; exit 1; fi
          echo "quality ok"
  mutation:
    runs-on: ubuntu-latest
    steps: [{run: "echo mutation ok"}]
  clean-start:
    runs-on: ubuntu-latest
    steps: [{run: "echo clean-start ok"}]
  security:
    runs-on: ubuntu-latest
    steps: [{run: "echo security ok"}]
YML
git add -A && git commit --quiet -m "ci: workflow com os 5 jobs exigidos" && git push --quiet origin HEAD:main || exit 1

say ""
say "## 1. Ruleset copiado da \`main\` real"
gh api "repos/${SOURCE}/rulesets/${RULESET_ID}" \
  | jq '{name: "main-protect-proof", target, enforcement, bypass_actors, conditions, rules}' >"$WORK/ruleset.json"
say '```json'
jq -c '{enforcement, bypass_actors, rules: [.rules[] | {type, checks: [.parameters.required_status_checks[]?.context], strict: .parameters.strict_required_status_checks_policy, approvals: .parameters.required_approving_review_count}]}' "$WORK/ruleset.json" | tee -a "$OUT"
say '```'
run "Cria o ruleset no repositório descartável" \
  gh api "repos/${REPO}/rulesets" --method POST --input "$WORK/ruleset.json" --jq '{id,name,enforcement}' || exit 1

# Aguarda o run do push inicial para que os 5 checks existam no histórico da main.
for _ in $(seq 1 60); do
  concl="$(gh run list -R "$REPO" --branch main --limit 1 --json conclusion --jq '.[0].conclusion' 2>/dev/null)"
  [[ -n "$concl" ]] && break
  sleep 10
done
say ""
say "Run do push inicial na main: conclusão \`${concl:-desconhecida}\`"

say ""
say "## 2. PR com \`quality\` vermelho (FAIL_QUALITY presente)"
git switch -q -c proof/red
echo "violação sintética" >FAIL_QUALITY
git add FAIL_QUALITY && git commit -q -m "test: quality vermelho de propósito" && git push -q -u origin proof/red
RED_PR="$(gh pr create -R "$REPO" --base main --head proof/red --title "[NAO MERGEAR] quality vermelho" --body "Descartável." | grep -oE '[0-9]+$')"
say "PR vermelha: #${RED_PR}"
wait_checks "$RED_PR"
run "Checks da PR vermelha" gh pr checks "$RED_PR" -R "$REPO"
run "Estado de merge da PR vermelha" gh pr view "$RED_PR" -R "$REPO" --json mergeStateStatus,mergeable,statusCheckRollup \
  --jq '{mergeStateStatus, mergeable, checks: [.statusCheckRollup[] | {name, conclusion}]}'
run "Tentativa de merge da PR vermelha (esperado: recusada)" \
  gh api "repos/${REPO}/pulls/${RED_PR}/merge" --method PUT -f merge_method=merge
red_merge_rc=$?
state="$(gh pr view "$RED_PR" -R "$REPO" --json state --jq .state)"
say ""
say "Estado da PR vermelha após a tentativa: \`${state}\` (esperado: OPEN)"

say ""
say "## 3. Push direto, force push e deleção da \`main\` (esperado: recusados)"
git switch -q main
echo "push direto" >DIRECT.txt && git add DIRECT.txt && git commit -q -m "push direto"
run "Push direto na main" git push origin main
run "Force push na main" git push --force origin main
run "Deleção da main" git push origin --delete main

say ""
say "## 4. Controle: PR toda verde (apenas lê o estado; NÃO mergeia)"
git reset -q --hard origin/main
git switch -q -c proof/green
echo "mudança inofensiva" >GREEN.txt
git add GREEN.txt && git commit -q -m "docs: mudança inofensiva" && git push -q -u origin proof/green
GREEN_PR="$(gh pr create -R "$REPO" --base main --head proof/green --title "controle verde" --body "Descartável." | grep -oE '[0-9]+$')"
wait_checks "$GREEN_PR"
run "Checks da PR verde" gh pr checks "$GREEN_PR" -R "$REPO"
run "Estado de merge da PR verde" gh pr view "$GREEN_PR" -R "$REPO" --json mergeStateStatus,mergeable \
  --jq '{mergeStateStatus, mergeable}'

say ""
say "## 5. Encerramento"
gh pr close "$RED_PR" -R "$REPO" >/dev/null 2>&1
gh pr close "$GREEN_PR" -R "$REPO" >/dev/null 2>&1
run "Arquiva o repositório descartável" gh repo archive "$REPO" --yes
say ""
say "Para apagar: \`gh repo delete ${REPO} --yes\` (exige escopo delete_repo)."
if [[ "$red_merge_rc" -ne 0 && "$state" == "OPEN" ]]; then
  say "**Veredito: merge BLOQUEADO pelo check vermelho.**"
  exit 0
fi
say "**Veredito: o merge NÃO foi bloqueado — achado a investigar.**"
exit 1
