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
Plantilla de ejemplo:
## [YYYY.MM.DD.N] - YYYY-MM-DD (`Build YYMMDDNN`)
### Agregado
- ...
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
        self.assertIn("<!--\nPlantilla de ejemplo:\n## [YYYY.MM.DD.N] - YYYY-MM-DD (`Build YYMMDDNN`)\n### Agregado\n- ...\n-->", promoted)
        self.assertIn("### Agregado\n- Nueva función visible.", promoted)
        # La plantilla comentada nunca debe fugarse fuera del comentario ni aparecer en LITE
        entries = gen.parse_changelog_entries(promoted, use_curated=False)
        self.assertEqual([e.version for e in entries], ["2026.12.19.1", "2026.12.13.1"])

        # Segunda ejecución idempotente: sin cambios
        promoted_again, changed_again = gen.promote_unreleased_section(
            promoted, version_name="2026.12.19.1", release_date="2026-12-19", build_code="26121901"
        )
        self.assertFalse(changed_again)
        self.assertEqual(promoted_again, promoted)

    def test_placeholder_template_is_ignored_and_rejected_in_lite(self) -> None:
        uncommented_template = """# Changelog
## [2026.12.19.3] - 2026-12-19

### Cambiado
- Ajuste menor.

## [YYYY.MM.DD.N] - YYYY-MM-DD

### Cambiado
- Plantilla.
"""
        entries = gen.parse_changelog_entries(uncommented_template, use_curated=False)
        self.assertEqual([e.version for e in entries], ["2026.12.19.3"])

        bad_lite = """# Historial resumido — Luz Isla
## [YYYY.MM.DD.N] - YYYY-MM-DD

### Cambiado
- Plantilla.
"""
        with self.assertRaises(ValueError):
            gen.validate_lite_structure(bad_lite)

    def test_sync_app_updates_catalog_and_test_idempotently(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            cl_path = os.path.join(tmp, "CHANGELOG.md")
            lite_path = os.path.join(tmp, "CHANGELOG_LITE.md")
            cat_path = os.path.join(tmp, "AppChangelogCatalog.kt")
            test_path = os.path.join(tmp, "ChangelogSyncTest.kt")

            with open(cl_path, "w", encoding="utf-8") as f:
                f.write(VALID_CHANGELOG)
            with open(cat_path, "w", encoding="utf-8") as f:
                f.write(
                    "object AppChangelogCatalog {\n"
                    "    fun bundledLiteHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseLiteSummary> = listOf(\n"
                    "        AppReleaseLiteSummary(\n"
                    '            version = "v1.0.0",\n'
                    '            dateLabel = "Inicial",\n'
                    "            sections = listOf()\n"
                    "        )\n"
                    "    )\n"
                    "}\n"
                )
            with open(test_path, "w", encoding="utf-8") as f:
                f.write('assertEquals("v1.0.0", bundled.first().version)\n')

            # Debe fallar --check-app antes de sincronizar
            gen.main(["--ignore-curated", "--changelog", cl_path, "--output", lite_path])
            self.assertEqual(
                gen.main([
                    "--check", "--check-app", "--ignore-curated",
                    "--changelog", cl_path, "--output", lite_path,
                    "--app-catalog", cat_path, "--changelog-test", test_path,
                ]),
                1,
            )

            # Sincronizar y verificar
            self.assertEqual(
                gen.main([
                    "--sync-app", "--ignore-curated",
                    "--changelog", cl_path, "--output", lite_path,
                    "--app-catalog", cat_path, "--changelog-test", test_path,
                ]),
                0,
            )
            self.assertEqual(
                gen.main([
                    "--check", "--check-app", "--ignore-curated",
                    "--changelog", cl_path, "--output", lite_path,
                    "--app-catalog", cat_path, "--changelog-test", test_path,
                ]),
                0,
            )
            with open(cat_path, "r", encoding="utf-8") as f:
                cat_text = f.read()
            with open(test_path, "r", encoding="utf-8") as f:
                test_text = f.read()
            self.assertIn('version = "v2026.12.20.1"', cat_text)
            self.assertIn('dateLabel = "20/12/2026"', cat_text)
            self.assertIn('assertEquals("v2026.12.20.1", bundled.first().version)', test_text)

    def test_promote_unreleased_require_content_rejects_empty_or_bulletless(self) -> None:
        missing_unreleased = "# Changelog\n\n## [2026.12.20.1] - 2026-12-20\n\n### Agregado\n- Algo.\n"
        empty_unreleased = "# Changelog\n\n## [Unreleased]\n\n---\n\n## [2026.12.20.1] - 2026-12-20\n\n### Agregado\n- Algo.\n"
        template_only = (
            "# Changelog\n\n## [Unreleased]\n<!--\n### Agregado\n- Ejemplo.\n-->\n\n---\n\n"
            "## [2026.12.20.1] - 2026-12-20\n\n### Agregado\n- Algo.\n"
        )
        bulletless = (
            "# Changelog\n\n## [Unreleased]\n\n### Agregado\n\n### Corregido\nTexto sin viñeta.\n\n---\n\n"
            "## [2026.12.20.1] - 2026-12-20\n\n### Agregado\n- Algo.\n"
        )
        for label, content in (
            ("missing", missing_unreleased),
            ("empty", empty_unreleased),
            ("template_only", template_only),
            ("bulletless", bulletless),
        ):
            with self.subTest(case=label):
                with self.assertRaises(ValueError):
                    gen.promote_unreleased_section(
                        content,
                        version_name="2026.12.21.1",
                        release_date="2026-12-21",
                        build_code="26122101",
                        require_content=True,
                    )

        # Ya promovida: sigue siendo idempotente aunque [Unreleased] esté vacío
        promoted_again, changed_again = gen.promote_unreleased_section(
            empty_unreleased,
            version_name="2026.12.20.1",
            release_date="2026-12-20",
            build_code="26122001",
            require_content=True,
        )
        self.assertFalse(changed_again)
        self.assertEqual(promoted_again, empty_unreleased)

    def test_repo_changelog_lite_is_in_sync_and_contains_2026_12_19_1(self) -> None:
        repo_root = os.path.dirname(SCRIPT_DIR)
        lite_path = os.path.join(repo_root, "CHANGELOG_LITE.md")
        rc = gen.main([
            "--check",
            "--check-app",
            "--changelog", os.path.join(repo_root, "CHANGELOG.md"),
            "--output", lite_path,
            "--app-catalog", os.path.join(repo_root, gen.DEFAULT_APP_CATALOG_PATH),
            "--changelog-test", os.path.join(repo_root, gen.DEFAULT_CHANGELOG_TEST_PATH),
        ])
        self.assertEqual(rc, 0)
        with open(lite_path, "r", encoding="utf-8") as f:
            text = f.read()
        self.assertIn("## [2026.12.19.3] - 2026-12-19", text)
        self.assertIn("## [2026.12.19.2] - 2026-12-19", text)
        self.assertIn("## [2026.12.19.1] - 2026-12-19", text)
        self.assertNotIn("YYYY.MM.DD.N", text)
        self.assertNotIn("Unreleased", text)
        self.assertNotIn("`", text)


if __name__ == "__main__":
    unittest.main()
