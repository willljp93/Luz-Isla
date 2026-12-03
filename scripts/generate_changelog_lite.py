#!/usr/bin/env python3
"""Genera y valida CHANGELOG_LITE.md usando CHANGELOG.md como fuente única de verdad."""

from __future__ import annotations

import argparse
import datetime
import os
import re
import sys
from dataclasses import dataclass
from typing import List, Tuple

MAX_SUMMARY_CHARS = 120
LITE_HEADER = (
    "# Historial resumido — Luz Isla\n\n"
    "<!-- Archivo generado automáticamente desde CHANGELOG.md. No editar manualmente. -->\n"
)

SECTION_HEADER_RE = re.compile(r"^##\s+\[([^\]]+)\](.*)$", re.MULTILINE)
SUBSECTION_RE = re.compile(r"^###\s+(.+?)\s*$", re.MULTILINE)
ISO_DATE_RE = re.compile(r"\b(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})\b")
SENTENCE_SPLIT_RE = re.compile(r"[.!?]\s+\S")


@dataclass(frozen=True)
class LiteEntry:
    version: str
    date_label: str
    summary: str
    sort_key: Tuple[int, ...]


def strip_html_comments(text: str) -> str:
    return re.sub(r"<!--.*?-->", "", text, flags=re.DOTALL)


def version_sort_key(version: str) -> Tuple[int, ...]:
    nums = [int(part) for part in re.findall(r"\d+", version)]
    if len(nums) == 4 and nums[0] >= 2000:
        # YYYY.MM.DD.N -> sort strictly after legacy 1.x versions
        return (1, nums[0], nums[1], nums[2], nums[3])
    while len(nums) < 4:
        nums.append(0)
    return (0, nums[0], nums[1], nums[2], nums[3])


def parse_date_label(version: str, header_rest: str) -> str:
    rest = re.sub(r"\(`[^`]*`\)", "", header_rest).strip()
    if not rest.startswith("-"):
        raise ValueError(
            f"La versión [{version}] no tiene fecha o etiqueta de publicación después de ' - ' en su encabezado."
        )
    date_part = rest[1:].strip()
    if not date_part:
        raise ValueError(f"Falta la fecha en la versión [{version}].")

    iso_match = ISO_DATE_RE.search(date_part)
    if iso_match:
        y, m, d = map(int, iso_match.groups())
        try:
            parsed = datetime.date(y, m, d)
        except ValueError as exc:
            raise ValueError(f"La versión [{version}] tiene una fecha inválida ({date_part}): {exc}") from exc
        return parsed.isoformat()

    # Si parece una fecha numérica malformada (ej. 2026-99 o 12-01), fallar
    if re.search(r"\d{2,}[-/.]\d{1,}", date_part):
        raise ValueError(f"La versión [{version}] tiene un formato de fecha inválido: '{date_part}'.")

    return date_part


def extract_brief_summary(version: str, body: str) -> str:
    subsections = list(SUBSECTION_RE.finditer(body))
    brief_match = None
    brief_idx = -1
    for idx, match in enumerate(subsections):
        heading = match.group(1).strip().lower()
        if heading == "resumen breve":
            if brief_match is not None:
                raise ValueError(
                    f"La versión [{version}] tiene más de una subsección '### Resumen breve'."
                )
            brief_match = match
            brief_idx = idx

    if brief_match is None:
        raise ValueError(
            f"La versión [{version}] no tiene la subsección obligatoria '### Resumen breve'."
        )

    start = brief_match.end()
    end = subsections[brief_idx + 1].start() if brief_idx + 1 < len(subsections) else len(body)
    sub_body = body[start:end]

    lines: List[str] = []
    for raw_line in sub_body.splitlines():
        stripped = raw_line.strip()
        if not stripped or stripped == "---":
            continue
        cleaned = re.sub(r"^[-*]\s+", "", stripped).strip()
        if cleaned:
            lines.append(cleaned)

    if not lines:
        raise ValueError(
            f"La versión [{version}] tiene '### Resumen breve' vacío; debe incluir exactamente una frase breve."
        )
    if len(lines) > 1:
        raise ValueError(
            f"La versión [{version}] tiene {len(lines)} líneas en '### Resumen breve'; debe incluir exactamente un resumen de una sola frase."
        )

    summary = lines[0]
    if SENTENCE_SPLIT_RE.search(summary):
        raise ValueError(
            f"El resumen breve de la versión [{version}] contiene más de una frase: '{summary}'."
        )

    plain_ver = version.lstrip("vV")
    if plain_ver and re.search(rf"(?<![0-9.]){re.escape(plain_ver)}(?![0-9.])", summary):
        raise ValueError(
            f"El resumen breve de la versión [{version}] no debe repetir el número de versión."
        )

    if len(summary) > MAX_SUMMARY_CHARS:
        raise ValueError(
            f"El resumen breve de la versión [{version}] supera el límite de {MAX_SUMMARY_CHARS} caracteres "
            f"(actual: {len(summary)})."
        )

    return summary


def parse_changelog_entries(changelog_text: str) -> List[LiteEntry]:
    clean = strip_html_comments(changelog_text)
    matches = list(SECTION_HEADER_RE.finditer(clean))
    if not matches:
        raise ValueError("CHANGELOG.md no contiene secciones de versiones con formato '## [versión]'.")

    seen_versions = set()
    entries: List[LiteEntry] = []

    for idx, match in enumerate(matches):
        raw_version = match.group(1).strip()
        header_rest = match.group(2).strip()
        if not raw_version or raw_version.lower() == "unreleased":
            continue

        norm_version = raw_version.lstrip("vV")
        if norm_version in seen_versions:
            raise ValueError(f"Versión duplicada detectada en CHANGELOG.md: [{raw_version}].")
        seen_versions.add(norm_version)

        body_start = match.end()
        body_end = matches[idx + 1].start() if idx + 1 < len(matches) else len(clean)
        body = clean[body_start:body_end]

        date_label = parse_date_label(norm_version, header_rest)
        summary = extract_brief_summary(norm_version, body)

        entries.append(
            LiteEntry(
                version=norm_version,
                date_label=date_label,
                summary=summary,
                sort_key=version_sort_key(norm_version),
            )
        )

    if not entries:
        raise ValueError("No se encontraron versiones publicadas válidas en CHANGELOG.md.")

    entries.sort(key=lambda item: item.sort_key, reverse=True)
    return entries


def render_lite_markdown(entries: List[LiteEntry]) -> str:
    blocks = [LITE_HEADER.rstrip("\n")]
    for entry in entries:
        blocks.append(f"## [{entry.version}] - {entry.date_label}\n{entry.summary}")
    return "\n\n".join(blocks) + "\n"


def validate_existing_lite(existing_text: str, entries: List[LiteEntry], expected_text: str) -> None:
    expected_versions = {e.version for e in entries}
    lite_versions = []
    for match in SECTION_HEADER_RE.finditer(strip_html_comments(existing_text)):
        ver = match.group(1).strip().lstrip("vV")
        if ver:
            lite_versions.append(ver)

    extra_versions = [v for v in lite_versions if v not in expected_versions]
    if extra_versions:
        raise ValueError(
            "CHANGELOG_LITE.md contiene versiones inexistentes en CHANGELOG.md: "
            + ", ".join(f"[{v}]" for v in extra_versions)
        )

    if existing_text != expected_text:
        raise ValueError(
            "CHANGELOG_LITE.md está desincronizado respecto a CHANGELOG.md. "
            "Ejecuta 'python3 scripts/generate_changelog_lite.py' y confirma ambos archivos."
        )


def main(argv: List[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Genera o valida CHANGELOG_LITE.md a partir de CHANGELOG.md."
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="Comprueba sincronización y validaciones sin modificar archivos.",
    )
    parser.add_argument(
        "--changelog",
        default="CHANGELOG.md",
        help="Ruta al archivo CHANGELOG.md fuente (por defecto: CHANGELOG.md).",
    )
    parser.add_argument(
        "--output",
        default="CHANGELOG_LITE.md",
        help="Ruta al archivo CHANGELOG_LITE.md destino (por defecto: CHANGELOG_LITE.md).",
    )
    args = parser.parse_args(argv)

    if not os.path.exists(args.changelog):
        print(f"Error: No existe el archivo fuente '{args.changelog}'.", file=sys.stderr)
        return 1

    with open(args.changelog, "r", encoding="utf-8") as f:
        changelog_text = f.read()

    try:
        entries = parse_changelog_entries(changelog_text)
        expected_lite = render_lite_markdown(entries)
    except ValueError as exc:
        print(f"Error de validación en {args.changelog}: {exc}", file=sys.stderr)
        return 1

    if args.check:
        if not os.path.exists(args.output):
            print(
                f"Error: No existe '{args.output}'. Ejecuta 'python3 scripts/generate_changelog_lite.py'.",
                file=sys.stderr,
            )
            return 1
        with open(args.output, "r", encoding="utf-8") as f:
            existing_lite = f.read()
        try:
            validate_existing_lite(existing_lite, entries, expected_lite)
        except ValueError as exc:
            print(f"Error de sincronización en {args.output}: {exc}", file=sys.stderr)
            return 1
        print(f"OK: {args.output} está sincronizado con {args.changelog} ({len(entries)} versiones).")
        return 0

    with open(args.output, "w", encoding="utf-8") as f:
        f.write(expected_lite)
    print(f"Generado {args.output} correctamente ({len(entries)} versiones).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
