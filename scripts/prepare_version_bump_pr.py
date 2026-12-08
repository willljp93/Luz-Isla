#!/usr/bin/env python3
"""Prepara de forma idempotente y segura la rama y PR de version.properties tras un Release oficial."""

from __future__ import annotations

import argparse
import json
import os
import subprocess
import sys
import tempfile
from typing import Callable, Optional, Sequence

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import validate_version_bump_pr as vbp  # noqa: E402


Runner = Callable[[Sequence[str], Optional[dict[str, str]]], subprocess.CompletedProcess]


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


def render_version_properties(year: int, month: int, day: int, build: int) -> str:
    return (
        "# Fuente única de verdad para el versionado AÑO.MES.DÍA.COMPILACIÓN (YYYY.MM.DD.N)\n"
        f"APP_VERSION_YEAR={year}\n"
        f"APP_VERSION_MONTH={month}\n"
        f"APP_VERSION_DAY={day}\n"
        f"APP_VERSION_BUILD={build}\n"
    )


def _git_cmd(
    repo_root: str,
    git_args: Sequence[str],
    override_http_header: bool,
) -> list[str]:
    cmd = ["git", "-C", repo_root]
    if override_http_header:
        # Anula cualquier header persistido por actions/checkout para usar el token dedicado del paso.
        cmd.extend(["-c", "http.https://github.com/.extraheader="])
    cmd.extend(git_args)
    return cmd


def _create_askpass_helper() -> str:
    fd, path = tempfile.mkstemp(prefix="luz_isla_askpass_", suffix=".sh")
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


def prepare_and_merge_version_bump_pr(
    *,
    repo_root: str,
    repo_slug: str,
    next_year: int,
    next_month: int,
    next_day: int,
    next_build: int,
    released_vname: str,
    release_tag: str,
    pr_token: str = "",
    token_source: str = "github_token",
    summary_path: str = "",
    runner: Runner = default_runner,
) -> int:
    vbp.validate_version_parts(
        next_year, next_month, next_day, next_build, "siguiente ciclo"
    )
    next_tuple = (next_year, next_month, next_day, next_build)
    next_vname = vbp.format_version_name(*next_tuple)
    branch_name = f"{vbp.BRANCH_PREFIX}{released_vname}"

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
        # 1. Siempre partir del origin/main más reciente
        run_git(["fetch", "origin", "main"])

        main_vp_res = run_git(["show", "origin/main:version.properties"], check=False)
        if main_vp_res.returncode == 0 and main_vp_res.stdout.strip():
            main_tuple = vbp.parse_version_properties_text(
                main_vp_res.stdout, "origin/main:version.properties"
            )
            if main_tuple >= next_tuple:
                print(
                    f"origin/main ya se encuentra en {vbp.format_version_name(*main_tuple)} "
                    f">= objetivo {next_vname}; no se requiere PR."
                )
                append_summary(
                    summary_path,
                    f"### Siguiente ciclo de versión (`{next_vname}`)\n"
                    f"- `origin/main` ya está en `{vbp.format_version_name(*main_tuple)}`; no se creó un PR duplicado.",
                )
                return 0

        # 2. Comprobar si ya existe la rama remota y validar que no tenga cambios inesperados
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
            diff_lines = [
                ln.strip() for ln in diff_res.stdout.splitlines() if ln.strip()
            ]
            parsed_diff = []
            for ln in diff_lines:
                parts = ln.split("\t")
                status = parts[0].strip()
                path = parts[1].strip() if len(parts) == 2 else "\t".join(parts[1:])
                parsed_diff.append((status, path))

            unexpected = [
                f"{st}:{p}"
                for st, p in parsed_diff
                if not (st in ("M", "A") and p == "version.properties")
            ]
            if unexpected:
                msg = (
                    f"::error::La rama remota '{branch_name}' ya existe y contiene cambios inesperados "
                    f"fuera de 'version.properties' ({', '.join(unexpected)}). "
                    "Se aborta la actualización automática para evitar sobrescribir trabajo."
                )
                print(msg, file=sys.stderr)
                append_summary(
                    summary_path,
                    f"### Protección de rama automática (`{branch_name}`)\n"
                    f"- No se sobrescribió la rama existente porque contiene cambios adicionales: `{', '.join(unexpected)}`.",
                )
                return 1

            branch_vp_res = run_git(
                ["show", f"origin/{branch_name}:version.properties"], check=False
            )
            if branch_vp_res.returncode == 0:
                try:
                    remote_tuple = vbp.parse_version_properties_text(
                        branch_vp_res.stdout,
                        f"origin/{branch_name}:version.properties",
                    )
                    if remote_tuple == next_tuple and len(parsed_diff) == 1:
                        branch_already_up_to_date = True
                        print(
                            f"La rama remota '{branch_name}' ya apunta exactamente a {next_vname} "
                            "con diff exclusivo en version.properties; se omite commit/push duplicado."
                        )
                    elif remote_tuple > next_tuple:
                        msg = (
                            f"::error::La rama remota '{branch_name}' ya tiene versión "
                            f"{vbp.format_version_name(*remote_tuple)} > objetivo {next_vname}. "
                            "Se aborta para evitar degradación o sobrescritura."
                        )
                        print(msg, file=sys.stderr)
                        return 1
                except vbp.VersionBumpValidationError as exc:
                    print(
                        f"Rama remota '{branch_name}' tiene version.properties inválido ({exc}); "
                        "se reconstruirá limpiamente desde origin/main."
                    )

        # 3. Crear o actualizar la rama únicamente si hace falta
        if not branch_already_up_to_date:
            run_git(["checkout", "-B", branch_name, "origin/main"])
            vp_file = os.path.join(repo_root, "version.properties")
            with open(vp_file, "w", encoding="utf-8") as f:
                f.write(render_version_properties(*next_tuple))

            actor_name = (
                "luz-isla-release-bot[bot]"
                if token_source == "github_app"
                else "github-actions[bot]"
            )
            actor_email = f"{actor_name}@users.noreply.github.com"
            run_git(["config", "user.name", actor_name])
            run_git(["config", "user.email", actor_email])
            run_git(["add", "version.properties"])

            commit_msg = (
                f"chore: bump version.properties after release v{released_vname} to {next_vname}"
            )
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

        # 4. Reutilizar PR abierto existente o crear uno nuevo (idempotente)
        pr_title = (
            f"chore: actualizar version.properties a {next_vname} tras {release_tag}"
        )
        pr_body = (
            f"Actualiza `version.properties` al siguiente ciclo (`{next_vname}`) tras la publicación oficial de `{release_tag}`.\n\n"
            "Este Pull Request respeta las reglas de protección de `main`, modifica exclusivamente `version.properties` "
            "y ejecuta la validación ligera automática en `build-and-test` antes de fusionarse."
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
                prs = json.loads(existing.stdout)
                if isinstance(prs, list) and prs:
                    pr_url = (prs[0].get("url") or "").strip()
                    print(f"Reutilizando PR abierto existente: {pr_url}")
            except json.JSONDecodeError:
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
                print(f"PR creado: {pr_url}")
            else:
                err_detail = f"{pr_res.stdout}\n{pr_res.stderr}".strip()
                if "not permitted to create or approve pull requests" in err_detail:
                    print(
                        f"::warning::La rama '{branch_name}' está lista con version.properties={next_vname}, "
                        "pero GitHub Actions no tiene permiso para crear Pull Requests. "
                        "Configura GitHub App (RELEASE_BOT_CLIENT_ID/APP_ID + RELEASE_BOT_PRIVATE_KEY) o "
                        "activa Settings -> Actions -> General -> 'Allow GitHub Actions to create and approve pull requests'. "
                        f"Enlace manual: {compare_url}"
                    )
                else:
                    print(
                        f"::warning::El Release '{release_tag}' se publicó y la rama '{branch_name}' está lista, "
                        f"pero no se pudo crear el PR automáticamente ({err_detail}). Ábrelo manualmente: {compare_url}"
                    )
                append_summary(
                    summary_path,
                    f"### Acción opcional: actualizar `version.properties` a `{next_vname}`\n"
                    f"- Rama preparada: `{branch_name}`\n"
                    f"- Token utilizado: `{token_source}`\n"
                    f"- Abrir PR manualmente: {compare_url}",
                )
                return 0

        # 5. Solicitar auto-merge respetando el ruleset (sin --admin, tanto si es nuevo como si ya existía)
        merge_res = run_gh(
            ["pr", "merge", pr_url, "--auto", "--squash", "--delete-branch"]
        )
        if merge_res.returncode == 0:
            auto_merge_status = "programado (`--auto --squash --delete-branch`)"
            print(f"Auto-merge programado exitosamente para {pr_url}")
        else:
            merge_detail = f"{merge_res.stdout}\n{merge_res.stderr}".strip()
            auto_merge_status = (
                "pendiente de configuración o estado del ruleset "
                f"(detalle: {merge_detail or 'verifica Allow auto-merge en Settings'})"
            )
            print(
                f"Auto-merge no pudo activarse inmediatamente para {pr_url}: {merge_detail}"
            )

        append_summary(
            summary_path,
            "### Siguiente ciclo de versión\n"
            f"- PR automático: {pr_url}\n"
            f"- Token empleado para rama/PR: `{token_source}`\n"
            f"- Auto-merge (sin bypass de reglas): {auto_merge_status}",
        )
        return 0
    finally:
        if askpass_path and os.path.exists(askpass_path):
            os.unlink(askpass_path)


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(
        description="Crea o reutiliza el PR post-release de version.properties y programa auto-merge."
    )
    parser.add_argument("--repo-root", default=".")
    args = parser.parse_args(argv)

    pr_token = os.environ.get("PR_AUTH_TOKEN", "").strip()
    token_source = os.environ.get("PR_TOKEN_SOURCE", "github_token").strip() or "github_token"
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY", "").strip()

    try:
        return prepare_and_merge_version_bump_pr(
            repo_root=args.repo_root,
            repo_slug=os.environ["REPO_SLUG"],
            next_year=int(os.environ["NEXT_YEAR"]),
            next_month=int(os.environ["NEXT_MONTH"]),
            next_day=int(os.environ["NEXT_DAY"]),
            next_build=int(os.environ["NEXT_BUILD"]),
            released_vname=os.environ["RELEASED_VNAME"],
            release_tag=os.environ["RELEASE_TAG"],
            pr_token=pr_token,
            token_source=token_source,
            summary_path=summary_path,
        )
    except Exception as exc:
        print(f"::error::{exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
