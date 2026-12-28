# Funciones y Arquitectura Técnica – Luz Isla

Documentación técnica de la arquitectura interna, motor de cálculo, formatos de intercambio, sincronización y automatización de compilaciones.

---

## 1. Arquitectura del proyecto

La aplicación sigue una arquitectura **MVVM + capas de dominio limpias** sin dependencias de servicios cerrados en la nube:

```text
app/src/main/java/com/example/
├── domain/
│   ├── model/         # Modelos inmutables (Circuit, ScheduleGroup, RotationCycle, ManualException, etc.)
│   ├── engine/        # ScheduleEngine puro en Kotlin y CalendarWeekUtils (semanas naturales y numeración regional/ISO)
│   └── version/       # AppVersionConfig (YYYY.MM.DD.N / YYMMDDNN) y AppChangelogCatalog (créditos e historial)
├── data/
│   ├── local/         # Room AppDatabase (v7), DAOs, Entities, RecordOrigin, SeedDataProvider y BundledConfigProvider (assets/luz_isla_config.json)
│   ├── preferences/   # DataStore Preferences (apariencia, Modo Lite, zona, inicio de semana, ciclo solar, sync HTTPS, migración v4, actualizaciones, widgets)
│   └── repository/    # LuzIslaRepository (transacciones atómicas, fusión segura, respaldos y ciclos por membresía)
├── transfer/          # ConfigCodec (JSON + firma SHA-256) y CrockfordBase32 (códigos LUZ1-)
├── sync/              # HttpsSyncManager (con guardia anti-retroceso), ConfigDiffAnalyzer, StartupRefreshCoordinator, ForecastSyncWorker, SolarSyncWorker, AppUpdateWorker, SyncReconnectScheduler, SunriseSunsetService, AppUpdateService, ChangelogSyncService
├── notifications/     # ScheduleNotificationManager (alertas de horario y avisos deduplicados de versión/cambios) y BroadcastReceivers
├── widget/            # PrimaryFavoriteWidgetProvider, ConfigurableCircuitWidgetProvider, FavoritesSummaryWidgetProvider, WidgetUpdateHelper (fitTextSizeSp), FavoritesWidgetRenderer, LauncherIconManager
└── ui/
    ├── theme/         # Tema Material 3 Expressive, LuzIslaMotion, LocalLiteMode, fuentes locales (Space Grotesk, Plus Jakarta Sans, JetBrains Mono) y tokens
    ├── components/    # ExpressiveDialogs, ExpressiveMenuTokens, ExpressiveSnackbarHost (verde suave + borde), LuzIslaTooltipBox, CollapsibleBottomBarTab, SingleLineScrollableRow, ConfigChangeSummarySheet, Timeline24hBar, Continuous3DTickerTimeline, DayNightBackdrop, IslaEmblemBadge
    └── screens/       # Onboarding, Home, Calendar, Circuits (HorizontalPager Edición/Programación + bandejas de acción con tuerquita) y Settings (hub + subpantallas)
```
> La barra de navegación inferior (`ExpressiveFloatingBottomBar` en `MainActivity.kt`) soporta navegación por deslizamiento horizontal entre destinos principales. En modo `PILL_HANDLE`, `CollapsibleBottomBarFrame` y `CollapsibleBarTopTab` integran una pestaña esculpida en el borde superior central sin sumar altura a `LocalBottomOverlayPadding`, conservando zona táctil de `48 dp`, gesto vertical y tooltip.

---

## 2. Motor de cálculo (`ScheduleEngine`)

`ScheduleEngine` evalúa cualquier instante o ventana temporal trabajando en la zona horaria activa del usuario (por defecto `America/Havana`) mediante intervalos semiabiertos **`[inicioMillis, finMillis)`**. Para preservar la hora real de inicio de bloques que cruzan la medianoche desde días anteriores sin recortar `currentIntervalStartMillis` a las `00:00`, `evaluateCircuit(...)` construye la línea de tiempo con una ventana de retrospectiva de **7 días** (`LOOKBACK_DAYS = 7`) y **14 días** hacia adelante (`LOOKAHEAD_DAYS = 14`), manteniendo `todaySegments` estrictamente acotado al día actual.

### Jerarquía estricta de precedencia

Para determinar el estado de un circuito en un instante dado, el motor aplica el siguiente orden de prioridad de mayor a menor y resuelve los intervalos mediante un algoritmo *sweep-line* con cola de prioridad en complejidad **`O(K log K)`** (con desempate conservador para la seguridad del usuario cuando dos candidatos tienen idéntica prioridad: **`OUTAGE_SCHEDULED` > `SERVICE_SCHEDULED` > `UNKNOWN`**):

1. **Excepciones manuales (`ManualException`, prioridad 1)**: soporta excepciones de 1 día o rangos continuos (`dateEpochDay` .. `endDateEpochDay`) con cruce de medianoche opcional. Ante dos excepciones superpuestas sobre el mismo circuito, prevalece **`Sin servicio`** por prudencia.
2. **Horarios por fecha (`ExplicitForecast`, prioridad 2)**: bloques asignados explícitamente a una fecha y lista de circuitos (`SERVICE` u `OUTAGE`). En caso de superposición entre dos pronósticos del mismo nivel, prevalece **`Sin servicio`**.
3. **Relaciones sincronizadas (`CircuitRelation` con `syncRuleEnabled = true`, prioridad 3)**:
   - `MISMO_HORARIO`: replica los segmentos del circuito referencia (`SERVICE`, `OUTAGE` o `UNKNOWN`).
   - `HORARIO_INVERSO`: invierte `SERVICE` ↔ `OUTAGE` respecto al circuito referencia (conservando `UNKNOWN` si no hay programación).
   - `DEPENDIENTE`: habilita `SERVICE` únicamente cuando el circuito referencia tiene **`SERVICE_SCHEDULED`** confirmado; cuando el referencia está `OUTAGE_SCHEDULED` o `UNKNOWN`, el dependiente se evalúa como **`OUTAGE_SCHEDULED`**.
   - `PERSONALIZADA`: replica los intervalos de estado del circuito referencia conservando notas propias.
   - *Unicidad y determinismo*: la UI advierte y `LuzIslaRepository.upsertRelation` desactiva automáticamente sincronizaciones previas del mismo circuito origen al guardar una nueva relación sincronizada. Si una configuración externa importada contiene múltiples relaciones sincronizadas activas para un mismo origen, `ScheduleEngine` selecciona de forma determinista (independiente del orden del JSON) según precedencia (`DEPENDIENTE` > `HORARIO_INVERSO` > `MISMO_HORARIO` > `PERSONALIZADA`), código destino y `id`. *(Incluye protección anti-ciclos para evitar recursión infinita si dos circuitos se referencian mutuamente).*
4. **Programación base del circuito**:
   - **Reglas fijas (`FixedScheduleRule`)**: máscara semanal de 7 bits (`bit 0 = Lunes` .. `bit 6 = Domingo`), inicio/fin diario (con soporte de cruce de medianoche) y vigencia opcional (`validFromEpochDay` / `validToEpochDay`). Emite base `OUTAGE_SCHEDULED` (prioridad 4) y ventanas de servicio `SERVICE_SCHEDULED` (prioridad 3).
   - **Grupos rotativos (`ScheduleGroup` / `RotationCycle`, prioridad 3)**: aritmética modular continua usando `referenceEpochMillis`, `phaseOffsetMinutes`, `serviceDurationMinutes` y `outageDurationMinutes`. Cuando existen ciclos rotativos activos, las fechas y horas previas al `referenceEpochMillis` del primer ciclo activo se evalúan como **`ScheduledState.UNKNOWN`** tanto en el cálculo de línea de tiempo (`selectEffectiveRotatingGroupAt`) como en la vista de *Rotativos* (`resolveGoverningActiveCycleForDay`, `resolveEffectiveGroupsForDay` e `isGroupEffectiveInRange`).
5. **Sin información (`ScheduledState.UNKNOWN`)**.

### Ventana de línea de tiempo, resumen diario y rueda 3D
- `Timeline24hBar` calcula las marcas del eje mediante `buildTimelineAxisTicks(...)`:
  - **Ticks menores** cada **1 hora**.
  - **Ticks mayores con etiqueta** cada **2 h**, **3 h** o **4 h** según `timelineHourStepHours`, escalando automáticamente el tamaño tipográfico cuando hay mayor densidad para evitar solapamientos. En modo centrado ±12 h se alinean a horas exactas en punto sin minutos.
  - **Cambio de día**: identifica los cruces de medianoche (`12am` / `00h`) para alternar el tono de las etiquetas del día contiguo.
- `ScheduleEngine.centeredWindowBounds(...)` alinea el inicio y el fin de la ventana centrada `±12 h` al minuto exacto (`24 h = 1440 min`) para la representación visual centrada en **Ahora**, mientras que `ScheduleEngine.summarizeTimelineDurations(...)`, los intervalos diarios en *Calendario → Detallado* (`fullDaySegments`) y `TimelineDailyHoursSummaryCard` calculan y muestran siempre el día completo de **24 h** (`00:00` – `24:00`).
- `ScheduleEngine.resolveGoverningActiveCycleForDay(...)` y `resolveEffectiveGroupsForDay(...)` determinan el único ciclo activo vigente para la fecha seleccionada en *Calendario → Rotativos* (mostrando únicamente el ciclo nuevo el día de transición, y sin grupos en fechas previas al primer ciclo activo) y exponen la metadata de activación (`ActiveCycleBannerUi`) en la barra superior de fecha.
- `CalendarViewModel` fija dinámicamente la fecha mínima navegable del calendario en la fecha más temprana de inicio de los ciclos registrados (extendiéndola hacia atrás únicamente si existen excepciones manuales, pronósticos explícitos o reglas fijas con `validFromEpochDay` previo) o sin límite cuando no hay ciclos, deshabilitando el retroceso en cabecera, modo semanal y rueda 3D (`Continuous3DTickerTimeline`).
- `CalendarWeekUtils` centraliza el cálculo de semanas naturales de 7 días y su numeración anual usando `LocalePreferences` / `WeekFields.of(locale)` (Automático Android), `WeekFields.of(DayOfWeek.SUNDAY, 1)` (Domingo) o `WeekFields.ISO` (Lunes ISO 8601).
- `LuzIslaRepository` ofrece eliminación atómica opcional de grupos exclusivos al borrar un ciclo no vigente (`deleteCycle(cycleId, deleteExclusiveGroups)` con respaldo local automático en `ConfigBackupEntity`, preservando siempre grupos compartidos y reasignando circuitos rotativos) y duplicación transaccional de ciclos con grupos clonados inactivos (`saveCycleWithClonedGroups`) sin alterar `circuit.groupId`.
- `LocalLiteMode` propaga el modo optimizado para equipos modestos: anula `LocalOverscrollFactory`, reemplaza gradientes y transparencias por fondos/superficies/bordes opacos y elevaciones `0.dp` (tema, diálogos, menús, hojas, tooltips, barra inferior, chips, vista previa de `WidgetConfigActivity` con preferencias reales), acota estrictamente el arrastre de la píldora inferior, aligera `Continuous3DTickerTimeline` y `Timeline24hBar` (reutilización de `Path`/`Paint` y lectura en fase de dibujo), desactiva el deslizamiento del `HorizontalPager` en `CircuitsScreen` y espacia el trabajo periódico (`HomeViewModel` alineado al minuto; `SettingsScreen` y `TimezonePickerDialog` cada `30 s`).
- En ambos modos, las `LazyColumn` declaran `contentType` en sus `items()` y `Timeline24hBar` almacena en caché las mediciones `TextMeasurer` de las etiquetas del eje fuera del bucle de dibujo mediante `BoxWithConstraints` + `remember`.
- `Continuous3DTickerTimeline` adapta toda su paleta de tambor, texto, retícula y degradados automáticamente al tema **Claro** u **Oscuro** activo.

### Persistencia local (`AppDatabase` v7) y migraciones
La base de datos Room (`luz_isla.db`) se encuentra en **versión 7** con esquemas exportados (`app/schemas/`) y migraciones explícitas no destructivas:
- **v1 → v2**: añade la tabla `rotation_cycles`.
- **v2 → v3**: migración de preservación sin eliminación de registros del usuario.
- **v3 → v4**: añade `endDateEpochDay` a `manual_exceptions` para rangos continuos (`Desde` / `Hasta`).
- **v4 → v5**: limpieza referencial de reglas, excepciones, relaciones, pronósticos y ciclos huérfanos.
- **v5 → v6**: añade la columna `dataOrigin` (`RecordOrigin`: `LOCAL`, `REMOTE`, `LEGACY`) para reconciliar sincronizaciones remotas sin sobrescribir personalizaciones locales del usuario.
- **v7 → v8**: añade `phaseMode`, `customPhaseStepMinutes` y `customPhaseOffsetsCsv` en `rotation_cycles` para el desfase personalizado por grupo; los ciclos existentes quedan en Automático.
- **v6 → v7**: añade `memberCodesCsv` en `schedule_groups` y migra los códigos de `circuits.groupId` para soportar membresía de circuitos en múltiples ciclos rotativos manteniendo unicidad dentro de cada ciclo.

### Configuración base embebida, migración de preferencias y componentes UI
- **`SyncBundledConfigTask` + `BundledConfigProvider`**: en cada compilación Gradle copia automáticamente `ConfCircuitos/luz_isla_config.json` hacia `assets/luz_isla_config.json` (`variant.sources.assets.addGeneratedSourceDirectory`). En una instalación limpia, `BundledConfigProvider` valida su firma SHA-256, siembra la base offline sin disparar banner de cambios y registra metadatos silenciosos de línea base (`lastRemoteConfigVersion` / `lastRemoteConfigVersionName`). `HomeViewModel` espera la señal `seedCompleted` antes de evaluar el estado inicial.
- **Guardia anti-retroceso (`HttpsSyncManager`)**: rechaza respuestas remotas cuyo `configVersion` sea estrictamente menor que `lastRemoteConfigVersion` para impedir degradaciones accidentales respecto a la base embebida o a una sincronización más reciente.
- **Migración de preferencias (`CURRENT_PREFS_MIGRATION_VERSION = 4`)**: unifica el formato de reloj predeterminado a **24 horas** (`DEFAULT_SYNC_INTERVAL_HOURS = 6`).
- **Componentes expresivos unificados**: `ExpressiveSnackbarHost` aplica la paleta verde suave (`primaryContainer` / `onPrimaryContainer`, borde de `1.dp` con `primary.copy(alpha = 0.35f)` y `RoundedCornerShape(16.dp)`) en claro y oscuro; `LuzIslaTooltipBox` unifica las ayudas emergentes por pulsación larga; `SingleLineScrollableRow` añade desplazamiento horizontal en una sola línea con desvanecimiento lateral; y `CircuitsScreen` emplea `HorizontalPager` entre *Edición* y *Programación*.

---

## 3. Formato JSON (`ConfCircuitos/luz_isla_config.json`)

La carpeta pública [`ConfCircuitos/`](../ConfCircuitos/) contiene la configuración comunitaria predeterminada que además se embebe automáticamente en `assets/luz_isla_config.json` durante cada compilación y se sincroniza por HTTPS desde:
`https://raw.githubusercontent.com/willljp93/Luz-Isla/main/ConfCircuitos/luz_isla_config.json`

A la fecha de esta revisión documental, la base embebida actual (`configVersion = 26122801` / `2026.12.28.1-6x6`) contiene **18 circuitos**, **20 grupos**, **4 ciclos** (activo el `6h/6h` del 28/12/2026 con `phaseMode = CUSTOM`, paso de 60 minutos y desfases `[0, 60, 120, 180, 360, 420, 480]`; históricos inactivos), **3 reglas fijas**, **1 relación** y ningún horario extraordinario por fecha ni excepción manual.

### Esquema ilustrativo (`schemaVersion = 1`)

```json
{
  "schemaVersion": 1,
  "configVersion": 26112401,
  "configVersionName": "2026.11.24.1",
  "generatedAtIso": "2026-11-24T12:00:00Z",
  "sourceName": "Luz Isla",
  "includesPersonalData": false,
  "circuits": [
    {
      "code": "A210",
      "customName": "",
      "comment": "",
      "groupId": "grp_1",
      "scheduleType": "ROTATING",
      "isActive": true,
      "isFavorite": false,
      "isPrimaryHome": false,
      "displayOrder": 0,
      "createdAt": 1795300000000,
      "updatedAt": 1795300000000
    }
  ],
  "groups": [
    {
      "id": "grp_1",
      "name": "Grupo 1",
      "description": "Ciclo 4h con servicio / 12h sin servicio",
      "serviceDurationMinutes": 240,
      "outageDurationMinutes": 720,
      "referenceEpochMillis": 1795064400000,
      "phaseOffsetMinutes": 0,
      "isActive": true
    }
  ],
  "cycles": [
    {
      "id": "cyc_1",
      "name": "Ciclo principal",
      "description": "",
      "serviceDurationMinutes": 240,
      "outageDurationMinutes": 720,
      "referenceEpochMillis": 1795064400000,
      "orderedGroupIds": ["grp_1", "grp_2", "grp_3", "grp_4"],
      "isActive": true
    }
  ],
  "fixedRules": [
    {
      "id": "fixed_a030",
      "circuitCode": "A030",
      "daysOfWeekMask": 127,
      "startMinuteOfDay": 540,
      "endMinuteOfDay": 1020,
      "validFromEpochDay": null,
      "validToEpochDay": null,
      "label": "Horario fijo 09:00 - 17:00"
    }
  ],
  "explicitForecasts": [],
  "manualExceptions": [
    {
      "id": "exc_1",
      "circuitCode": "A210",
      "dateEpochDay": 20780,
      "endDateEpochDay": 20782,
      "startMinuteOfDay": 480,
      "endMinuteOfDay": 720,
      "hasService": false,
      "reason": "Mantenimiento programado"
    }
  ],
  "relations": [
    {
      "id": "rel_1",
      "sourceCircuitCode": "A080",
      "targetCircuitCode": "A060",
      "relationType": "MISMO_HORARIO",
      "syncRuleEnabled": true,
      "notes": ""
    }
  ],
  "sha256": "<opcional_sha256_hex_sobre_json_compacto_con_sha256_vacio>"
}
```

### Reglas de sincronización segura
- **Normalización y privacidad visual**: `HttpsSyncManager.normalizeSyncUrl` convierte enlaces `github.com/.../blob/...` a `raw.githubusercontent.com/...`, codifica espacios (`%20`) y migra rutas heredadas hacia `ConfCircuitos/luz_isla_config.json`. En la UI se muestra **«Dirección predeterminada»** cuando coincide con la URL oficial, con restauración directa en un toque.
- **Respaldo previo**: toda sincronización o importación guarda primero una copia local restaurable en Room.
- **Revisión y preservación granular**: tanto la importación local como la sincronización manual por URL muestran `ImportReviewDialog` (*Resumen de sincronización*), permitiendo elegir entre `MERGE_KEEP_PERSONAL`, `REPLACE_SCHEDULE_KEEP_PERSONAL` o `REPLACE_ALL_INCLUDING_PERSONAL`, además del interruptor `replaceCustomNamesAndDescriptions` para conservar o sobrescribir nombres y comentarios sin perder favoritos ni *Mi vivienda*.

---

## 4. Código compacto `LUZ1-`

1. Serializa el `LuzIslaConfigPayload` a JSON compacto UTF-8 (sin datos personales cuando se comparte programación pública).
2. Calcula el SHA-256 de los bytes JSON y toma los primeros **4 bytes** como verificación de integridad.
3. Comprime los bytes JSON con `Deflate` (`BEST_COMPRESSION`).
4. Codifica `[4 bytes SHA-256] + [payload comprimido]` en **Base32 Crockford** y antepone el prefijo **`LUZ1-`**.

---

## 5. Integraciones externas independientes (solo HTTPS de lectura)

### Resumen de cambios, banner en Inicio y política de sincronización
- `StartupRefreshCoordinator` comprueba automáticamente al abrir la app toda fuente habilitada (`autoSyncEnabled`, `autoSolarSyncEnabled` si falta la caché del día, `notifyAppUpdates` y `CHANGELOG_LITE.md`), omitiendo por completo cualquier fuente desactivada.
- `ConfigDiffAnalyzer` compara los horarios efectivos antes y después de sincronizar por URL y genera un `ConfigChangeSummary` serializable en DataStore; si una nueva versión solo cambia metadatos sin impacto material (`hasMaterialChanges == false`), suprime por completo el banner y la notificación del sistema.
- `SyncReconnectScheduler` programa `SyncRetryWorker` (`OneTimeWorkRequest` con `NetworkType.CONNECTED`) y un `ConnectivityManager.NetworkCallback` mientras la app está en primer plano para reintentar automáticamente las fuentes marcadas en `pendingRetrySources`.
- `HomeViewModel` resuelve un único banner visible con cola de prioridad (`Error > Éxito > Info`) y temporizador de autocierre configurable (`homeBannerAutoDismissSeconds`: `0`, `5`, `10`, `30`, `60`, con `10 s` por defecto).

| Servicio | Política y frecuencia | Comportamiento offline |
| :--- | :--- | :--- |
| **GitHub Raw (`ConfCircuitos/luz_isla_config.json`)** | Comprobación al abrir la app si está activa + `ForecastSyncWorker` configurable (`Solo al abrir`, `1 h`, `3 h`, `6 h` [defecto], `12 h`, `24 h`). Guardia anti-retroceso frente a `lastRemoteConfigVersion`. | Conserva programación local (incluida la base embebida), registra fallo técnico en Ajustes, muestra banner simple `"Sin conexión · datos locales"` y agenda reintento al reconectar. |
| **GitHub Raw (`CHANGELOG_LITE.md`)** | Caché local aislada en DataStore válida por `6 h` + refresco manual desde *Acerca de Luz Isla*. Generado por `scripts/generate_changelog_lite.py` con secciones breves (`Agregado`, `Cambiado`, `Corregido`, `Eliminado`, máx. 4 puntos cortos c/u) y parser retrocompatible con entradas antiguas de una línea. | Muestra la última copia cacheada (*GitHub • Sincronizado*) o el historial incluido en `AppChangelogCatalog` (*Incluido en la app*). |
| **GitHub Releases API** (`willljp93/Luz-Isla`) | Comprobación al abrir la app si `notifyAppUpdates` está activo + `AppUpdateWorker` (`Solo al abrir`, `6 h`, `12 h`, `24 h`, `48 h`). Banner informativo descartable por versión (`lastDismissedUpdateTag`). | Devuelve el último estado cacheado y agenda reintento al recuperar conectividad sin bloquear la app. |
| **SunriseSunset.io** | Al abrir la app si falta la caché diaria de Nueva Gerona (`21.8867, -82.8056`) + `SolarSyncWorker` cada `24 h`. Emite banner de éxito en Inicio solo si cambian las horas calculadas (sin notificación del sistema). | Usa la caché más reciente o los valores locales configurados (`06:30`–`18:30` por defecto) y agenda reintento al reconectar. |

---

## 6. Versionado, CI/CD y Firma Release

### Versionado único (`version.properties`)
`version.properties` centraliza el versionado diario `YYYY.MM.DD.N`:
- Formato compacto `versionCode = (YY * 1_000_000) + (MM * 10_000) + (DD * 100) + N` (ejemplo genérico: `YYYY.MM.DD.N` → `YYMMDDNN`).

`app/build.gradle.kts` lee directamente `version.properties` como fuente predeterminada (con validación estricta de fecha real de calendario `LocalDate` y `APP_VERSION_BUILD` en `1..99`, fallando si falta o es inválido) y acepta sobrescritura validada mediante `-PoverrideVersionName`, `-PoverrideVersionCode` y `-PoverrideApplicationId` (manteniendo `com.aistudio.luzisla.ijvapp` como predeterminado de desarrollo local y exigiendo `com.threeare.luzisla` en Releases oficiales).

### Optimización Release (R8) y dependencias principales
El tipo de compilación `release` habilita **`isMinifyEnabled = true`** y **`isShrinkResources = true`** con reglas específicas en `app/proguard-rules.pro` (serialización `kotlinx.serialization`, entidades/DAOs/base de datos Room, `WorkManager`, widgets y receptores del manifiesto, DataStore y acceso reflectivo necesario).

Versiones estables alineadas en `gradle/libs.versions.toml` (`compileSdk 36.1`):
- `activity-compose`: `1.13.1` · `lifecycle-*`: `2.10.0` · `navigation-compose`: `2.9.8`
- `room-*`: `2.8.5` · `datastore-preferences`: `1.3.0` · `work-runtime-ktx`: `2.12.0`
- `kotlinx-coroutines-*`: `1.11.0` · `kotlinx-serialization-json`: `1.13.0` · `desugar_jdk_libs`: `2.1.5` · `androidx.test:core`: `1.7.0`

### Workflows independientes de GitHub Actions
1. **CI automático sin Releases (`.github/workflows/android-ci.yml`)**:
   - Se activa automáticamente en cada `push` a `main`/`master` (omitiendo cambios exclusivos en `ConfCircuitos/**` y `version.properties`) y en todo `pull_request` sobre `main`/`master` (sin `paths-ignore`, preservando siempre el check requerido `build-and-test`), con acciones fijadas por *commit SHA*.
   - Clasifica el Pull Request (`scripts/validate_version_bump_pr.py`): ejecuta validación ligera sin JDK/Gradle cuando el PR hacia `main` es `automation/bump-version-after-*` (solo `version.properties`, `Validate Automated Version Bump`) o `automation/sync-changelog-after-*` (`CHANGELOG.md`, `CHANGELOG_LITE.md` y regiones administradas de `AppChangelogCatalog.kt` y `ChangelogSyncTest.kt`, `Validate Automated Changelog Sync` con `--check --check-app`); para cualquier otro PR o `push` ejecuta la compilación completa (`generate_changelog_lite.py --check --check-app`, `:app:testDebugUnitTest`, `:app:lintDebug`, APK Debug ABI-split con `Gradle 9.9.3` y `scripts/verify_apk_metadata.py`), subiendo `lint-debug-report` si Lint falla.
   - **No crea GitHub Releases, no publica etiquetas ni modifica `version.properties`.**
2. **Release Oficial manual (`.github/workflows/release.yml`)**:
   - Se activa manualmente mediante *Run workflow* (`workflow_dispatch`: `auto_next`, `use_version_properties` o `custom`) o al empujar una etiqueta `v*`, con concurrencia serializada sobre `main` y tres jobs en orden estricto: `prepare-release` → `build-release` → `publish-release`.
   - En `prepare-release` (`contents: write`, sin `pull-requests: write`) exige estrictamente `vars.CUSTOM_APP_ID == com.threeare.luzisla`, secretos de firma (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`), monotonicidad de `versionCode` y novedades válidas en `## [Unreleased]` (o la sección `## [YYYY.MM.DD.N]` ya promovida). Mediante `scripts/prepare_release_commit.py` promueve `[Unreleased]` en `CHANGELOG.md`, regenera `CHANGELOG_LITE.md`, sincroniza `AppChangelogCatalog.bundledLiteHistory()` y `ChangelogSyncTest.kt`, avanza `version.properties` al siguiente ciclo (si aplica) y hace un commit normal `[skip ci]` directo a `main` (sin *force-push* y fallando antes de compilar/publicar si `main` divergió o `[Unreleased]` está vacío).
   - En `build-release` hace *checkout* del commit recién preparado (para que el APK ya incluya la nueva versión en su catálogo de novedades), verifica `generate_changelog_lite.py --check --check-app`, ejecuta `:app:testDebugUnitTest`, `:app:lintRelease` y `:app:assembleRelease` con `-PenableAbiSplits=true` y `-PoverrideApplicationId=com.threeare.luzisla`, borra inmediatamente `my-upload-key.jks` y verifica las tres variantes (`arm64-v8a`, `armeabi-v7a`, `universal`), firma criptográfica, continuidad SHA-256 y `sha256.txt` mediante `scripts/verify_apk_metadata.py`.
   - En `publish-release` extrae las notas estrictamente de `## [<versión>]` en `CHANGELOG.md` (sin respaldo crudo de `git log`) y publica el **GitHub Release** oficial apuntando al mismo commit preparado, **sin abrir PRs automáticos post-release**. Más detalles en [Automatización de Releases](RELEASE_AUTOMATION.md).
   - `StartupRefreshCoordinator` y `AppUpdateService.notifyIfNewVersionFound` emiten una notificación local única (si `notifyAppUpdates` está activo, con *deep link* `EXTRA_OPEN_UPDATES` hacia *Actualizaciones y descargas*) y muestran un aviso compacto en Inicio cuando detectan una versión remota superior, mientras que `ChangelogSyncService` actualiza el historial resumido desde `CHANGELOG_LITE.md`.

---

## 7. Ícono dinámico y Widgets en Android

- **Widgets adaptativos (`WidgetUpdateHelper` y `FavoritesWidgetRenderer`)**: los widgets de circuito (`SMALL`, `COMPACT`, `LARGE`) miden el espacio real disponible (`resolveEffectiveDimensions` + `TextPaint`) para ajustar dinámicamente el tamaño tipográfico, rellenos y saltos de línea entre código, nombre y descripción, empleando iconos vectoriales dedicados y refresco automático tras actualizaciones (`MY_PACKAGE_REPLACED` / `APPWIDGET_RESTORED` / inicio de app). El widget `FavoritesSummaryWidgetProvider` agrupa todos los circuitos favoritos activos en filas compactas interactivas.
- **Ícono dinámico seguro (`LauncherIconManager`)**: los cambios entre alias (`LauncherDefault`, `LauncherService`, `LauncherOutage`) se aplican inmediatamente solo cuando la app está en segundo plano (`flushPendingIfBackground`), evitando que Android cierre la actividad mientras el usuario interactúa con la aplicación.
- `AppWidgetManager` fija un período mínimo de actualización automática de **30 minutos** (`1800000 ms`) y el modo **Doze** o ahorro de batería del fabricante puede retrasar tareas en segundo plano de `WorkManager`; por ello, los widgets muestran el estado calculado, la hora del próximo cambio, un botón de **actualización manual inmediata** y acceso directo a la app para el conteo segundo a segundo.
