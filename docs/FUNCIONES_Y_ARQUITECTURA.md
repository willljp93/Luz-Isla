# Funciones y Arquitectura Técnica – Luz Isla

Documentación técnica de la arquitectura interna, motor de cálculo, formatos de intercambio, sincronización y automatización de compilaciones.

---

## 1. Arquitectura del proyecto

La aplicación sigue una arquitectura **MVVM + capas de dominio limpias** sin dependencias de servicios cerrados en la nube:

```text
app/src/main/java/com/example/
├── domain/
│   ├── model/         # Modelos inmutables (Circuit, ScheduleGroup, RotationCycle, ManualException, etc.)
│   ├── engine/        # ScheduleEngine puro en Kotlin (intervalos [inicio, fin) y resumen diario de horas)
│   └── version/       # AppVersionConfig (YYYY.MM.DD.N / YYMMDDNN) y AppChangelogCatalog (créditos e historial)
├── data/
│   ├── local/         # Room AppDatabase (v3), DAOs, Entities y SeedDataProvider
│   ├── preferences/   # DataStore Preferences (apariencia, zona, ciclo solar, sync HTTPS, actualizaciones, widgets)
│   └── repository/    # LuzIslaRepository (transacciones atómicas, fusión segura, respaldos y ciclos)
├── transfer/          # ConfigCodec (JSON + firma SHA-256) y CrockfordBase32 (códigos LUZ1-)
├── sync/              # HttpsSyncManager, StartupRefreshCoordinator, ForecastSyncWorker, SunriseSunsetService, AppUpdateService, ChangelogSyncService
├── notifications/     # ScheduleNotificationManager (alertas de horario y avisos de nueva versión) y BroadcastReceivers
├── widget/            # PrimaryFavoriteWidgetProvider, ConfigurableCircuitWidgetProvider, LauncherIconManager
└── ui/
    ├── theme/         # Tema Material 3, fuentes locales y tokens semánticos
    ├── components/    # Timeline24hBar, TimelineDailyHoursSummaryCard, Continuous3DTickerTimeline, DayNightBackdrop, IslaEmblemBadge
    └── screens/       # Onboarding, Home, Calendar, Circuits y Settings (hub + subpantallas)
```

---

## 2. Motor de cálculo (`ScheduleEngine`)

`ScheduleEngine` evalúa cualquier instante o ventana temporal trabajando en la zona horaria activa del usuario (por defecto `America/Havana`) mediante intervalos semiabiertos **`[inicioMillis, finMillis)`**.

### Jerarquía estricta de precedencia

Para determinar el estado de un circuito en un instante dado, el motor aplica el siguiente orden de prioridad de mayor a menor:

1. **Excepciones manuales (`ManualException`)**: soporta excepciones de 1 día o rangos continuos (`dateEpochDay` .. `endDateEpochDay`) con cruce de medianoche opcional.
2. **Horarios por fecha (`ExplicitForecast`)**: bloques asignados explícitamente a una fecha y lista de circuitos (`SERVICE` u `OUTAGE`).
3. **Relaciones sincronizadas (`CircuitRelation` con `syncRuleEnabled = true`)**:
   - `MISMO_HORARIO`: replica los segmentos del circuito referencia.
   - `HORARIO_INVERSO`: invierte `SERVICE` ↔ `OUTAGE` respecto al circuito referencia.
   - `DEPENDIENTE`: habilita `SERVICE` únicamente durante los bloques con servicio del circuito referencia.
   - `PERSONALIZADA`: replica los intervalos de estado del circuito referencia conservando notas propias.
   *(Incluye protección anti-ciclos para evitar recursión infinita si dos circuitos se referencian mutuamente).*
4. **Programación base del circuito**:
   - **Reglas fijas (`FixedScheduleRule`)**: máscara semanal de 7 bits (`bit 0 = Lunes` .. `bit 6 = Domingo`), inicio/fin diario (con soporte de cruce de medianoche) y vigencia opcional (`validFromEpochDay` / `validToEpochDay`).
   - **Grupos rotativos (`ScheduleGroup` / `RotationCycle`)**: aritmética modular continua usando `referenceEpochMillis`, `phaseOffsetMinutes`, `serviceDurationMinutes` y `outageDurationMinutes`.
5. **Sin información (`ScheduledState.UNKNOWN`)**.

### Ventana de línea de tiempo, resumen diario y rueda 3D
- `Timeline24hBar` calcula las marcas del eje mediante `buildTimelineAxisTicks(...)`:
  - **Ticks menores** cada **1 hora**.
  - **Ticks mayores con etiqueta** cada **2 h**, **3 h** o **4 h** según `timelineHourStepHours`, escalando automáticamente el tamaño tipográfico cuando hay mayor densidad para evitar solapamientos. En modo centrado ±12 h se alinean a horas exactas en punto sin minutos.
  - **Cambio de día**: identifica los cruces de medianoche (`12am` / `00h`) para alternar el tono de las etiquetas del día contiguo.
- `ScheduleEngine.centeredWindowBounds(...)` alinea el inicio y el fin de la ventana centrada `±12 h` al minuto exacto (`24 h = 1440 min`), garantizando que la suma de duraciones en `ScheduleEngine.summarizeTimelineDurations(...)` y `TimelineDailyHoursSummaryCard` sea exacta sin pérdida de 1 minuto.
- `Continuous3DTickerTimeline` adapta toda su paleta de tambor, texto, retícula y degradados automáticamente al tema **Claro** u **Oscuro** activo.

---

## 3. Formato JSON (`ConfCircuitos/luz_isla_config.json`)

La carpeta pública [`ConfCircuitos/`](../ConfCircuitos/) contiene la configuración comunitaria predeterminada sincronizada por la app:
`https://raw.githubusercontent.com/willljp93/Luz-Isla/main/ConfCircuitos/luz_isla_config.json`

### Esquema (`schemaVersion = 1`)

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
- **Normalización automática**: `HttpsSyncManager.normalizeSyncUrl` convierte enlaces `github.com/.../blob/...` a `raw.githubusercontent.com/...`, codifica espacios (`%20`) y migra automáticamente las rutas heredadas hacia `ConfCircuitos/luz_isla_config.json`.
- **Respaldo previo**: toda sincronización o importación guarda primero una copia local restaurable en Room.
- **Preservación personal**: el modo `MERGE_KEEP_PERSONAL` mantiene intactos favoritos, *Mi vivienda*, nombres personalizados y comentarios locales.

---

## 4. Código compacto `LUZ1-`

1. Serializa el `LuzIslaConfigPayload` a JSON compacto UTF-8 (sin datos personales cuando se comparte programación pública).
2. Calcula el SHA-256 de los bytes JSON y toma los primeros **4 bytes** como verificación de integridad.
3. Comprime los bytes JSON con `Deflate` (`BEST_COMPRESSION`).
4. Codifica `[4 bytes SHA-256] + [payload comprimido]` en **Base32 Crockford** y antepone el prefijo **`LUZ1-`**.

---

## 5. Integraciones externas independientes (solo HTTPS de lectura)

`StartupRefreshCoordinator` coordina al arranque cada fuente de manera independiente respetando su propio interruptor, frecuencia de comprobación y caché local:

| Servicio | Política y frecuencia | Comportamiento offline |
| :--- | :--- | :--- |
| **GitHub Raw (`ConfCircuitos/luz_isla_config.json`)** | `Al abrir la app` (arranque) o periódico por `WorkManager` (`Cada 1 h` / `Cada 24 h`). | Conserva programación local sin sobrescribir nada y muestra aviso compacto en Inicio si falla. |
| **GitHub Raw (`CHANGELOG.md`)** | Caché local en DataStore válida por `6 h` + refresco manual desde *Acerca de Luz Isla*. | Muestra la última copia cacheada o el historial incluido en `AppChangelogCatalog`. |
| **GitHub Releases API** (`willljp93/Luz-Isla`) | Frecuencia propia (`12 h`, `24 h`, `48 h` o `Solo manual`) + interruptor `notifyAppUpdates` para alertas. | Devuelve el último estado cacheado sin bloquear la app. |
| **SunriseSunset.io** | Caché diaria para Nueva Gerona (`21.8867, -82.8056`) si `autoSolarSyncEnabled = true`. | Usa la caché más reciente o los valores locales configurados (`06:30`–`18:30` por defecto). |

---

## 6. Versionado, CI/CD y Firma Release

### Versionado único (`version.properties`)
`version.properties` centraliza el versionado diario `YYYY.MM.DD.N`:
- Formato compacto `versionCode = (YY * 1_000_000) + (MM * 10_000) + (DD * 100) + N` (por ejemplo `2026.12.01.1` → `26120101`).

`app/build.gradle.kts` lee directamente `version.properties` como fuente predeterminada (manteniendo prioridad para `-PoverrideVersionName` y `-PoverrideVersionCode` cuando los envían los workflows de GitHub Actions), manteniendo alineados `BuildConfig`, los nombres de APK, las etiquetas de Release, la ficha de texto en GitHub y las comparaciones de actualización de `AppUpdateService`.

### Workflows independientes de GitHub Actions
1. **CI automático sin Releases (`.github/workflows/android-ci.yml`)**:
   - Se activa automáticamente en cada `push` o `pull_request` sobre `main`/`master` (y también puede lanzarse manualmente).
   - Ejecuta `:app:testDebugUnitTest`, compila los APK Debug divididos por ABI, valida los metadatos internos con `scripts/verify_apk_metadata.py` y sube el artefacto temporal `luz-isla-ci-apks`.
   - **No crea GitHub Releases, no publica etiquetas ni modifica `version.properties`.**
2. **Release Oficial manual (`.github/workflows/release.yml`)**:
   - Se activa manualmente mediante *Run workflow* (`workflow_dispatch`, permitiendo elegir entre incremento automático `auto_next`, usar `version.properties` exacto o indicar una versión `custom`) o al empujar una etiqueta `v*`.
   - Aplica `vars.CUSTOM_APP_ID` si está definido, ejecuta las pruebas completas y compila los APK **`release`** firmados (si existen `secrets.KEYSTORE_BASE64`, `STORE_PASSWORD` y `KEY_PASSWORD`) divididos por ABI (`arm64-v8a`, `armeabi-v7a`, `universal`).
   - Verifica la integridad y metadatos (`aapt`), extrae automáticamente las notas de `CHANGELOG.md` (o `prev_tag..HEAD` excluyendo `[skip ci]`), limpia activos obsoletos, publica el **GitHub Release** oficial e incrementa `version.properties` (`[skip ci]`) para el siguiente ciclo.
   - `StartupRefreshCoordinator` y `AppUpdateService.notifyIfNewVersionFound` emiten una notificación local única (si `notifyAppUpdates` está activo, con *deep link* `EXTRA_OPEN_UPDATES` hacia *Actualizaciones y descargas*) y muestran un aviso compacto en Inicio cuando detectan una versión remota superior, mientras que `ChangelogSyncService` actualiza el historial desde `CHANGELOG.md`.

---

## 7. Ícono dinámico y Widgets en Android

- **Ícono dinámico seguro (`LauncherIconManager`)**: los cambios entre alias (`LauncherDefault`, `LauncherService`, `LauncherOutage`) se aplican inmediatamente solo cuando la app está en segundo plano (`flushPendingIfBackground`), evitando que Android cierre la actividad mientras el usuario interactúa con la aplicación.
- `AppWidgetManager` fija un período mínimo de actualización automática de **30 minutos** (`1800000 ms`) y el modo **Doze** o ahorro de batería del fabricante puede retrasar tareas en segundo plano de `WorkManager`; por ello, los widgets muestran el estado calculado, la hora del próximo cambio, un botón de **actualización manual inmediata** y acceso directo a la app para el conteo segundo a segundo.
