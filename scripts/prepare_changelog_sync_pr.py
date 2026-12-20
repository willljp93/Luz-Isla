#!/usr/bin/env python3
"""Prepara de forma idempotente el PR separado de CHANGELOG.md y CHANGELOG_LITE.md tras un Release oficial."""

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
ALLOWED_CHANGELOG_FILES = vbp.ALLOWED_CHANGELOG_FILES
APP_CATALOG_REL_PATH = gcl.DEFAULT_APP_CATALOG_PATH
CHANGELOG_TEST_REL_PATH = gcl.DEFAULT_CHANGELOG_TEST_PATH


def default_runner(
    cmd: Sequence[str], extra_env: Optional[dict[str, str]] = None
) -> subprocess.CompletedProcess:
    env = os.environ.copy()
    if extra_env:
        env.update(extra_env)
    return subprocess.run(cmd, capture_output=True, text=True, check=False, env=env)


def append_summary(summary_path: str, markdown_text: str) -> None:
    if not summary_path:
        return
    with open(summary_path, "a", encoding="utf-8") as sf:
        sf.write(markdown_text.rstrip() + "\n\n")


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
    fd, path = tempfile.mkstemp(prefix="luz_isla_changelog_askpass_", suffix=".sh")
    try:
        os.chmod(path, 0o700)
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            f.write(
                "#!/bin/sh\n"
                "case \"$1\" in\n"
                "  *Username*|*username*) printf '%s\\n' 'x-access-token' ;;\n"
                "  *) printf '%s\\n' \"${PR_GIT_PASSWORD:-}\" ;;\n"
                "esac\n"
            )
    except Exception:
        if os.path.exists(path):
            os.unlink(path)
        raise
    return path


_CONVENTIONAL_COMMIT_RE = re.compile(
    r"^(?:feat|fix|chore|docs|style|refactor|perf|test|build|ci|revert|merge|bump)"
    r"(?:\([^)]+\))?!?\s*:",
    re.IGNORECASE,
)
_ENGLISH_COMMIT_WORDS = frozenset(
    {
        "add", "added", "allow", "and", "automation", "avoid", "before", "after",
        "broken", "bug", "build", "bump", "change", "changes", "cleanup", "crash",
        "disable", "enable", "ensure", "error", "errors", "feat", "feature", "fix",
        "fixed", "for", "from", "handle", "hide", "improve", "improved", "into",
        "issue", "keep", "make", "merge", "missing", "move", "prevent", "refactor",
        "release", "remove", "removed", "rename", "replace", "revert", "script",
        "scripts", "show", "support", "sync", "test", "tests", "the", "to", "unused",
        "update", "updated", "version", "warning", "warnings", "when", "with",
        "workflow", "wrong",
    }
)
_SPANISH_HINT_WORDS = frozenset(
    {
        "actualiza", "actualizado", "agrega", "agregado", "ajustes", "aviso", "avisos",
        "calendario", "cambios", "circuito", "circuitos", "con", "corrige", "corregido",
        "cuando", "del", "desde", "elimina", "eliminado", "entre", "hasta", "historial",
        "inicio", "las", "los", "mejora", "mejorado", "novedades", "para", "por", "sin",
        "sobre", "tras", "una", "uno", "versión",
    }
)


def _looks_like_raw_commit_or_english(msg: str) -> bool:
    """Detecta mensajes de commit crudos (Conventional Commits o inglés) no aptos para usuarios."""
    stripped = msg.strip()
    if not stripped:
        return True
    if _CONVENTIONAL_COMMIT_RE.match(stripped):
        return True
    low = stripped.lower()
    if low.startswith(("merge ", "revert ", "bump ")):
        return True
    if re.search(r"[áéíóúñü¿¡]", low):
        return False
    words = re.findall(r"[a-z]+", low)
    if not words:
        return True
    en_hits = sum(1 for w in words if w in _ENGLISH_COMMIT_WORDS)
    es_hits = sum(1 for w in words if w in _SPANISH_HINT_WORDS)
    return en_hits >= 2 and en_hits > es_hits


def _build_fallback_body_from_git(run_git, prev_tag: str) -> str:
    if prev_tag:
        res = run_git(["log", f"{prev_tag}..HEAD", "--oneline", "--no-merges"], check=False)
    else:
        res = run_git(["log", "-n", "10", "--oneline", "--no-merges"], check=False)
    items: list[str] = []
    if res.returncode == 0 and res.stdout.strip():
        for row in res.stdout.strip().splitlines():
            if " " not in row:
                continue
            msg = row.split(" ", 1)[1].strip()
            low = msg.lower()
            if (
                "[skip ci]" in low
                or msg.startswith("chore: bump version.properties")
                or msg.startswith("docs: sync CHANGELOG")
                or _looks_like_raw_commit_or_english(msg)
            ):
                continue
            simplified = gcl.simplify_bullet_text(msg)
            if simplified:
                bullet = f"- {simplified}"
                if bullet not in items:
                    items.append(bullet)
    if items:
        return "### Cambiado\n" + "\n".join(items[:8])
    return f"### Cambiado\n- {gcl.DEFAULT_MAINTENANCE_BULLET}"


def prepare_and_merge_changelog_sync_pr(
    *,
    repo_root: str,
    repo_slug: str,
    released_vname: str,
    released_vcode: str,
    release_tag: str,
    release_date: str,
    prev_tag: str = "",
    pr_token: str = "",
    token_source: str = "github_token",
    summary_path: str = "",
    runner: Runner = default_runner,
) -> int:
    norm_ver = released_vname.strip().lstrip("vV")
    if not norm_ver:
        raise ValueError("RELEASED_VNAME es obligatorio.")
    branch_name = f"{vbp.CHANGELOG_BRANCH_PREFIX}{norm_ver}"

    use_override_auth = bool(pr_token)
    askpass_path = _create_askpass_helper() if use_override_auth else ""

    extra_env: dict[str, str] = {}
    if pr_token:
        extra_env["GH_TOKEN"] = pr_token
        extra_env["PR_GIT_PASSWORD"] = pr_token
        extra_env["GIT_TERMINAL_PROMPT"] = "0"
        extra_env["GIT_ASKPASS"] = askpass_path

    def run_git(git_args: Sequence[str], check: bool = True) -> subprocess.CompletedProcess:
        cmd = _git_cmd(repo_root, git_args, override_http_header=use_override_auth)
        res = runner(cmd, extra_env)
        if check and res.returncode != 0:
            raise RuntimeError(
                f"Comando git {' '.join(git_args)} falló ({res.returncode}):\n{res.stdout}\n{res.stderr}".strip()
            )
        return res

    def run_gh(gh_args: Sequence[str], check: bool = False) -> subprocess.CompletedProcess:
        res = runner(["gh", *gh_args], extra_env)
        if check and res.returncode != 0:
            raise RuntimeError(
                f"Comando gh {' '.join(gh_args)} falló ({res.returncode}):\n{res.stdout}\n{res.stderr}".strip()
            )
        return res

    try:
        # 1. Partir siempre del origin/main más reciente
        run_git(["fetch", "origin", "main"])

        main_cl_res = run_git(["show", "origin/main:CHANGELOG.md"], check=False)
        if main_cl_res.returncode != 0 or not main_cl_res.stdout.strip():
            raise RuntimeError("No se pudo leer origin/main:CHANGELOG.md.")
        main_cl_text = main_cl_res.stdout

        main_lite_res = run_git(["show", "origin/main:CHANGELOG_LITE.md"], check=False)
        main_lite_text = main_lite_res.stdout if main_lite_res.returncode == 0 else ""

        main_cat_res = run_git(["show", f"origin/main:{APP_CATALOG_REL_PATH}"], check=False)
        has_main_catalog = main_cat_res.returncode == 0 and bool(main_cat_res.stdout.strip())
        main_cat_text = main_cat_res.stdout if has_main_catalog else ""

        main_test_res = run_git(["show", f"origin/main:{CHANGELOG_TEST_REL_PATH}"], check=False)
        has_main_test = main_test_res.returncode == 0 and bool(main_test_res.stdout.strip())
        main_test_text = main_test_res.stdout if has_main_test else ""

        fallback_body = _build_fallback_body_from_git(run_git, prev_tag)
        updated_cl_text, cl_changed = gcl.promote_unreleased_section(
            changelog_text=main_cl_text,
            version_name=norm_ver,
            release_date=release_date,
            build_code=released_vcode,
            fallback_body=fallback_body,
        )
        entries = gcl.parse_changelog_entries(updated_cl_text)
        expected_lite_text = gcl.render_lite_markdown(entries)
        gcl.validate_lite_structure(expected_lite_text)

        updated_cat_text, cat_changed = (
            gcl.update_app_changelog_catalog_text(main_cat_text, entries)
            if has_main_catalog
            else ("", False)
        )
        updated_test_text, test_changed = (
            gcl.update_changelog_sync_test_text(main_test_text, entries[0].version)
            if has_main_test
            else ("", False)
        )

        lite_changed = main_lite_text != expected_lite_text
        if not cl_changed and not lite_changed and not cat_changed and not test_changed:
            print(
                f"origin/main ya tiene CHANGELOG.md ({norm_ver}), CHANGELOG_LITE.md y catálogo Android sincronizados; no se requiere PR."
            )
            append_summary(
                summary_path,
                f"### Sincronización de CHANGELOG y CHANGELOG_LITE (`{norm_ver}`)\n"
                "- `origin/main` ya estaba al día; no se creó un PR duplicado.",
            )
            return 0

        # 2. Comprobar rama remota existente sin sobrescribir trabajo inesperado
        ls_remote = run_git(
            ["ls-remote", "--heads", "origin", f"refs/heads/{branch_name}"],
            check=True,
        )
        remote_oid = ""
        if ls_remote.stdout.strip():
            remote_oid = ls_remote.stdout.strip().splitlines()[0].split()[0].strip()

        branch_already_up_to_date = False
        if remote_oid:
            run_git(
                [
                    "fetch",
                    "origin",
                    f"refs/heads/{branch_name}:refs/remotes/origin/{branch_name}",
                ]
            )
            diff_res = run_git(
                ["diff", "--name-status", f"origin/main...origin/{branch_name}"]
            )
            parsed_diff = []
            for ln in diff_res.stdout.splitlines():
                ln = ln.strip()
                if not ln:
                    continue
                parts = ln.split("\t")
                status = parts[0].strip()
                path = parts[1].strip() if len(parts) == 2 else "\t".join(parts[1:])
                parsed_diff.append((status, path))

            unexpected = [
                f"{st}:{p}"
                for st, p in parsed_diff
                if not (st in ("M", "A") and p in ALLOWED_CHANGELOG_FILES)
            ]
            if unexpected:
                msg = (
                    f"::error::La rama remota '{branch_name}' ya existe y contiene cambios inesperados "
                    f"fuera de los archivos permitidos de changelog ({', '.join(unexpected)}). "
                    "Se aborta para evitar sobrescribir trabajo."
                )
                print(msg, file=sys.stderr)
                append_summary(
                    summary_path,
                    f"### Protección de rama de changelog (`{branch_name}`)\n"
                    f"- No se sobrescribió la rama existente porque contiene cambios adicionales: `{', '.join(unexpected)}`.",
                )
                return 1

            rem_cl = run_git(["show", f"origin/{branch_name}:CHANGELOG.md"], check=False)
            rem_lite = run_git(["show", f"origin/{branch_name}:CHANGELOG_LITE.md"], check=False)
            rem_cat = (
                run_git(["show", f"origin/{branch_name}:{APP_CATALOG_REL_PATH}"], check=False)
                if has_main_catalog
                else None
            )
            rem_test = (
                run_git(["show", f"origin/{branch_name}:{CHANGELOG_TEST_REL_PATH}"], check=False)
                if has_main_test
                else None
            )
            cat_matches = (not has_main_catalog) or (
                rem_cat is not None and rem_cat.returncode == 0 and rem_cat.stdout == updated_cat_text
            )
            test_matches = (not has_main_test) or (
                rem_test is not None and rem_test.returncode == 0 and rem_test.stdout == updated_test_text
            )
            if (
                rem_cl.returncode == 0
                and rem_lite.returncode == 0
                and rem_cl.stdout == updated_cl_text
                and rem_lite.stdout == expected_lite_text
                and cat_matches
                and test_matches
            ):
                branch_already_up_to_date = True
                print(
                    f"La rama remota '{branch_name}' ya contiene exactamente CHANGELOG.md, "
                    "CHANGELOG_LITE.md y el catálogo Android actualizados; se omite commit/push duplicado."
                )

        # 3. Crear o actualizar la rama únicamente si hace falta
        if not branch_already_up_to_date:
            run_git(["checkout", "-B", branch_name, "origin/main"])
            cl_path = os.path.join(repo_root, "CHANGELOG.md")
            lite_path = os.path.join(repo_root, "CHANGELOG_LITE.md")
            with open(cl_path, "w", encoding="utf-8") as f:
                f.write(updated_cl_text)
            with open(lite_path, "w", encoding="utf-8") as f:
                f.write(expected_lite_text)

            files_to_add = []
            if cl_changed:
                files_to_add.append("CHANGELOG.md")
            if lite_changed:
                files_to_add.append("CHANGELOG_LITE.md")
            if has_main_catalog and cat_changed:
                cat_path = os.path.join(repo_root, APP_CATALOG_REL_PATH)
                os.makedirs(os.path.dirname(cat_path), exist_ok=True)
                with open(cat_path, "w", encoding="utf-8") as f:
                    f.write(updated_cat_text)
                files_to_add.append(APP_CATALOG_REL_PATH)
            if has_main_test and test_changed:
                test_path = os.path.join(repo_root, CHANGELOG_TEST_REL_PATH)
                os.makedirs(os.path.dirname(test_path), exist_ok=True)
                with open(test_path, "w", encoding="utf-8") as f:
                    f.write(updated_test_text)
                files_to_add.append(CHANGELOG_TEST_REL_PATH)

            actor_name = (
                "luz-isla-release-bot[bot]"
                if token_source == "github_app"
                else "github-actions[bot]"
            )
            actor_email = f"{actor_name}@users.noreply.github.com"
            run_git(["config", "user.name", actor_name])
            run_git(["config", "user.email", actor_email])

            run_git(["add", *files_to_add])

            commit_msg = f"docs: sync CHANGELOG and CHANGELOG_LITE after release v{norm_ver}"
            run_git(["commit", "-m", commit_msg])

            if remote_oid:
                run_git(
                    [
                        "push",
                        f"--force-with-lease=refs/heads/{branch_name}:{remote_oid}",
                        "origin",
                        f"HEAD:refs/heads/{branch_name}",
                    ]
                )
            else:
                run_git(["push", "origin", f"HEAD:refs/heads/{branch_name}"])

        # 4. Crear o reutilizar PR (idempotente)
        pr_title = f"docs: actualizar CHANGELOG y CHANGELOG_LITE tras {release_tag}"
        pr_body = (
            f"Promueve `[Unreleased]` (si aún estaba pendiente) a `[{norm_ver}]` en `CHANGELOG.md`, "
            f"regenera `CHANGELOG_LITE.md` y sincroniza `AppChangelogCatalog.bundledLiteHistory()` y "
            f"`ChangelogSyncTest` tras la publicación oficial de `{release_tag}`.\n\n"
            "Este Pull Request modifica exclusivamente archivos de historial y sus regiones administradas "
            "de paridad Android, respeta las reglas de protección de `main` y ejecuta la validación "
            "automática ligera (`validate-changelog-sync`, `generate_changelog_lite.py --check --check-app` "
            "y `test_generate_changelog_lite.py`)."
        )
        compare_url = (
            f"https://github.com/{repo_slug}/compare/main...{branch_name}?expand=1"
        )

        pr_url = ""
        existing = run_gh(
            [
                "pr",
                "list",
                "--base",
                "main",
                "--head",
                branch_name,
                "--state",
                "open",
                "--json",
                "number,url,headRefOid",
            ]
        )
        if existing.returncode == 0 and existing.stdout.strip():
            try:
                prs = __import__("json").loads(existing.stdout)
                if isinstance(prs, list) and prs:
                    pr_url = (prs[0].get("url") or "").strip()
                    print(f"Reutilizando PR abierto de changelog: {pr_url}")
            except Exception:
                pass

        if not pr_url:
            pr_res = run_gh(
                [
                    "pr",
                    "create",
                    "--base",
                    "main",
                    "--head",
                    branch_name,
                    "--title",
                    pr_title,
                    "--body",
                    pr_body,
                ]
            )
            if pr_res.returncode == 0:
                pr_url = pr_res.stdout.strip()
                print(f"PR de changelog creado: {pr_url}")
            else:
                err_detail = f"{pr_res.stdout}\n{pr_res.stderr}".strip()
                print(
                    f"::warning::El Release '{release_tag}' se publicó y la rama '{branch_name}' está lista, "
                    f"pero no se pudo crear el PR de changelog automáticamente ({err_detail}). "
                    f"Ábrelo manualmente: {compare_url}"
                )
                append_summary(
                    summary_path,
                    f"### Acción opcional: sincronizar CHANGELOG y CHANGELOG_LITE (`{norm_ver}`)\n"
                    f"- Rama preparada: `{branch_name}`\n"
                    f"- Token utilizado: `{token_source}`\n"
                    f"- Abrir PR manualmente: {compare_url}",
                )
                return 0

        # 5. Solicitar auto-merge respetando ruleset (sin --admin)
        merge_res = run_gh(
            ["pr", "merge", pr_url, "--auto", "--squash", "--delete-branch"]
        )
        if merge_res.returncode == 0:
            auto_merge_status = "programado (`--auto --squash --delete-branch`)"
        else:
            merge_detail = f"{merge_res.stdout}\n{merge_res.stderr}".strip()
            auto_merge_status = (
                "pendiente de configuración o estado del ruleset "
                f"(detalle: {merge_detail or 'verifica Allow auto-merge en Settings'})"
            )

        append_summary(
            summary_path,
            "### Sincronización de CHANGELOG y CHANGELOG_LITE\n"
            f"- PR automático: {pr_url}\n"
            f"- Token empleado: `{token_source}`\n"
            f"- Auto-merge (sin bypass de reglas): {auto_merge_status}",
        )
        return 0
    finally:
        if askpass_path and os.path.exists(askpass_path):
            os.unlink(askpass_path)


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(
        description="Crea o reutiliza el PR post-release de CHANGELOG.md y CHANGELOG_LITE.md."
    )
    parser.add_argument("--repo-root", default=".")
    args = parser.parse_args(argv)

    try:
        return prepare_and_merge_changelog_sync_pr(
            repo_root=args.repo_root,
            repo_slug=os.environ["REPO_SLUG"],
            released_vname=os.environ["RELEASED_VNAME"],
            released_vcode=os.environ.get("RELEASED_VCODE", "").strip(),
            release_tag=os.environ["RELEASE_TAG"],
            release_date=os.environ["RELEASE_DATE"],
            prev_tag=os.environ.get("PREV_TAG", "").strip(),
            pr_token=os.environ.get("PR_AUTH_TOKEN", "").strip(),
            token_source=os.environ.get("PR_TOKEN_SOURCE", "github_token").strip() or "github_token",
            summary_path=os.environ.get("GITHUB_STEP_SUMMARY", "").strip(),
        )
    except Exception as exc:
        print(f"::error::{exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
