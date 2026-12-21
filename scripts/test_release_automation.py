#!/usr/bin/env python3
"""Pruebas automatizadas (escenarios A-G) para scripts y workflows de version.properties."""

from __future__ import annotations

import json
import os
import re
import subprocess
import sys
import tempfile
import unittest

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SCRIPT_DIR = os.path.join(REPO_ROOT, "scripts")
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import prepare_release_commit as prep  # noqa: E402
import validate_version_bump_pr as vbp  # noqa: E402


def _git(repo: str, *args: str) -> str:
    res = subprocess.run(
        ["git", "-C", repo, *args],
        capture_output=True,
        text=True,
        check=True,
    )
    return res.stdout.strip()


def _init_git_repo(root: str, initial_vp: str) -> str:
    subprocess.run(["git", "init", "-b", "main", root], capture_output=True, text=True, check=True)
    _git(root, "config", "user.name", "Test Bot")
    _git(root, "config", "user.email", "test@example.com")
    with open(os.path.join(root, "version.properties"), "w", encoding="utf-8") as f:
        f.write(initial_vp)
    with open(os.path.join(root, "README.md"), "w", encoding="utf-8") as f:
        f.write("# Luz Isla\n")
    _git(root, "add", ".")
    _git(root, "commit", "-m", "init")
    return _git(root, "rev-parse", "HEAD")


def _extract_on_block(workflow_text: str) -> str:
    m = re.search(r"(?ms)^on:\n(.*?)(?=^\S|\Z)", workflow_text)
    assert m is not None
    return m.group(1)


class ValidateVersionBumpPrTest(unittest.TestCase):
    def test_case_a_automated_bump_pr_only_version_properties_passes_and_skips_gradle(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            base_sha = _init_git_repo(tmp, prep.render_version_properties(2026, 12, 7, 2))
            branch = "automation/bump-version-after-2026.12.07.2"
            _git(tmp, "checkout", "-b", branch)
            with open(os.path.join(tmp, "version.properties"), "w", encoding="utf-8") as f:
                f.write(prep.render_version_properties(2026, 12, 7, 3))
            _git(tmp, "add", "version.properties")
            _git(tmp, "commit", "-m", "chore: bump version")
            head_sha = _git(tmp, "rev-parse", "HEAD")

            out_file = os.path.join(tmp, "github_output.txt")
            rc_cls = vbp.main(
                [
                    "classify",
                    "--event-name",
                    "pull_request",
                    "--base-ref",
                    "main",
                    "--head-ref",
                    branch,
                    "--base-sha",
                    base_sha,
                    "--head-sha",
                    head_sha,
                    "--repo-root",
                    tmp,
                    "--github-output",
                    out_file,
                ]
            )
            self.assertEqual(rc_cls, 0)
            with open(out_file, "r", encoding="utf-8") as f:
                out_content = f.read()
            self.assertIn("skip_build=true", out_content)
            self.assertIn("skip_reason=version_bump", out_content)

            summary_file = os.path.join(tmp, "step_summary.md")
            rc_val = vbp.main(
                [
                    "validate",
                    "--base-ref",
                    "main",
                    "--head-ref",
                    branch,
                    "--base-sha",
                    base_sha,
                    "--head-sha",
                    head_sha,
                    "--repo-root",
                    tmp,
                    "--github-step-summary",
                    summary_file,
                ]
            )
            self.assertEqual(rc_val, 0)
            with open(summary_file, "r", encoding="utf-8") as f:
                summary = f.read()
            self.assertIn("Validación ligera administrativa", summary)
            self.assertIn("No equivale a una compilación Android", summary)
            self.assertIn("2026.12.07.3", summary)
            self.assertIn("26120703", summary)

    def test_case_a_rollover_build_99_to_next_day_build_1(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            base_sha = _init_git_repo(tmp, prep.render_version_properties(2026, 12, 31, 99))
            branch = "automation/bump-version-after-2026.12.31.99"
            _git(tmp, "checkout", "-b", branch)
            with open(os.path.join(tmp, "version.properties"), "w", encoding="utf-8") as f:
                f.write(prep.render_version_properties(2027, 1, 1, 1))
            _git(tmp, "add", "version.properties")
            _git(tmp, "commit", "-m", "chore: rollover")
            head_sha = _git(tmp, "rev-parse", "HEAD")

            info = vbp.validate_version_bump_pr(
                repo_root=tmp,
                base_ref="main",
                head_ref=branch,
                base_sha=base_sha,
                head_sha=head_sha,
            )
            self.assertEqual(info["new_version_name"], "2027.01.01.1")
            self.assertEqual(info["new_version_code"], 27010101)

    def test_case_b_automation_branch_touching_extra_file_forces_full_ci_and_fails_validator(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            base_sha = _init_git_repo(tmp, prep.render_version_properties(2026, 12, 7, 2))
            branch = "automation/bump-version-after-2026.12.07.2"
            _git(tmp, "checkout", "-b", branch)
            with open(os.path.join(tmp, "version.properties"), "w", encoding="utf-8") as f:
                f.write(prep.render_version_properties(2026, 12, 7, 3))
            with open(os.path.join(tmp, "MainActivity.kt"), "w", encoding="utf-8") as f:
                f.write("class MainActivity {}\n")
            _git(tmp, "add", ".")
            _git(tmp, "commit", "-m", "sneaky code change")
            head_sha = _git(tmp, "rev-parse", "HEAD")

            out_file = os.path.join(tmp, "github_output.txt")
            rc_cls = vbp.main(
                [
                    "classify",
                    "--event-name",
                    "pull_request",
                    "--base-ref",
                    "main",
                    "--head-ref",
                    branch,
                    "--base-sha",
                    base_sha,
                    "--head-sha",
                    head_sha,
                    "--repo-root",
                    tmp,
                    "--github-output",
                    out_file,
                ]
            )
            self.assertEqual(rc_cls, 0)
            with open(out_file, "r", encoding="utf-8") as f:
                out_content = f.read()
            self.assertIn("skip_build=false", out_content)
            self.assertIn("skip_reason=full_ci", out_content)

            # Defensa en profundidad: el validador ligero también rechaza cualquier archivo extra
            with self.assertRaises(vbp.VersionBumpValidationError):
                vbp.validate_version_bump_pr(
                    repo_root=tmp,
                    base_ref="main",
                    head_ref=branch,
                    base_sha=base_sha,
                    head_sha=head_sha,
                )

    def test_case_c_normal_pr_even_touching_version_properties_runs_full_ci(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            base_sha = _init_git_repo(tmp, prep.render_version_properties(2026, 12, 7, 2))
            _git(tmp, "checkout", "-b", "feat/nueva-funcion")
            with open(os.path.join(tmp, "version.properties"), "w", encoding="utf-8") as f:
                f.write(prep.render_version_properties(2026, 12, 7, 3))
            _git(tmp, "add", "version.properties")
            _git(tmp, "commit", "-m", "manual bump on feature branch")
            head_sha = _git(tmp, "rev-parse", "HEAD")

            diff_entries = vbp.get_git_diff_entries(tmp, base_sha, head_sha)
            skip_build, skip_reason = vbp.classify_pr_changes(
                event_name="pull_request",
                base_ref="main",
                head_ref="feat/nueva-funcion",
                diff_entries=diff_entries,
            )
            self.assertFalse(skip_build)
            self.assertEqual(skip_reason, "full_ci")

    def test_case_e_push_and_conf_circuitos_behavior(self) -> None:
        # Push a main (aunque solo cambiara algo) nunca es omitido por el clasificador de PR
        skip_push, reason_push = vbp.classify_pr_changes(
            event_name="push",
            base_ref="",
            head_ref="",
            diff_entries=[("M", "version.properties")],
        )
        self.assertFalse(skip_push)
        self.assertEqual(reason_push, "full_ci")

        # PR exclusivo de ConfCircuitos/ sigue omitiendo compilación
        skip_cc, reason_cc = vbp.classify_pr_changes(
            event_name="pull_request",
            base_ref="main",
            head_ref="update/circuitos",
            diff_entries=[("M", "ConfCircuitos/luz_isla_config.json")],
        )
        self.assertTrue(skip_cc)
        self.assertEqual(reason_cc, "conf_circuitos")

    def test_case_g_invalid_version_bump_scenarios_fail(self) -> None:
        scenarios = [
            ("wrong_target_branch", "develop", "automation/bump-version-after-2026.12.07.2", prep.render_version_properties(2026, 12, 7, 3)),
            ("same_version_cosmetic_diff", "main", "automation/bump-version-after-2026.12.07.2", prep.render_version_properties(2026, 12, 7, 2) + "# no-op\n"),
            ("downgrade_version", "main", "automation/bump-version-after-2026.12.07.2", prep.render_version_properties(2026, 12, 7, 1)),
            ("skipped_cycle_mismatch", "main", "automation/bump-version-after-2026.12.07.2", prep.render_version_properties(2026, 12, 7, 4)),
            ("invalid_calendar_feb30", "main", "automation/bump-version-after-2026.12.07.2", prep.render_version_properties(2026, 2, 30, 1)),
            ("build_out_of_range_100", "main", "automation/bump-version-after-2026.12.07.2", prep.render_version_properties(2026, 12, 7, 100)),
            ("build_zero", "main", "automation/bump-version-after-2026.12.07.2", prep.render_version_properties(2026, 12, 7, 0)),
            ("year_out_of_range", "main", "automation/bump-version-after-2026.12.07.2", prep.render_version_properties(2023, 12, 7, 3)),
            (
                "missing_property",
                "main",
                "automation/bump-version-after-2026.12.07.2",
                "APP_VERSION_YEAR=2026\nAPP_VERSION_MONTH=12\nAPP_VERSION_DAY=7\n",
            ),
            (
                "extra_property",
                "main",
                "automation/bump-version-after-2026.12.07.2",
                prep.render_version_properties(2026, 12, 7, 3) + "EXTRA_KEY=1\n",
            ),
        ]

        for label, base_ref, head_ref, content in scenarios:
            with self.subTest(scenario=label):
                with tempfile.TemporaryDirectory() as tmp:
                    base_sha = _init_git_repo(tmp, prep.render_version_properties(2026, 12, 7, 2))
                    _git(tmp, "checkout", "-b", head_ref)
                    with open(os.path.join(tmp, "version.properties"), "w", encoding="utf-8") as f:
                        f.write(content)
                    _git(tmp, "add", "version.properties")
                    _git(tmp, "commit", "-m", f"bad {label}")
                    head_sha = _git(tmp, "rev-parse", "HEAD")

                    rc = vbp.main(
                        [
                            "validate",
                            "--base-ref",
                            base_ref,
                            "--head-ref",
                            head_ref,
                            "--base-sha",
                            base_sha,
                            "--head-sha",
                            head_sha,
                            "--repo-root",
                            tmp,
                        ]
                    )
                    self.assertNotEqual(rc, 0, f"Expected failure for scenario {label}")

        # También falla si el diff entre base y head está completamente vacío
        with tempfile.TemporaryDirectory() as tmp:
            base_sha = _init_git_repo(tmp, prep.render_version_properties(2026, 12, 7, 2))
            branch = "automation/bump-version-after-2026.12.07.2"
            _git(tmp, "checkout", "-b", branch)
            _git(tmp, "commit", "--allow-empty", "-m", "empty diff")
            head_sha = _git(tmp, "rev-parse", "HEAD")
            self.assertNotEqual(
                vbp.main(
                    [
                        "validate",
                        "--base-ref",
                        "main",
                        "--head-ref",
                        branch,
                        "--base-sha",
                        base_sha,
                        "--head-sha",
                        head_sha,
                        "--repo-root",
                        tmp,
                    ]
                ),
                0,
            )


class PrepareReleaseCommitTest(unittest.TestCase):
    SAMPLE_CATALOG = (
        "object AppChangelogCatalog {\n"
        "    fun bundledLiteHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseLiteSummary> = listOf(\n"
        "        AppReleaseLiteSummary(\n"
        '            version = "v2026.12.19.1",\n'
        '            dateLabel = "19/12/2026",\n'
        "            sections = listOf()\n"
        "        )\n"
        "    )\n"
        "}\n"
    )
    SAMPLE_TEST = 'assertEquals("v2026.12.19.1", bundled.first().version)\n'

    def _setup_bare_and_clone(
        self, root: str, vp_content: str, changelog_content: str
    ) -> tuple[str, str]:
        bare = os.path.join(root, "remote.git")
        work = os.path.join(root, "work")
        subprocess.run(["git", "init", "--bare", bare], capture_output=True, text=True, check=True)
        subprocess.run(["git", "symbolic-ref", "HEAD", "refs/heads/main"], cwd=bare, capture_output=True, text=True, check=True)
        subprocess.run(["git", "clone", bare, work], capture_output=True, text=True, check=True)
        _git(work, "checkout", "-b", "main")
        _git(work, "config", "user.name", "Maintainer")
        _git(work, "config", "user.email", "maintainer@example.com")

        with open(os.path.join(work, "version.properties"), "w", encoding="utf-8") as f:
            f.write(vp_content)
        with open(os.path.join(work, "CHANGELOG.md"), "w", encoding="utf-8") as f:
            f.write(changelog_content)
        with open(os.path.join(work, "CHANGELOG_LITE.md"), "w", encoding="utf-8") as f:
            f.write("# Historial resumido — Luz Isla\n")

        cat_abs = os.path.join(work, prep.APP_CATALOG_REL_PATH)
        test_abs = os.path.join(work, prep.CHANGELOG_TEST_REL_PATH)
        os.makedirs(os.path.dirname(cat_abs), exist_ok=True)
        os.makedirs(os.path.dirname(test_abs), exist_ok=True)
        with open(cat_abs, "w", encoding="utf-8") as f:
            f.write(self.SAMPLE_CATALOG)
        with open(test_abs, "w", encoding="utf-8") as f:
            f.write(self.SAMPLE_TEST)

        _git(work, "add", ".")
        _git(work, "commit", "-m", "initial")
        _git(work, "push", "-u", "origin", "main")
        return bare, work

    def _read_outputs(self, path: str) -> dict[str, str]:
        data: dict[str, str] = {}
        with open(path, "r", encoding="utf-8") as f:
            for line in f:
                if "=" in line:
                    k, v = line.strip().split("=", 1)
                    data[k] = v
        return data

    def test_commits_all_files_directly_to_main_and_is_idempotent(self) -> None:
        cl = (
            "# Changelog\n\n## [Unreleased]\n<!-- plantilla -->\n\n"
            "### Agregado\n- Nueva función lista para publicar.\n\n---\n\n"
            "## [2026.12.19.1] - 2026-12-19 (`Build 26121901`)\n\n"
            "### Agregado\n- Versión anterior.\n"
        )
        with tempfile.TemporaryDirectory() as tmp:
            bare, work = self._setup_bare_and_clone(
                tmp, prep.render_version_properties(2026, 12, 21, 2), cl
            )
            out1 = os.path.join(tmp, "out1.txt")
            git_commands: list[list[str]] = []

            def recording_runner(cmd, extra_env=None):
                git_commands.append(list(cmd))
                return prep.default_runner(cmd, extra_env)

            rc1 = prep.prepare_and_push_release_commit(
                repo_root=work,
                released_vname="2026.12.21.2",
                released_vcode="26122102",
                release_date="2026-12-21",
                next_year=2026,
                next_month=12,
                next_day=21,
                next_build=3,
                sync_version_properties=True,
                output_path=out1,
                runner=recording_runner,
            )
            self.assertEqual(rc1, 0)
            outputs1 = self._read_outputs(out1)
            self.assertEqual(outputs1["committed"], "true")
            first_sha = outputs1["target_commit_sha"]
            self.assertEqual(_git(bare, "rev-parse", "refs/heads/main"), first_sha)

            # Sin force-push ni bypass
            for cmd in git_commands:
                self.assertNotIn("--force", cmd)
                self.assertNotIn("--force-with-lease", cmd)
                self.assertNotIn("--admin", cmd)

            commit_msg = _git(bare, "log", "-1", "--pretty=%s", "main")
            self.assertIn("v2026.12.21.2", commit_msg)
            self.assertIn("[skip ci]", commit_msg)

            with open(os.path.join(work, "CHANGELOG.md"), "r", encoding="utf-8") as f:
                new_cl = f.read()
            with open(os.path.join(work, "CHANGELOG_LITE.md"), "r", encoding="utf-8") as f:
                new_lite = f.read()
            with open(os.path.join(work, prep.APP_CATALOG_REL_PATH), "r", encoding="utf-8") as f:
                new_cat = f.read()
            with open(os.path.join(work, prep.CHANGELOG_TEST_REL_PATH), "r", encoding="utf-8") as f:
                new_test = f.read()
            with open(os.path.join(work, "version.properties"), "r", encoding="utf-8") as f:
                new_vp = f.read()

            self.assertIn("## [2026.12.21.2] - 2026-12-21 (`Build 26122102`)", new_cl)
            self.assertIn("Nueva función lista para publicar.", new_cl)
            self.assertIn("## [2026.12.21.2] - 2026-12-21", new_lite)
            self.assertIn('version = "v2026.12.21.2"', new_cat)
            self.assertIn('assertEquals("v2026.12.21.2", bundled.first().version)', new_test)
            self.assertIn("APP_VERSION_BUILD=3", new_vp)

            # Segunda ejecución el mismo día: idempotente, no duplica commit ni retrocede version.properties
            out2 = os.path.join(tmp, "out2.txt")
            rc2 = prep.prepare_and_push_release_commit(
                repo_root=work,
                released_vname="2026.12.21.2",
                released_vcode="26122102",
                release_date="2026-12-21",
                next_year=2026,
                next_month=12,
                next_day=21,
                next_build=3,
                sync_version_properties=True,
                output_path=out2,
            )
            self.assertEqual(rc2, 0)
            outputs2 = self._read_outputs(out2)
            self.assertEqual(outputs2["committed"], "false")
            self.assertEqual(outputs2["target_commit_sha"], first_sha)
            self.assertEqual(_git(bare, "rev-parse", "refs/heads/main"), first_sha)
            self.assertEqual(new_cl.count("## [2026.12.21.2]"), 1)

    def test_empty_unreleased_fails_before_touching_files_or_pushing(self) -> None:
        empty_cl = (
            "# Changelog\n\n## [Unreleased]\n<!--\n### Agregado\n- Plantilla.\n-->\n\n---\n\n"
            "## [2026.12.19.1] - 2026-12-19 (`Build 26121901`)\n\n"
            "### Agregado\n- Versión anterior.\n"
        )
        with tempfile.TemporaryDirectory() as tmp:
            bare, work = self._setup_bare_and_clone(
                tmp, prep.render_version_properties(2026, 12, 21, 2), empty_cl
            )
            initial_sha = _git(bare, "rev-parse", "refs/heads/main")
            with self.assertRaises(ValueError) as ctx:
                prep.prepare_and_push_release_commit(
                    repo_root=work,
                    released_vname="2026.12.21.2",
                    released_vcode="26122102",
                    release_date="2026-12-21",
                    next_year=2026,
                    next_month=12,
                    next_day=21,
                    next_build=3,
                )
            self.assertIn("[Unreleased]", str(ctx.exception))
            self.assertEqual(_git(bare, "rev-parse", "refs/heads/main"), initial_sha)
            self.assertEqual(_git(work, "status", "--porcelain"), "")

    def test_diverged_main_fails_without_modifying_files_or_pushing(self) -> None:
        cl = (
            "# Changelog\n\n## [Unreleased]\n\n"
            "### Cambiado\n- Ajuste listo.\n\n---\n\n"
            "## [2026.12.19.1] - 2026-12-19 (`Build 26121901`)\n\n"
            "### Agregado\n- Versión anterior.\n"
        )
        with tempfile.TemporaryDirectory() as tmp:
            bare, work = self._setup_bare_and_clone(
                tmp, prep.render_version_properties(2026, 12, 21, 2), cl
            )
            other = os.path.join(tmp, "other")
            subprocess.run(["git", "clone", bare, other], capture_output=True, text=True, check=True)
            _git(other, "config", "user.name", "Other")
            _git(other, "config", "user.email", "other@example.com")
            with open(os.path.join(other, "NOTE.txt"), "w", encoding="utf-8") as f:
                f.write("concurrent commit\n")
            _git(other, "add", "NOTE.txt")
            _git(other, "commit", "-m", "concurrent push")
            _git(other, "push", "origin", "main")
            remote_sha = _git(bare, "rev-parse", "refs/heads/main")

            with self.assertRaises(RuntimeError) as ctx:
                prep.prepare_and_push_release_commit(
                    repo_root=work,
                    released_vname="2026.12.21.2",
                    released_vcode="26122102",
                    release_date="2026-12-21",
                    next_year=2026,
                    next_month=12,
                    next_day=21,
                    next_build=3,
                )
            self.assertIn("no coincide con 'origin/main'", str(ctx.exception))
            self.assertEqual(_git(bare, "rev-parse", "refs/heads/main"), remote_sha)
            self.assertEqual(_git(work, "status", "--porcelain"), "")

    def test_push_rejection_fails_with_clear_reason(self) -> None:
        cl = (
            "# Changelog\n\n## [Unreleased]\n\n"
            "### Corregido\n- Error corregido.\n\n---\n\n"
            "## [2026.12.19.1] - 2026-12-19 (`Build 26121901`)\n\n"
            "### Agregado\n- Versión anterior.\n"
        )
        with tempfile.TemporaryDirectory() as tmp:
            bare, work = self._setup_bare_and_clone(
                tmp, prep.render_version_properties(2026, 12, 21, 2), cl
            )
            hook_path = os.path.join(bare, "hooks", "pre-receive")
            with open(hook_path, "w", encoding="utf-8") as f:
                f.write("#!/bin/sh\necho 'protected branch denied' >&2\nexit 1\n")
            os.chmod(hook_path, 0o755)
            remote_sha = _git(bare, "rev-parse", "refs/heads/main")

            with self.assertRaises(RuntimeError) as ctx:
                prep.prepare_and_push_release_commit(
                    repo_root=work,
                    released_vname="2026.12.21.2",
                    released_vcode="26122102",
                    release_date="2026-12-21",
                    next_year=2026,
                    next_month=12,
                    next_day=21,
                    next_build=3,
                )
            self.assertIn("NO se compiló ni publicó ninguna release", str(ctx.exception))
            self.assertIn("protected branch denied", str(ctx.exception))
            self.assertEqual(_git(bare, "rev-parse", "refs/heads/main"), remote_sha)



class WorkflowConfigurationTest(unittest.TestCase):
    def setUp(self) -> None:
        with open(os.path.join(REPO_ROOT, ".github/workflows/android-ci.yml"), "r", encoding="utf-8") as f:
            self.ci_yml = f.read()
        with open(os.path.join(REPO_ROOT, ".github/workflows/release.yml"), "r", encoding="utf-8") as f:
            self.rel_yml = f.read()

    def test_cases_d_e_push_paths_ignore_and_pull_request_required_check(self) -> None:
        on_block = _extract_on_block(self.ci_yml)
        push_m = re.search(r"(?ms)^  push:\n(.*?)(?=^  [a-z_]+:|\Z)", on_block)
        pr_m = re.search(r"(?ms)^  pull_request:\n(.*?)(?=^  [a-z_]+:|\Z)", on_block)
        self.assertIsNotNone(push_m)
        self.assertIsNotNone(pr_m)
        push_block = push_m.group(1)
        pr_block = pr_m.group(1)

        # Caso D: push ignora ConfCircuitos/** y version.properties; pull_request NO tiene paths-ignore
        self.assertIn("'ConfCircuitos/**'", push_block)
        self.assertIn("'version.properties'", push_block)
        self.assertNotIn("paths-ignore", pr_block)

        # Job requerido preservado exactamente
        self.assertIn("  build-and-test:\n    name: Compilación y pruebas automáticas (sin Release)", self.ci_yml)
        self.assertIn("Validate Automated Version Bump", self.ci_yml)
        self.assertIn("steps.changes.outputs.skip_reason == 'version_bump'", self.ci_yml)

        # Cada paso de Gradle / JDK / SDK / Lint / APK sigue protegido por skip_build != 'true'
        for protected_step in (
            "Check CHANGELOG_LITE synchronization",
            "Set up JDK 21",
            "Setup Gradle",
            "Run Unit & Robolectric Tests",
            "Run Android Lint",
            "Assemble Debug APKs (CI Check)",
            "Stage CI APKs & Verify Metadata + Signatures",
            "Upload CI APK Artifacts",
        ):
            idx = self.ci_yml.index(f"- name: {protected_step}")
            snippet = self.ci_yml[idx : idx + 220]
            self.assertIn("steps.changes.outputs.skip_build != 'true'", snippet, f"Step '{protected_step}' must skip when skip_build=true")

    def test_case_f_release_workflow_commits_to_main_before_build_without_prs(self) -> None:
        # Orden estricto de jobs: prepare-release -> build-release -> publish-release
        idx_prep = self.rel_yml.index("  prepare-release:")
        idx_build = self.rel_yml.index("  build-release:")
        idx_pub = self.rel_yml.index("  publish-release:")
        self.assertLess(idx_prep, idx_build)
        self.assertLess(idx_build, idx_pub)

        self.assertIn("needs: prepare-release", self.rel_yml[idx_build:idx_pub])
        self.assertIn("needs: [prepare-release, build-release]", self.rel_yml[idx_pub:])

        # Concurrencia global por workflow/main para evitar carreras sobre main
        self.assertIn("group: release-${{ github.workflow }}-main", self.rel_yml)

        for required_step in (
            "Enforce Official Package ID (com.threeare.luzisla)",
            "Enforce Official Release Signing Secrets",
            "Resolve Official Release Version, Monotonicity & Changelog Presence",
            "Prepare & Commit Changelogs, Bundled Catalog and Next Version to main",
            "python3 scripts/prepare_release_commit.py",
            "Verify CHANGELOG_LITE and Bundled App Catalog Synchronization",
            "python3 scripts/generate_changelog_lite.py --check --check-app",
            "Run Unit & Robolectric Tests",
            "Run Android Lint (Release)",
            "Decode Keystore, Verify Upload Alias & Assemble Signed Release APKs",
            "Verify APK Metadata, Signing Continuity & Checksums",
            "Publish GitHub Release",
            "actions/create-github-app-token@1b10c78c7865c340bc4f6099eb2f838309f1e8c3",
            "permission-contents: write",
            "ref: ${{ needs.prepare-release.outputs.target_commit_sha }}",
            "target_commitish: ${{ needs.prepare-release.outputs.target_commit_sha }}",
        ):
            self.assertIn(required_step, self.rel_yml)

        # Eliminados completamente los PRs automáticos post-release y permisos innecesarios
        for forbidden in (
            "prepare_version_bump_pr.py",
            "prepare_changelog_sync_pr.py",
            "pull-requests: write",
            "permission-pull-requests",
            "--admin",
            "--force",
            "--force-with-lease",
        ):
            self.assertNotIn(forbidden, self.rel_yml, f"'{forbidden}' must not appear in release.yml")

        # En publish-release no hay respaldo silencioso con git log crudo
        pub_block = self.rel_yml[idx_pub:]
        self.assertNotIn("git log", pub_block)

        # En prepare_release_commit.py tampoco debe haber --force / --admin
        with open(os.path.join(REPO_ROOT, "scripts/prepare_release_commit.py"), "r", encoding="utf-8") as f:
            non_comment_lines = [
                ln for ln in f.read().splitlines() if not ln.lstrip().startswith("#")
            ]
        for flag in ("--admin", "--force", "--force-with-lease"):
            self.assertFalse(
                any(flag in ln for ln in non_comment_lines),
                f"{flag} forbidden in scripts/prepare_release_commit.py",
            )

        self.assertIn("Validate Automated Changelog Sync", self.ci_yml)
        self.assertIn("steps.changes.outputs.skip_reason == 'changelog_sync'", self.ci_yml)
        self.assertIn("validate-changelog-sync", self.ci_yml)
        self.assertIn("--check-app", self.ci_yml)

    def test_changelog_sync_classification_and_safety(self) -> None:
        # Solo CHANGELOG.md y CHANGELOG_LITE.md en rama dedicada -> skip_reason=changelog_sync
        skip, reason = vbp.classify_pr_changes(
            event_name="pull_request",
            base_ref="main",
            head_ref="automation/sync-changelog-after-2026.12.19.1",
            diff_entries=[("M", "CHANGELOG.md"), ("M", "CHANGELOG_LITE.md")],
        )
        self.assertTrue(skip)
        self.assertEqual(reason, "changelog_sync")

        # 4 archivos administrados en rama dedicada -> skip_reason=changelog_sync
        skip_4, reason_4 = vbp.classify_pr_changes(
            event_name="pull_request",
            base_ref="main",
            head_ref="automation/sync-changelog-after-2026.12.19.3",
            diff_entries=[
                ("M", "CHANGELOG.md"),
                ("M", "CHANGELOG_LITE.md"),
                ("M", "app/src/main/java/com/example/domain/version/AppChangelogCatalog.kt"),
                ("M", "app/src/test/java/com/example/ChangelogSyncTest.kt"),
            ],
        )
        self.assertTrue(skip_4)
        self.assertEqual(reason_4, "changelog_sync")

        # Si incluye cualquier archivo extra -> full_ci obligatorio
        skip_extra, reason_extra = vbp.classify_pr_changes(
            event_name="pull_request",
            base_ref="main",
            head_ref="automation/sync-changelog-after-2026.12.19.1",
            diff_entries=[("M", "CHANGELOG.md"), ("M", "version.properties")],
        )
        self.assertFalse(skip_extra)
        self.assertEqual(reason_extra, "full_ci")

        skip_kt, reason_kt = vbp.classify_pr_changes(
            event_name="pull_request",
            base_ref="main",
            head_ref="automation/sync-changelog-after-2026.12.19.3",
            diff_entries=[("M", "CHANGELOG.md"), ("M", "app/src/main/java/com/example/MainActivity.kt")],
        )
        self.assertFalse(skip_kt)
        self.assertEqual(reason_kt, "full_ci")


    def test_validate_changelog_sync_pr_rejects_unmanaged_kotlin_edits(self) -> None:
        cat_rel = "app/src/main/java/com/example/domain/version/AppChangelogCatalog.kt"
        test_rel = "app/src/test/java/com/example/ChangelogSyncTest.kt"
        with tempfile.TemporaryDirectory() as tmp:
            def run(cmd):
                res = subprocess.run(cmd, cwd=tmp, capture_output=True, text=True, check=False)
                self.assertEqual(res.returncode, 0, f"{cmd} failed: {res.stderr}")
                return res.stdout.strip()

            run(["git", "init", "-b", "main"])
            run(["git", "config", "user.name", "Test"])
            run(["git", "config", "user.email", "test@example.com"])
            os.makedirs(os.path.dirname(os.path.join(tmp, cat_rel)), exist_ok=True)
            os.makedirs(os.path.dirname(os.path.join(tmp, test_rel)), exist_ok=True)

            base_cat = (
                "object AppChangelogCatalog {\n"
                "    const val KEEP = 1\n"
                "    fun bundledLiteHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseLiteSummary> = listOf(\n"
                '        AppReleaseLiteSummary(version = "v2026.12.19.2", dateLabel = "19/12/2026", sections = listOf())\n'
                "    )\n"
                "}\n"
            )
            with open(os.path.join(tmp, cat_rel), "w", encoding="utf-8") as f:
                f.write(base_cat)
            with open(os.path.join(tmp, test_rel), "w", encoding="utf-8") as f:
                f.write('assertEquals("v2026.12.19.2", bundled.first().version)\n')
            run(["git", "add", "."])
            run(["git", "commit", "-m", "base"])
            base_sha = run(["git", "rev-parse", "HEAD"])

            # Cambio válido solo dentro de las regiones administradas
            run(["git", "checkout", "-b", "automation/sync-changelog-after-2026.12.19.3"])
            good_cat = base_cat.replace("v2026.12.19.2", "v2026.12.19.3")
            with open(os.path.join(tmp, cat_rel), "w", encoding="utf-8") as f:
                f.write(good_cat)
            with open(os.path.join(tmp, test_rel), "w", encoding="utf-8") as f:
                f.write('assertEquals("v2026.12.19.3", bundled.first().version)\n')
            run(["git", "add", "."])
            run(["git", "commit", "-m", "sync"])
            good_sha = run(["git", "rev-parse", "HEAD"])

            info = vbp.validate_changelog_sync_pr(
                repo_root=tmp,
                base_ref="main",
                head_ref="automation/sync-changelog-after-2026.12.19.3",
                base_sha=base_sha,
                head_sha=good_sha,
            )
            self.assertEqual(set(info["changed_files"]), {cat_rel, test_rel})

            # Cambio inválido fuera de la región administrada -> debe fallar
            bad_cat = good_cat.replace("const val KEEP = 1", "const val KEEP = 2")
            with open(os.path.join(tmp, cat_rel), "w", encoding="utf-8") as f:
                f.write(bad_cat)
            run(["git", "add", cat_rel])
            run(["git", "commit", "-m", "tamper"])
            bad_sha = run(["git", "rev-parse", "HEAD"])

            with self.assertRaises(vbp.VersionBumpValidationError):
                vbp.validate_changelog_sync_pr(
                    repo_root=tmp,
                    base_ref="main",
                    head_ref="automation/sync-changelog-after-2026.12.19.3",
                    base_sha=base_sha,
                    head_sha=bad_sha,
                )



if __name__ == "__main__":
    unittest.main()
