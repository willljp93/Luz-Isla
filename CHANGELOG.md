# Changelog – Luz Isla

Todos los cambios relevantes de **Luz Isla – Horarios Eléctricos** se documentan en este archivo.
El proyecto sigue el esquema de versionado **`YYYY.MM.DD.N`** definido en `version.properties` (con `versionCode` compacto `YYMMDDNN`).

---

## [Unreleased]

---

## [2026.12.28.1] - 2026-12-28 (`Build 26122801`)

### Agregado
- **Desfase personalizado en ciclos rotativos**: el editor de ciclos permite elegir entre desfase Automático (cada grupo entra al terminar el anterior, como hasta ahora) y Personalizado, con minutos entre grupos y ajuste exacto del desfase de cada grupo. Así el esquema 6×6 con 7 grupos escalonados cada 1 hora publicado el 28/12/2026 se guarda sin que la app ajuste la afectación a 36 horas ni reescriba los desfases; el modo, el paso y los desfases se conservan en la base de datos (migración v7→v8) y al exportar/importar JSON, y los JSON anteriores con grupos escalonados se reconocen como personalizados al importar sin romper su huella SHA-256.
- **Configuración comunitaria 6×6 del 28/12/2026** (`ConfCircuitos/luz_isla_config.json`, `configVersion 26122801` / `2026.12.28.1-6x6`): 18 circuitos, 20 grupos, 4 ciclos, 3 reglas fijas y 1 relación. El ciclo activo `6h/6h` usa desfase Personalizado con paso de 60 minutos y desfases `[0, 60, 120, 180, 360, 420, 480]` para sus 7 grupos (A480/A090, A210/A050, A070/A133, A060, A220/A040, A010/A310/A330/A340 y A147), con A020/A030/A230 fijos de 9:00 a 18:00, sin horarios extraordinarios por fecha ni excepciones manuales de la programación anterior; los ciclos históricos quedan guardados e inactivos.

### Cambiado
- **Filas de grupos legibles en el editor de ciclos**: el orden de rotación se muestra en dos niveles, con el nombre completo del grupo y su desfase legible arriba y el campo de minutos con las flechas de subir/bajar abajo, sin textos entrecortados.

### Corregido
- **Excepciones manuales y horarios por fecha visibles en el Calendario**: las barras de 24 horas y la lista de intervalos ahora distinguen visualmente las excepciones manuales y horarios por fecha (incluso cuando coinciden con el mismo estado del ciclo rotativo activo) mostrando su origen y motivo, y al tocar un intervalo en la vista detallada del Calendario y en la ficha de circuito se muestra la tarjeta completa del segmento seleccionado.
- **Pruebas de regresión**: prioridad de `ManualException` y `ExplicitForecast` sobre ciclos activos en Calendario (casos del 27/12 en `A220` y `A210`, también en Modo Lite), desfase personalizado 6×6 con horarios exactos del 28/12/2026, ida y vuelta JSON/base de datos, migración v7→v8 y validación de la configuración embebida 6×6 con su huella SHA-256.

<!--
Plantilla para futuras versiones (copia este bloque debajo de [Unreleased] al publicar):

## [YYYY.MM.DD.N] - YYYY-MM-DD (`Build YYMMDDNN`)
### Resumen breve
- Resumen breve en una sola frase para usuarios (máximo 120 caracteres).

### Agregado
- ...

### Cambiado
- ...

### Corregido
- ...

### Eliminado
- ...
-->

---

## [2026.12.21.1] - 2026-12-21 (`Build 26122101`)

### Agregado
- **Diagnóstico automático más claro cuando fallan las revisiones**: cuando `:app:lintDebug` falla en GitHub Actions, se adjunta el reporte HTML (`lint-debug-report`) para facilitar el análisis.
- **Pruebas automáticas para el Modo Lite y la píldora plegable**: verificación de desactivación de estiramiento, fondos y bordes sólidos, elevaciones en cero, bloqueo lateral del paginador en Circuitos y pestaña de plegado fusionada.

### Cambiado
- **Píldora plegable con flecha integrada en el borde superior**: la flecha para ocultar la barra de navegación inferior deja de ser un botón flotante separado y pasa a ser una pestaña centrada fusionada al borde superior de la propia píldora, recuperando espacio vertical en pantalla sin perder zona táctil cómoda, gesto de deslizamiento hacia abajo, tooltip ni aspecto sólido en Modo Lite (y tooltip también al volver a mostrarla).
- **Modo Lite optimizado sin rebotes ni transparencias**: desactiva el estiramiento (*overscroll*) en listas y desplazamiento horizontal, reemplaza gradientes y transparencias por fondos, bordes, menús, diálogos, hojas, tooltips y chips sólidos sin elevación, acota el arrastre de la píldora inferior y bloquea el cambio lateral por deslizamiento en el paginador de Circuitos.
- **Rueda 3D y actualización en segundo plano más ligeras en Modo Lite**: simplifica la rueda de días y la línea de tiempo de 24 horas en equipos modestos, alinea el reloj de Inicio al minuto, espacia el refresco horario en Ajustes y selector de zona horaria a `30 s`, y aplica el Modo Lite real en la vista previa de configuración de widgets.
- **Listas y barra de 24 horas más fluidas en ambos modos**: añade `contentType` en listas desplazables y guarda en caché las etiquetas horarias del eje para reducir trabajo al redibujar.
- **Descripción clara del Modo Lite y documentación actualizada**: actualiza el subtítulo en Ajustes junto con `README.md`, la guía de uso, arquitectura y automatización de releases.

### Corregido
- **Mayor estabilidad en la prueba de inicio de semana del calendario**: aislada la espera de actualización de preferencia en `CalendarWeeklyViewNavigationTest` para eliminar fallos intermitentes en CI.
- **Protección para evitar mensajes técnicos en inglés en las novedades**: la sincronización automática de novedades filtra mensajes crudos de commit y documenta las deprecaciones externas de Gradle `9.9.3` (AGP `9.1.1` y KSP `2.3.7`).

---

## [2026.12.19.3] - 2026-12-19 (`Build 26121903`)

### Cambiado
- Historial de novedades actualizado con la versión 19.2 y sincronización automática mejorada tras cada publicación.

---

## [2026.12.19.2] - 2026-12-19 (`Build 26121902`)

### Cambiado
- **Historial de novedades por secciones**: la sección *Historial de novedades* en *Acerca de Luz Isla* organiza cada versión en categorías claras (*Agregado*, *Cambiado*, *Corregido* y *Eliminado*) con etiquetas de color y puntos breves en lenguaje cotidiano, manteniendo compatibilidad con resúmenes anteriores de una sola línea.

### Corregido
- **Sincronización automática de novedades tras cada release**: corregido el flujo de publicación para mantener actualizado el historial resumido incluso cuando una versión no incluye puntos propios en `[Unreleased]`.

---

## [2026.12.19.1] - 2026-12-19 (`Build 26121901`)

### Agregado
- **Configuración base embebida en el APK (`BundledConfigProvider`, `SyncBundledConfigTask`)**: Gradle copia automáticamente `ConfCircuitos/luz_isla_config.json` (`configVersion 26121901` / `2026.12.19.1`, **18 circuitos, 13 grupos, 3 ciclos incluido el nuevo `3h/9h`, 3 reglas fijas y 1 relación**) a los `assets` generados en cada build. En una instalación limpia la app ya incluye todos los datos (conservando `Los Paneles` como principal y `Camilo` como favorito) sin necesidad de descargar ni tener conexión, registrando de forma silenciosa los metadatos base en DataStore sin emitir banner ni notificación de cambios.
- **Navegación por deslizamiento horizontal**:
  - En la barra inferior flotante (`ExpressiveFloatingBottomBar`), deslizar horizontalmente cambia entre **Inicio / Calendario / Circuitos / Ajustes** moviendo suavemente la píldora indicadora sin interferir con los gestos del contenido superior.
  - Dentro de **Circuitos**, un `HorizontalPager` permite deslizar lateralmente entre **Edición** y **Programación**.
- **Tooltips Material 3 accesibles (`LuzIslaTooltipBox`)**: pulsación larga en filtros, controles de cabecera (globo *Todos*, *Favoritos*, compartir, cambio de modo), botón `+`, orden, ayuda y acciones de tarjeta con fondo verde suave del tema (`primaryContainer` / `onPrimaryContainer`) y borde sutil `primary` tanto en claro como en oscuro.
- **Banner único de estado en Inicio (`HomeViewModel`, `HomeScreen`)**: barra compacta de una sola línea sin detalles técnicos con prioridad `Error > Éxito > Info`, ícono y color semánticos, anuncio accesible `LiveRegionMode.Polite`, botón manual `[✕]` y autocierre configurable en Ajustes (**Nunca**, **5 s**, **10 s**, **30 s**, **1 min**; `10 s` por defecto).
- **Resumen semántico de cambios de circuitos (`ConfigDiffAnalyzer`, `ConfigChangeSummarySheet`)**: compara la configuración anterior frente a la nueva destacando *Mi vivienda* y favoritos, mostrando rangos legibles de apagón (`antes → después`), renombrados, altas y bajas; consultable desde `[Ver cambios]`, Ajustes o la notificación (`EXTRA_OPEN_CONFIG_CHANGES`), y suprimido cuando solo cambian metadatos.
- **Sincronización en segundo plano y reintento al reconectar (`SolarSyncWorker`, `AppUpdateWorker`, `SyncReconnectScheduler`, `SyncRetryWorker`)**: tareas periódicas independientes en `WorkManager` (`NetworkType.CONNECTED`) para horarios solares cada `24 h` y comprobación de versiones (`Solo al abrir`, `6 h`, `12 h`, `24 h`, `48 h`), más reintento automático al recuperar conexión.
- **Minificación R8 y recorte de recursos en `release` (`app/build.gradle.kts`, `app/proguard-rules.pro`)**: activados `isMinifyEnabled = true` y `isShrinkResources = true` en `buildTypes.release` con reglas `keep` específicas para serialización `kotlinx`, enums persistidos, Room, WorkManager y componentes del manifiesto.
- **Pruebas unitarias de configuración embebida y snackbar (`BundledConfigAndSnackbarTest`)**: verificación byte a byte del JSON embebido, siembra offline silenciosa, comportamiento `UpToDate` ante remota idéntica, bloqueo de *downgrades*, actualización ante remota más nueva, protección de datos existentes y contraste del snackbar en tema oscuro.

### Cambiado
- **Tarjeta de Edición rediseñada (`CircuitsScreen`)**: muestra siempre el texto completo (código, nombre y etiquetas) sin recortes, mantiene la estrella de favorito visible a la izquierda y coloca un icono de opciones (tuerquita) a la derecha que despliega con animación deslizante una fila inferior a todo ancho con las acciones (*Eliminar*, *Editar*, *Ocultar/Ver*, *Subir*, *Bajar*) y su etiqueta corta bajo cada icono. Abrir las acciones de una tarjeta cierra las demás.
- **Tuerquita unificada en Programación (`CircuitsScreen`)**: las 5 tarjetas de *Programación* (**Ciclos**, **Grupos** —incluyendo *Circuitos del grupo*—, **Fijos**, **Excepciones** y **Relaciones**) adoptan el mismo botón de tuerquita y bandeja inferior animada exclusiva por tarjeta.
- **Filtro «Personalizados» y fila deslizable en Circuitos (`CircuitsScreen`, `CircuitsViewModel`, `SingleLineScrollableRow`)**: los filtros de *Edición* se centran en **Fijos**, **Rotativos**, **Personalizados** (limitado al circuito origen presente en relaciones o excepciones manuales) y **Favoritos**, ocultando los vacíos y mostrando degradado con flecha a la derecha cuando la fila desborda.
- **Snackbars tematizados unificados (`ExpressiveSnackbarHost`)**: reemplazado el estilo por defecto de alto contraste (`inverseSurface`, que se veía blanco en modo oscuro) por una superficie verde suave del tema (`primaryContainer` / `onPrimaryContainer`) con borde sutil `primary`, esquinas de `16.dp` y sombra suave, aplicable a **Circuitos** y **Ajustes**.
- **Cabecera de Inicio y tarjetas de dos columnas (`HomeScreen`, `FilterControls`)**: etiqueta de zona horaria (`GMT-X`) alineada completamente a la derecha igual que la etiqueta de ciclo (`↻ Xh ● / Yh ●`), botón de globo sin texto en el selector *Todos/Favoritos* y etiqueta *«Sin servicio»* / *«Con servicio»* centrada en el modo de tarjeta en dos columnas.
- **Formato de 24 horas unificado (`UserPreferencesRepository`, `PREFS_MIGRATION_VERSION = 4`)**: migración automática única para mostrar formato de **24 h** por defecto en toda la app y en los widgets tras actualizar (evitando ambigüedades `a.m.`/`p.m.`), conservando el selector `12 h / 24 h` en Ajustes.
- **Protección de precedencia y arranque sin parpadeos (`AppDatabase`, `LuzIslaRepository`, `HttpsSyncManager`, `HomeViewModel`)**: la configuración embebida nunca sobrescribe datos propios ni configuraciones descargadas más nuevas; en sincronización automática (`forceApply = false`) `HttpsSyncManager` descarta versiones remotas más antiguas que `lastRemoteConfigVersion`; `HomeViewModel` mantiene estado de carga hasta completar `ensureSeeded()` para evitar parpadeos de «sin circuitos».
- **Widgets de circuito y Favoritos (`WidgetUpdateHelper`, `FavoritesWidgetRenderer`)**: botón circular de actualizar y hora de última actualización siempre visibles arriba a la derecha en todos los tamaños (incluyendo `1x1` y Favoritos); eliminado el truncado con `…` mediante ajuste dinámico (`fitTextSizeSp`); micro `1x1` reorganizado; widgets grandes centrados verticalmente; Favoritos grande con filas tipo celda combinada (`widget_favorite_merged_row`); etiqueta unificada `Próx.: <hora>` y borde uniforme de `1dp` con esquinas de `18dp`.
- **Sincronización automática al abrir la app (`StartupRefreshCoordinator`, `UserPreferencesRepository`)**: comprobación al iniciar de las fuentes habilitadas (JSON, horarios solares y actualizaciones), intervalos de circuitos (**Solo al abrir**, `1 h`, `3 h`, `6 h`, `12 h`, `24 h`), migración heredada de `syncIntervalHours = 0` a `6 h`, descarte persistente por versión en banner de actualización y estado discreto por fuente en Ajustes.
- **Actualización segura de dependencias compatibles con `compileSdk 36.1` (`gradle/libs.versions.toml`)**: actualizadas `activity-compose` (`1.13.1`), `datastore-preferences` (`1.3.0`), `work-runtime-ktx` (`2.12.0`), `kotlinx-coroutines` (`1.11.0`), `desugar_jdk_libs` (`2.1.5`), `androidx.test:core` (`1.7.0`), `lifecycle` (`2.10.0`) y `navigation-compose` (`2.9.8`); pospuestas las librerías que requieren `compileSdk 37` o saltos mayores (`core-ktx 1.20.0`, `compose-bom 2026.12.00`, `lifecycle 2.11.1`, `navigation-compose 2.10.2`, `okhttp 5.x`, `kotlin 2.5.0`, `agp 9.5.3`).

### Corregido
- **Propagación de `CancellationException` en corrutinas**: corregidos bloques `try/catch` genéricos en `AppUpdateService`, `ChangelogSyncService`, `SunriseSunsetService` y `SettingsViewModel` para relanzar `CancellationException`.
- **Higiene de Lint y accesibilidad sin cambios visuales**: fijado `Locale.US` en formateo numérico (`CircuitsViewModel`, `SettingsDialogs`), sobrecarga lambda de `offset` en `FilterControls` y eliminadas etiquetas `android:label` redundantes en `AndroidManifest.xml` (`DefaultLocale`, `RedundantLabel`, `UnusedResources` y `UseOfNonLambdaOffsetOverload` reducidos a `0`).
- **Estabilidad de pruebas de UI y animaciones**: corregido el bloqueo en `CenteredTimelineDayTotalsTest` garantizando que `SingleLineScrollableRow` y los tooltips no impidan llegar a estado *idle*.

### Eliminado
- **Limpieza conservadora de archivos e imports sin uso**: eliminados `CenteredScrollableChipRow.kt`, `widget_card_bg_transparent.xml`, `widget_circuit_small.xml` y 24 importaciones muertas (17 en código principal y 7 en pruebas).

---

## [2026.12.13.1] - 2026-12-13 (`Build 26121301`)

### Resumen breve
- Filtro Solo vigentes, fecha mínima del calendario, duplicación y borrado de ciclos, y mejoras del motor.

### Agregado
- **Interruptor persistente «Solo vigentes» en Programación**: nuevo control accesible junto al botón de información en *Ciclos* y *Grupos* (`UserPreferencesRepository`) para ocultar históricos, programados e inactivos mostrando el conteo de elementos ocultos y tarjetas de estado vacío no destructivas con acción **Mostrar todos** (conservando grupos compartidos con el ciclo vigente).
- **Límite inferior inteligente en Calendario (`CalendarViewModel`, `Continuous3DTickerTimeline`)**: calcula dinámicamente la fecha mínima navegable desde el primer ciclo configurado (extendiéndola atrás únicamente si hay excepciones, pronósticos o reglas fijas con fecha previa), deshabilitando retrocesos diarios, semanales y la rueda 3D antes del límite mientras mantiene navegable la semana frontera.
- **Borrado opcional de grupos exclusivos al eliminar ciclos no vigentes**: casilla desmarcada por defecto que lista y elimina de forma atómica únicamente los grupos exclusivos de un ciclo no vigente (con respaldo local previo automático), preservando intactos los grupos compartidos y reasignando circuitos rotativos.
- **Duplicación de ciclos y grupos**: botones dedicados para clonar ciclos (creando copias inactivas con grupos propios clonados sin alterar los originales ni `circuit.groupId`) y duplicar grupos en *"Sin ciclo"* conservando circuitos, duraciones y desfase.

### Cambiado
- **Ordenamiento prioritario de ciclos y documentación actualizada**: *Ciclos* muestra primero el ciclo vigente ahora seguido por activos e inactivos ordenados descendentemente, y se actualizan `README.md`, `SECURITY.md`, `PRIVACY.md`, `docs/GUIA_DE_USO.md` y `docs/FUNCIONES_Y_ARQUITECTURA.md` para `2026.12.13.1`.

### Corregido
- **Estabilidad y determinismo de `ScheduleEngine` y relaciones (#22–#27)**: preservación del inicio real en cambios que cruzan la medianoche mediante retrospectiva de 7 días sin recortar el día actual; desempate conservador hacia *Sin servicio* ante excepciones o pronósticos superpuestos de igual prioridad; evaluación estricta de relaciones `DEPENDIENTE` (*Sin servicio* si el referencia no tiene servicio confirmado); evaluación consistente como *Sin información* antes del primer ciclo activo; unicidad de relación sincronizada activa por circuito origen con resolución determinista; y cálculo *sweep-line* `O(K log K)` fluido incluso en ciclos importados de 1 minuto.

---

## [2026.12.08.1] - 2026-12-08 (`Build 26120801`)

### Resumen breve
- Actualización a Room 2.8.5 y Serialization 1.13.0, limpieza integral del proyecto y corrección del flujo Release.

### Agregado
- **Validación ligera de PRs automáticos de `version.properties` (`validate_version_bump_pr.py`, `prepare_version_bump_pr.py`)**: excepción segura en `.github/workflows/android-ci.yml` para ramas `automation/bump-version-after-*` hacia `main` que modifiquen exclusivamente `version.properties`, omitiendo descargas de JDK/Gradle y compilaciones redundantes mientras mantiene el *check* requerido `build-and-test`, junto con documentación en `docs/RELEASE_AUTOMATION.md` y pruebas en `scripts/test_release_automation.py`.
- **Reglas en `.gitignore`**: exclusión automática de `public/assets/aistudio/` y `__pycache__/` para mantener adjuntos temporales y cachés de Python fuera del repositorio.

### Cambiado
- **Actualización coordinada de dependencias**: consolidación completa de la familia **Room** (`room-runtime`, `room-ktx`, `room-compiler`, `room-testing`) de `2.7.0` a **`2.8.5`** (conservando el esquema `AppDatabase` v7 y sus migraciones) y actualización de **`kotlinx-serialization-json`** de `1.8.0` a **`1.13.0`**.
- **Documentación y preparación para lanzamiento oficial**: sincronización de `version.properties`, `CHANGELOG.md`, `CHANGELOG_LITE.md`, `AppChangelogCatalog`, `README.md`, `SECURITY.md`, `PRIVACY.md` y `docs/FUNCIONES_Y_ARQUITECTURA.md` para la versión `2026.12.08.1`.

### Corregido
- **Visualización y ejecución del workflow `Release Oficial – Luz Isla` (`.github/workflows/release.yml`)**: reemplazadas las referencias directas a `secrets.*` dentro de condiciones `if:` mediante el paso `Detect GitHub App Credentials for Release Bot`, evitando errores de análisis YAML en GitHub Actions y habilitando la preparación idempotente de PR con auto-merge seguro.

### Eliminado
- **Limpieza integral de dependencias, código muerto y recursos sin uso**: eliminadas entradas comentadas y librerías no utilizadas del catálogo Gradle (CameraX, Firebase, Auth/Credentials, Coil, Retrofit, Moshi, Accompanist, ZXing y Location), duplicados transitivos (`material-icons-core`, `kotlinx-coroutines-core`), plugins `google-services` y `secrets` junto con `.env.example`, plantillas de prueba de ejemplo (`ExampleUnitTest`, `ExampleInstrumentedTest` y `androidTest`), 13 recursos XML/drawable/cadenas sin uso (`UnusedResources`), 44 importaciones huérfanas, 4 tokens de color sin uso, métodos auxiliares muertos y el flujo legado de historial completo (manteniendo `CHANGELOG_LITE.md` como única fuente dinámica).

---

## [2026.12.07.2] - 2026-12-07 (`Build 26120702`)

### Resumen breve
- Grupos filtrados por ciclo vigente en Rotativos, indicador de ciclo en fecha y barra de vistas más limpia.

### Agregado
- **Indicador de ciclo vigente y de activación en la barra superior de fecha (`ActiveCycleBannerUi`)**: la cabecera selectora de fecha (en vistas diarias y semanal) muestra siempre el ciclo activo que rige la fecha o semana seleccionada y resalta con una insignia diferenciada (*Nuevo ciclo: …*) el día o semana en que entra en vigor un ciclo nuevo.

### Cambiado
- **Controles del Calendario simplificados**: eliminada la etiqueta redundante *«Modo de vista»* sobre las píldoras selectoras y mejorados los avisos vacíos de *Rotativos* para distinguir fechas sin ciclo vigente o catálogos sin ciclos activos.

### Corregido
- **Filtrado estricto por ciclo vigente en Calendario / Rotativos (`ScheduleEngine.resolveEffectiveGroupsForDay`)**: la vista *Rotativos* muestra únicamente los grupos activos del ciclo activo vigente en la fecha seleccionada (mostrando solo el ciclo nuevo en el día de cambio), evitando mostrar grupos heredados de ciclos anteriores, ciclos inactivos o grupos sueltos sin ciclo asignado.

---

## [2026.12.07.1] - 2026-12-07 (`Build 26120701`)

### Resumen breve
- Semanas reales configurables en Calendario, Modo Lite de rendimiento y canal oficial en Apklis.

### Agregado
- **Calendario semanal por semanas naturales configurables (`CalendarWeekUtils`)**: la vista **Semanal** muestra siempre la semana completa correspondiente a la fecha seleccionada con número de semana en formato compacto, e incorpora selector en *Ajustes → Zona horaria y formato → Calendario • Inicio de semana* entre **Automático (Android)** (preferencia regional real del sistema), **Domingo** y **Lunes (ISO 8601)**.
- **Modo Lite (rendimiento)** en *Ajustes → Apariencia e interfaz*: opción dedicada (`LocalLiteMode`) para dispositivos de bajos recursos que desactiva animaciones, física de resortes, desenfoques, elevaciones y pulsos eléctricos, inhibiendo automáticamente *Animar los estados eléctricos* mientras esté activo.
- **Canal oficial de descargas en Apklis**: habilitado el acceso directo a **Apklis** (`https://www.apklis.cu/application/com.threeare.luzisla`) en *Ajustes → Actualizaciones y descargas* y en la documentación oficial.

### Cambiado
- **Reorganización y limpieza visual en Ajustes y Calendario**: traslado de *Calendario • Inicio de semana* a *Zona horaria y formato*, eliminación de la etiqueta redundante de versión en la cabecera de Ajustes, ajuste de márgenes en el selector de *Modo de vista*, eliminación de la etiqueta redundante de fecha y selección individual en las tarjetas semanales, e indicador compacto de número de semana.
- **Etiquetas responsivas de estado eléctrico**: los indicadores *Con servicio* y *Sin servicio* se muestran en una sola línea por defecto y solo pasan a dos líneas en escalas de texto grandes para evitar recortes.
- **Documentación y preparación para release oficial**: actualización de `README.md`, `SECURITY.md`, `PRIVACY.md`, `docs/GUIA_DE_USO.md`, `docs/FUNCIONES_Y_ARQUITECTURA.md` e historial integrado para el lanzamiento oficial `2026.12.07.1`.

### Corregido
- **Botón «Hoy» y rueda 3D en Calendario / Detallado**: sincronización exacta entre la fecha seleccionada y el desplazamiento de la rueda cilíndrica 3D para navegar al día actual sin desfases de días anteriores.
- **Intervalos diarios bajo «Centrar la vista en la hora actual»**: en *Calendario → Detallado*, la lista de horarios inferior muestra siempre los intervalos completos del día (`00:00` – `24:00`) sin alterarse por el desplazamiento visual `±12 h` de la línea de tiempo.

---

## [2026.12.06.2] - 2026-12-06 (`Build 26120602`)

### Resumen breve
- Separación visual de la línea de tiempo, estabilidad offline en CI de Robolectric y auditoría integral de textos UX.

### Agregado
- **Auditoría y mejora integral de textos UX Writing (`Microcopy`)**: reescritura de todos los títulos, subtítulos y descripciones de Ajustes, pantallas y menús para ofrecer expresiones más claras, concisas, naturales y consistentes con los lineamientos de Material 3 Expressive.
- **Documentación de diseño de textos (`docs/REVISION_TEXTOS_UI.md`)**: glosario y guía de estilo aplicados para estandarizar el vocabulario técnico y de usuario en toda la aplicación.

### Cambiado
- **Independencia de la vista centrada frente a los datos y totales**: la preferencia *«Centrar la vista en la hora actual»* (`±12 h`) se aplica exclusivamente a la representación visual del gráfico de 24 horas, mientras que los totales diarios, los intervalos, los filtros y la efectividad de los grupos calculan siempre sobre el día completo de 00:00 a 24:00.

### Corregido
- **Estabilidad de pruebas unitarias y de integración en GitHub Actions**: incorporación de espejo Maven Central GCS y tarea de preparación local para artefactos instrumentados de Robolectric, eliminando errores HTTP 429 de límite de tasa en compilaciones remotas de CI.

---

## [2026.12.06.1] - 2026-12-06 (`Build 26120601`)

### Resumen breve
- Rediseño integral a Material 3 Expressive, grupos rotativos por ciclo y sincronización por URL mejorada.

### Agregado
- **Rediseño integral a Material 3 Expressive**: nuevo sistema visual centralizado con movimiento físico por resortes (`LuzIslaMotion`), escala táctil al pulsar (`expressivePressScale`), tipografía modular local (`Space Grotesk`, `Plus Jakarta Sans` y `JetBrains Mono` con numerales tabulares `tnum`), insignias `SquircleShape`, profundidad tonal (`surfaceContainer*`), barra inferior flotante (`ExpressiveFloatingBottomBar`) y desenfoque atmosférico compatible, respetando la escala de animaciones del sistema.
- **Diálogos, pop-ups, menús y snackbars Material 3 Expressive**: unificación de toda la capa modal (`ExpressiveDialogShell`, `ExpressiveSnackbarHost`, `ExpressiveMenuTokens`) en diálogos de Ajustes, selector de zona horaria, selectores de fecha y hora, hoja de detalles, editores de circuitos/ciclos/grupos/reglas, alertas destructivas de confirmación y menús desplegables de *Inicio*, *Circuitos* y *Ajustes* con áreas táctiles mínimas de `48 dp`.
- **Membresía de grupos rotativos por ciclo (`Cycle-scoped membership`)**: un mismo circuito puede pertenecer a grupos de **ciclos rotativos distintos** (bloqueando únicamente duplicados dentro del mismo ciclo), con selección directa del ciclo desde *Editar grupo*, evaluación por estado activo/fecha de inicio y migración no destructiva de Room a **versión 7** (`memberCodesCsv`).
- **Revisión unificada al sincronizar por URL y control de nombres**: la sincronización manual por URL abre el diálogo **Resumen de sincronización** con verificación SHA-256, conteos detallados e interruptor **«Reemplazar nombres y descripciones personalizadas»** para elegir si conservar o restablecer nombres y comentarios sin perder favoritos ni *Mi vivienda*.

### Cambiado
- **Fuente oficial simplificada como «Dirección predeterminada»**: en *Ajustes → Sincronización*, la fuente comunitaria oficial se presenta como **Dirección predeterminada** sin exponer la URL cruda de GitHub, con botones dedicados para **Personalizar** o restaurar **Usar dirección predeterminada**.
- **Actualización de base Compose y diseño adaptable**: actualización a Compose BOM `2026.06.01` y `graphics-shapes 1.1.0` con soporte fluido para pantallas compactas, medianas y expandidas.

### Corregido
- **Prevención de solapamientos y recortes en diálogos compactos**: adaptación automática con `FlowRow` para acciones de texto largo en alertas de integridad SHA-256, semántica de encabezados (`heading`) y contraste M3 Expressive en todos los modales y selectores.

---

## [2026.12.03.2] - 2026-12-03 (`Build 26120302`)

### Resumen breve
- Corrección de carga de widgets, ajuste automático de texto y tamaño y nuevo widget de Todos los favoritos.

### Agregado
- **Nuevo widget «Luz Isla (Todos los favoritos)»**: widget compacto y sencillo (`FavoritesSummaryWidgetProvider`) que agrupa en una sola tarjeta todos tus circuitos favoritos (con *Mi vivienda* primero y estado/tiempo restante por fila), acceso directo a cada circuito al tocarlo y adaptación automática a la altura y el ancho disponibles.

### Cambiado
- **Widgets más responsivos con salto automático de línea**: los widgets de circuito ajustan dinámicamente sus rellenos y tamaños tipográficos al espacio real y al escalado de fuente del sistema, mostrando **código**, **nombre** y **descripción** en líneas separadas cuando el texto no cabe en una sola línea para evitar recortes prematuros.

### Corregido
- **Corrección de carga en widgets tras actualizar o recompilar la app**: reemplazado el tintado por reflexión sobre `@android:drawable/ic_popup_sync` por iconos vectoriales dedicados, reforzado el refresco automático al iniciar la app, al reemplazar el paquete (`MY_PACKAGE_REPLACED`) y al restaurar widgets (`APPWIDGET_RESTORED`), y añadido respaldo seguro por instancia para evitar el estado *«Problema al cargar el widget»*.

---

## [2026.12.03.1] - 2026-12-03 (`Build 26120301`)

### Resumen breve
- Buscador unificado, orden por código oficial, historial Lite, totales 24 h exactos y CI optimizado.

### Agregado
- **Orden por Código oficial (`A–Z`) en Circuitos**: nueva modalidad predeterminada en *Circuitos → Edición* que ordena de forma alfanumérica natural por código oficial (`Circuit.code`), guardando la preferencia del usuario y deshabilitando el reordenamiento manual cuando está activa.
- **Historial de novedades Lite (`CHANGELOG_LITE.md`)**: nuevo archivo resumido generado y validado automáticamente desde `CHANGELOG.md` mediante `scripts/generate_changelog_lite.py` para mostrar en la aplicación resúmenes breves y limpios sin boletines técnicos extensos ni secciones internas.
- **Exclusión de `ConfCircuitos/**` en Android CI**: los cambios exclusivos en la carpeta de configuración comunitaria de circuitos omiten la compilación y las pruebas de la app en GitHub Actions.

### Cambiado
- **Fila unificada de controles y buscador en Inicio y Circuitos**: altura visual uniforme (`48 dp`), radios M3 consistentes, placeholder adaptativo en escala compacta (`bodySmall`) con prioridad de espacio en pantallas estrechas y preservación de la tipografía legible (`bodyMedium`) en el texto introducido.
- **Tarjeta renovada de Historial de novedades**: *Acerca de Luz Isla* ahora sincroniza `CHANGELOG_LITE.md` con caché aislada e indicación clara de origen (*GitHub • En vivo*, *GitHub • Sincronizado* o *Incluido en la app*), sin insignias de categoría redundantes ni texto técnico.
- **Notas limpias en GitHub Releases**: el workflow oficial excluye automáticamente la subsección `### Resumen breve` al publicar las notas completas del lanzamiento.

### Corregido
- **Totales exactos de 24 h del día en ventana centrada**: al activar *Centrar línea de tiempo en la hora actual* (`±12 h`), el bloque *Totales del período* en *Calendario* y *Detalles del circuito* vuelve a calcular siempre las horas **Con servicio** y **Sin servicio** del día completo de 24 horas en lugar de sumar la ventana móvil centrada.

### Eliminado
- **Eliminado `ConfCircuitos/changelog.json`**: retirado el archivo auxiliar innecesario tras consolidar la sincronización ligera en `CHANGELOG_LITE.md`.

---

## [2026.12.01.4] - 2026-12-01 (`Build 26120104`)

### Resumen breve
- Alineación del identificador Android para publicar la aplicación en Google Play.

### Cambiado
- **Alineación de Package ID para Google Play**: restablecido el `applicationId` predeterminado a `com.aistudio.luzisla.ijvapp` para la publicación en Google Play Console preservando el soporte de sobrescritura para releases oficiales.

---

## [2026.12.01.3] - 2026-12-01 (`Build 26120103`)

### Resumen breve
- Canales oficiales de Telegram y WhatsApp y mejoras en la publicación y verificación de firmas.

### Agregado
- **Canales oficiales en Ajustes y documentación**: accesos directos validados y operativos para **Telegram** (`https://t.me/Luz_Isla`) y **WhatsApp** dentro de *Actualizaciones y descargas*.

### Corregido
- **Manejo resiliente de Pull Requests en Release oficial**: el workflow `.github/workflows/release.yml` ahora maneja de forma no bloqueante la restricción de permisos de GitHub Actions para crear Pull Requests, generando un resumen informativo con el enlace de apertura manual en 1 clic en lugar de marcar como fallido un Release ya publicado.
- **Compatibilidad con Build-Tools 37.0.0**: verificación continua de firmas APK y certificados X.509 en CI y Release con respaldo de extracción binaria directa.

---

## [2026.12.01.2] - 2026-12-01 (`Build 26120102`)

### Resumen breve
- Incorporación de los canales oficiales en Telegram y WhatsApp y refuerzo de validación APK.

### Agregado
- **Canales oficiales activos en Telegram y WhatsApp**: activados dentro de *Ajustes → Actualizaciones y descargas* y en la documentación los enlaces directos al canal de **Telegram** (`https://t.me/Luz_Isla`) y al canal de **WhatsApp**.

### Corregido
- **Verificación de firma APK en CI/Release (`build-tools 37.0.0`)**: reforzado `scripts/verify_apk_metadata.py` y `.github/workflows/release.yml` para leer `stdout` + `stderr` de `apksigner` con expresiones flexibles, respaldo `--print-certs-pem` y extracción binaria directa del certificado X.509 desde `APK Sig Block 42` / PKCS#7 v1.

---

## [2026.12.01.1] - 2026-12-01 (`Build 26120101`)

### Resumen breve
- Fuentes externas independientes, paso horario configurable, orden en Circuitos y avisos discretos.

### Agregado
- **Control independiente de fuentes externas**: *Configuración JSON comunitaria*, *Horarios solares de Nueva Gerona* y *Actualizaciones en GitHub Releases* ahora gestionan por separado su frecuencia automática (`12 h`, `24 h`, `48 h` o *Solo manual* en actualizaciones; `Al abrir`, `1 h` o `24 h` en JSON; caché diaria en solar), caché local y última comprobación mediante `StartupRefreshCoordinator`.
- **Paso configurable de etiquetas horarias**: control deslizante en *Ajustes → Apariencia e interfaz* para elegir intervalos de **2 h**, **3 h** o **4 h** en la línea de tiempo de 24 horas con ajuste automático de tamaño tipográfico para evitar solapamientos.
- **Ordenamiento en Edición de circuitos**: selector en *Circuitos → Edición* para ordenar la lista por *Orden manual*, *Nombre* o *Modalidad* (bloqueando el reordenamiento manual cuando hay un criterio automático activo).
- **Control de avisos de actualización**: interruptor en *Ajustes → Notificaciones* para activar o desactivar todas las notificaciones del sistema y los avisos automáticos de nuevas versiones.

### Cambiado
- **Avisos discretos y no bloqueantes en Inicio y Ajustes**: el diálogo modal de error de sincronización y la tarjeta grande de actualización en **Inicio** se reemplazan por avisos compactos en línea; en la fila *Actualizaciones y descargas* se sustituye la etiqueta de versión por un discreto punto indicador junto al texto.
- **Etiquetas más compactas en Rotativos y Fijos**: reducidas en un 50 % las insignias de circuitos dentro de *Calendario* para aprovechar mejor el espacio vertical.
- **Sincronización única de versionado en Gradle**: restaurada en `app/build.gradle.kts` la lectura directa de `version.properties` (`YYYY.MM.DD.N` / `YYMMDDNN`) para compilaciones locales y de CI, manteniendo la prioridad de sobrescritura en GitHub Actions.
- **Créditos actualizados**: autoría actualizada a **William JP** en *Acerca de Luz Isla*.

### Corregido
- **Totales exactos de 24 h en ventana centrada (±12 h)**: corregido el desfase de 1 minuto (`23 h 59 m`) en *Totales del período* alineando los límites de la ventana centrada al minuto exacto (`ScheduleEngine.centeredWindowBounds`).
- **Cambio seguro del ícono dinámico del lanzador**: los cambios de estado de *Mi vivienda* (por programación en vivo o cambio de circuito principal) difieren la actualización del alias del lanzador hasta pasar a segundo plano, evitando que Android cierre la app mientras está en uso.

### Eliminado
- **Comprobación global unificada**: retirado el interruptor maestro único en favor del panel de solo lectura *Estado de las fuentes* en *Acerca de Luz Isla* y políticas independientes por fuente.

---

## [2026.11.27.16] - 2026-11-30 (`Build 26112716`)

### Resumen breve
- Flujos separados de compilación y lanzamiento e historial dinámico con caché sin conexión.

### Agregado
- **Dos workflows independientes en GitHub Actions**:
  - **Android CI** (`.github/workflows/android-ci.yml`): se ejecuta automáticamente en cada cambio o Pull Request sobre `main`/`master` para validar pruebas y compilar artefactos de verificación, **sin publicar Releases ni modificar versiones**.
  - **Release Oficial** (`.github/workflows/release.yml`): se lanza manualmente mediante *Run workflow* (`workflow_dispatch`, con opción de autoincremento, versión de `version.properties` o personalizada) o por etiqueta `v*`; compila los APK firmados por arquitectura, publica el Release oficial en GitHub e incrementa `version.properties` para el siguiente ciclo.
- **Historial de novedades dinámico desde GitHub**: `ChangelogSyncService` y `AppChangelogCatalog.parseChangelogMarkdown` leen directamente `CHANGELOG.md` desde GitHub al abrir la app o pulsar el botón de actualización en *Acerca de Luz Isla*, guardando una copia local en DataStore para lectura sin conexión.

### Cambiado
- **Acerca de Luz Isla**: la tarjeta *Historial de novedades* muestra la etiqueta de origen (*GitHub • En vivo* o *Incluido en la app*), fecha de última sincronización y botón de recarga manual sin necesidad de recompilar la aplicación para actualizar las notas.

---

## [2026.11.27.12] - 2026-11-29 (`Build 26112712`)

### Resumen breve
- Avisos de actualización, descarga directa del instalador, resumen diario de horas y rueda 3D.

### Agregado
- **Notificación y aviso en Inicio para nuevas versiones**: alerta local automática y tarjeta descartable en la pantalla principal al detectar una versión más reciente en GitHub Releases con acceso directo a *Actualizaciones y descargas*.
- **Descarga directa desde GitHub Releases**: opción configurable para descargar directamente el APK compatible (`arm64-v8a`, `armeabi-v7a` o `universal`) sin abrir el navegador, mostrando además la etiqueta de arquitectura detectada del dispositivo.
- **Resumen diario de horas**: tarjeta con la suma total de horas **Con servicio** y **Sin servicio** en *Detalle del día* (Calendario) y en la hoja de detalle de cada circuito.
- **Créditos e historial en Acerca de Luz Isla**: tarjeta de créditos del autor (`willljp93`) e **Historial de novedades** categorizado por *Nuevo*, *Mejorado*, *Arreglado* y *Eliminado*.

### Cambiado
- **Inicio**: fecha completa en la cabecera principal sin recortes ni puntos suspensivos y ajuste tipográfico en tarjetas compactas y detalladas.
- **Calendario y rueda 3D**:
  - `Continuous3DTickerTimeline` se adapta automáticamente a los modos **Claro** y **Oscuro**, y elimina el título redundante *"Línea de tiempo 3D dinámica"*.
  - Las tarjetas de **Rotativos** y **Fijos** muestran los circuitos representados en una línea dedicada mediante etiquetas destacadas de color pulsables.
- **Ajustes y formularios**: chips de estilo de widgets alineados en una sola fila horizontal, fuente más compacta en la entrada de URL HTTPS y estado de la aplicación unificado dentro de *Acerca de Luz Isla*.

### Corregido
- Corregido el recorte superior en la primera etiqueta de los formularios compactos al editar o crear circuitos.
- Evitados los saltos de línea en rangos horarios (`a.m.` / `p.m.`) dentro de *Detalle del día*.
- Corregida la extracción completa del historial de commits y notas en GitHub Actions (`fetch-depth: 0` en el job `release` excluyendo commits automáticos `[skip ci]`).

---

## [2026.11.26.1] - 2026-11-26 (`Build 26112601`)

### Resumen breve
- Menús desplegables Material 3, ajustes en cuadrícula 2×2 y conteos regresivos más legibles.

### Agregado
- Incremento automático de fecha y número de compilación diaria en GitHub Actions (`.github/workflows/android-ci.yml`) cuando se publican nuevos commits en `main`/`master` sin modificar manualmente `version.properties`, con extracción automática de notas desde `CHANGELOG.md` o historial de commits.
- Menús desplegables Material 3 (`ExposedDropdownMenuBox`) en Ajustes para elegir la antelación de avisos (`Sin antelación`, `5 min`, `10 min`, `15 min`, `30 min`, `1 hora`) y la frecuencia de sincronización HTTPS (`Al abrir la app`, `Cada 1h`, `Cada 24h`).
- Limpieza automática de activos obsoletos en Releases y envío directo de `overrideVersionName` / `overrideVersionCode` a Gradle para garantizar coincidencia total entre el APK, su nombre de archivo, la etiqueta y el texto de la ficha en GitHub.

### Cambiado
- **Sincronización única de versión**: `app/build.gradle.kts` ahora lee directamente `version.properties` como fuente de verdad (y acepta sobrescritura desde CI), manteniendo alineados `BuildConfig.VERSION_NAME`, `BuildConfig.VERSION_CODE`, `AppUpdateService` y los APK compilados.
- **Refactorización visual y ergonómica**: pestañas de **Ajustes** en cuadrícula simétrica `2×2` sin scroll horizontal, filas envolventes (`FlowRow`) para chips de selección sin recortes en bordes, formato compacto de fecha en Inicio (`Jue, 26 nov`) y nombre de pestaña **Edición** más limpio en **Circuitos**.
- **Jerarquía tipográfica y legibilidad**: tipografía monoespaciada reservada estrictamente para conteos regresivos en vivo (`HH:MM:SS`) y tipografía sans-serif limpia en etiquetas y textos; mayor contraste en bordes nocturnos de la línea de tiempo 24 h.

### Corregido
- Corregido el desfase de compilaciones en GitHub Actions donde nuevos commits reutilizaban el mismo tag, título, ficha de texto y nombres de APK de la versión anterior junto con archivos residuales.
- Eliminada la franja vacía inferior residual al colapsar la barra de navegación en modo *Píldora plegable*, así como el recorte de estado y textos en filas de *Comprobación unificada*.

---

## [2026.11.25.2] - 2026-11-25 (`Build 26112502`)

### Resumen breve
- Nueva ruta comunitaria de horarios, marcas cada hora en la barra de 24 h y conteos Quedan/Faltan.

### Agregado
- Carpeta dedicada `ConfCircuitos/` en el repositorio para alojar la configuración JSON comunitaria (`ConfCircuitos/luz_isla_config.json`).
- Documentación completa para GitHub en `README.md`, `docs/GUIA_DE_USO.md`, `docs/FUNCIONES_Y_ARQUITECTURA.md` y este `CHANGELOG.md` con sección preparada para futuros lanzamientos.
- En la barra de 24 horas: marcas verticales (ticks) cada **1 hora** en el borde inferior (mayores cada 4 h y menores cada 1 h) y diferenciación visual de tono al cruzar la medianoche (`12am` / `00h`) para distinguir dos días consecutivos.
- Soporte en `.github/workflows/android-ci.yml` para definir un `applicationId` personalizado en CI mediante la variable `CUSTOM_APP_ID` (ej. `com.threeare.luzisla`) y mostrarlo en las notas de Release.

### Cambiado
- **Actualización de ruta JSON por defecto**: `HttpsSyncManager` ahora apunta a `https://raw.githubusercontent.com/willljp93/Luz-Isla/main/ConfCircuitos/luz_isla_config.json`, codifica espacios automáticamente en URLs copiadas y migra de forma transparente las rutas heredadas anteriores.
- **Nombres de APK limpios en GitHub Releases**: los instaladores pasan a llamarse `LuzIsla-v<versión>-<arquitectura>.apk` (sin sufijos `-b<build>` ni `-debug`/`-release`).
- **Ajustes y línea de tiempo**: cuando *Centrar línea de tiempo en la hora actual* está activo, las etiquetas muestran únicamente horas exactas en punto (`2pm`, `6pm` o `14h`, `18h`) manteniendo el cursor blanco en el minuto real.
- **Contadores de estado**: las tarjetas y widgets muestran **`Quedan`** mientras el circuito tiene servicio y **`Faltan`** cuando está sin servicio.
- **Unificación de textos**: se ajustó la terminología general de la interfaz hacia *horarios y reglas programadas* y *horario por fecha*.

### Corregido
- Eliminada la opción duplicada *Centrar línea de tiempo en la hora actual* dentro de *Zona horaria y formato de hora* (conservándola únicamente en *Línea de tiempo / Apariencia*).
- Corregida la maquetación en *Actualizaciones y descargas* y *Comprobación unificada* para evitar textos partidos letra por letra o recortados, y limpieza automática de sintaxis Markdown cruda (`**`, `` ` ``, encabezados) en las notas de Release.

### Eliminado
- Retirado el canal *Google Play Store (Próximamente)* de la sección de canales de descarga para centrar la distribución en **GitHub Releases**.

---

## [2026.11.25.1] - 2026-11-25 (`Build 26112501`)

### Resumen breve
- Sincronización entre calendario y rueda 3D, barra fija en Circuitos y detalle en relaciones.

### Agregado
- Sincronización bidireccional entre el selector de fechas y la rueda cilíndrica 3D continua al deslizar días pasados o futuros.
- Barra superior de selector de fechas fija en la pantalla de **Circuitos** al hacer scroll.
- Explicación detallada dentro del editor de **Relaciones** para cada tipo de relación (*Mismo horario*, *Horario inverso*, *Dependiente*, *Personalizada*, *Informativa*) y su prioridad frente a grupos o reglas fijas.
- Íconos sencillos en todos los chips de filtro que no tenían ícono y centrado horizontal uniforme cuando caben en el ancho de pantalla.

### Cambiado
- Renombrado el botón **"Ver 3D"** a **"Detalles"** en los circuitos.
- Renombrado el chip **"Todos los grupos"** a **"Todos"** en *Edición de circuitos*.

### Corregido
- Eliminada la franja negra superior residual que aparecía en **Circuitos** y **Ajustes**.
- Ajustado el control en **Ajustes** para alternar *Centrar línea de tiempo en la hora actual*.

---

## [2026.11.24.1] - 2026-11-24 (`Build 26112401`)

### Resumen breve
- Ciclo solar real de Nueva Gerona, excepciones por rango de fechas, filtros y modo ±12 h.

### Agregado
- Archivo de configuración comunitaria inicial `luz_isla_config_2026.11.24.1.json` con los 19 circuitos, 4 grupos, ciclo rotativo y reglas fijas configurado como URL predeterminada de GitHub.
- Filtros completos con íconos en **Calendario** (*Favoritos*, *Con servicio*, *Sin servicio*, *Sin info* y *Fijos*), además de chip *Fijos* en Circuitos.
- Soporte para **Excepciones manuales con rango de fechas (Desde / Hasta)** guardadas como un único registro (migración de esquema Room v2 → v3).
- Degradado de cielo día/noche en cabeceras y tarjetas de circuitos sincronizado con horarios solares reales de `sunrisesunset.io`.
- Opción **Centrar línea de tiempo en la hora actual** (ventana móvil de 12 h antes y 12 h después en *Hoy*).
- Indicadores `am` / `pm` en las etiquetas de la línea de tiempo de 24 horas.

### Cambiado
- Píldora plegable de la barra inferior rediseñada con mayor transparencia y suavidad visual, especialmente al estar oculta.
- Ocultación automática de chips de filtro en Inicio cuando no existen circuitos que coincidan con ese criterio.

### Corregido
- Corregida la evaluación y aplicación de **Relaciones sincronizadas** en `ScheduleEngine` para que tengan precedencia sobre el grupo rotativo o regla fija del circuito dependiente.

---

## [2026.11.23.1] - 2026-11-23 (`Build 26112301`)

### Resumen breve
- Versionado diario unificado y detección de nuevas versiones disponibles en GitHub.

### Agregado
- Sistema de versionado diario unificado `YYYY.MM.DD.N` (`version.properties`) sincronizado entre compilaciones, exportaciones JSON y Releases.
- Comprobación unificada al abrir la app (sincronización JSON HTTPS, ciclo solar `sunrisesunset.io` y búsqueda de nuevas versiones en GitHub Releases).
- Servicio `AppUpdateService` para detectar nuevas versiones en GitHub Releases y seleccionar automáticamente el APK adecuado según las ABIs del dispositivo.

---

## [1.0.0] - Lanzamiento inicial

### Resumen breve
- Catálogo inicial de circuitos, grupos rotativos, horarios fijos, excepciones, alertas y widgets.

### Agregado
- Base de datos local Room con los **19 circuitos** iniciales de la Isla de la Juventud, grupos rotativos `4h / 12h`, horarios fijos, excepciones y relaciones.
- Motor de cálculo determinista `ScheduleEngine` 100 % offline con intervalos `[inicio, fin)` y soporte de zona horaria `America/Havana` o del sistema.
- Pantallas **Inicio**, **Calendario**, **Circuitos**, **Ajustes** y asistente de bienvenida (**Onboarding**).
- Exportación/importación en **JSON** (con suma SHA-256) y códigos alfanuméricos compactos **`LUZ1-`** (Deflate + Base32 Crockford) con respaldo local previo y preservación de datos personales.
- Notificaciones locales anticipadas (5, 10, 15, 30 min), widgets configurables de escritorio e ícono dinámico del lanzador vinculado a *Mi vivienda*.
