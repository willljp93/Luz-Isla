# Luz Isla

![Luz Isla](app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png)

**Horarios eléctricos de la Isla de la Juventud, Cuba.**

Luz Isla es una aplicación Android *offline-first* para consultar, organizar y administrar horarios eléctricos programados por circuito. Reúne en un solo lugar los estados previstos, calendarios, ciclos rotativos, reglas fijas, excepciones y herramientas para compartir o sincronizar configuraciones.

<p align="left">
  <a href="https://github.com/willljp93/Luz-Isla/releases/latest">
    <strong>⬇ Descargar última versión (GitHub)</strong>
  </a>
  &nbsp;•&nbsp;
  <a href="https://www.apklis.cu/application/com.threeare.luzisla">
    <strong>📱 Descargar en Apklis</strong>
  </a>
</p>

<p align="left">
  <a href="https://github.com/willljp93/Luz-Isla/actions/workflows/android-ci.yml">
    <img src="https://github.com/willljp93/Luz-Isla/actions/workflows/android-ci.yml/badge.svg?branch=main" alt="Android CI">
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0 o superior">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin y Jetpack Compose">
  <img src="https://img.shields.io/badge/Material%20Design-3%20Expressive-6750A4" alt="Material Design 3 Expressive">
</p>

> **Proyecto independiente y no oficial.** Luz Isla no pertenece a la Empresa Eléctrica, no está afiliada a ella y no mide el estado físico de la red en tiempo real. Los estados y las cuentas regresivas se calculan a partir de horarios y reglas programadas disponibles en la aplicación. Su exactitud depende de que esa información esté actualizada.

---

## ¿Qué puedes hacer con Luz Isla?

### Consultar el estado de los circuitos
- Ver de un vistazo los circuitos con servicio programado, sin servicio o sin información.
- Consultar la hora actual, fecha, zona horaria y cuenta regresiva hasta el próximo cambio previsto.
- Marcar circuitos como favoritos y configurar **Mi vivienda** para destacarla.
- Buscar por código, nombre personalizado o comentario.

### Explorar horarios y calendarios
- Consultar la programación en las vistas **Diario**, **Semanal**, **Detallado**, **Rotativos** y **Fijos**.
- Ver semanas naturales completas en **Semanal** con número anual de semana e inicio configurable (**Automático según Android**, **Domingo** o **Lunes ISO 8601**).
- Ver el **indicador del ciclo vigente** en la barra superior de fechas (destacando el día o semana de activación de un nuevo ciclo) y consultar en **Rotativos** únicamente los grupos del ciclo activo en esa fecha.
- Explorar líneas de tiempo y segmentos de servicio durante el día completo (`00:00` – `24:00`).
- Navegar entre fechas desde la activación del primer ciclo (incluyendo rueda cilíndrica 3D acotada y botón **Hoy**) y consultar grupos y ciclos de rotación.

### Administrar la programación
- Crear y editar circuitos, nombres, comentarios y favoritos, con ordenamiento predeterminado por **Código oficial (`A–Z`)**, además de **Orden manual**, **Nombre** o **Modalidad**.
- Filtrar en **Edición** por **Fijos**, **Rotativos**, **Personalizados** (circuitos origen en relaciones o excepciones) y **Favoritos** en una barra deslizable que oculta los filtros vacíos.
- Tarjetas de **Edición** y **Programación** con texto completo sin recortes, estrella visible a la izquierda y botón de **tuerquita** a la derecha que despliega con animación una fila inferior de acciones con etiqueta (*Eliminar*, *Editar*, *Ocultar/Ver*, *Subir*, *Bajar* y *Circuitos del grupo* en Grupos).
- Definir **grupos rotativos por ciclo** (reutilizando circuitos en ciclos distintos sin duplicarlos dentro de un mismo ciclo) y ciclos con duración de servicio/afectación, estado activo y desfase Automático o Personalizado (minutos entre grupos y ajuste exacto por grupo, para esquemas escalonados como el 6×6 del 28/12/2026), **duplicación de ciclos y grupos**, borrado opcional de grupos exclusivos con respaldo previo e interruptor persistente **Solo vigentes**.
- Configurar **horarios fijos** por días de la semana y rangos de vigencia.
- Añadir **excepciones manuales** para fechas concretas o períodos.
- Establecer relaciones entre circuitos, como mismo horario, horario inverso o dependiente.

### Sincronizar, importar y compartir
- **Base inicial embebida lista sin internet:** la configuración comunitaria actual (`ConfCircuitos/luz_isla_config.json`) se incluye automáticamente en el APK al compilar, de modo que la app funciona desde el primer arranque sin requerir descarga ni sobrescribir nunca datos de usuarios existentes ni disparar avisos falsos en instalaciones limpias.
- Control independiente de fuentes externas: **Configuración JSON comunitaria** por HTTPS (mostrada como **Dirección predeterminada** con opción de personalizar y restaurar en un toque), **horarios solares de Nueva Gerona** y **actualizaciones en GitHub Releases**, con comprobación automática al abrir la app cuando están activadas, intervalos configurables en segundo plano, protección contra versiones remotas más antiguas y reintento al recuperar la conexión.
- Revisión previa unificada (**Resumen de sincronización**) tanto al importar archivos JSON como al sincronizar manualmente por URL, con opción dedicada para conservar o **reemplazar nombres y descripciones personalizadas** sin afectar favoritos ni *Mi vivienda*.
- **Banner único de estado en Inicio** con prioridad (`Error > Éxito > Info`), autocierre configurable (`10 s` por defecto), **resumen de cambios de circuitos** consultable desde el banner, Ajustes o la notificación (resaltando *Mi vivienda* y favoritos) y descarte por versión en avisos de nueva app.
- Importar y exportar archivos JSON con suma de verificación SHA-256.
- Compartir configuraciones mediante códigos compactos **LUZ1**.
- Crear respaldos locales antes de aplicar importaciones o sincronizaciones y conservar datos personales al fusionar configuraciones compatibles.

### Recibir avisos y consultar widgets
- Configurar notificaciones locales relacionadas con los cambios de servicio programados y elegir si recibir avisos de nuevas versiones de la app.
- Elegir la anticipación de los avisos y si se aplican a todos los circuitos o solo a favoritos.
- Añadir widgets adaptativos para consultar un circuito favorito, elegir cualquier circuito o ver **todos los favoritos en un solo widget compacto**, con ajuste automático al tamaño y sin recortes.
- Utilizar el icono dinámico del lanzador asociado al estado programado de Mi vivienda, con aplicación segura al pasar a segundo plano.

### Personalizar la experiencia
- Interfaz basada en **Material Design 3 Expressive** con movimiento físico por resortes, escala táctil al pulsar, tipografía modular (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`), tema claro, oscuro o del sistema y colores dinámicos en Android 12+.
- **Barra inferior flotante y Píldora plegable**: desliza sobre la barra inferior para cambiar de sección principal y dentro de **Circuitos** para alternar entre **Edición** y **Programación**. En modo **Píldora plegable**, la flecha de ocultar va integrada como una pestaña en el borde superior de la píldora sin restar espacio vertical, con zona táctil cómoda y tooltip al mantener pulsado.
- **Tooltips de pulsación larga y snackbars unificados**: etiquetas de ayuda verde suave con borde sutil del tema al mantener pulsado un botón de icono y avisos emergentes con el mismo estilo Material 3 en claro y oscuro.
- **Modo Lite (rendimiento)** para dispositivos modestos: sin rebotes ni estiramientos (*overscroll*), fondos y superficies sólidos sin gradientes decorativos ni transparencias, elevaciones en cero, rueda 3D y barra de 24 h más ligeras, desplazamiento horizontal del paginador de Circuitos desactivado y menos actualizaciones periódicas (reloj alineado al minuto en Inicio y cada `30 s` en Ajustes y selector de zona horaria).
- Diálogos, hojas de detalles, selectores de fecha/hora/zona horaria, menús desplegables y snackbars unificados bajo componentes M3 Expressive.
- Preferencias de zona horaria, formato **24 horas** predeterminado (con opción de cambiar a **12 horas**), inicio de semana del calendario, ventana centrada **±12 h** en Hoy y paso configurable de etiquetas horarias (**2 h**, **3 h** o **4 h**) en la línea de tiempo.
- Pantallas adaptables a diferentes tamaños y resoluciones (`NavigationBar` flotante / `NavigationRail`).

---

## Descargar e instalar

<p align="left">
  <a href="https://github.com/willljp93/Luz-Isla/releases/latest">
    <img src="https://img.shields.io/badge/Descargar_en_GitHub-2ea44f?style=for-the-badge&logo=android&logoColor=white" alt="Descargar última versión en GitHub">
  </a>
  <a href="https://www.apklis.cu/application/com.threeare.luzisla">
    <img src="https://img.shields.io/badge/Descargar_en_Apklis-0077CC?style=for-the-badge&logo=googleplay&logoColor=white" alt="Descargar en Apklis">
  </a>
</p>

Todas las compilaciones oficiales se publican en **[GitHub Releases](https://github.com/willljp93/Luz-Isla/releases)** y en **[Apklis (`com.threeare.luzisla`)](https://www.apklis.cu/application/com.threeare.luzisla)**.

En cada versión de GitHub Releases encontrarás, cuando estén disponibles, estas variantes:

| Archivo | Dispositivo recomendado |
|---|---|
| `LuzIsla-v<versión>-arm64-v8a.apk` | Teléfonos Android modernos de 64 bits. |
| `LuzIsla-v<versión>-armeabi-v7a.apk` | Dispositivos ARM de 32 bits. |
| `LuzIsla-v<versión>-universal.apk` | Instalador universal para las arquitecturas compatibles. |
| `LuzIsla-v<versión>-sha256.txt` | Checksums para verificar la integridad de los APK. |

**Recomendación:** descarga `arm64-v8a` si tu teléfono es de 64 bits (o instala directamente desde **[Apklis](https://www.apklis.cu/application/com.threeare.luzisla)** en Cuba). Si no conoces la arquitectura, utiliza el APK universal. Los instaladores oficiales usan el paquete `com.threeare.luzisla` y su firma puede verificarse con `sha256sum` y `apksigner` según se detalla en [Seguridad](SECURITY.md).

También puedes consultar nuevas versiones desde **Ajustes → Actualizaciones y descargas** dentro de la aplicación (con descarga directa opcional del APK compatible) o seguir los canales oficiales de difusión y descargas:

- **Apklis:** [Luz Isla en Apklis](https://www.apklis.cu/application/com.threeare.luzisla) (`com.threeare.luzisla`)
- **GitHub Releases:** [Últimas versiones oficiales](https://github.com/willljp93/Luz-Isla/releases)
- **Telegram:** [Canal oficial de Luz Isla](https://t.me/Luz_Isla) (`https://t.me/Luz_Isla`)
- **WhatsApp:** [Canal oficial de Luz Isla](https://whatsapp.com/channel/0029VbDi6cMIyPtYsb8FeR3a)

## Compatibilidad

- **Android mínimo:** Android 7.0 (API 24).
- **Arquitecturas publicadas:** ARM de 32 bits (`armeabi-v7a`) y ARM de 64 bits (`arm64-v8a`), además del APK universal.
- La consulta de la programación guardada y los cálculos locales no requieren conexión permanente.
- La conexión se utiliza para tareas opcionales e independientes: descargar configuraciones JSON, consultar horarios solares diarios, leer el historial resumido desde `CHANGELOG_LITE.md` y comprobar nuevas versiones.

## Documentación

| Documento | Descripción |
|---|---|
| [Guía de uso](docs/GUIA_DE_USO.md) | Recorrido por Inicio, Calendario, Circuitos, Ajustes, notificaciones y widgets. |
| [Funciones y arquitectura](docs/FUNCIONES_Y_ARQUITECTURA.md) | Motor de horarios, prioridades de reglas, Room v7, formatos de intercambio, versionado y CI/CD. |
| [Privacidad](PRIVACY.md) | Datos locales, conexiones HTTPS opcionales y permisos declarados. |
| [Seguridad](SECURITY.md) | Reporte de vulnerabilidades y verificación criptográfica de APK oficiales. |
| [Changelog](CHANGELOG.md) | Historial completo de cambios del proyecto. |
| [Changelog Lite](CHANGELOG_LITE.md) | Historial resumido por secciones (*Agregado*, *Cambiado*, *Corregido*, *Eliminado*, máx. 4 puntos breves c/u) sincronizado automáticamente para la app. |
| [Automatización de Releases](docs/RELEASE_AUTOMATION.md) | Validación ligera de `version.properties`, idempotencia de PR, auto-merge y configuración de GitHub App. |
| [Configuración comunitaria](ConfCircuitos/luz_isla_config.json) | JSON de configuración utilizado como fuente predeterminada de sincronización. |
| [Todas las versiones](https://github.com/willljp93/Luz-Isla/releases) | APK, checksums y notas de cada publicación. |

## Tecnologías

- **Kotlin** y **Jetpack Compose** (`Compose BOM 2026.06.01`).
- **Material Design 3 Expressive** (`graphics-shapes`, animaciones por resortes y fuentes locales integradas).
- Arquitectura **MVVM** y flujos reactivos con Coroutines `1.11.0` / StateFlow.
- **Room** `2.8.5` (esquema v7) para persistencia local y semilla embebida validada por SHA-256.
- **DataStore Preferences** `1.3.0` para preferencias.
- **WorkManager** `2.12.0` y alarmas para tareas y notificaciones programadas.
- **R8** (`isMinifyEnabled = true`, `isShrinkResources = true`) en compilaciones `release` oficiales.
- **Gradle** y **GitHub Actions** para pruebas, compilaciones y publicaciones.

## Compilar desde el código fuente

### Requisitos
- JDK 21.
- Android SDK con las plataformas y herramientas requeridas por el proyecto.
- Gradle Wrapper incluido en el repositorio (`Gradle 9.9.3`).

### Versionado y Package ID
La fuente única de verdad es [`version.properties`](version.properties) con formato `YYYY.MM.DD.N` y `versionCode` compacto `YYMMDDNN`. `app/build.gradle.kts` valida calendario y rango `1..99` directamente desde `version.properties`, incrusta automáticamente `ConfCircuitos/luz_isla_config.json` en `assets` en cada compilación, usa `com.aistudio.luzisla.ijvapp` como `applicationId` predeterminado de desarrollo local y acepta `-PoverrideVersionName`, `-PoverrideVersionCode` y `-PoverrideApplicationId` (`com.threeare.luzisla` en Releases oficiales).

### Comandos

Ejecutar las pruebas unitarias y Robolectric:

```bash
./gradlew :app:testDebugUnitTest
```

Compilar APK de depuración:

```bash
./gradlew :app:assembleDebug
```

Compilar APK Release:

```bash
./gradlew :app:assembleRelease
```

Generar APK separados por arquitectura (por ejemplo con ID de paquete oficial):

```bash
./gradlew :app:assembleRelease -PenableAbiSplits=true -PoverrideApplicationId=com.threeare.luzisla
```

El repositorio incluye dos workflows en GitHub Actions: **Android CI** (`.github/workflows/android-ci.yml`), automático en cada `push` fuera de `ConfCircuitos/**` y `version.properties` y en cada `pull_request` (con compilación completa para cambios de código), y **Release Oficial** (`.github/workflows/release.yml`), manual mediante *Run workflow* (o etiquetas `v*`) que **antes de compilar** promueve `[Unreleased]` en `CHANGELOG.md`, regenera `CHANGELOG_LITE.md`, sincroniza el catálogo incluido en la app y su test, avanza `version.properties` y commitea todo directamente en `main` (`[skip ci]`, sin *force-push* y sin PRs post-release); después compila los APK Release firmados (ya con la versión nueva en su catálogo), verifica su firma y metadatos y publica la release en GitHub. Ver [Automatización de Releases](docs/RELEASE_AUTOMATION.md).

## Reportar problemas o sugerir mejoras

¿Encontraste un error, una diferencia en un horario o tienes una idea para mejorar Luz Isla?

- [Reportar un problema](https://github.com/willljp93/Luz-Isla/issues/new)
- [Consultar problemas existentes](https://github.com/willljp93/Luz-Isla/issues)
- [Proponer cambios mediante Pull Request](https://github.com/willljp93/Luz-Isla/pulls)

Al reportar una diferencia de programación, incluye el circuito, la fecha y la regla o configuración utilizada. No incluyas información personal sensible.

## Créditos

Desarrollado y mantenido por **William JP** (`willljp93`).

---

<p align="center">
  <b>Luz Isla</b><br>
  Una forma más clara de consultar los horarios eléctricos programados de la Isla de la Juventud.
</p>
