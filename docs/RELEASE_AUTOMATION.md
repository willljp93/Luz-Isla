# Automatización de Releases y `version.properties`

Este documento describe cómo funciona la automatización entre **Release Oficial** (`.github/workflows/release.yml`) y **Android CI** (`.github/workflows/android-ci.yml`) para preparar `version.properties` después de cada publicación sin repetir compilaciones Android redundantes y sin relajar la protección de `main`.

---

## 1. Flujo completo tras publicar un Release oficial

### Qué se valida durante el Release oficial (`.github/workflows/release.yml`)

Antes de crear o actualizar un GitHub Release sobre el commit de origen, el workflow **Release Oficial** ejecuta íntegramente:

1. Validación estricta de `vars.CUSTOM_APP_ID == com.threeare.luzisla` y presencia de los secretos de firma oficial (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`, alias `upload`).
2. Resolución de versión, monotonicidad contra Releases previos y extracción de notas desde `CHANGELOG.md`.
3. Pruebas unitarias y Robolectric (`:app:testDebugUnitTest`).
4. Android Lint Release (`:app:lintRelease`).
5. Compilación Release firmada con ABI splits (`arm64-v8a`, `armeabi-v7a`, `universal`).
6. Verificación de `applicationId`, `versionName`, `versionCode`, firma criptográfica con `apksigner`, continuidad de certificado SHA-256 contra el release anterior y manifiesto `sha256.txt` mediante `scripts/verify_apk_metadata.py`.
7. Publicación de los artefactos en GitHub Releases usando `secrets.GITHUB_TOKEN`.

### Qué ocurre después de publicar el Release

A continuación, el paso `Create Pull Request to Bump version.properties for Next Cycle` (`scripts/prepare_version_bump_pr.py`):

1. Actualiza la referencia de `origin/main` y comprueba que `main` no esté ya en una versión igual o superior a la del siguiente ciclo.
2. Prepara de forma idempotente la rama `automation/bump-version-after-<versión_publicada>` con el único cambio en `version.properties`:
   - Si la rama remota ya existe, inspecciona `git diff --name-status origin/main...origin/<rama>`; si detecta cambios fuera de `version.properties`, **aborta sin sobrescribir**.
   - Si la rama ya contiene exactamente la versión esperada y modifica solo `version.properties`, **omite crear un commit o push duplicado**.
3. Reutiliza el PR abierto si ya existe para esa rama, o abre uno nuevo hacia `main`.
4. Programa auto-merge respetando las reglas de protección (`gh pr merge <url> --auto --squash --delete-branch`), **sin usar `--admin`, sin empujar directo a `main` y sin omitir rulesets**.

A continuación, en paralelo lógico y en un **PR separado**, el paso `Create Pull Request to Sync CHANGELOG and CHANGELOG_LITE` (`scripts/prepare_changelog_sync_pr.py`):

1. Parte siempre de `origin/main`.
2. Si `CHANGELOG.md` aún no tiene el encabezado `## [<versión_publicada>]`, promueve de forma idempotente `## [Unreleased]` usando la fecha del release (`YYYY-MM-DD`) y el `versionCode`, dejando `[Unreleased]` limpio con su comentario plantilla (si debe recurrir al log de Git, filtra mensajes crudos en inglés o *Conventional Commits*). Si `[Unreleased]` está vacío o sus puntos no generan novedades útiles para el usuario, registra un resumen breve de mantenimiento (`Mejoras internas y correcciones menores de estabilidad.`) en lugar de abortar el flujo.
3. Regenera `CHANGELOG_LITE.md` con `scripts/generate_changelog_lite.py` (formato por secciones breves `Agregado`, `Cambiado`, `Corregido`, `Eliminado`, máx. 4 puntos cortos por categoría; aplica el mismo respaldo breve si una versión carece de puntos válidos tras limpiar sintaxis técnica) y sincroniza las regiones administradas de `AppChangelogCatalog.kt` (`bundledLiteHistory()`) y `ChangelogSyncTest.kt`.
4. Si todos los archivos ya están al día, sale sin crear rama ni PR; de lo contrario abre o reutiliza el PR `automation/sync-changelog-after-<versión_publicada>` (modificando exclusivamente `CHANGELOG.md`, `CHANGELOG_LITE.md` y las regiones administradas del catálogo/test Android) y solicita `--auto --squash --delete-branch` sin `--admin`.
5. En Android CI, `skip_reason == 'changelog_sync'` ejecuta la validación ligera `Validate Automated Changelog Sync` (`validate-changelog-sync`, `generate_changelog_lite.py --check --check-app` y `test_generate_changelog_lite.py`) sin instalar JDK ni Gradle.

---

## 2. Validación ligera en Android CI (`.github/workflows/android-ci.yml`)

### Identificación estricta del PR administrativo

El job requerido **`build-and-test`** (`Compilación y pruebas automáticas (sin Release)`) mantiene exactamente su identificador y nombre para no dejar el check en estado *Pending*. Su primer paso (`scripts/validate_version_bump_pr.py classify`) clasifica el evento verificando **todas** estas condiciones:

- `github.event_name == 'pull_request'`
- Rama destino (`base.ref`) == `main`
- Rama origen (`head.ref`) comienza por `automation/bump-version-after-`
- `git diff --name-status "$BASE_SHA...$HEAD_SHA"` modifica **exclusivamente** `version.properties` (estado `M` o `A`, sin otros archivos)

Solo cuando se cumplen todas ellas (`skip_reason == 'version_bump'`), se omiten JDK, Android SDK, Gradle, pruebas unitarias/Robolectric, Android Lint y compilación de APK, y en su lugar se ejecuta el paso **`Validate Automated Version Bump`** (`scripts/validate_version_bump_pr.py validate`).

### Las 12 comprobaciones ligeras obligatorias

`Validate Automated Version Bump` verifica en Python puro:

1. El Pull Request apunta a `main`.
2. La rama origen comienza por `automation/bump-version-after-` e identifica la versión publicada.
3. El `git diff` entre base y head modifica exclusivamente `version.properties`.
4. El archivo `version.properties` existe como archivo regular.
5. Contiene estrictamente las cuatro propiedades obligatorias (`APP_VERSION_YEAR`, `APP_VERSION_MONTH`, `APP_VERSION_DAY`, `APP_VERSION_BUILD`), sin claves adicionales ni duplicadas.
6. La fecha de calendario es válida (`datetime.date`).
7. El año está en el rango `2024..2099`.
8. El número de compilación está entre `1` y `99`.
9. El `versionName` calculado sigue exactamente el formato `YYYY.MM.DD.N`.
10. El `versionCode` calculado coincide con `((year % 100) * 1_000_000) + (month * 10_000) + (day * 100) + build`.
11. La nueva versión es estrictamente superior a la versión publicada en el nombre de la rama y a la versión actual en `main`.
12. La nueva versión coincide exactamente con el siguiente ciclo calculado por `release.yml` (`build + 1` si `< 99`, o día siguiente `build = 1`).

Además, escribe un resumen en `GITHUB_STEP_SUMMARY` dejando explícito que **se trata de una validación ligera administrativa y no equivale a una compilación Android**.

---

## 3. Cuándo sigue ejecutándose Android CI completo

Se ejecuta el flujo Android CI completo (pruebas unitarias/Robolectric, `lintDebug`, APK Debug y verificación con `verify_apk_metadata.py`) en todos estos casos:

- Cualquier Pull Request normal hacia `main` o `master`.
- Un Pull Request cuya rama empiece por `automation/bump-version-after-`, pero modifique cualquier otro archivo además de `version.properties` o apunte a otra rama distinta de `main`.
- Todo `push` a `main`/`master` que modifique archivos distintos de `ConfCircuitos/**` y `version.properties`.
- Ejecuciones manuales (`workflow_dispatch`).

Nota importante: `on.pull_request` **no** incluye `paths-ignore` para `version.properties` ni para `ConfCircuitos/**`, de modo que el check requerido `build-and-test` siempre se ejecuta y reporta estado al ruleset. En cambio, `on.push` sí ignora `'ConfCircuitos/**'` y `'version.properties'` para evitar repetir Android CI tras fusionar el PR administrativo de `version.properties`.

---

## 4. Configuración recomendada con GitHub App (opcional)

Por defecto, cuando un PR es creado con `secrets.GITHUB_TOKEN`, GitHub puede restringir el disparo automático de workflows `on: pull_request` sobre ese PR o requerir aprobación manual según la configuración del repositorio y sus rulesets.

Para emitir la rama y el PR con una **GitHub App** dedicada (sin usar un Classic PAT personal):

1. Crea una GitHub App en tu cuenta/organización e instálala únicamente en `willljp93/Luz-Isla` con permisos mínimos:
   - **Repository permissions → Contents:** `Read and write`
   - **Repository permissions → Pull requests:** `Read and write`
   - Sin permisos de administración, workflows ni secretos adicionales.
2. Genera una clave privada (`.pem`) en la configuración de la GitHub App.
3. Añade en **Settings → Secrets and variables → Actions → Repository secrets**:
   - `RELEASE_BOT_CLIENT_ID` (recomendado en `actions/create-github-app-token@v3`) **o** `RELEASE_BOT_APP_ID`.
   - `RELEASE_BOT_PRIVATE_KEY` (contenido completo del archivo `.pem`).
4. Activa **Settings → General → Pull Requests → Allow auto-merge** en el repositorio.

Si esos secretos no están configurados todavía, el paso post-release utiliza automáticamente `secrets.GITHUB_TOKEN` como respaldo sin interrumpir la publicación del Release oficial.

> **Importante:** El comportamiento real de activación automática sin *Approve workflows to run* ni intervención manual depende de los rulesets, políticas de forks/colaboradores y ajustes de GitHub Actions activos en el repositorio en GitHub; debe comprobarse tras configurar la GitHub App y ejecutar un Release real.

---

## 5. Checklist previo al Release Oficial

1. **Configuración base embebida (`syncBundledConfig`)**: en cada compilación de CI y Release, Gradle copia automáticamente `ConfCircuitos/luz_isla_config.json` hacia `assets/luz_isla_config.json` (verificando su integridad). Confirma antes de lanzar que `ConfCircuitos/luz_isla_config.json` refleja la configuración deseada para instalaciones limpias.
2. **Validación de `CHANGELOG_LITE.md` y catálogo Android**: mantén sincronizado `CHANGELOG_LITE.md`, `AppChangelogCatalog.bundledLiteHistory()` y `ChangelogSyncTest.kt` con las secciones publicadas de `CHANGELOG.md` mediante `python3 scripts/generate_changelog_lite.py --check --check-app` (el formato usa hasta 4 puntos breves en lenguaje cotidiano por categoría: `Agregado`, `Cambiado`, `Corregido`, `Eliminado`).
3. **Al lanzar el release**: si `## [Unreleased]` aún no se promovió manualmente antes de ejecutar **Release Oficial**, el paso post-release (`prepare_changelog_sync_pr.py`) se encarga de promover la versión en `CHANGELOG.md`, regenerar `CHANGELOG_LITE.md`, actualizar el catálogo incluido y el test de sincronía, y abrir su PR separado (sin interferir con el PR de `version.properties`). Si ya estaba versionado y sincronizado en `main`, ese paso no crea PR duplicado.
4. **Optimización Release (R8)**: recuerda que `buildTypes.release` aplica `isMinifyEnabled = true` y `isShrinkResources = true` con `app/proguard-rules.pro`; conviene probar el APK firmado (incluido widgets, sincronización HTTPS, respaldo/importación y alertas en segundo plano) antes de anunciar la publicación.

---

## 6. Avisos conocidos de Gradle 9.9.3 y reportes de CI

- **Deprecaciones de plugins externos (sin saltos riesgosos de versión)**: con `--warning-mode all` en Gradle `9.9.3`, ninguno de los avisos proviene de `build.gradle.kts`, `app/build.gradle.kts` ni `settings.gradle.kts`:
  1. `Using a Project object as a dependency notation has been deprecated` (error en Gradle 10): originado en **AGP `9.1.1`** (`com.android.build.gradle.internal.dependency.VariantDependenciesBuilder.build`, líneas `279` y `333`).
  2. `The Configuration.setVisible(boolean) method has been deprecated` (eliminación en Gradle 11): originado en **AGP `9.1.1`** (`BasePlugin.kt:363`, `SourceSetManager.kt:122`, `JavaPreCompileTaskCreationConfig.kt:117`) y **KSP `2.3.7`** (`KspSubplugin.kt:461`).
  - Se resolverán al actualizar **AGP** y **KSP** a versiones compatibles con Gradle 10/11 en un ciclo dedicado.
- **Reporte HTML de Lint en CI**: cuando `:app:lintDebug` falla en `android-ci.yml`, se sube `app/build/reports/lint-results-debug.html` como artefacto (`lint-debug-report`, retención 7 días).
