#!/usr/bin/env python3
"""Clasificación de PRs y validación ligera de bump automático de version.properties."""

from __future__ import annotations

import argparse
import datetime
from datetime import timedelta
import os
import re
import subprocess
import sys
from typing import Iterable, List, Optional, Sequence, Tuple


REQUIRED_KEYS = (
    "APP_VERSION_YEAR",
    "APP_VERSION_MONTH",
    "APP_VERSION_DAY",
    "APP_VERSION_BUILD",
)
BRANCH_PREFIX = "automation/bump-version-after-"
CHANGELOG_BRANCH_PREFIX = "automation/sync-changelog-after-"
ALLOWED_CHANGELOG_FILES = (
    "CHANGELOG.md",
    "CHANGELOG_LITE.md",
    "app/src/main/java/com/example/domain/version/AppChangelogCatalog.kt",
    "app/src/test/java/com/example/ChangelogSyncTest.kt",
)
MIN_YEAR = 2024
MAX_YEAR = 2099
MIN_BUILD = 1
MAX_BUILD = 99

_VERSION_BRANCH_RE = re.compile(
    r"^v?(\d{4})\.(\d{2})\.(\d{2})\.(\d{1,2})(?:-b(\d+))?$"
)
_STRICT_INT_RE = re.compile(r"^\d+$")
_VNAME_STRICT_RE = re.compile(r"^\d{4}\.\d{2}\.\d{2}\.([1-9]|[1-9]\d)$")


class VersionBumpValidationError(ValueError):
    """Error de validación para PRs automáticos de version.properties."""


def encode_version_code(year: int, month: int, day: int, build: int) -> int:
    return ((year % 100) * 1_000_000) + (month * 10_000) + (day * 100) + build


def format_version_name(year: int, month: int, day: int, build: int) -> str:
    return f"{year}.{month:02d}.{day:02d}.{build}"


def validate_version_parts(
    year: int, month: int, day: int, build: int, label: str
) -> datetime.date:
    if not (MIN_YEAR <= year <= MAX_YEAR):
        raise VersionBumpValidationError(
            f"{label}: año fuera de rango ({MIN_YEAR}..{MAX_YEAR}): {year}"
        )
    if not (MIN_BUILD <= build <= MAX_BUILD):
        raise VersionBumpValidationError(
            f"{label}: número de compilación fuera de rango ({MIN_BUILD}..{MAX_BUILD}): {build}"
        )
    try:
        return datetime.date(year, month, day)
    except ValueError as exc:
        raise VersionBumpValidationError(
            f"{label}: fecha de calendario inválida ({year:04d}-{month:02d}-{day:02d}): {exc}"
        ) from exc


def parse_version_properties_text(
    content: str, label: str = "version.properties"
) -> Tuple[int, int, int, int]:
    props: dict[str, int] = {}
    for idx, raw_line in enumerate(content.splitlines(), start=1):
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        if "=" not in line:
            raise VersionBumpValidationError(
                f"{label}: línea {idx} inválida (sin '='): {line}"
            )
        key_raw, val_raw = line.split("=", 1)
        key = key_raw.strip()
        val = val_raw.strip()
        if key not in REQUIRED_KEYS:
            raise VersionBumpValidationError(
                f"{label}: propiedad inesperada o no permitida '{key}' en línea {idx}."
            )
        if key in props:
            raise VersionBumpValidationError(
                f"{label}: propiedad duplicada '{key}' en línea {idx}."
            )
        if not _STRICT_INT_RE.match(val):
            raise VersionBumpValidationError(
                f"{label}: valor no entero para '{key}': '{val}'."
            )
        props[key] = int(val)

    missing = [k for k in REQUIRED_KEYS if k not in props]
    if missing:
        raise VersionBumpValidationError(
            f"{label}: faltan propiedades obligatorias: {', '.join(missing)}."
        )

    y = props["APP_VERSION_YEAR"]
    m = props["APP_VERSION_MONTH"]
    d = props["APP_VERSION_DAY"]
    b = props["APP_VERSION_BUILD"]
    validate_version_parts(y, m, d, b, label)
    return y, m, d, b


def parse_released_version_from_branch(head_ref: str) -> Tuple[int, int, int, int]:
    if not head_ref.startswith(BRANCH_PREFIX):
        raise VersionBumpValidationError(
            f"La rama origen '{head_ref}' no comienza por '{BRANCH_PREFIX}'."
        )
    suffix = head_ref[len(BRANCH_PREFIX) :].strip()
    match = _VERSION_BRANCH_RE.match(suffix)
    if not match:
        raise VersionBumpValidationError(
            f"La rama '{head_ref}' no contiene una versión de release válida después del prefijo."
        )
    y, m, d, b = map(int, match.groups()[:4])
    validate_version_parts(y, m, d, b, f"rama '{head_ref}'")
    expected_vcode = encode_version_code(y, m, d, b)
    if match.group(5) is not None and int(match.group(5)) != expected_vcode:
        raise VersionBumpValidationError(
            f"La rama '{head_ref}' tiene sufijo -b{match.group(5)} incompatible con versionCode {expected_vcode}."
        )
    return y, m, d, b


def compute_expected_next_version(
    rel_year: int, rel_month: int, rel_day: int, rel_build: int
) -> Tuple[int, int, int, int]:
    rel_date = validate_version_parts(
        rel_year, rel_month, rel_day, rel_build, "versión publicada"
    )
    if rel_build < MAX_BUILD:
        return rel_date.year, rel_date.month, rel_date.day, rel_build + 1
    next_date = rel_date + timedelta(days=1)
    return next_date.year, next_date.month, next_date.day, 1


def get_git_diff_entries(
    repo_root: str, base_sha: str, head_sha: str
) -> List[Tuple[str, str]]:
    if not base_sha or not head_sha:
        raise VersionBumpValidationError(
            "BASE_SHA y HEAD_SHA son obligatorios para inspeccionar git diff."
        )
    res = subprocess.run(
        ["git", "-C", repo_root, "diff", "--name-status", f"{base_sha}...{head_sha}"],
        capture_output=True,
        text=True,
        check=False,
    )
    if res.returncode != 0:
        raise VersionBumpValidationError(
            f"No se pudo ejecutar git diff {base_sha}...{head_sha}: {res.stderr.strip()}"
        )
    entries: List[Tuple[str, str]] = []
    for raw in res.stdout.splitlines():
        line = raw.strip()
        if not line:
            continue
        parts = line.split("\t")
        status = parts[0].strip()
        # For renames/copies (R100\told\tnew), include all path segments so extra paths fail safely
        if len(parts) == 2:
            entries.append((status, parts[1].strip()))
        else:
            entries.append((status, "\t".join(p.strip() for p in parts[1:])))
    return entries


def classify_pr_changes(
    *,
    event_name: str,
    base_ref: str,
    head_ref: str,
    diff_entries: Optional[Sequence[Tuple[str, str]]] = None,
) -> Tuple[bool, str]:
    """
    Retorna (skip_build, skip_reason):
    - skip_reason = 'conf_circuitos' si solo cambian archivos dentro de ConfCircuitos/
    - skip_reason = 'version_bump' si es PR a main desde automation/bump-version-after-*
      y el diff modifica exclusivamente version.properties (estado A o M)
    - skip_reason = 'full_ci' en cualquier otro caso
    """
    if event_name != "pull_request":
        return False, "full_ci"

    entries = list(diff_entries or [])
    if not entries:
        return False, "full_ci"

    paths = [path for _, path in entries if path]
    if paths and all(path.startswith("ConfCircuitos/") for path in paths):
        return True, "conf_circuitos"

    if (
        base_ref == "main"
        and head_ref.startswith(BRANCH_PREFIX)
        and len(entries) == 1
        and entries[0][0] in ("M", "A")
        and entries[0][1] == "version.properties"
    ):
        return True, "version_bump"

    if (
        base_ref == "main"
        and head_ref.startswith(CHANGELOG_BRANCH_PREFIX)
        and entries
        and all(st in ("M", "A") and p in ALLOWED_CHANGELOG_FILES for st, p in entries)
    ):
        return True, "changelog_sync"

    return False, "full_ci"


def read_git_file_at_commit(
    repo_root: str, rev: str, rel_path: str
) -> Optional[str]:
    res = subprocess.run(
        ["git", "-C", repo_root, "show", f"{rev}:{rel_path}"],
        capture_output=True,
        text=True,
        check=False,
    )
    if res.returncode != 0:
        return None
    return res.stdout


def validate_version_bump_pr(
    *,
    repo_root: str,
    base_ref: str,
    head_ref: str,
    base_sha: str,
    head_sha: str,
) -> dict:
    """Ejecuta las 12 comprobaciones ligeras del PR de version.properties."""
    # 1. El PR apunta a main
    if base_ref != "main":
        raise VersionBumpValidationError(
            f"1. Rama destino inválida: se esperaba 'main', se recibió '{base_ref}'."
        )

    # 2. La rama comienza por automation/bump-version-after- y contiene versión publicada válida
    rel_tuple = parse_released_version_from_branch(head_ref)
    rel_y, rel_m, rel_d, rel_b = rel_tuple
    rel_vname = format_version_name(rel_y, rel_m, rel_d, rel_b)
    rel_vcode = encode_version_code(rel_y, rel_m, rel_d, rel_b)

    # 3. El diff contiene exclusivamente version.properties (estado M o A)
    diff_entries = get_git_diff_entries(repo_root, base_sha, head_sha)
    if not diff_entries:
        raise VersionBumpValidationError(
            "3. El diff entre base y head está vacío; no se detectaron cambios en version.properties."
        )
    if len(diff_entries) != 1 or diff_entries[0][1] != "version.properties" or diff_entries[0][0] not in ("M", "A"):
        summary_paths = ", ".join(f"{st}:{p}" for st, p in diff_entries)
        raise VersionBumpValidationError(
            f"3. El diff debe modificar exclusivamente 'version.properties', pero contiene: {summary_paths}"
        )

    # 4. El archivo existe (archivo regular en la copia de trabajo / HEAD)
    vp_path = os.path.join(repo_root, "version.properties")
    if not os.path.isfile(vp_path) or os.path.islink(vp_path):
        raise VersionBumpValidationError(
            f"4. No existe el archivo regular '{vp_path}'."
        )

    # 5, 6, 7, 8. Cuatro propiedades obligatorias, fecha válida, año en rango, build 1..99
    with open(vp_path, "r", encoding="utf-8") as f:
        vp_content = f.read()
    new_tuple = parse_version_properties_text(vp_content, "version.properties")
    new_y, new_m, new_d, new_b = new_tuple

    # También comprobar que en HEAD_SHA el contenido coincida (si head_sha difiere o por consistencia)
    head_vp = read_git_file_at_commit(repo_root, head_sha, "version.properties")
    if head_vp is not None:
        head_tuple = parse_version_properties_text(head_vp, f"{head_sha}:version.properties")
        if head_tuple != new_tuple:
            raise VersionBumpValidationError(
                f"El archivo version.properties en el árbol ({new_tuple}) no coincide con HEAD ({head_tuple})."
            )

    # 9. versionName calculado sigue YYYY.MM.DD.N
    new_vname = format_version_name(new_y, new_m, new_d, new_b)
    if not _VNAME_STRICT_RE.match(new_vname):
        raise VersionBumpValidationError(
            f"9. versionName '{new_vname}' no cumple el formato YYYY.MM.DD.N."
        )

    # 10. versionCode calculado coincide con la fórmula vigente del proyecto
    new_vcode = encode_version_code(new_y, new_m, new_d, new_b)
    expected_vcode = ((new_y % 100) * 1_000_000) + (new_m * 10_000) + (new_d * 100) + new_b
    if new_vcode != expected_vcode or new_vcode <= 0:
        raise VersionBumpValidationError(
            f"10. versionCode calculado inválido: {new_vcode} != {expected_vcode}."
        )

    # 11. Nueva versión estrictamente superior a la versión publicada y a la versión base en main
    if new_vcode <= rel_vcode or new_tuple <= rel_tuple:
        raise VersionBumpValidationError(
            f"11. La nueva versión {new_vname} ({new_vcode}) no es estrictamente superior a la versión publicada {rel_vname} ({rel_vcode})."
        )

    base_vp = read_git_file_at_commit(repo_root, base_sha, "version.properties")
    base_vname = None
    base_vcode = None
    if base_vp is not None:
        base_tuple = parse_version_properties_text(base_vp, f"{base_sha}:version.properties")
        base_vname = format_version_name(*base_tuple)
        base_vcode = encode_version_code(*base_tuple)
        if new_vcode <= base_vcode or new_tuple <= base_tuple:
            raise VersionBumpValidationError(
                f"11. La nueva versión {new_vname} ({new_vcode}) debe superar la versión actual en main ({base_vname} / {base_vcode})."
            )

    # 12. Coincide con el siguiente ciclo calculado por el workflow Release Oficial
    expected_next_tuple = compute_expected_next_version(*rel_tuple)
    expected_next_vname = format_version_name(*expected_next_tuple)
    expected_next_vcode = encode_version_code(*expected_next_tuple)
    if new_tuple != expected_next_tuple:
        raise VersionBumpValidationError(
            f"12. La versión {new_vname} ({new_vcode}) no coincide con el siguiente ciclo esperado por Release Oficial "
            f"tras v{rel_vname}: {expected_next_vname} ({expected_next_vcode})."
        )

    return {
        "base_ref": base_ref,
        "head_ref": head_ref,
        "released_version_name": rel_vname,
        "released_version_code": rel_vcode,
        "base_version_name": base_vname,
        "base_version_code": base_vcode,
        "new_version_name": new_vname,
        "new_version_code": new_vcode,
        "changed_files": [p for _, p in diff_entries],
    }


def validate_changelog_sync_pr(
    *,
    repo_root: str,
    base_ref: str,
    head_ref: str,
    base_sha: str,
    head_sha: str,
) -> dict:
    """Verifica que un PR automation/sync-changelog-after-* solo toque archivos permitidos y regiones administradas Kotlin."""
    if base_ref != "main":
        raise VersionBumpValidationError(
            f"Rama destino inválida para changelog_sync: se esperaba 'main', se recibió '{base_ref}'."
        )
    if not head_ref.startswith(CHANGELOG_BRANCH_PREFIX):
        raise VersionBumpValidationError(
            f"La rama origen '{head_ref}' no comienza por '{CHANGELOG_BRANCH_PREFIX}'."
        )
    diff_entries = get_git_diff_entries(repo_root, base_sha, head_sha)
    if not diff_entries:
        raise VersionBumpValidationError("El diff del PR de sincronización de changelog está vacío.")
    unexpected = [
        f"{st}:{p}"
        for st, p in diff_entries
        if not (st in ("M", "A") and p in ALLOWED_CHANGELOG_FILES)
    ]
    if unexpected:
        raise VersionBumpValidationError(
            f"El PR de changelog modifica archivos no permitidos: {', '.join(unexpected)}"
        )

    import generate_changelog_lite as gcl  # noqa: E402

    managed_checks = (
        ("app/src/main/java/com/example/domain/version/AppChangelogCatalog.kt", "catalog"),
        ("app/src/test/java/com/example/ChangelogSyncTest.kt", "test"),
    )
    changed_paths = {p for _, p in diff_entries}
    for rel_path, kind in managed_checks:
        if rel_path not in changed_paths:
            continue
        base_text = read_git_file_at_commit(repo_root, base_sha, rel_path)
        head_text = read_git_file_at_commit(repo_root, head_sha, rel_path)
        if base_text is None or head_text is None:
            raise VersionBumpValidationError(
                f"No se pudo leer base/head para '{rel_path}' durante la validación de changelog_sync."
            )
        if gcl.strip_managed_region(base_text, kind) != gcl.strip_managed_region(head_text, kind):
            raise VersionBumpValidationError(
                f"'{rel_path}' contiene cambios fuera de la región administrada de historial."
            )

    return {
        "base_ref": base_ref,
        "head_ref": head_ref,
        "changed_files": [p for _, p in diff_entries],
    }


def write_step_output(path: str, pairs: Iterable[Tuple[str, str]]) -> None:
    if not path:
        return
    with open(path, "a", encoding="utf-8") as f:
        for k, v in pairs:
            f.write(f"{k}={v}\n")


def append_step_summary(path: str, markdown: str) -> None:
    if not path:
        return
    with open(path, "a", encoding="utf-8") as f:
        f.write(markdown.rstrip() + "\n\n")


def build_success_summary(info: dict) -> str:
    return "\n".join(
        [
            "## Validación ligera administrativa (`version.properties`)",
            "",
            "> **Nota:** Esta ejecución verificó exclusivamente un Pull Request automático de incremento administrativo en `version.properties`. **No equivale a una compilación Android ni sustituye pruebas/lint de código** (esas comprobaciones ya se ejecutaron en el workflow **Release Oficial** sobre el commit de origen).",
            "",
            f"- **Rama destino:** `{info['base_ref']}`",
            f"- **Rama origen:** `{info['head_ref']}`",
            f"- **Archivo modificado (único):** `{', '.join(info['changed_files'])}`",
            f"- **Release publicado de origen:** `{info['released_version_name']}` (`versionCode={info['released_version_code']}`)",
            f"- **Siguiente ciclo validado:** `{info['new_version_name']}` (`versionCode={info['new_version_code']}`)",
            "- **Comprobaciones Android omitidas de forma segura:** JDK, Android SDK, Gradle, pruebas unitarias/Robolectric, Android Lint y compilación/verificación de APKs.",
        ]
    )


def build_failure_summary(error_message: str, base_ref: str, head_ref: str) -> str:
    return "\n".join(
        [
            "## Error en validación ligera (`version.properties`)",
            "",
            f"- **Rama destino:** `{base_ref}`",
            f"- **Rama origen:** `{head_ref}`",
            f"- **Motivo:** {error_message}",
        ]
    )


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(
        description="Clasifica PRs en Android CI y valida PRs automáticos de version.properties."
    )
    sub = parser.add_subparsers(dest="command", required=True)

    p_cls = sub.add_parser("classify", help="Clasifica los cambios del evento CI")
    p_cls.add_argument("--event-name", required=True)
    p_cls.add_argument("--base-ref", default="")
    p_cls.add_argument("--head-ref", default="")
    p_cls.add_argument("--base-sha", default="")
    p_cls.add_argument("--head-sha", default="")
    p_cls.add_argument("--repo-root", default=".")
    p_cls.add_argument("--github-output", default=os.environ.get("GITHUB_OUTPUT", ""))

    p_val = sub.add_parser("validate", help="Ejecuta las 12 validaciones de version.properties")
    p_val.add_argument("--base-ref", required=True)
    p_val.add_argument("--head-ref", required=True)
    p_val.add_argument("--base-sha", required=True)
    p_val.add_argument("--head-sha", required=True)
    p_val.add_argument("--repo-root", default=".")
    p_val.add_argument(
        "--github-step-summary", default=os.environ.get("GITHUB_STEP_SUMMARY", "")
    )

    p_cl = sub.add_parser(
        "validate-changelog-sync",
        help="Verifica que un PR de sync de changelog solo altere archivos y regiones permitidas",
    )
    p_cl.add_argument("--base-ref", required=True)
    p_cl.add_argument("--head-ref", required=True)
    p_cl.add_argument("--base-sha", required=True)
    p_cl.add_argument("--head-sha", required=True)
    p_cl.add_argument("--repo-root", default=".")

    args = parser.parse_args(argv)

    if args.command == "classify":
        diff_entries: List[Tuple[str, str]] = []
        if args.event_name == "pull_request":
            try:
                diff_entries = get_git_diff_entries(
                    args.repo_root, args.base_sha, args.head_sha
                )
            except VersionBumpValidationError as exc:
                print(f"::error::{exc}", file=sys.stderr)
                return 1

        skip_build, skip_reason = classify_pr_changes(
            event_name=args.event_name,
            base_ref=args.base_ref,
            head_ref=args.head_ref,
            diff_entries=diff_entries,
        )
        skip_str = "true" if skip_build else "false"
        write_step_output(
            args.github_output,
            [("skip_build", skip_str), ("skip_reason", skip_reason)],
        )
        print(f"CI classification: skip_build={skip_str}, skip_reason={skip_reason}")
        return 0

    if args.command == "validate":
        try:
            info = validate_version_bump_pr(
                repo_root=args.repo_root,
                base_ref=args.base_ref,
                head_ref=args.head_ref,
                base_sha=args.base_sha,
                head_sha=args.head_sha,
            )
        except VersionBumpValidationError as exc:
            msg = str(exc)
            print(f"::error::{msg}", file=sys.stderr)
            append_step_summary(
                args.github_step_summary,
                build_failure_summary(msg, args.base_ref, args.head_ref),
            )
            return 1

        print(
            "Validación ligera satisfactoria (no es compilación Android): "
            f"{info['released_version_name']} -> {info['new_version_name']} "
            f"(versionCode={info['new_version_code']})"
        )
        append_step_summary(args.github_step_summary, build_success_summary(info))
        return 0

    if args.command == "validate-changelog-sync":
        try:
            info = validate_changelog_sync_pr(
                repo_root=args.repo_root,
                base_ref=args.base_ref,
                head_ref=args.head_ref,
                base_sha=args.base_sha,
                head_sha=args.head_sha,
            )
        except (VersionBumpValidationError, ValueError) as exc:
            print(f"::error::{exc}", file=sys.stderr)
            return 1
        print(
            "Validación ligera de changelog_sync satisfactoria: "
            + ", ".join(info["changed_files"])
        )
        return 0

    return 2


if __name__ == "__main__":
    raise SystemExit(main())
