#!/usr/bin/env python3
"""kit-lint — valida o Agent Engineering Kit (skills, docs, settings.json).

Só biblioteca padrão do Python (nenhuma dependência externa). Ver
docs/engineering/phase-3-plan.md §0.7 (grupos de verificação exigidos) e
docs/agent-kit/README.md §9 (requisitos detalhados) para a origem de cada
regra abaixo. Nenhuma regra aqui é inventada: cada uma aponta, em comentário,
para o trecho do plano ou achado que a motiva.

Uso:
    python3 scripts/kit-lint.py [--root DIR] [--quiet]

Saída: cada violação bloqueante é uma linha "ERROR <origem>: <mensagem>";
avisos não bloqueantes são "WARN <origem>: <mensagem>". O exit code é 1 se
houver pelo menos um ERROR, senão 0. Determinístico: não depende de rede,
hora do sistema ou ordem de iteração do sistema de arquivos (listas são
ordenadas antes de processar).

Limite explícito (documentar, não esconder): isto prova que referências e
comandos citados *existem*; não prova que o comando funciona nem que a
conclusão da skill está certa (mesma ressalva já registrada em
docs/agent-kit/README.md §6.1).
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

# ---------------------------------------------------------------------------
# Constantes (cada uma com a origem documental)
# ---------------------------------------------------------------------------

# phase-3-plan.md §3.5 / agent-kit-plan.md §6: "description ≤ 1.536 caracteres"
# (limite de listagem do Claude Code, citado em docs/agent-kit/README.md §6).
MAX_DESCRIPTION_CHARS = 1536

# Diretório do Agent Engineering Kit (skills e settings.json), usado em mais
# de um ponto deste lint — constante para evitar duplicação (SonarCloud
# shell:S1192 / python:S1192).
CLAUDE_DIR = ".claude"

# Prefixos de URL absoluta: um link/token com um destes não é um caminho
# relativo a resolver no repositório.
URL_PREFIXES = ("http://", "https://")

# phase-3-plan.md §3.5 e agent-kit-plan.md §6: "SKILL.md ≤ ~150 linhas".
MAX_SKILL_LINES = 150

# phase-3-plan.md §0.7 ("seções obrigatórias... não vazias e com tamanho
# mínimo"). Abaixo disso a seção é tratada como "vazia" para fins de lint.
MIN_SECTION_CHARS = 30

# Seções obrigatórias por §0.6 (itens 2, 3, 5, 6): quando aplicar / quando não,
# relação com outras skills, como validar, como evoluir. Casamento por
# substring porque o cabeçalho varia ("Como validar" x "Como validar o uso
# desta skill"), mas o texto precisa estar presente nas 8 skills reais.
REQUIRED_SECTION_SUBSTRINGS = [
    "Quando aplicar",
    "Como validar",
    "Relação com outras skills",
    "Evoluir e manter",
]

# AGENT_EXECUTION.md §6 / phase-3-plan.md §0.6: os 14 itens do documento de
# projeto de cada skill.
REQUIRED_NUMBERED_ITEMS = 14

# Uma skill com esta palavra na sua própria seção de relação fica isenta de
# listar cada skill individualmente (ela é apontada por todas, não aponta
# para todas) — é o caso documentado de `testing-and-verification`
# ("Transversal: todas apontam para cá").
TRANSVERSAL_MARKER = "transversal"

# phase-3-plan.md §0.7 ("settings.json com os ask/deny exigidos") e as
# decisões do autor registradas em docs/agent-kit/data-and-permissions.md e
# AI_USAGE.md (Intervenção 8, O-26; correção de 2026-12-09 11:06 sobre
# `git merge`): estas entradas de `deny` são obrigatórias.
REQUIRED_DENY_SUBSTRINGS = [
    "Read(*.env)",
    "git add -f",
    "gh pr merge",
    "gh api *merge*",
    "git merge",
]

# Menções documentadas como intencionalmente inexistentes (futuro da Fase 4,
# S11) ou já removidas (prova negativa de uma validação anterior). Ver
# docs/agent-kit/README.md §6.1. Qualquer novo item desta lista precisa da
# mesma justificativa — não é para "silenciar" falha real.
INTENTIONALLY_NONEXISTENT = {
    "docs/api/openapi.json",
    "application/problem+json",
    "TmpNow.java",
    "TMP_UNMAPPED_CODE",
}

# Prefixos de identificador de achado/decisão citados pelas skills e seus
# documentos. Cada prefixo resolve num conjunto fixo de arquivos "fonte da
# verdade" (não os próprios arquivos do kit, para não validar contra si
# mesmo). Ver baseline-findings.md (F#), AI_USAGE.md (O-#, Intervenção N),
# docs/engineering/clean-code-lessons.md (L#) e quality-gates.md (G#).
ID_SOURCES = {
    "F": ["docs/ai-sessions/baseline-findings.md"],
    "O": ["AI_USAGE.md"],
    "L": ["docs/engineering/clean-code-lessons.md"],
    "G": ["docs/engineering/quality-gates.md"],
}

CODE_FENCE_RE = re.compile(r"```.*?```", re.DOTALL)
INLINE_CODE_RE = re.compile(r"`([^`\n]+)`")
MD_LINK_RE = re.compile(r"\[[^\]]*\]\(([^)\s]+)\)")
HEADING_RE = re.compile(r"^(#+)\s+")
ADR_RE = re.compile(r"\bADR-(\d{4})\b")
FINDING_ID_RE = re.compile(r"\b([FOLG])-?(\d+)\b")
INTERVENTION_RE = re.compile(r"Intervenç(?:ão|oes)\s+(\d+)|\bInt\.?\s*(\d+)\b")
# Identificador "tipo classe": tem pelo menos uma transição minúscula->maiúscula
# (camelCase/PascalCase interno) — exclui palavras comuns capitalizadas
# (Spring, Docker, Flyway) que não são símbolos do projeto.
CAMEL_IDENTIFIER_RE = re.compile(r"\b[A-Za-z][A-Za-z0-9]*\b")
HUMP_RE = re.compile(r"[a-z][A-Z]")
FILE_EXT_RE = re.compile(r"\.(java|sql|sh|yml|yaml|json|md|xml)$")


@dataclass
class Report:
    errors: list[str] = field(default_factory=list)
    warnings: list[str] = field(default_factory=list)

    def error(self, origin: str, message: str) -> None:
        self.errors.append(f"ERROR {origin}: {message}")

    def warn(self, origin: str, message: str) -> None:
        self.warnings.append(f"WARN {origin}: {message}")

    def lines(self) -> list[str]:
        return sorted(self.errors) + sorted(self.warnings)

    def ok(self) -> bool:
        return not self.errors


# ---------------------------------------------------------------------------
# Parser YAML mínimo e real para o frontmatter das skills
# ---------------------------------------------------------------------------
#
# Não é um parser YAML completo (sem âncoras, tags, fluxo, multi-documento).
# É um parser real do subconjunto em uso (mapeamento de bloco, até 1 nível de
# aninhamento, escalares simples/com aspas), que aplica a regra real da
# especificação YAML 1.2 §7.3.3 (estilo "plain"): um escalar simples não pode
# conter ": " (dois-pontos seguido de espaço) nem terminar em ":", porque
# isso é o indicador de valor de mapeamento. É exatamente a classe de erro
# registrada como O-31 (AI_USAGE.md): um `description` com "`: `" dentro do
# valor quebrava o YAML real ("mapping values are not allowed here"), mas
# passava num verificador por regex. Por isso este parser rejeita, não só
# "aceita porque tem `key: value`".


class YamlError(Exception):
    pass


def _parse_scalar(raw: str) -> str:
    value = raw.strip()
    if len(value) >= 2 and value[0] == '"' and value[-1] == '"':
        # Regras mínimas de aspas duplas: \" e \\ escapados; não cobre \u etc.
        inner = value[1:-1]
        return inner.replace('\\"', '"').replace("\\\\", "\\")
    if len(value) >= 2 and value[0] == "'" and value[-1] == "'":
        # Aspas simples em YAML: '' dentro da string é um ' literal.
        inner = value[1:-1]
        return inner.replace("''", "'")
    # Escalar simples (plain): a regra central do YAML 1.2 §7.3.3 — ": " ou
    # ":" no fim não são permitidos dentro de um escalar simples em contexto
    # de bloco, porque colidem com o indicador de mapeamento.
    if ": " in value or value.endswith(":"):
        raise YamlError(
            "escalar simples contém ': ' ou termina em ':' — isto não é YAML "
            "válido (YAML 1.2 §7.3.3; o valor precisa de aspas). "
            f"Valor: {value!r}"
        )
    if value[:1] in {"[", "{", "&", "*", "!", "|", ">", "%", "@", "#"}:
        raise YamlError(
            f"escalar simples não pode começar com {value[:1]!r} sem aspas "
            "(indicador YAML reservado)."
        )
    return value


def _parse_nested_mapping(lines: list[str], start: int) -> tuple[dict, int]:
    """Lê o mapeamento aninhado (indentado com 2 espaços) a partir de `start`.

    Retorna o dict aninhado e o índice da próxima linha não consumida.
    """
    n = len(lines)
    nested: dict = {}
    i = start
    while i < n and (lines[i].startswith("  ") or not lines[i].strip()):
        sub = lines[i]
        if not sub.strip():
            i += 1
            continue
        if ":" not in sub:
            raise YamlError(f"linha sem ':' em mapeamento aninhado: {sub!r}")
        sub_key, _, sub_rest = sub.strip().partition(":")
        nested[sub_key.strip()] = _parse_scalar(sub_rest)
        i += 1
    return nested, i


def parse_frontmatter_yaml(text: str) -> dict:
    """Interpreta o bloco YAML entre os dois `---` como mapeamento de bloco.

    Levanta YamlError se o conteúdo não respeitar a gramática mínima
    suportada (ver docstring do módulo). Retorna um dict; `metadata` vira um
    dict aninhado quando usa o formato `chave:\n  sub: valor`.
    """
    lines = text.split("\n")
    result: dict = {}
    i = 0
    n = len(lines)
    while i < n:
        line = lines[i]
        if not line.strip():
            i += 1
            continue
        if line.startswith((" ", "\t")):
            raise YamlError(f"indentação inesperada no nível raiz: {line!r}")
        if ":" not in line:
            raise YamlError(f"linha sem ':' no nível raiz: {line!r}")
        key, _, rest = line.partition(":")
        key = key.strip()
        if not key:
            raise YamlError(f"chave vazia na linha: {line!r}")
        rest = rest.strip()
        if rest == "":
            # Mapeamento aninhado: linhas seguintes indentadas com 2 espaços.
            nested, i = _parse_nested_mapping(lines, i + 1)
            result[key] = nested
            continue
        result[key] = _parse_scalar(rest)
        i += 1
    return result


def extract_frontmatter(text: str) -> tuple[str | None, str]:
    """Separa o frontmatter (entre os dois `---`) do corpo. None se ausente."""
    if not text.startswith("---"):
        return None, text
    parts = text.split("\n")
    if parts[0].strip() != "---":
        return None, text
    for idx in range(1, len(parts)):
        if parts[idx].strip() == "---":
            front = "\n".join(parts[1:idx])
            body = "\n".join(parts[idx + 1 :])
            return front, body
    return None, text


# ---------------------------------------------------------------------------
# Utilidades de Markdown
# ---------------------------------------------------------------------------


def strip_code_fences(body: str) -> str:
    return CODE_FENCE_RE.sub("", body)


def _fenced_code_mask(lines: list[str]) -> list[bool]:
    """True nas linhas dentro de um bloco ```...```, para não confundir um
    comentário '# ...' de um script citado com um heading Markdown (bug real
    encontrado ao rodar este lint em secure-data-handling/SKILL.md: o bloco
    bash tem linhas '# 1. ...' que o regex de heading casava como título)."""
    mask = []
    inside = False
    for line in lines:
        if line.strip().startswith("```"):
            mask.append(True)
            inside = not inside
            continue
        mask.append(inside)
    return mask


def iter_sections(body: str) -> list[tuple[int, str, str]]:
    """Retorna [(nível, título, conteúdo-até-o-próximo-heading-do-mesmo-nível)]."""
    lines = body.split("\n")
    code_mask = _fenced_code_mask(lines)
    headings = []
    for idx, line in enumerate(lines):
        if code_mask[idx]:
            continue
        m = HEADING_RE.match(line)
        if m:
            headings.append((idx, len(m.group(1)), line[m.end() :].strip()))
    sections = []
    for pos, (idx, level, title) in enumerate(headings):
        end = len(lines)
        for next_idx, next_level, _ in headings[pos + 1 :]:
            if next_level <= level:
                end = next_idx
                break
        content = "\n".join(lines[idx + 1 : end])
        sections.append((level, title, content))
    return sections


def extract_backtick_tokens(prose: str) -> list[str]:
    return [m.group(1).strip() for m in INLINE_CODE_RE.finditer(prose)]


def extract_md_links(prose: str) -> list[str]:
    return [m.group(1) for m in MD_LINK_RE.finditer(prose)]


def extract_fenced_blocks(body: str, lang: str | None = None) -> list[str]:
    blocks = []
    for m in re.finditer(r"```([^\n`]*)\n(.*?)```", body, re.DOTALL):
        if lang is None or m.group(1).strip() == lang:
            blocks.append(m.group(2))
    return blocks


# ---------------------------------------------------------------------------
# Resolução de referências
# ---------------------------------------------------------------------------


def path_exists(root: Path, candidate: str) -> bool:
    candidate = candidate.split("#", 1)[0].strip()
    if not candidate:
        return False
    cleaned = candidate.rstrip(".,;:)")
    cleaned = cleaned.lstrip("./") if cleaned.startswith("./") else cleaned
    try:
        return (root / cleaned).exists()
    except OSError:
        return False


_REPO_TEXT_CACHE: dict[Path, str] = {}


def repo_text_excluding_kit(root: Path) -> str:
    """Concatena o texto de todo o repositório, exceto os arquivos do próprio
    kit (.claude/skills, docs/agent-kit) e diretórios de build/VCS, para
    checar se um identificador citado existe em código/doc *real*, não só na
    própria skill que o cita (prova negativa descrita em
    docs/agent-kit/README.md §6.1: `NonExistentServiceXyz` falha mesmo
    citado, porque só existe dentro da skill que o cita)."""
    if root in _REPO_TEXT_CACHE:
        return _REPO_TEXT_CACHE[root]
    skip_dirs = {
        ".git",
        "target",
        "node_modules",
        CLAUDE_DIR,
        "docs",
    }
    allow_doc_dirs = {"adr", "engineering", "ai-sessions"}
    chunks = []
    for path in sorted(root.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(root)
        parts = rel.parts
        if not parts:
            continue
        top = parts[0]
        if top == "docs":
            if len(parts) < 2 or parts[1] not in allow_doc_dirs:
                continue
        elif top in skip_dirs:
            continue
        try:
            chunks.append(path.read_text(encoding="utf-8", errors="ignore"))
        except OSError:
            continue
    text = "\n".join(chunks)
    _REPO_TEXT_CACHE[root] = text
    return text


def _strip_quotes(token: str) -> str:
    if len(token) >= 2 and token[0] == token[-1] and token[0] in {'"', "'"}:
        return token[1:-1]
    return token


def looks_like_reference(token: str) -> bool:
    """Decide se um token entre crases vale a checagem de existência.

    Propositalmente **não** verifica caminhos abreviados/ilustrativos do tipo
    `organization/usecase/CreateDepartment` (convenção real e consistente nas
    7 skills: encurtar o caminho completo do pacote Java por legibilidade) —
    só o `basename` com extensão reconhecida ou um identificador isolado
    (classe/método, sem espaço) são checados. Isto evita o falso positivo
    encontrado ao rodar este lint pela 1ª vez contra o kit real."""
    token = _strip_quotes(token)
    if token in INTENTIONALLY_NONEXISTENT:
        return True
    if any(ch.isspace() for ch in token):
        return False  # frase/trecho ilustrativo, não uma referência única
    if "*" in token or "<" in token or ">" in token:
        return False  # padrão glob (`useCases*`) ou placeholder (`<slug>`)
    if token.startswith("-"):
        return False  # flag de linha de comando (`-DskipTests`), não identificador
    if token.startswith(URL_PREFIXES):
        return False
    if FILE_EXT_RE.search(token):
        return True  # nome de arquivo (com ou sem caminho), extensão reconhecida
    if "/" in token:
        return False  # caminho abreviado ilustrativo; não é um caminho real a checar
    head = token.lstrip("@").split("(", 1)[0].split(".", 1)[0]
    return bool(HUMP_RE.search(head))


def reference_resolves(root: Path, token: str, cache: dict[str, bool]) -> bool:
    token = _strip_quotes(token)
    if token in INTENTIONALLY_NONEXISTENT:
        return True  # aceito como "intencionalmente inexistente" (ver INTENTIONALLY_NONEXISTENT)
    if token in cache:
        return cache[token]
    candidate = token.split("(", 1)[0].strip().rstrip(".,;:")
    if FILE_EXT_RE.search(candidate):
        basename = candidate.rsplit("/", 1)[-1]
        resolved = path_exists(root, candidate) or any(root.rglob(basename))
    else:
        # identificador isolado (sem caminho): existe em algum lugar do
        # repositório fora do próprio kit? (prova negativa documentada em
        # docs/agent-kit/README.md §6.1 — `NonExistentServiceXyz` não existe
        # em lugar nenhum além da própria citação)
        head = candidate.lstrip("@").split(".", 1)[0]
        # Substring simples (sem \b): \b falha quando o token começa com um
        # caractere não alfanumérico (ex.: `@RestControllerAdvice`), porque
        # não há transição \w/\W no início do próprio símbolo não-\w.
        resolved = head in repo_text_excluding_kit(root)
    cache[token] = resolved
    return resolved


# ---------------------------------------------------------------------------
# Validação de comandos citados em blocos "Como validar"
# ---------------------------------------------------------------------------


def _validate_maven_modules_cited(root: Path, line: str, origin: str, report: Report) -> None:
    for m in re.finditer(r"\./mvnw[^\n]*?-pl\s+([\w,.\-]+)", line):
        modules = m.group(1).split(",")
        for module in modules:
            module = module.strip()
            if not module or module == "app":
                if not (root / "app" / "pom.xml").exists():
                    report.error(origin, f"módulo Maven 'app' citado não existe em {root}")
                continue
            if not (root / module / "pom.xml").exists():
                report.error(
                    origin,
                    f"comando cita módulo Maven '{module}' sem {module}/pom.xml",
                )


def _validate_make_targets_cited(root: Path, line: str, origin: str, report: Report) -> None:
    for m in re.finditer(r"\bmake\s+([a-zA-Z][\w-]*)", line):
        target = m.group(1)
        makefile = root / "Makefile"
        if not makefile.exists():
            report.error(origin, f"comando cita 'make {target}' mas não há Makefile em {root}")
            continue
        text = makefile.read_text(encoding="utf-8", errors="ignore")
        if not re.search(rf"^{re.escape(target)}:", text, re.MULTILINE):
            report.error(origin, f"comando cita alvo 'make {target}' inexistente no Makefile")


def _validate_shell_scripts_cited(root: Path, line: str, origin: str, report: Report) -> None:
    for m in re.finditer(r"\bscripts/([\w.\-]+\.sh)\b", line):
        script = root / "scripts" / m.group(1)
        if not script.exists():
            report.error(origin, f"comando cita script inexistente: scripts/{m.group(1)}")


def validate_commands(root: Path, commands_text: str, origin: str, report: Report) -> None:
    for raw_line in commands_text.split("\n"):
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        _validate_maven_modules_cited(root, line, origin, report)
        _validate_make_targets_cited(root, line, origin, report)
        _validate_shell_scripts_cited(root, line, origin, report)


# ---------------------------------------------------------------------------
# Validação de uma skill (.claude/skills/<nome>/SKILL.md)
# ---------------------------------------------------------------------------


@dataclass
class SkillInfo:
    name: str
    path: Path
    frontmatter: dict
    body: str
    relation_section: str
    is_transversal: bool


def _validate_frontmatter_fields(frontmatter: dict, skill_dir: Path, origin: str, report: Report) -> None:
    name = frontmatter.get("name")
    if not name:
        report.error(origin, "campo 'name' ausente no frontmatter")
    elif name != skill_dir.name:
        report.error(
            origin, f"'name: {name}' no frontmatter não corresponde à pasta '{skill_dir.name}'"
        )

    description = frontmatter.get("description")
    if not description or not str(description).strip():
        report.error(origin, "campo 'description' ausente ou vazio no frontmatter")
    else:
        if len(description) > MAX_DESCRIPTION_CHARS:
            report.error(
                origin,
                f"'description' com {len(description)} caracteres, "
                f"acima do limite de {MAX_DESCRIPTION_CHARS}",
            )
        if "<" in description or ">" in description:
            report.error(origin, "'description' contém '<' ou '>' (não permitido)")

    metadata = frontmatter.get("metadata")
    if not isinstance(metadata, dict) or not metadata.get("version") or not metadata.get("owner"):
        report.error(origin, "'metadata.version' e 'metadata.owner' são obrigatórios")


def _validate_skill_sections(body: str, origin: str, report: Report) -> str:
    """Valida H1 e seções obrigatórias; retorna o conteúdo da seção de relação
    com outras skills (vazio se a seção não existir)."""
    if not re.search(r"^#\s+\S", body, re.MULTILINE):
        report.error(origin, "corpo sem título H1")

    sections = iter_sections(body)
    section_by_title = {title: content for _, title, content in sections if _ == 2}
    for required in REQUIRED_SECTION_SUBSTRINGS:
        matches = [
            content for title, content in section_by_title.items() if required in title
        ]
        if not matches:
            report.error(origin, f"seção obrigatória ausente (contendo '{required}')")
            continue
        content = matches[0]
        if len(content.strip()) < MIN_SECTION_CHARS:
            report.error(
                origin,
                f"seção '{required}' vazia ou curta demais "
                f"(< {MIN_SECTION_CHARS} caracteres de conteúdo)",
            )

    for title, content in section_by_title.items():
        if "Relação com outras skills" in title:
            return content
    return ""


def _validate_cross_references(
    root: Path, base_dir: Path, prose: str, origin: str, report: Report
) -> None:
    """Valida referências entre crases, links relativos e citações de ADR e
    de achados (F/O/L/G, Intervenção N). Usado tanto para SKILL.md quanto
    para o documento de projeto (docs/agent-kit/<nome>.md)."""
    ref_cache: dict[str, bool] = {}
    for token in extract_backtick_tokens(prose):
        if not looks_like_reference(token):
            continue
        if not reference_resolves(root, token, ref_cache):
            report.error(origin, f"referência não resolve em nenhum lugar do repositório: `{token}`")

    for link in extract_md_links(prose):
        if link.startswith(URL_PREFIXES):
            continue
        target = link.split("#", 1)[0]
        if target and not path_exists(base_dir, target):
            report.error(origin, f"link relativo não resolve: {link}")

    for m in ADR_RE.finditer(prose):
        number = m.group(1)
        if not list((root / "docs" / "adr").glob(f"{number}-*.md")):
            report.error(origin, f"ADR-{number} citada, mas docs/adr/{number}-*.md não existe")

    validate_finding_ids(root, prose, origin, report)


def validate_skill(root: Path, skill_dir: Path, report: Report) -> SkillInfo | None:
    skill_md = skill_dir / "SKILL.md"
    origin = str(skill_md.relative_to(root))
    if not skill_md.exists():
        report.error(str(skill_dir.relative_to(root)), "SKILL.md ausente")
        return None
    text = skill_md.read_text(encoding="utf-8")

    front_text, body = extract_frontmatter(text)
    if front_text is None:
        report.error(origin, "frontmatter ausente (esperado bloco '---' no início do arquivo)")
        return None
    try:
        frontmatter = parse_frontmatter_yaml(front_text)
    except YamlError as exc:
        report.error(origin, f"frontmatter não é YAML válido: {exc}")
        return None

    _validate_frontmatter_fields(frontmatter, skill_dir, origin, report)

    non_blank_lines = [line for line in text.split("\n") if line.strip()]
    if len(non_blank_lines) > MAX_SKILL_LINES:
        report.error(
            origin,
            f"SKILL.md com {len(non_blank_lines)} linhas não vazias, "
            f"acima do limite de {MAX_SKILL_LINES} (phase-3-plan.md §3.5)",
        )

    relation_section = _validate_skill_sections(body, origin, report)
    is_transversal = TRANSVERSAL_MARKER in relation_section.lower()

    prose = strip_code_fences(body)
    _validate_cross_references(root, skill_md.parent, prose, origin, report)

    for block in extract_fenced_blocks(body):
        if re.search(r"\./mvnw|make\s+\w|scripts/", block):
            validate_commands(root, block, origin, report)

    return SkillInfo(
        name=skill_dir.name,
        path=skill_md,
        frontmatter=frontmatter,
        body=body,
        relation_section=relation_section,
        is_transversal=is_transversal,
    )


def _validate_finding_id_tokens(root: Path, prose: str, origin: str, report: Report) -> None:
    for m in FINDING_ID_RE.finditer(prose):
        letter, number = m.group(1), m.group(2)
        token = f"{letter}{number}" if letter != "O" else f"O-{number}"
        sources = ID_SOURCES[letter]
        found = False
        for rel in sources:
            source_path = root / rel
            if not source_path.exists():
                continue
            text = source_path.read_text(encoding="utf-8", errors="ignore")
            pattern = re.escape(token)
            if re.search(rf"\b{pattern}\b", text):
                found = True
                break
        if not found:
            report.error(
                origin,
                f"identificador de achado '{token}' não aparece em {sources} "
                "(citação sem evidência rastreável)",
            )


def _validate_intervention_mentions(root: Path, prose: str, origin: str, report: Report) -> None:
    for m in INTERVENTION_RE.finditer(prose):
        number = m.group(1) or m.group(2)
        ai_usage = root / "AI_USAGE.md"
        if not ai_usage.exists():
            report.error(origin, f"'Intervenção {number}' citada, mas AI_USAGE.md não existe")
            continue
        text = ai_usage.read_text(encoding="utf-8", errors="ignore")
        if not re.search(rf"Intervenç[aã]o\s+{number}\b", text):
            report.error(
                origin,
                f"'Intervenção {number}' citada, mas não há '### Intervenção {number}' em AI_USAGE.md",
            )


def validate_finding_ids(root: Path, prose: str, origin: str, report: Report) -> None:
    _validate_finding_id_tokens(root, prose, origin, report)
    _validate_intervention_mentions(root, prose, origin, report)


# ---------------------------------------------------------------------------
# Validação do documento de projeto (docs/agent-kit/<nome>.md)
# ---------------------------------------------------------------------------


def _validate_changelog_rows(changelog: str, origin: str, report: Report) -> None:
    rows = [
        line
        for line in changelog.split("\n")
        if line.strip().startswith("|") and not re.match(r"^\s*\|[-\s|]+\|\s*$", line)
    ]
    data_rows = [r for r in rows if not re.search(r"Versão\s*\|\s*Data", r)]
    if not data_rows:
        report.error(origin, "tabela do CHANGELOG sem nenhuma linha de dado")
    for row in data_rows:
        cells = [c.strip() for c in row.strip().strip("|").split("|")]
        if len(cells) < 4 or not cells[-1]:
            report.error(
                origin,
                f"linha do CHANGELOG sem 'Evidência de origem' preenchida: {row.strip()}",
            )


def validate_project_doc(root: Path, skill_name: str, report: Report) -> None:
    doc_path = root / "docs" / "agent-kit" / f"{skill_name}.md"
    origin = str(doc_path.relative_to(root)) if doc_path.exists() else f"docs/agent-kit/{skill_name}.md"
    if not doc_path.exists():
        report.error(origin, "documento de projeto (14 itens) ausente")
        return
    text = doc_path.read_text(encoding="utf-8")
    body = text

    numbered = re.findall(r"^(\d+)\.\s+\*\*", body, re.MULTILINE)
    numbers = {int(n) for n in numbered}
    if len(numbers) < REQUIRED_NUMBERED_ITEMS or set(range(1, REQUIRED_NUMBERED_ITEMS + 1)) - numbers:
        report.error(
            origin,
            f"itens numerados 1..{REQUIRED_NUMBERED_ITEMS} incompletos "
            f"(encontrados: {sorted(numbers)})",
        )

    sections = iter_sections(body)
    fundamentacao = next((c for _, t, c in sections if t.startswith("Fundamentação")), None)
    if fundamentacao is None:
        report.error(origin, "seção 'Fundamentação' ausente")
    elif not re.search(r"\*\*[RPN]\*\*", fundamentacao):
        report.error(
            origin, "seção 'Fundamentação' sem nenhuma evidência tipo R/P/N marcada (**R**/**P**/**N**)"
        )

    changelog = next((c for _, t, c in sections if t.strip() == "CHANGELOG"), None)
    if changelog is None:
        report.error(origin, "seção 'CHANGELOG' ausente")
        return
    _validate_changelog_rows(changelog, origin, report)

    prose = strip_code_fences(body)
    _validate_cross_references(root, doc_path.parent, prose, origin, report)


# ---------------------------------------------------------------------------
# Consistência do índice e simetria de relações
# ---------------------------------------------------------------------------


def validate_index(root: Path, skill_names: list[str], report: Report) -> None:
    readme = root / "docs" / "agent-kit" / "README.md"
    origin = "docs/agent-kit/README.md"
    if not readme.exists():
        report.error(origin, "índice do kit ausente")
        return
    text = readme.read_text(encoding="utf-8")
    listed = set(re.findall(r"`([a-z][a-z0-9-]*)`\]\(\.\./\.\./\.claude/skills/", text))
    missing_from_index = set(skill_names) - listed
    missing_from_fs = listed - set(skill_names)
    for name in sorted(missing_from_index):
        report.error(origin, f"skill '{name}' existe em .claude/skills/ mas não está no índice")
    for name in sorted(missing_from_fs):
        report.error(origin, f"índice cita skill '{name}' que não existe em .claude/skills/")


def validate_symmetry(root: Path, skills: dict[str, SkillInfo], report: Report) -> None:
    names = sorted(skills)
    for a in names:
        if skills[a].is_transversal:
            continue  # skill transversal: a relação é assimétrica por definição (nos dois sentidos)
        mentioned = {
            b for b in names if b != a and re.search(rf"`{re.escape(b)}`", skills[a].relation_section)
        }
        for b in mentioned:
            if skills[b].is_transversal:
                continue
            back_mentions = re.search(rf"`{re.escape(a)}`", skills[b].relation_section)
            if not back_mentions:
                report.error(
                    str(skills[a].path.relative_to(root)),
                    f"relação assimétrica: '{a}' cita '{b}', mas '{b}' não cita '{a}' de volta "
                    f"(e nenhuma das duas está marcada como transversal)",
                )


# ---------------------------------------------------------------------------
# settings.json
# ---------------------------------------------------------------------------


def validate_settings(root: Path, report: Report) -> None:
    path = root / CLAUDE_DIR / "settings.json"
    origin = ".claude/settings.json"
    if not path.exists():
        report.error(origin, "arquivo ausente")
        return
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        report.error(origin, f"JSON inválido: {exc}")
        return
    deny = data.get("permissions", {}).get("deny", [])
    if not isinstance(deny, list):
        report.error(origin, "'permissions.deny' ausente ou não é uma lista")
        return
    deny_text = "\n".join(deny)
    for required in REQUIRED_DENY_SUBSTRINGS:
        if required not in deny_text:
            report.error(origin, f"'permissions.deny' não contém nenhuma regra com '{required}'")


# ---------------------------------------------------------------------------
# Execução
# ---------------------------------------------------------------------------


def run(root: Path) -> Report:
    report = Report()
    skills_root = root / CLAUDE_DIR / "skills"
    if not skills_root.exists():
        report.error(".claude/skills", "diretório de skills ausente")
        return report

    skill_dirs = sorted(p for p in skills_root.iterdir() if p.is_dir())
    skills: dict[str, SkillInfo] = {}
    for skill_dir in skill_dirs:
        info = validate_skill(root, skill_dir, report)
        if info is not None:
            skills[skill_dir.name] = info
        validate_project_doc(root, skill_dir.name, report)

    validate_index(root, [d.name for d in skill_dirs], report)
    validate_symmetry(root, skills, report)
    validate_settings(root, report)
    return report


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--root",
        default=None,
        help="raiz do repositório (ou de uma fixture isolada); padrão: raiz real do projeto",
    )
    parser.add_argument("--quiet", action="store_true", help="só imprime em caso de erro")
    args = parser.parse_args(argv)

    root = Path(args.root).resolve() if args.root else Path(__file__).resolve().parent.parent
    report = run(root)

    for line in report.lines():
        print(line)
    if report.ok() and not args.quiet:
        print(f"OK: kit-lint sem violações bloqueantes em {root}")
    if not report.ok():
        print(f"{len(report.errors)} erro(s), {len(report.warnings)} aviso(s)", file=sys.stderr)
    return 0 if report.ok() else 1


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
