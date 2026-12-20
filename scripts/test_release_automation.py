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

import prepare_version_bump_pr as prep  # noqa: E402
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


class PrepareVersionBumpPrTest(unittest.TestCase):
    def _setup_bare_and_clone(self, root: str, vp_content: str) -> tuple[str, str]:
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
        with open(os.path.join(work, "README.md"), "w", encoding="utf-8") as f:
            f.write("# Luz Isla\n")
        _git(work, "add", ".")
        _git(work, "commit", "-m", "initial")
        _git(work, "push", "-u", "origin", "main")
        return bare, work

    def test_idempotent_creation_reuse_and_auto_merge_without_admin(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            _, work = self._setup_bare_and_clone(tmp, prep.render_version_properties(2026, 12, 7, 2))
            gh_calls: list[list[str]] = []
            open_prs: list[dict] = []

            def fake_runner(cmd, extra_env=None):
                if cmd[0] == "gh":
                    gh_calls.append(list(cmd))
                    if cmd[1:3] == ["pr", "list"]:
                        return subprocess.CompletedProcess(cmd, 0, json.dumps(open_prs), "")
                    if cmd[1:3] == ["pr", "create"]:
                        pr_url = "https://github.com/willljp93/Luz-Isla/pull/999"
                        open_prs.append({"number": 999, "url": pr_url, "headRefOid": "abc"})
                        return subprocess.CompletedProcess(cmd, 0, pr_url + "\n", "")
                    if cmd[1:3] == ["pr", "merge"]:
                        return subprocess.CompletedProcess(cmd, 0, "auto-merge enabled", "")
                    return subprocess.CompletedProcess(cmd, 1, "", "unexpected gh")
                return prep.default_runner(cmd, extra_env)

            # Primera ejecución: crea rama, sube commit, abre PR y programa --auto sin --admin
            rc1 = prep.prepare_and_merge_version_bump_pr(
                repo_root=work,
                repo_slug="willljp93/Luz-Isla",
                next_year=2026,
                next_month=12,
                next_day=7,
                next_build=3,
                released_vname="2026.12.07.2",
                release_tag="v2026.12.07.2-b26120702",
                runner=fake_runner,
            )
            self.assertEqual(rc1, 0)
            self.assertTrue(any(c[1:3] == ["pr", "create"] for c in gh_calls))
            merge_cmds = [c for c in gh_calls if c[1:3] == ["pr", "merge"]]
            self.assertEqual(len(merge_cmds), 1)
            self.assertIn("--auto", merge_cmds[0])
            self.assertNotIn("--admin", merge_cmds[0])

            first_remote_sha = _git(work, "rev-parse", "origin/automation/bump-version-after-2026.12.07.2")

            # Segunda ejecución: idempotente -> no repite pr create, no cambia commit SHA, y reintenta --auto merge
            gh_calls.clear()
            rc2 = prep.prepare_and_merge_version_bump_pr(
                repo_root=work,
                repo_slug="willljp93/Luz-Isla",
                next_year=2026,
                next_month=12,
                next_day=7,
                next_build=3,
                released_vname="2026.12.07.2",
                release_tag="v2026.12.07.2-b26120702",
                runner=fake_runner,
            )
            self.assertEqual(rc2, 0)
            self.assertFalse(any(c[1:3] == ["pr", "create"] for c in gh_calls))
            merge_cmds_2 = [c for c in gh_calls if c[1:3] == ["pr", "merge"]]
            self.assertEqual(len(merge_cmds_2), 1)
            second_remote_sha = _git(work, "rev-parse", "origin/automation/bump-version-after-2026.12.07.2")
            self.assertEqual(first_remote_sha, second_remote_sha)

    def test_refuses_to_overwrite_branch_with_unexpected_extra_files(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            _, work = self._setup_bare_and_clone(tmp, prep.render_version_properties(2026, 12, 7, 2))
            branch = "automation/bump-version-after-2026.12.07.2"
            _git(work, "checkout", "-b", branch)
            with open(os.path.join(work, "extra.txt"), "w", encoding="utf-8") as f:
                f.write("unexpected\n")
            _git(work, "add", "extra.txt")
            _git(work, "commit", "-m", "manual work")
            _git(work, "push", "-u", "origin", branch)
            _git(work, "checkout", "main")

            rc = prep.prepare_and_merge_version_bump_pr(
                repo_root=work,
                repo_slug="willljp93/Luz-Isla",
                next_year=2026,
                next_month=12,
                next_day=7,
                next_build=3,
                released_vname="2026.12.07.2",
                release_tag="v2026.12.07.2-b26120702",
            )
            self.assertEqual(rc, 1)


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

    def test_case_f_release_workflow_keeps_all_official_validations_and_safe_app_token(self) -> None:
        for required_step in (
            "Enforce Official Package ID (com.threeare.luzisla)",
            "Enforce Official Release Signing Secrets",
            "Resolve Official Release Version, Monotonicity & Changelog Presence",
            "Run Unit & Robolectric Tests",
            "Run Android Lint (Release)",
            "Decode Keystore, Verify Upload Alias & Assemble Signed Release APKs",
            "Verify APK Metadata, Signing Continuity & Checksums",
            "Publish GitHub Release",
            "actions/create-github-app-token@1b10c78c7865c340bc4f6099eb2f838309f1e8c3",
            "permission-contents: write",
            "permission-pull-requests: write",
            "python3 scripts/prepare_version_bump_pr.py",
            "Create Pull Request to Sync CHANGELOG and CHANGELOG_LITE",
            "python3 scripts/prepare_changelog_sync_pr.py",
        ):
            self.assertIn(required_step, self.rel_yml)

        self.assertIn("Validate Automated Changelog Sync", self.ci_yml)
        self.assertIn("steps.changes.outputs.skip_reason == 'changelog_sync'", self.ci_yml)
        self.assertIn("validate-changelog-sync", self.ci_yml)
        self.assertIn("--check-app", self.ci_yml)

        # Prohibido usar --admin o bypass en release.yml, prepare_version_bump_pr.py y prepare_changelog_sync_pr.py
        self.assertNotIn("--admin", self.rel_yml)
        for rel_script in ("scripts/prepare_version_bump_pr.py", "scripts/prepare_changelog_sync_pr.py"):
            with open(os.path.join(REPO_ROOT, rel_script), "r", encoding="utf-8") as f:
                non_comment_lines = [
                    ln for ln in f.read().splitlines() if not ln.lstrip().startswith("#")
                ]
            self.assertFalse(any("--admin" in ln for ln in non_comment_lines), f"--admin forbidden in {rel_script}")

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

    def test_prepare_changelog_sync_pr_promotes_and_skips_when_already_synced(self) -> None:
        import prepare_changelog_sync_pr as cl_prep

        with tempfile.TemporaryDirectory() as tmp:
            origin_cl = (
                "# Changelog\n\n## [Unreleased]\n\n### Agregado\n- Novedad clara.\n\n---\n\n"
                "## [2026.12.13.1] - 2026-12-13\n\n### Agregado\n- Anterior.\n"
            )
            origin_cat = (
                "object AppChangelogCatalog {\n"
                "    fun bundledLiteHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseLiteSummary> = listOf(\n"
                "        AppReleaseLiteSummary(\n"
                '            version = "v2026.12.13.1",\n'
                '            dateLabel = "13/12/2026",\n'
                "            sections = listOf()\n"
                "        )\n"
                "    )\n"
                "}\n"
            )
            origin_test = 'assertEquals("v2026.12.13.1", bundled.first().version)\n'
            calls = []

            def fake_runner(cmd, _extra_env):
                calls.append(cmd)
                joined = " ".join(cmd)
                if "show origin/main:CHANGELOG.md" in joined:
                    return subprocess.CompletedProcess(cmd, 0, origin_cl, "")
                if "show origin/main:CHANGELOG_LITE.md" in joined:
                    return subprocess.CompletedProcess(cmd, 0, "", "")
                if f"show origin/main:{cl_prep.APP_CATALOG_REL_PATH}" in joined:
                    return subprocess.CompletedProcess(cmd, 0, origin_cat, "")
                if f"show origin/main:{cl_prep.CHANGELOG_TEST_REL_PATH}" in joined:
                    return subprocess.CompletedProcess(cmd, 0, origin_test, "")
                if "ls-remote" in joined:
                    return subprocess.CompletedProcess(cmd, 0, "", "")
                if cmd[0] == "gh" and cmd[1:3] == ["pr", "list"]:
                    return subprocess.CompletedProcess(cmd, 0, "[]", "")
                if cmd[0] == "gh" and cmd[1:3] == ["pr", "create"]:
                    return subprocess.CompletedProcess(cmd, 0, "https://github.com/org/repo/pull/99", "")
                if cmd[0] == "gh" and cmd[1:3] == ["pr", "merge"]:
                    return subprocess.CompletedProcess(cmd, 0, "", "")
                return subprocess.CompletedProcess(cmd, 0, "", "")

            rc = cl_prep.prepare_and_merge_changelog_sync_pr(
                repo_root=tmp,
                repo_slug="willljp93/Luz-Isla",
                released_vname="2026.12.19.1",
                released_vcode="26121901",
                release_tag="v2026.12.19.1-b26121901",
                release_date="2026-12-19",
                runner=fake_runner,
            )
            self.assertEqual(rc, 0)
            self.assertTrue(any(c[0] == "gh" and c[1:3] == ["pr", "create"] for c in calls))
            with open(os.path.join(tmp, "CHANGELOG.md"), "r", encoding="utf-8") as f:
                written_cl = f.read()
            with open(os.path.join(tmp, "CHANGELOG_LITE.md"), "r", encoding="utf-8") as f:
                written_lite = f.read()
            with open(os.path.join(tmp, cl_prep.APP_CATALOG_REL_PATH), "r", encoding="utf-8") as f:
                written_cat = f.read()
            with open(os.path.join(tmp, cl_prep.CHANGELOG_TEST_REL_PATH), "r", encoding="utf-8") as f:
                written_test = f.read()
            self.assertIn("## [2026.12.19.1] - 2026-12-19 (`Build 26121901`)", written_cl)
            self.assertIn("## [2026.12.19.1] - 2026-12-19", written_lite)
            self.assertIn('version = "v2026.12.19.1"', written_cat)
            self.assertIn('assertEquals("v2026.12.19.1", bundled.first().version)', written_test)

            # Si origin/main ya está sincronizado, no debe abrir PR ni hacer push
            calls2 = []

            def synced_runner(cmd, _extra_env):
                calls2.append(cmd)
                joined = " ".join(cmd)
                if "show origin/main:CHANGELOG.md" in joined:
                    return subprocess.CompletedProcess(cmd, 0, written_cl, "")
                if "show origin/main:CHANGELOG_LITE.md" in joined:
                    return subprocess.CompletedProcess(cmd, 0, written_lite, "")
                if f"show origin/main:{cl_prep.APP_CATALOG_REL_PATH}" in joined:
                    return subprocess.CompletedProcess(cmd, 0, written_cat, "")
                if f"show origin/main:{cl_prep.CHANGELOG_TEST_REL_PATH}" in joined:
                    return subprocess.CompletedProcess(cmd, 0, written_test, "")
                return subprocess.CompletedProcess(cmd, 0, "", "")

            rc2 = cl_prep.prepare_and_merge_changelog_sync_pr(
                repo_root=tmp,
                repo_slug="willljp93/Luz-Isla",
                released_vname="2026.12.19.1",
                released_vcode="26121901",
                release_tag="v2026.12.19.1-b26121901",
                release_date="2026-12-19",
                runner=synced_runner,
            )
            self.assertEqual(rc2, 0)
            self.assertFalse(any(c[0] == "gh" and c[1:3] == ["pr", "create"] for c in calls2))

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

    def test_prepare_changelog_sync_pr_empty_unreleased_uses_maintenance_fallback(self) -> None:
        import generate_changelog_lite as gcl
        import prepare_changelog_sync_pr as cl_prep

        with tempfile.TemporaryDirectory() as tmp:
            origin_cl = (
                "# Changelog\n\n## [Unreleased]\n<!-- plantilla -->\n\n---\n\n"
                "## [2026.12.19.1] - 2026-12-19\n\n### Agregado\n- Anterior.\n"
            )
            calls = []

            def fake_runner(cmd, _extra_env):
                calls.append(cmd)
                joined = " ".join(cmd)
                if "show origin/main:CHANGELOG.md" in joined:
                    return subprocess.CompletedProcess(cmd, 0, origin_cl, "")
                if "show origin/main:CHANGELOG_LITE.md" in joined:
                    return subprocess.CompletedProcess(cmd, 0, "", "")
                if "log " in joined:
                    return subprocess.CompletedProcess(
                        cmd,
                        0,
                        "abc1234 chore: bump version.properties after release [skip ci]\n"
                        "def5678 docs: sync CHANGELOG and CHANGELOG_LITE after release\n",
                        "",
                    )
                if "ls-remote" in joined:
                    return subprocess.CompletedProcess(cmd, 0, "", "")
                if cmd[0] == "gh" and cmd[1:3] == ["pr", "list"]:
                    return subprocess.CompletedProcess(cmd, 0, "[]", "")
                if cmd[0] == "gh" and cmd[1:3] == ["pr", "create"]:
                    return subprocess.CompletedProcess(cmd, 0, "https://github.com/org/repo/pull/100", "")
                if cmd[0] == "gh" and cmd[1:3] == ["pr", "merge"]:
                    return subprocess.CompletedProcess(cmd, 0, "", "")
                return subprocess.CompletedProcess(cmd, 0, "", "")

            rc = cl_prep.prepare_and_merge_changelog_sync_pr(
                repo_root=tmp,
                repo_slug="willljp93/Luz-Isla",
                released_vname="2026.12.20.1",
                released_vcode="26122001",
                release_tag="v2026.12.20.1-b26122001",
                release_date="2026-12-20",
                prev_tag="v2026.12.19.1-b26121901",
                runner=fake_runner,
            )
            self.assertEqual(rc, 0)
            self.assertTrue(any(c[0] == "gh" and c[1:3] == ["pr", "create"] for c in calls))
            with open(os.path.join(tmp, "CHANGELOG.md"), "r", encoding="utf-8") as f:
                written_cl = f.read()
            with open(os.path.join(tmp, "CHANGELOG_LITE.md"), "r", encoding="utf-8") as f:
                written_lite = f.read()
            self.assertIn("## [2026.12.20.1] - 2026-12-20 (`Build 26122001`)", written_cl)
            self.assertIn(gcl.DEFAULT_MAINTENANCE_BULLET, written_cl)
            self.assertIn("## [2026.12.20.1] - 2026-12-20", written_lite)
            self.assertIn(gcl.DEFAULT_MAINTENANCE_BULLET, written_lite)

            # Los errores reales (rama remota con archivos inesperados) siguen abortando
            def unexpected_branch_runner(cmd, _extra_env):
                joined = " ".join(cmd)
                if "show origin/main:CHANGELOG.md" in joined:
                    return subprocess.CompletedProcess(cmd, 0, origin_cl, "")
                if "show origin/main:CHANGELOG_LITE.md" in joined:
                    return subprocess.CompletedProcess(cmd, 0, "", "")
                if "ls-remote" in joined:
                    return subprocess.CompletedProcess(cmd, 0, "deadbeef\trefs/heads/automation/sync-changelog-after-2026.12.20.1\n", "")
                if "diff --name-status" in joined:
                    return subprocess.CompletedProcess(cmd, 0, "M\tREADME.md\n", "")
                return subprocess.CompletedProcess(cmd, 0, "", "")

            rc_err = cl_prep.prepare_and_merge_changelog_sync_pr(
                repo_root=tmp,
                repo_slug="willljp93/Luz-Isla",
                released_vname="2026.12.20.1",
                released_vcode="26122001",
                release_tag="v2026.12.20.1-b26122001",
                release_date="2026-12-20",
                runner=unexpected_branch_runner,
            )
            self.assertEqual(rc_err, 1)

    def test_fallback_body_filters_raw_commits_and_english_messages(self) -> None:
        import generate_changelog_lite as gcl
        import prepare_changelog_sync_pr as cl_prep

        def only_raw_runner(args, check=False):
            return subprocess.CompletedProcess(
                ["git", *args],
                0,
                "1112223 feat(changelog): add v2026.12.19.2 and improve sync automation\n"
                "2223334 Update release workflow scripts and tests\n"
                "3334445 fix: resolve crash on startup\n",
                "",
            )

        body_fallback = cl_prep._build_fallback_body_from_git(only_raw_runner, "v2026.12.19.2-b26121902")
        self.assertEqual(body_fallback, f"### Cambiado\n- {gcl.DEFAULT_MAINTENANCE_BULLET}")

        def spanish_runner(args, check=False):
            return subprocess.CompletedProcess(
                ["git", *args],
                0,
                "4445556 Mejora el aviso diario en Inicio para mayor claridad\n"
                "5556667 feat(ui): adjust spacing\n",
                "",
            )

        body_es = cl_prep._build_fallback_body_from_git(spanish_runner, "v2026.12.19.2-b26121902")
        self.assertIn("Mejora el aviso diario en Inicio para mayor claridad.", body_es)
        self.assertNotIn("adjust spacing", body_es)


if __name__ == "__main__":
    unittest.main()
