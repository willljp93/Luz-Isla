#!/usr/bin/env python3
"""Prepara y commitea en main, ANTES de compilar y publicar, los changelogs, catálogo incluido y siguiente versión."""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
import tempfile
from typing import Callable, Optional, Sequence

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import generate_changelog_lite as gcl  # noqa: E402
import validate_version_bump_pr as vbp  # noqa: E402

Runner = Callable[[Sequence[str], Optional[dict[str, str]]], subprocess.CompletedProcess]
APP_CATALOG_REL_PATH = gcl.DEFAULT_APP_CATALOG_PATH
CHANGELOG_TEST_REL_PATH = gcl.DEFAULT_CHANGELOG_TEST_PATH


def default_runner(
    cmd: Sequence[str], extra_env: Optional[dict[str, str]] = None
) -> subprocess.CompletedProcess:
    env = os.environ.copy()
    if extra_env:
        env.update(extra_env)
    return subprocess.run(cmd, capture_output=True, text=True, check=False, env=env)


def render_version_properties(year: int, month: int, day: int, build: int) -> str:
    return (
        "# Fuente única de verdad para el versionado AÑO.MES.DÍA.COMPILACIÓN (YYYY.MM.DD.N)\n"
        f"APP_VERSION_YEAR={year}\n"
        f"APP_VERSION_MONTH={month}\n"
        f"APP_VERSION_DAY={day}\n"
        f"APP_VERSION_BUILD={build}\n"
    )


def append_summary(summary_path: str, markdown_text: str) -> None:
    if not summary_path:
        return
    with open(summary_path, "a", encoding="utf-8") as sf:
        sf.write(markdown_text.rstrip() + "\n\n")


def write_outputs(output_path: str, pairs: Sequence[tuple[str, str]]) -> None:
    if not output_path:
        return
    with open(output_path, "a", encoding="utf-8") as out:
        for key, value in pairs:
            out.write(f"{key}={value}\n")


def _git_cmd(
    repo_root: str,
    git_args: Sequence[str],
    override_http_header: bool,
) -> list[str]:
    cmd = ["git", "-C", repo_root]
    if override_http_header:
        cmd.extend(["-c", "http.https://github.com/.extraheader="])
    cmd.extend(git_args)
    return cmd


def _create_askpass_helper() -> str:
    fd, path = tempfile.mkstemp(prefix="luz_isla_release_askpass_", suffix=".sh")
    try:
        os.chmod(path, 0o700)
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            f.write(
                "#!/bin/sh\n"
                "case \"$1\" in\n"
                "  *Username*|*username*) printf '%s\\n' 'x-access-token' ;;\n"
                "  *) printf '%s\\n' \"${PUSH_GIT_PASSWORD:-}\" ;;\n"
                "esac\n"
            )
    except Exception:
        if os.path.exists(path):
            os.unlink(path)
        raise
    return path


def _has_real_version_section(changelog_text: str, norm_ver: str) -> bool:
    clean = gcl.strip_html_comments(changelog_text)
    pattern = re.compile(rf"^##\s+\[v?{re.escape(norm_ver)}\](?:\s|$)", re.MULTILINE)
    return bool(pattern.search(clean))


def _ensure_release_section_has_bullets(changelog_text: str, norm_ver: str) -> None:
    clean = gcl.strip_html_comments(changelog_text)
    pattern = re.compile(
        rf"^##\s+\[v?{re.escape(norm_ver)}\][^\n]*\n(.*?)(?=^##\s+\[|\Z)",
        re.MULTILINE | re.DOTALL,
    )
    match = pattern.search(clean)
    if not match:
        raise ValueError(
            f"CHANGELOG.md no contiene la sección '## [{norm_ver}]' después de la promoción."
        )
    body = re.sub(r"\n---\s*$", "", match.group(1).strip()).strip()
    if not body:
        raise ValueError(
            f"La sección '## [{norm_ver}]' en CHANGELOG.md está vacía. "
            "No se publicará una release sin notas."
        )


def prepare_and_push_release_commit(
    *,
    repo_root: str,
    released_vname: str,
    released_vcode: str,
    release_date: str,
    next_year: int,
    next_month: int,
    next_day: int,
    next_build: int,
    sync_version_properties: bool = True,
    is_tag_push: bool = False,
    push_token: str = "",
    token_source: str = "github_token",
    summary_path: str = "",
    output_path: str = "",
    runner: Runner = default_runner,
) -> int:
    """
    Promueve [Unreleased], regenera CHANGELOG_LITE.md, sincroniza AppChangelogCatalog.kt y
    ChangelogSyncTest.kt, avanza version.properties (si aplica) y hace push normal a main.
    Nunca usa force-push. Falla antes de modificar main si [Unreleased] está vacío.
    """
    norm_ver = released_vname.strip().lstrip("vV")
    if not norm_ver:
        raise ValueError("RELEASED_VNAME es obligatorio.")

    vbp.validate_version_parts(
        next_year, next_month, next_day, next_build, "siguiente ciclo"
    )
    next_tuple = (next_year, next_month, next_day, next_build)
    next_vname = vbp.format_version_name(*next_tuple)

    # 1. Leer archivos requeridos en el árbol de trabajo
    cl_path = os.path.join(repo_root, "CHANGELOG.md")
    lite_path = os.path.join(repo_root, "CHANGELOG_LITE.md")
    cat_path = os.path.join(repo_root, APP_CATALOG_REL_PATH)
    test_path = os.path.join(repo_root, CHANGELOG_TEST_REL_PATH)
    vp_path = os.path.join(repo_root, "version.properties")

    for required in (cl_path, cat_path, test_path, vp_path):
        if not os.path.isfile(required):
            raise RuntimeError(f"Falta el archivo requerido para preparar la release: '{required}'.")

    with open(cl_path, "r", encoding="utf-8") as f:
        current_cl = f.read()
    current_lite = ""
    if os.path.isfile(lite_path):
        with open(lite_path, "r", encoding="utf-8") as f:
            current_lite = f.read()
    with open(cat_path, "r", encoding="utf-8") as f:
        current_cat = f.read()
    with open(test_path, "r", encoding="utf-8") as f:
        current_test = f.read()
    with open(vp_path, "r", encoding="utf-8") as f:
        current_vp = f.read()

    # 2. Validar contenido y calcular TODOS los cambios en memoria antes de tocar disco o git
    already_promoted = _has_real_version_section(current_cl, norm_ver)
    updated_cl, cl_changed = gcl.promote_unreleased_section(
        changelog_text=current_cl,
        version_name=norm_ver,
        release_date=release_date,
        build_code=released_vcode,
        require_content=not already_promoted,
    )
    _ensure_release_section_has_bullets(updated_cl, norm_ver)

    entries = gcl.parse_changelog_entries(updated_cl)
    expected_lite = gcl.render_lite_markdown(entries)
    gcl.validate_lite_structure(expected_lite)
    gcl.validate_existing_lite(expected_lite, entries, expected_lite)
    lite_changed = current_lite != expected_lite

    updated_cat, cat_changed = gcl.update_app_changelog_catalog_text(current_cat, entries)
    updated_test, test_changed = gcl.update_changelog_sync_test_text(
        current_test, entries[0].version
    )

    current_vp_tuple = vbp.parse_version_properties_text(current_vp, "version.properties")
    vp_changed = False
    updated_vp = current_vp
    if sync_version_properties and next_tuple > current_vp_tuple:
        updated_vp = render_version_properties(next_year, next_month, next_day, next_build)
        vp_changed = updated_vp != current_vp

    pending_writes: list[tuple[str, str, str]] = []
    if cl_changed:
        pending_writes.append(("CHANGELOG.md", cl_path, updated_cl))
    if lite_changed:
        pending_writes.append(("CHANGELOG_LITE.md", lite_path, expected_lite))
    if cat_changed:
        pending_writes.append((APP_CATALOG_REL_PATH, cat_path, updated_cat))
    if test_changed:
        pending_writes.append((CHANGELOG_TEST_REL_PATH, test_path, updated_test))
    if vp_changed:
        pending_writes.append(("version.properties", vp_path, updated_vp))

    use_override_auth = bool(push_token)
    askpass_path = _create_askpass_helper() if use_override_auth else ""
    extra_env: dict[str, str] = {}
    if push_token:
        extra_env["PUSH_GIT_PASSWORD"] = push_token
        extra_env["GIT_TERMINAL_PROMPT"] = "0"
        extra_env["GIT_ASKPASS"] = askpass_path

    def run_git(git_args: Sequence[str], check: bool = True) -> subprocess.CompletedProcess:
        cmd = _git_cmd(repo_root, git_args, override_http_header=use_override_auth)
        res = runner(cmd, extra_env)
        if check and res.returncode != 0:
            raise RuntimeError(
                f"Comando git {' '.join(git_args)} falló ({res.returncode}):\n"
                f"{res.stdout}\n{res.stderr}".strip()
            )
        return res

    try:
        head_sha = run_git(["rev-parse", "HEAD"]).stdout.strip()

        # 3. Idempotencia: si nada cambió, no hacer commit ni push vacío
        if not pending_writes:
            print(
                f"Idempotente: main ya tiene v{norm_ver} sincronizado "
                f"(CHANGELOG, CHANGELOG_LITE, catálogo Android, test y version.properties al día)."
            )
            write_outputs(
                output_path,
                [
                    ("target_commit_sha", head_sha),
                    ("committed", "false"),
                    ("changed_files", ""),
                ],
            )
            append_summary(
                summary_path,
                f"### Preparación previa a Release (`v{norm_ver}`)\n"
                f"- Commit base reutilizado sin cambios duplicados: `{head_sha[:7]}`\n"
                "- `CHANGELOG.md`, `CHANGELOG_LITE.md`, `AppChangelogCatalog.kt`, `ChangelogSyncTest.kt` y `version.properties` ya estaban al día.",
            )
            return 0

        # 4. Verificar que HEAD coincide con origin/main antes de escribir y empujar (sin force-push)
        run_git(["fetch", "origin", "main"])
        remote_main_sha = run_git(["rev-parse", "origin/main"]).stdout.strip()
        if head_sha != remote_main_sha:
            context = "el tag empujado" if is_tag_push else "el commit actual"
            raise RuntimeError(
                f"No se puede commitear directamente en 'main' porque {context} ({head_sha[:7]}) "
                f"no coincide con 'origin/main' ({remote_main_sha[:7]}). "
                "Vuelve a lanzar la release desde la punta de 'main' (no se usa force-push)."
            )

        # 5. Escribir únicamente los archivos modificados y comprobar paridad final
        changed_rel_paths: list[str] = []
        for rel_path, abs_path, content in pending_writes:
            with open(abs_path, "w", encoding="utf-8") as f:
                f.write(content)
            changed_rel_paths.append(rel_path)

        # 6. Commit y push normal a main (PROHIBIDO --force / --force-with-lease)
        actor_name = (
            "luz-isla-release-bot[bot]"
            if token_source == "github_app"
            else "github-actions[bot]"
        )
        actor_email = f"{actor_name}@users.noreply.github.com"
        run_git(["config", "user.name", actor_name])
        run_git(["config", "user.email", actor_email])
        run_git(["add", "--", *changed_rel_paths])

        commit_msg = (
            f"chore(release): preparar v{norm_ver} "
            "(changelog, catálogo incluido y siguiente versión) [skip ci]"
        )
        run_git(["commit", "-m", commit_msg])

        push_res = run_git(["push", "origin", "HEAD:refs/heads/main"], check=False)
        if push_res.returncode != 0:
            detail = f"{push_res.stdout}\n{push_res.stderr}".strip()
            raise RuntimeError(
                f"No se pudo hacer push directo a 'main' para preparar v{norm_ver} "
                f"(posible protección de rama, permisos insuficientes en token '{token_source}' "
                f"o push concurrente en 'main'). NO se compiló ni publicó ninguna release. "
                f"Detalle: {detail}"
            )

        new_head_sha = run_git(["rev-parse", "HEAD"]).stdout.strip()
        changed_list = ", ".join(changed_rel_paths)
        print(
            f"Preparación en main completada para v{norm_ver}: commit {new_head_sha[:7]} "
            f"({changed_list})."
        )
        write_outputs(
            output_path,
            [
                ("target_commit_sha", new_head_sha),
                ("committed", "true"),
                ("changed_files", changed_list),
            ],
        )
        vp_note = (
            f"`{next_vname}`"
            if vp_changed
            else f"sin cambio (`{vbp.format_version_name(*current_vp_tuple)}`)"
        )
        append_summary(
            summary_path,
            f"### Preparación previa a Release (`v{norm_ver}`)\n"
            f"- Commit publicado en `main`: `{new_head_sha[:7]}` (token: `{token_source}`)\n"
            f"- Archivos actualizados: `{changed_list}`\n"
            f"- `version.properties` para el siguiente ciclo: {vp_note}",
        )
        return 0
    finally:
        if askpass_path and os.path.exists(askpass_path):
            os.unlink(askpass_path)


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(
        description="Promueve changelogs, sincroniza catálogo Android, actualiza version.properties y commitea en main antes de publicar."
    )
    parser.add_argument("--repo-root", default=".")
    args = parser.parse_args(argv)

    sync_vp_raw = os.environ.get("SYNC_VERSION_PROPERTIES", "true").strip().lower()
    sync_vp = sync_vp_raw not in ("false", "0", "no")
    is_tag_push = os.environ.get("GITHUB_REF_TYPE", "").strip() == "tag"

    try:
        return prepare_and_push_release_commit(
            repo_root=args.repo_root,
            released_vname=os.environ["RELEASED_VNAME"],
            released_vcode=os.environ.get("RELEASED_VCODE", "").strip(),
            release_date=os.environ["RELEASE_DATE"],
            next_year=int(os.environ["NEXT_YEAR"]),
            next_month=int(os.environ["NEXT_MONTH"]),
            next_day=int(os.environ["NEXT_DAY"]),
            next_build=int(os.environ["NEXT_BUILD"]),
            sync_version_properties=sync_vp,
            is_tag_push=is_tag_push,
            push_token=os.environ.get("PUSH_AUTH_TOKEN", "").strip(),
            token_source=os.environ.get("PUSH_TOKEN_SOURCE", "github_token").strip() or "github_token",
            summary_path=os.environ.get("GITHUB_STEP_SUMMARY", "").strip(),
            output_path=os.environ.get("GITHUB_OUTPUT", "").strip(),
        )
    except Exception as exc:
        print(f"::error::{exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
