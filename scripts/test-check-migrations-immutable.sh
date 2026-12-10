#!/usr/bin/env bash
# Testes de scripts/check-migrations-immutable.sh num repositório Git temporário (não toca o seu clone).
#   scripts/test-check-migrations-immutable.sh
# Cada caso cria um repositório com a migration V1 publicada em `main`, aplica uma alteração e confere
# o código de saída do script: 0 = permitido, 1 = migration publicada alterada, 2 = base não resolvida.
set -uo pipefail

SCRIPT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/check-migrations-immutable.sh"
DIR="infrastructure/src/main/resources/db/migration"
V1="$DIR/V1__create_departments.sql"
EDIT_MARKER="-- editada"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

passed=0
failed=0

new_repo() { # cria o repositório com V1 e V2 em main e uma branch de trabalho
  rm -rf "$WORK/repo"
  mkdir -p "$WORK/repo"
  cd "$WORK/repo" || exit 1
  git init -q
  git config user.name teste
  git config user.email teste@example.com
  git config commit.gpgsign false
  git checkout -q -b main
  mkdir -p "$DIR"
  echo "create table departments (id int);" >"$V1"
  echo "alter table departments add column name text;" >"$DIR/V2__add_name.sql"
  git add -A
  git commit -q -m "base"
  git checkout -q -b feature
}

expect() { # descricao, codigo-esperado, [argumentos do script]
  local description="$1"
  local expected="$2"
  shift 2
  "$SCRIPT" "$@" >"$WORK/out" 2>&1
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

echo "== sem alterações"
new_repo
expect "nenhuma alteração é permitida" 0 main

echo "== staged"
new_repo
echo "$EDIT_MARKER" >>"$V1"
git add "$V1"
expect "edição staged de migration existente" 1 main

new_repo
git rm -q "$V1"
expect "remoção staged de migration existente" 1 main

new_repo
git mv "$V1" "$DIR/V1__renamed.sql"
expect "renomeação staged de migration existente" 1 main

new_repo
echo "$EDIT_MARKER" >>"$V1"
git add "$V1"
git show HEAD:"$V1" >"$V1"
expect "edição staged mesmo com o arquivo restaurado no disco" 1 main

new_repo
git rm -q --cached "$V1"
expect "remoção staged do índice (arquivo mantido no disco)" 1 main

new_repo
echo "create index i on departments (id);" >"$DIR/V3__add_index.sql"
git add "$DIR/V3__add_index.sql"
expect "migration nova staged é permitida" 0 main

echo "== committed"
new_repo
echo "$EDIT_MARKER" >>"$V1"
git commit -q -am "edita V1"
expect "migration existente alterada em commit" 1 main

new_repo
git rm -q "$V1"
git commit -q -m "remove V1"
expect "migration existente removida em commit" 1 main

new_repo
echo "create index i on departments (id);" >"$DIR/V3__add_index.sql"
git add -A
git commit -q -m "nova migration"
expect "migration nova em commit é permitida" 0 main

new_repo
echo "$EDIT_MARKER" >>"$V1"
git commit -q -am "edita V1"
git show main:"$V1" >"$V1"
git commit -q -am "restaura conteúdo original de V1"
expect "alteração desfeita em commit posterior (conteúdo final igual à base) é permitida" 0 main

echo "== não staged"
new_repo
echo "$EDIT_MARKER" >>"$V1"
expect "edição apenas no disco, sem staged, não entra no commit" 0 main

echo "== base"
new_repo
expect "base inexistente falha de forma segura" 2 refs/heads/nao-existe
expect "base vazia de commit (zeros) não tem o que comparar" 0 0000000000000000000000000000000000000000

new_repo
echo "$EDIT_MARKER" >>"$V1"
git add "$V1"
expect "base inexistente falha mesmo com migration alterada" 2 refs/heads/nao-existe

echo
echo "$passed passaram, $failed falharam"
[[ "$failed" -eq 0 ]]
