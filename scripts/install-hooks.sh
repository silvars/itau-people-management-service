#!/usr/bin/env bash
# Ativa os hooks versionados em .githooks/ neste clone (opcional; o CI não depende disto).
#   scripts/install-hooks.sh            instala
#   scripts/install-hooks.sh --remove   desinstala
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

if [[ "${1:-}" == "--remove" ]]; then
  git config --unset core.hooksPath || true
  echo "hooks desativados (core.hooksPath removido)"
  exit 0
fi

git config core.hooksPath .githooks
echo "hooks ativos: core.hooksPath=.githooks (pre-commit: Spotless e migrations imutáveis)"
