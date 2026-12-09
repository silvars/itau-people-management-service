#!/usr/bin/env bash
# Testes de scripts/kit-lint.py contra um kit de exemplo (fixture), isolado num
# diretório temporário — não toca o kit real em .claude/skills nem em docs/agent-kit.
#   scripts/test-kit-lint.sh
# Cada caso parte de um kit "bom" (2 skills, válidas e simétricas) e muda
# exatamente UMA coisa; kit-lint precisa reprovar (exit 1) com a mensagem
# esperada. O caso "bom" sem mutação precisa passar (exit 0). Sem isso, o
# kit-lint não está provado (phase-3-plan.md §0.7: "fixtures ruins que
# precisam falhar; sem isso o lint não é considerado verificado").
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LINT="$HERE/kit-lint.py"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

passed=0
failed=0

# ---------------------------------------------------------------------------
# Kit "bom": 2 skills de exemplo (sample-skill-a, sample-skill-b), simétricas,
# com os arquivos de apoio que o kit-lint precisa para resolver referências
# (ADR, achados F/O/L/G/Intervenção, índice, settings.json, Makefile, módulo
# Maven e script citados no bloco "Como validar").
# ---------------------------------------------------------------------------
new_fixture() {
  rm -rf "$WORK/repo"
  mkdir -p "$WORK/repo"
  cd "$WORK/repo" || exit 1

  mkdir -p .claude/skills/sample-skill-a .claude/skills/sample-skill-b
  mkdir -p docs/agent-kit docs/adr docs/ai-sessions docs/engineering
  mkdir -p scripts sample/src

  cat >.claude/skills/sample-skill-a/SKILL.md <<'EOF'
---
name: sample-skill-a
description: Skill de exemplo A, só para os testes do kit-lint (nunca usar fora de scripts/test-kit-lint.sh) — cobre `SampleService`, ADR-0001 e a skill B.
metadata:
  version: "1"
  owner: engineering
---

# sample-skill-a — skill de teste (fixture do kit-lint)

Problema: fixture de teste para o kit-lint, não uma skill real do projeto. Decisão de exemplo: ADR-0001 (`Proposta`).

## Quando aplicar
Só dentro do harness de teste do kit-lint, para provar que o kit-lint detecta violações reais em skills malformadas. Nunca use fora dos testes automatizados do próprio lint.

## Padrões (exemplos de teste)
1. Regra de exemplo citando `SampleService` (F1) e o alvo `make sample`.
2. Outra regra citando `scripts/sample.sh` e `L1`.

## Como validar
```bash
make sample
./mvnw -pl sample test
scripts/sample.sh
```

## Relação com outras skills
`sample-skill-b` (par simétrico desta fixture).

## Evoluir e manter
Fixture mantida só pelo harness de teste do kit-lint; não editar manualmente fora de um teste novo.
EOF

  cat >.claude/skills/sample-skill-b/SKILL.md <<'EOF'
---
name: sample-skill-b
description: Skill de exemplo B, só para os testes do kit-lint (nunca usar fora de scripts/test-kit-lint.sh) — par simétrico de `sample-skill-a`.
metadata:
  version: "1"
  owner: engineering
---

# sample-skill-b — skill de teste (fixture do kit-lint)

Problema: fixture de teste para o kit-lint, não uma skill real do projeto (O-1).

## Quando aplicar
Só dentro do harness de teste do kit-lint. Nunca use fora dos testes automatizados do próprio lint.

## Padrões (exemplos de teste)
1. Regra de exemplo citando `Intervenção 1` como evidência de teste.
2. Outra regra sem referência externa.

## Como validar
Roda o alvo `make sample`, que é todo o procedimento desta fixture de teste.
```bash
make sample
```

## Relação com outras skills
`sample-skill-a` (par simétrico desta fixture).

## Evoluir e manter
Fixture mantida só pelo harness de teste do kit-lint; não editar manualmente fora de um teste novo.
EOF

  cat >docs/agent-kit/sample-skill-a.md <<'EOF'
# Skill `sample-skill-a` — documentação de projeto (fixture de teste)

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência | O que prova | O que não prova |
|---|---|---|---|
| **R** | ADR-0001 (`Proposta`) | Decisão de exemplo existe | Nada sobre o kit real |
| **P** | F1 (achado de exemplo) | Fixture tem evidência tipo P | — |

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** Fixture de teste do kit-lint.
2. **Problema que resolve.** Nenhum (teste).
3. **Por que existe.** Provar o kit-lint com dado real.
4. **Por que este recorte.** Mínimo necessário para exercitar as regras.
5. **Por que não combinada.** N/A (fixture).
6. **Entradas e contexto.** Nenhuma.
7. **Procedimento.** N/A.
8. **Restrições.** Só usar em testes.
9. **Artefatos.** Nenhum.
10. **Critérios de qualidade.** `kit-lint` verde no caso "bom".
11. **Como verificar.** o harness de teste do kit-lint.
12. **Relação com outras skills.** `sample-skill-b`.
13. **ADRs e padrões.** ADR-0001.
14. **Como evolui.** Só com novo caso de teste do kit-lint.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação da fixture | R: ADR-0001. Fixture de teste, sem "falha da v1" |
EOF

  cat >docs/agent-kit/sample-skill-b.md <<'EOF'
# Skill `sample-skill-b` — documentação de projeto (fixture de teste)

## Fundamentação (phase-3-plan §0.5)
| Tipo | Evidência | O que prova | O que não prova |
|---|---|---|---|
| **N** | Derivada de necessidade de teste, não de falha real | Fixture tem evidência tipo N | Nada sobre o kit real |

## Os 14 itens (AGENT_EXECUTION §6)
1. **Nome e responsabilidade.** Fixture de teste do kit-lint.
2. **Problema que resolve.** Nenhum (teste).
3. **Por que existe.** Provar simetria de relações.
4. **Por que este recorte.** Mínimo necessário.
5. **Por que não combinada.** N/A (fixture).
6. **Entradas e contexto.** Nenhuma.
7. **Procedimento.** N/A.
8. **Restrições.** Só usar em testes.
9. **Artefatos.** Nenhum.
10. **Critérios de qualidade.** `kit-lint` verde no caso "bom".
11. **Como verificar.** o harness de teste do kit-lint.
12. **Relação com outras skills.** `sample-skill-a`.
13. **ADRs e padrões.** Nenhum.
14. **Como evolui.** Só com novo caso de teste do kit-lint.

## CHANGELOG
| Versão | Data | Mudança | Evidência de origem |
|---|---|---|---|
| 1 | 2026-12-09 | Criação da fixture | N: derivada de necessidade de teste |
EOF

  cat >docs/agent-kit/README.md <<'EOF'
# Índice de teste (fixture do kit-lint)

| Skill | Doc |
|---|---|
| [`sample-skill-a`](../../.claude/skills/sample-skill-a/SKILL.md) | [doc](sample-skill-a.md) |
| [`sample-skill-b`](../../.claude/skills/sample-skill-b/SKILL.md) | [doc](sample-skill-b.md) |
EOF

  cat >docs/adr/0001-sample-decision.md <<'EOF'
# ADR-0001 — Decisão de exemplo (fixture de teste)
Status: Proposta.
EOF

  cat >docs/ai-sessions/baseline-findings.md <<'EOF'
# Achados de exemplo (fixture de teste)
| F1 | Achado de exemplo | — | — | — |
EOF

  cat >docs/engineering/clean-code-lessons.md <<'EOF'
# Lições de exemplo (fixture de teste)
| L1 | Lição de exemplo | — | — | — |
EOF

  cat >docs/engineering/quality-gates.md <<'EOF'
# Gates de exemplo (fixture de teste)
**G1** gate de exemplo.
EOF

  cat >AI_USAGE.md <<'EOF'
# Diário de exemplo (fixture de teste)
- **O-1 — Ocorrência de exemplo.** Registrada só para o teste do kit-lint.

### Intervenção 1 — Intervenção de exemplo (fixture de teste)
Registrada só para o teste do kit-lint.
EOF

  cat >Makefile <<'EOF'
.PHONY: sample
sample:
	@echo sample
EOF

  cat >scripts/sample.sh <<'EOF'
#!/usr/bin/env bash
echo sample
EOF
  chmod +x scripts/sample.sh

  cat >sample/pom.xml <<'EOF'
<project><modelVersion>4.0.0</modelVersion></project>
EOF

  cat >sample/src/Main.java <<'EOF'
class SampleService {}
EOF

  cat >.claude/settings.json <<'EOF'
{
  "permissions": {
    "allow": ["Bash(./mvnw *)"],
    "ask": [],
    "deny": [
      "Read(*.env)",
      "Bash(git add -f)",
      "Bash(gh pr merge)",
      "Bash(gh api *merge*)",
      "Bash(git merge)"
    ]
  }
}
EOF
}

run_lint() {
  python3 "$LINT" --root "$WORK/repo" >"$WORK/out" 2>&1
}

expect_fail() { # descricao, grep-pattern-esperado
  local description="$1"
  local pattern="$2"
  run_lint
  local rc=$?
  if [[ "$rc" -ne 0 ]] && grep -qE "$pattern" "$WORK/out"; then
    passed=$((passed + 1))
    echo "  ok    $description (exit $rc, mensagem encontrada)"
  else
    failed=$((failed + 1))
    echo "  FALHA $description: esperado exit != 0 e mensagem '$pattern' (exit obtido: $rc)"
    sed 's/^/        | /' "$WORK/out"
  fi
}

expect_pass() { # descricao
  local description="$1"
  run_lint
  local rc=$?
  if [[ "$rc" -eq 0 ]]; then
    passed=$((passed + 1))
    echo "  ok    $description (exit 0)"
  else
    failed=$((failed + 1))
    echo "  FALHA $description: esperado exit 0, obtido $rc"
    sed 's/^/        | /' "$WORK/out"
  fi
}

echo "== caso bom (sem mutação)"
new_fixture
expect_pass "kit de exemplo, sem violação, passa"

echo "== frontmatter"
new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-a/SKILL.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace(
    "description: Skill de exemplo A, só para os testes do kit-lint (nunca usar fora de scripts/test-kit-lint.sh) — cobre `SampleService`, ADR-0001 e a skill B.",
    "description: nota: isto quebra o YAML porque tem dois-pontos e espaço dentro do escalar simples",
)
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "YAML inválido (': ' em escalar simples)" "não é YAML válido"

new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-a/SKILL.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace("name: sample-skill-a", "name: nome-errado", 1)
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "'name' divergente da pasta" "não corresponde à pasta"

new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-a/SKILL.md" <<'PYEOF'
import sys, re
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = re.sub(r"description:.*\n", "", text, count=1)
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "skill sem 'description'" "'description' ausente"

echo "== referências"
new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-a/SKILL.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace(
    "## Evoluir e manter",
    "Cita uma decisão inexistente: ADR-9999.\n\n## Evoluir e manter",
    1,
)
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "ADR citada que não existe" "ADR-9999 citada"

new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-a/SKILL.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace(
    "## Evoluir e manter",
    "Cita um símbolo inexistente: `NonExistentServiceXyz`.\n\n## Evoluir e manter",
    1,
)
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "identificador citado que não existe em lugar nenhum do repositório" "não resolve em nenhum lugar do repositório"

echo "== comandos"
new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-a/SKILL.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace("make sample", "make alvo-inexistente")
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "comando cita alvo de Makefile inexistente" "alvo 'make alvo-inexistente' inexistente"

echo "== índice"
new_fixture
python3 - "$WORK/repo/docs/agent-kit/README.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.split("| [`sample-skill-b`")[0]
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "skill ausente do índice" "não está no índice"

echo "== settings.json"
new_fixture
python3 - "$WORK/repo/.claude/settings.json" <<'PYEOF'
import sys, json
path = sys.argv[1]
data = json.load(open(path, encoding="utf-8"))
data["permissions"]["deny"] = [d for d in data["permissions"]["deny"] if "git merge" not in d]
json.dump(data, open(path, "w", encoding="utf-8"))
PYEOF
expect_fail "regra de segurança obrigatória ausente em settings.json" "não contém nenhuma regra com 'git merge'"

echo "== tamanho"
new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-a/SKILL.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace("## Evoluir e manter", ("linha de enchimento\n" * 160) + "\n## Evoluir e manter")
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "SKILL.md acima do limite de linhas" "acima do limite de 150"

echo "== estrutura"
new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-a/SKILL.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace(
    "## Relação com outras skills\n`sample-skill-b` (par simétrico desta fixture).",
    "## Relação com outras skills\n.",
)
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "seção obrigatória vazia/curta demais" "vazia ou curta demais"

echo "== CHANGELOG"
new_fixture
python3 - "$WORK/repo/docs/agent-kit/sample-skill-a.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace(
    "| 1 | 2026-12-09 | Criação da fixture | R: ADR-0001. Fixture de teste, sem \"falha da v1\" |",
    "| 1 | 2026-12-09 | Criação da fixture | |",
)
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "linha de CHANGELOG sem evidência de origem" "sem 'Evidência de origem' preenchida"

echo "== simetria"
new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-b/SKILL.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace(
    "## Relação com outras skills\n`sample-skill-a` (par simétrico desta fixture).",
    "## Relação com outras skills\nNenhuma relação citada nesta versão da fixture.",
)
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "relação assimétrica entre skills" "relação assimétrica"

echo "== achado sem evidência rastreável"
new_fixture
python3 - "$WORK/repo/.claude/skills/sample-skill-a/SKILL.md" <<'PYEOF'
import sys
path = sys.argv[1]
text = open(path, encoding="utf-8").read()
text = text.replace("2. Outra regra citando `scripts/sample.sh` e `L1`.", "2. Outra regra citando `scripts/sample.sh` e F999 (achado inventado).")
open(path, "w", encoding="utf-8").write(text)
PYEOF
expect_fail "identificador de achado sem evidência rastreável" "identificador de achado 'F999' não aparece"

echo
echo "$passed passaram, $failed falharam"
[[ "$failed" -eq 0 ]]
