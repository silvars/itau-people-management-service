#!/usr/bin/env bash
# Migrations Flyway já publicadas (V*.sql) são imutáveis (salvaguarda S8, ADR-0005/0012).
#   scripts/check-migrations-immutable.sh [ref-base]      padrão: origin/main
#
# Reprova se, em relação ao ancestral comum com a base, uma V*.sql foi alterada, removida ou
# renomeada. Migrations novas são permitidas.
# Compara o ÍNDICE (o que já foi commitado + o que está staged), não o disco: é isso que entra no
# commit. Alterações apenas no disco, sem `git add`, não contam. No CI o índice é o próprio checkout.
# Saídas: 0 = ok, 1 = migration publicada alterada, 2 = não foi possível comparar.
# O CI é a verdade; o mesmo comando roda no pre-commit.
# Testes: scripts/test-check-migrations-immutable.sh
set -euo pipefail

DIR="infrastructure/src/main/resources/db/migration"
BASE="${1:-origin/main}"
ZERO="0000000000000000000000000000000000000000"

cd "$(git rev-parse --show-toplevel)"

if [[ "$BASE" == "$ZERO" ]]; then
  echo "base inexistente (primeiro push da branch): nada a comparar"
  exit 0
fi
if ! git rev-parse --verify --quiet "$BASE^{commit}" >/dev/null; then
  echo "erro: ref base '$BASE' não existe (rode 'git fetch origin' ou informe outra base)" >&2
  exit 2
fi
if ! MERGE_BASE="$(git merge-base "$BASE" HEAD)"; then
  echo "erro: sem ancestral comum entre '$BASE' e HEAD" >&2
  exit 2
fi

# --no-renames: um V*.sql renomeado aparece como remoção do nome publicado
CHANGED="$(git diff --cached --no-renames --name-status --diff-filter=MDT "$MERGE_BASE" -- "$DIR" | grep -E "/V[0-9]+__[^/]*\.sql" || true)"

if [[ -n "$CHANGED" ]]; then
  echo "FALHA: migration já publicada em '$BASE' foi alterada, removida ou renomeada:" >&2
  echo "$CHANGED" >&2
  echo "Migrations publicadas são imutáveis: crie uma nova V<n+1>__*.sql com a correção." >&2
  exit 1
fi
echo "OK: nenhuma migration publicada foi alterada (base: $BASE, ancestral: ${MERGE_BASE:0:7})"
