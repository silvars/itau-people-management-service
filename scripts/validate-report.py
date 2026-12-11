#!/usr/bin/env python3
"""Helpers do Validation Kit (scripts/validate.sh).

Dois subcomandos, cada um só lê arquivos locais (sem rede, sem segredo):

  mutations <mutations.xml> <saida.txt>
      Resume um relatório do PIT: contagem por status, mutation score, test
      strength e a lista de sobreviventes (classe/método/linha/mutador).

  manifest <run_dir> <mode> <stamp> <overall_rc>
      Lê "<run_dir>/00-steps.tsv" (uma linha por etapa, gravada pelo
      validate.sh) e gera "00-manifest.json" (máquina) e "00-summary.md"
      (humano) dentro do próprio <run_dir>.

Gerar o manifesto em Python evita escapar JSON manualmente em bash.
"""

from __future__ import annotations

import argparse
import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

STEPS_COLUMNS = ("name", "status", "exit_code", "duration_s", "log", "mandatory", "reason")


def _survivor_info(mutation: ET.Element) -> dict:
    mutator = (mutation.findtext("mutator") or "").strip()
    return {
        "class": (mutation.findtext("mutatedClass") or "").strip(),
        "method": (mutation.findtext("mutatedMethod") or "").strip(),
        "line": (mutation.findtext("lineNumber") or "").strip(),
        "mutator": mutator.rsplit(".", 1)[-1] if mutator else "",
    }


def _collect_mutation_counts(root_element: ET.Element) -> tuple[dict[str, int], list[dict]]:
    counts: dict[str, int] = {}
    survivors = []
    for mutation in root_element.findall("mutation"):
        status = mutation.get("status", "UNKNOWN")
        counts[status] = counts.get(status, 0) + 1
        if status == "SURVIVED":
            survivors.append(_survivor_info(mutation))
    return counts, survivors


def summarize_mutations(xml_path: Path, out_path: Path) -> None:
    if not xml_path.is_file():
        out_path.write_text("mutations.xml não encontrado (o PIT não gerou relatório nesta execução).\n")
        return

    tree = ET.parse(xml_path)
    counts, survivors = _collect_mutation_counts(tree.getroot())

    total = sum(counts.values())
    killed = counts.get("KILLED", 0) + counts.get("TIMED_OUT", 0)
    no_coverage = counts.get("NO_COVERAGE", 0)
    strength_base = total - no_coverage
    score = (killed / total * 100) if total else 0.0
    strength = (killed / strength_base * 100) if strength_base else 0.0

    lines = [
        f"Mutações totais: {total}",
        f"Mutation score: {score:.2f}% ({killed}/{total})",
        f"Test strength: {strength:.2f}%",
        "",
        "Por status:",
    ]
    for status in sorted(counts):
        lines.append(f"  {status}: {counts[status]}")
    if survivors:
        lines.append("")
        lines.append("Sobreviventes (revisar manualmente: lacuna real x equivalente):")
        for survivor in survivors:
            lines.append(
                "  {class_}#{method}:{line} ({mutator})".format(**survivor, class_=survivor["class"])
            )
    out_path.write_text("\n".join(lines) + "\n")


def _read_steps(run_dir: Path) -> list[dict]:
    steps_file = run_dir / "00-steps.tsv"
    if not steps_file.is_file():
        return []
    steps = []
    for raw_line in steps_file.read_text().splitlines():
        if not raw_line.strip():
            continue
        parts = raw_line.split("\t")
        parts += [""] * (len(STEPS_COLUMNS) - len(parts))
        row = dict(zip(STEPS_COLUMNS, parts[: len(STEPS_COLUMNS)]))
        steps.append(
            {
                "name": row["name"],
                "status": row["status"],
                "exit_code": int(row["exit_code"]) if row["exit_code"].lstrip("-").isdigit() else None,
                "duration_s": int(row["duration_s"]) if row["duration_s"].isdigit() else None,
                "log": row["log"] or None,
                "mandatory": row["mandatory"] == "yes",
                "reason": row["reason"] or None,
            }
        )
    return steps


_OVERALL_STATUS_DESCRIPTIONS = {
    "PASS": "todas as etapas obrigatórias foram executadas e terminaram em OK",
    "INCOMPLETE": "nenhuma etapa obrigatória falhou, mas há etapa(s) obrigatória(s) não executada(s) (NOT RUN)",
    "FAIL": "pelo menos uma etapa obrigatória terminou em FAIL",
}


def _compute_overall_status(steps: list[dict]) -> str:
    """Classifica o resultado geral considerando só as etapas obrigatórias.

    Etapas opcionais (mandatory=False) nunca entram nesta conta. FAIL
    prevalece sobre NOTRUN quando os dois ocorrem entre as obrigatórias.
    Nenhuma etapa obrigatória registrada não é evidência de que todas rodaram
    e terminaram OK: trata como INCOMPLETE, não como PASS.
    """
    mandatory_statuses = [step["status"] for step in steps if step["mandatory"]]
    if not mandatory_statuses:
        return "INCOMPLETE"
    # Fail closed: somente OK é evidência positiva. Status desconhecido ou
    # malformado não pode ser promovido a PASS por engano.
    if any(status not in {"OK", "FAIL", "NOTRUN"} for status in mandatory_statuses):
        return "FAIL"
    if any(status == "FAIL" for status in mandatory_statuses):
        return "FAIL"
    if any(status == "NOTRUN" for status in mandatory_statuses):
        return "INCOMPLETE"
    return "PASS"


def build_manifest(run_dir: Path, mode: str, stamp: str, overall_rc: int) -> None:
    steps = _read_steps(run_dir)
    overall_status = _compute_overall_status(steps)

    manifest = {
        "stamp": stamp,
        "mode": mode,
        "overall_exit_code": overall_rc,
        "overall_status": overall_status,
        "step_count": len(steps),
        "steps": steps,
    }
    (run_dir / "00-manifest.json").write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n")

    status_order = {"FAIL": 0, "OK": 1, "NOTRUN": 2}
    md_lines = [
        f"# Validation Kit — resumo da execução ({mode}, {stamp})",
        "",
        f"Resultado geral: **{overall_status}** ({_OVERALL_STATUS_DESCRIPTIONS[overall_status]})",
        f"Código de saída final: **{overall_rc}** "
        + ("(sem falha obrigatória)" if overall_rc == 0 else "(houve ao menos uma falha obrigatória)"),
        "",
    ]
    if overall_status == "INCOMPLETE":
        notrun_mandatory = [step["name"] for step in steps if step["mandatory"] and step["status"] == "NOTRUN"]
        md_lines.append("Etapas obrigatórias não executadas (NOT RUN): " + ", ".join(notrun_mandatory))
        md_lines.append("")
    md_lines += [
        "## Índice da execução",
        "",
        "| # | Etapa | Status | Obrigatória | Duração | Log / motivo |",
        "|---|---|---|---|---|---|",
    ]
    for index, step in enumerate(
        sorted(steps, key=lambda item: status_order.get(item["status"], 9)), start=1
    ):
        detail = step["reason"] if step["status"] == "NOTRUN" else (step["log"] or "—")
        duration = f"{step['duration_s']}s" if step["duration_s"] is not None else "—"
        md_lines.append(
            "| {idx} | {name} | {status} | {mandatory} | {duration} | {detail} |".format(
                idx=index,
                name=step["name"],
                status=step["status"],
                mandatory="sim" if step["mandatory"] else "não",
                duration=duration,
                detail=detail,
            )
        )
    md_lines.append("")
    (run_dir / "00-summary.md").write_text("\n".join(md_lines) + "\n")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    subparsers = parser.add_subparsers(dest="command", required=True)

    mutations_parser = subparsers.add_parser("mutations", help="resume um mutations.xml do PIT")
    mutations_parser.add_argument("xml_path")
    mutations_parser.add_argument("out_path")

    manifest_parser = subparsers.add_parser("manifest", help="gera 00-manifest.json e 00-summary.md")
    manifest_parser.add_argument("run_dir")
    manifest_parser.add_argument("mode")
    manifest_parser.add_argument("stamp")
    manifest_parser.add_argument("overall_rc", type=int)

    args = parser.parse_args()
    if args.command == "mutations":
        summarize_mutations(Path(args.xml_path), Path(args.out_path))
    elif args.command == "manifest":
        build_manifest(Path(args.run_dir), args.mode, args.stamp, args.overall_rc)
    return 0


if __name__ == "__main__":
    sys.exit(main())
