#!/usr/bin/env python3
"""Pruebas automatizadas para scripts/generate_changelog_lite.py."""

from __future__ import annotations

import os
import sys
import tempfile
import unittest

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

import generate_changelog_lite as gen  # noqa: E402


VALID_CHANGELOG = """# Changelog – Luz Isla

## [Unreleased]
<!--
### Resumen breve
Resumen de ejemplo comentado.
-->

---

## [2026.12.01.1] - 2026-12-01 (`Build 26120101`)

### Resumen breve
Fuentes externas independientes, paso horario configurable y orden en Circuitos.

### Agregado
- Nueva funcionalidad.

---

## [1.0.0] - Lanzamiento inicial

### Resumen breve
Catálogo inicial de circuitos, horarios y alertas.

### Agregado
- Versión base.
"""


class GenerateChangelogLiteTest(unittest.TestCase):
    def test_generate_and_check_succeed_and_ignore_unreleased_sorted_newest_first(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            changelog_path = os.path.join(tmp, "CHANGELOG.md")
            lite_path = os.path.join(tmp, "CHANGELOG_LITE.md")
            with open(changelog_path, "w", encoding="utf-8") as f:
                f.write(VALID_CHANGELOG)

            rc_gen = gen.main(["--changelog", changelog_path, "--output", lite_path])
            self.assertEqual(rc_gen, 0)

            with open(lite_path, "r", encoding="utf-8") as f:
                content = f.read()

            self.assertNotIn("Unreleased", content)
            self.assertLess(content.index("## [2026.12.01.1]"), content.index("## [1.0.0]"))
            self.assertIn("Fuentes externas independientes", content)

            rc_check = gen.main(["--check", "--changelog", changelog_path, "--output", lite_path])
            self.assertEqual(rc_check, 0)

    def test_fails_when_resumen_breve_missing(self) -> None:
        bad = """# Changelog
## [2026.12.01.1] - 2026-12-01
### Agregado
- Cambio sin resumen breve.
"""
        with self.assertRaises(ValueError):
            gen.parse_changelog_entries(bad)

    def test_fails_when_resumen_breve_exceeds_max_chars(self) -> None:
        long_summary = "x" * (gen.MAX_SUMMARY_CHARS + 1)
        bad = f"""# Changelog
## [2026.12.01.1] - 2026-12-01
### Resumen breve
{long_summary}
"""
        with self.assertRaises(ValueError):
            gen.parse_changelog_entries(bad)

    def test_fails_when_resumen_breve_has_multiple_sentences_or_repeats_version(self) -> None:
        two_sentences = """# Changelog
## [2026.12.01.1] - 2026-12-01
### Resumen breve
Primera frase corta. Segunda frase prohibida.
"""
        with self.assertRaises(ValueError):
            gen.parse_changelog_entries(two_sentences)

        repeats_version = """# Changelog
## [2026.12.01.1] - 2026-12-01
### Resumen breve
Lanzamiento de la versión 2026.12.01.1 con ajustes visuales.
"""
        with self.assertRaises(ValueError):
            gen.parse_changelog_entries(repeats_version)

    def test_check_fails_when_lite_is_out_of_sync_or_has_extra_version(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            changelog_path = os.path.join(tmp, "CHANGELOG.md")
            lite_path = os.path.join(tmp, "CHANGELOG_LITE.md")
            with open(changelog_path, "w", encoding="utf-8") as f:
                f.write(VALID_CHANGELOG)

            # Missing output
            self.assertEqual(
                gen.main(["--check", "--changelog", changelog_path, "--output", lite_path]),
                1,
            )

            # Out of sync / extra version
            gen.main(["--changelog", changelog_path, "--output", lite_path])
            with open(lite_path, "a", encoding="utf-8") as f:
                f.write("\n## [9.9.9] - 2026-12-31\nExtra no existente.\n")

            self.assertEqual(
                gen.main(["--check", "--changelog", changelog_path, "--output", lite_path]),
                1,
            )

    def test_repo_changelog_lite_is_in_sync(self) -> None:
        repo_root = os.path.dirname(SCRIPT_DIR)
        rc = gen.main([
            "--check",
            "--changelog", os.path.join(repo_root, "CHANGELOG.md"),
            "--output", os.path.join(repo_root, "CHANGELOG_LITE.md"),
        ])
        self.assertEqual(rc, 0)


if __name__ == "__main__":
    unittest.main()
