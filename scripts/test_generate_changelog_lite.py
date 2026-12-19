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
Plantilla para futuras versiones:
## [YYYY.MM.DD.N] - YYYY-MM-DD (`Build YYMMDDNN`)
-->

---

## [2026.12.20.1] - 2026-12-20 (`Build 26122001`)

### Agregado
- **Ayudas rápidas (`LuzIslaTooltipBox`)**: muestra consejos breves en `FilterControls.kt`.
- Punto dos.
- Punto tres.
- Punto cuatro.
- Punto cinco que debe quedar fuera por el límite.

### Corregido
- **Estabilidad en corrutinas**: corregido cierre inesperado en `SettingsViewModel.kt`.

---

## [1.0.0] - Lanzamiento inicial

### Agregado
- Catálogo inicial de circuitos y alertas.
"""


class GenerateChangelogLiteTest(unittest.TestCase):
    def test_generate_sectioned_format_caps_bullets_and_omits_empty_sections(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            changelog_path = os.path.join(tmp, "CHANGELOG.md")
            lite_path = os.path.join(tmp, "CHANGELOG_LITE.md")
            with open(changelog_path, "w", encoding="utf-8") as f:
                f.write(VALID_CHANGELOG)

            rc_gen = gen.main(["--ignore-curated", "--changelog", changelog_path, "--output", lite_path])
            self.assertEqual(rc_gen, 0)

            with open(lite_path, "r", encoding="utf-8") as f:
                content = f.read()

            self.assertNotIn("Unreleased", content)
            self.assertLess(content.index("## [2026.12.20.1]"), content.index("## [1.0.0]"))
            self.assertIn("### Agregado", content)
            self.assertIn("### Corregido", content)
            self.assertNotIn("### Cambiado", content)
            self.assertNotIn("### Eliminado", content)
            self.assertNotIn("Punto cinco", content)
            self.assertNotIn("LuzIslaTooltipBox", content)
            self.assertNotIn("SettingsViewModel", content)
            self.assertNotIn("`", content)

            rc_check = gen.main(["--check", "--ignore-curated", "--changelog", changelog_path, "--output", lite_path])
            self.assertEqual(rc_check, 0)

    def test_uses_maintenance_fallback_when_no_valid_sections_or_only_technical_bullets(self) -> None:
        no_sections = """# Changelog
## [2026.12.20.1] - 2026-12-20
Texto suelto sin categorías.
"""
        entries = gen.parse_changelog_entries(no_sections, use_curated=False)
        self.assertEqual(len(entries), 1)
        self.assertEqual(entries[0].sections[0].title, "Cambiado")
        self.assertEqual(entries[0].sections[0].items, (gen.DEFAULT_MAINTENANCE_BULLET,))

        only_empty_section = """# Changelog
## [2026.12.20.1] - 2026-12-20

### Agregado

### Corregido
- `scripts/generate_changelog_lite.py`
"""
        entries2 = gen.parse_changelog_entries(only_empty_section, use_curated=False)
        self.assertEqual(entries2[0].sections[0].title, "Cambiado")
        self.assertEqual(entries2[0].sections[0].items, (gen.DEFAULT_MAINTENANCE_BULLET,))

        # Errores reales (como fecha inválida o duplicados) deben seguir fallando
        with self.assertRaises(ValueError):
            gen.parse_changelog_entries("## [2026.12.20.1] - 2026-02-30\n### Cambiado\n- Ok.\n", use_curated=False)

    def test_validate_lite_structure_rejects_too_many_bullets_or_empty_section(self) -> None:
        too_many = """# Historial resumido — Luz Isla
## [2026.12.20.1] - 2026-12-20

### Agregado
- Uno.
- Dos.
- Tres.
- Cuatro.
- Cinco.
"""
        with self.assertRaises(ValueError):
            gen.validate_lite_structure(too_many)

        empty_sec = """# Historial resumido — Luz Isla
## [2026.12.20.1] - 2026-12-20

### Agregado
- Uno.

### Cambiado
"""
        with self.assertRaises(ValueError):
            gen.validate_lite_structure(empty_sec)

    def test_check_fails_when_lite_is_out_of_sync_or_has_extra_version(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            changelog_path = os.path.join(tmp, "CHANGELOG.md")
            lite_path = os.path.join(tmp, "CHANGELOG_LITE.md")
            with open(changelog_path, "w", encoding="utf-8") as f:
                f.write(VALID_CHANGELOG)

            self.assertEqual(
                gen.main(["--check", "--ignore-curated", "--changelog", changelog_path, "--output", lite_path]),
                1,
            )

            gen.main(["--ignore-curated", "--changelog", changelog_path, "--output", lite_path])
            with open(lite_path, "a", encoding="utf-8") as f:
                f.write("\n## [9.9.9] - 2026-12-31\n\n### Agregado\n- Extra no existente.\n")

            self.assertEqual(
                gen.main(["--check", "--ignore-curated", "--changelog", changelog_path, "--output", lite_path]),
                1,
            )

    def test_promote_unreleased_is_idempotent_and_preserves_template_comment(self) -> None:
        raw = """# Changelog – Luz Isla

## [Unreleased]
<!--
Plantilla de ejemplo
-->

### Agregado
- Nueva función visible.

---

## [2026.12.13.1] - 2026-12-13 (`Build 26121301`)

### Agregado
- Anterior.
"""
        promoted, changed = gen.promote_unreleased_section(
            raw, version_name="2026.12.19.1", release_date="2026-12-19", build_code="26121901"
        )
        self.assertTrue(changed)
        self.assertIn("## [2026.12.19.1] - 2026-12-19 (`Build 26121901`)", promoted)
        self.assertIn("Plantilla de ejemplo", promoted)
        self.assertIn("### Agregado\n- Nueva función visible.", promoted)

        # Segunda ejecución idempotente: sin cambios
        promoted_again, changed_again = gen.promote_unreleased_section(
            promoted, version_name="2026.12.19.1", release_date="2026-12-19", build_code="26121901"
        )
        self.assertFalse(changed_again)
        self.assertEqual(promoted_again, promoted)

    def test_repo_changelog_lite_is_in_sync_and_contains_2026_12_19_1(self) -> None:
        repo_root = os.path.dirname(SCRIPT_DIR)
        lite_path = os.path.join(repo_root, "CHANGELOG_LITE.md")
        rc = gen.main([
            "--check",
            "--changelog", os.path.join(repo_root, "CHANGELOG.md"),
            "--output", lite_path,
        ])
        self.assertEqual(rc, 0)
        with open(lite_path, "r", encoding="utf-8") as f:
            text = f.read()
        self.assertIn("## [2026.12.19.2] - 2026-12-19", text)
        self.assertIn("## [2026.12.19.1] - 2026-12-19", text)
        self.assertNotIn("Unreleased", text)
        self.assertNotIn("`", text)


if __name__ == "__main__":
    unittest.main()
