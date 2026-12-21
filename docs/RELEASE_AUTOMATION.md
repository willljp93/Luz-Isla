# Automatización de Releases y `version.properties`

Este documento describe cómo funciona la automatización entre **Release Oficial** (`.github/workflows/release.yml`) y **Android CI** (`.github/workflows/android-ci.yml`). Al lanzar una release oficial, el propio workflow prepara los changelogs, el catálogo incluido en la app y la siguiente versión directamente en `main` **antes** de compilar y publicar, de modo que el repositorio y los APK publicados salen sincronizados a la vez sin Pull Requests automáticos post-release.

---

## 1. Flujo completo al lanzar un Release oficial (`.github/workflows/release.yml`)

El workflow se ejecuta con concurrencia serializada (`group: release-${{ github.workflow }}-main`, `cancel-in-progress: false`) para evitar carreras sobre `main`, y se divide en **tres jobs secuenciales**:

### Job 1: `prepare-release` (`contents: write`)

1. Hace *checkout* de `main` (o del tag empujado en eventos `push.tags`) con `fetch-depth: 0` y `fetch-tags: true`.
2. Valida **antes de tocar `main`** que `vars.CUSTOM_APP_ID == com.threeare.luzisla` y que estén presentes los secretos de firma oficial (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).
3. Detecta credenciales opcionales de **GitHub App** (`RELEASE_BOT_CLIENT_ID` / `RELEASE_BOT_APP_ID` + `RELEASE_BOT_PRIVATE_KEY`) para emitir un token con permiso mínimo **`contents: write`** (sin `pull-requests: write`); si no existen, usa `secrets.GITHUB_TOKEN`.
4. Resuelve la versión del día (`auto_next`, `use_version_properties` o `custom`), comprueba colisiones de tag y monotonicidad de `versionCode` contra todos los releases publicados:
   - Si se relanza `auto_next` tras un intento previo cuyo commit de preparación ya avanzó `version.properties` a `N+1` pero el tag `N` aún no se publicó (y `[Unreleased]` está vacío), reutiliza `N` de forma idempotente para no romper la numeración diaria.
   - Si la versión todavía no existe en `CHANGELOG.md`, verifica **antes de commitear nada** que `## [Unreleased]` contenga puntos válidos en `Agregado`, `Cambiado`, `Corregido` o `Eliminado`; si está vacío o solo contiene la plantilla comentada, **aborta** dejando `main` intacto.
5. Ejecuta `scripts/prepare_release_commit.py`:
   - Promueve `## [Unreleased]` a `## [<versión>] - YYYY-MM-DD (Build YYMMDDNN)` en `CHANGELOG.md`, preservando el comentario plantilla.
   - Regenera `CHANGELOG_LITE.md` en formato de secciones breves (`Agregado`, `Cambiado`, `Corregido`, `Eliminado`, máx. 4 puntos cortos c/u).
   - Sincroniza las regiones administradas de `AppChangelogCatalog.kt` (`bundledLiteHistory()`) y `ChangelogSyncTest.kt`.
   - Avanza `version.properties` al siguiente ciclo (`build + 1` si `< 99`, o día siguiente `build = 1`) cuando `sync_version_properties` es `true` y la nueva versión es estrictamente superior a la actual.
   - Si todo ya estaba sincronizado en `main`, omite crear commit o push duplicado (idempotencia) y reutiliza `HEAD`.
   - Comprueba que `HEAD == origin/main` tras `git fetch origin main` (si `main` divergió, **aborta sin sobrescribir**).
   - Crea un commit claro (`chore(release): preparar v<versión> (changelog, catálogo incluido y siguiente versión) [skip ci]`) y ejecuta un **push normal** (`git push origin HEAD:refs/heads/main`, **sin `--force`, sin `--force-with-lease` y sin `--admin`**). Si el push falla por protección de rama, permisos o push concurrente, el workflow se detiene con un mensaje claro **sin compilar ni publicar ninguna release**.

### Job 2: `build-release` (`contents: read`)

1. Hace *checkout* exactamente del commit preparado (`needs.prepare-release.outputs.target_commit_sha`), garantizando que el APK publicado **ya incluye la versión recién lanzada** en `AppChangelogCatalog.bundledLiteHistory()`.
2. Comprueba paridad con `python3 scripts/generate_changelog_lite.py --check --check-app`.
3. Ejecuta `:app:testDebugUnitTest`, `:app:lintRelease` y `:app:assembleRelease -PenableAbiSplits=true` usando `-PoverrideVersionName`, `-PoverrideVersionCode` y `-PoverrideApplicationId=com.threeare.luzisla` (para que el APK lleve exactamente la versión que se está publicando aunque `version.properties` ya haya avanzado al siguiente ciclo).
4. Borra inmediatamente `my-upload-key.jks` (`if: always()`).
5. Empaqueta las tres variantes (`arm64-v8a`, `armeabi-v7a`, `universal`) y `LuzIsla-v<versión>-sha256.txt`, verificando firma, huella SHA-256, continuidad criptográfica contra el release oficial previo y checksums con `scripts/verify_apk_metadata.py`.
6. Sube los artefactos verificados (`luz-isla-release-apks`).

### Job 3: `publish-release` (`contents: write`)

1. Hace *checkout* del mismo commit preparado (`target_commit_sha`) y descarga los artefactos verificados.
2. Extrae las notas de publicación **estrictamente** desde `## [<versión>]` en `CHANGELOG.md` (quitando comentarios HTML y `### Resumen breve`). Si falta la sección o está vacía, falla explícitamente sin recurrir a volcados crudos de `git log`.
3. Limpia activos obsoletos si se está republicando el mismo tag y crea/actualiza la **GitHub Release** apuntando a `target_commit_sha` (`softprops/action-gh-release`).
4. **No abre ningún Pull Request post-release** (ni para changelog ni para `version.properties`).

---

## 2. Permisos y protección de rama `main`

- **`release.yml` ya no requiere `pull-requests: write`**; únicamente usa `contents: write` en `prepare-release` y `publish-release` (`contents: read` en `build-release`).
- Con la protección ligera de `main` (sin *force-push*, sin borrado de rama y sin exigir PR ni checks obligatorios para push), el push normal del commit de preparación funciona directamente.
- Si en el futuro se añade una regla que exija PR o bloquee push directo con `GITHUB_TOKEN`, el paso `prepare-release` fallará de forma segura **antes** de compilar o publicar; en ese caso habrá que habilitar una excepción de bypass para la GitHub App dedicada (`RELEASE_BOT_CLIENT_ID` / `RELEASE_BOT_APP_ID` + `RELEASE_BOT_PRIVATE_KEY`, con permiso único `Contents: Read and write`).

---

## 3. Validación ligera en Android CI (`.github/workflows/android-ci.yml`)

El job requerido **`build-and-test`** (`Compilación y pruebas automáticas (sin Release)`) mantiene su nombre e identificador:

- En todo `push` a `main`/`master` fuera de `ConfCircuitos/**` y `version.properties` (y omitiendo commits con `[skip ci]` como el commit de preparación de release), ejecuta la verificación completa (`generate_changelog_lite.py --check --check-app`, `:app:testDebugUnitTest`, `:app:lintDebug`, APK Debug ABI-split y `verify_apk_metadata.py`).
- En `pull_request` hacia `main`/`master` (sin `paths-ignore`), `scripts/validate_version_bump_pr.py classify` sigue permitiendo omitir Gradle únicamente para cambios exclusivos de `ConfCircuitos/**` y para ramas administrativas heredadas (`automation/bump-version-after-*` / `automation/sync-changelog-after-*`) si alguna vez se usan manualmente; cualquier PR normal o con archivos extra ejecuta CI completo.

---

## 4. Checklist previo al Release Oficial

1. **Redactar novedades en `## [Unreleased]`** de `CHANGELOG.md` con viñetas claras en español bajo `Agregado`, `Cambiado`, `Corregido` o `Eliminado`. Sin contenido válido allí (salvo que la versión ya esté promovida), el workflow aborta antes de tocar `main` ni publicar.
2. **Configuración base embebida (`syncBundledConfig`)**: verifica que `ConfCircuitos/luz_isla_config.json` refleje la configuración deseada para instalaciones limpias; Gradle lo copia automáticamente a `assets/luz_isla_config.json`.
3. **Pruebas y sincronía previas**: ejecuta `python3 scripts/generate_changelog_lite.py --check --check-app`, `python3 scripts/test_generate_changelog_lite.py` y `python3 scripts/test_release_automation.py`.
4. **Optimización Release (R8)**: `buildTypes.release` aplica `isMinifyEnabled = true` y `isShrinkResources = true` con `app/proguard-rules.pro`; conviene probar el APK firmado (widgets, sincronización HTTPS, respaldo/importación y alertas en segundo plano) tras publicar.

---

## 5. Avisos conocidos de Gradle 9.9.3 y reportes de CI

- **Deprecaciones de plugins externos (sin saltos riesgosos de versión)**: con `--warning-mode all` en Gradle `9.9.3`, ninguno de los avisos proviene de `build.gradle.kts`, `app/build.gradle.kts` ni `settings.gradle.kts`:
  1. `Using a Project object as a dependency notation has been deprecated` (error en Gradle 10): originado en **AGP `9.1.1`** (`com.android.build.gradle.internal.dependency.VariantDependenciesBuilder.build`, líneas `279` y `333`).
  2. `The Configuration.setVisible(boolean) method has been deprecated` (eliminación en Gradle 11): originado en **AGP `9.1.1`** (`BasePlugin.kt:363`, `SourceSetManager.kt:122`, `JavaPreCompileTaskCreationConfig.kt:117`) y **KSP `2.3.7`** (`KspSubplugin.kt:461`).
  - Se resolverán al actualizar **AGP** y **KSP** a versiones compatibles con Gradle 10/11 en un ciclo dedicado.
- **Reporte HTML de Lint en CI**: cuando `:app:lintDebug` falla en `android-ci.yml`, se sube `app/build/reports/lint-results-debug.html` como artefacto (`lint-debug-report`, retención 7 días).
