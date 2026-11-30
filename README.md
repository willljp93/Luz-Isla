# Luz Isla

![Luz Isla](app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png)

**Horarios eléctricos de la Isla de la Juventud, Cuba.**

Luz Isla es una aplicación Android *offline-first* para consultar, organizar y administrar horarios eléctricos programados por circuito. Reúne en un solo lugar los estados previstos, calendarios, ciclos rotativos, reglas fijas, excepciones y herramientas para compartir o sincronizar configuraciones.

<p align="left">
  <a href="https://github.com/willljp93/Luz-Isla/releases/latest">
    <strong>⬇ Descargar la última versión</strong>
  </a>
</p>

<p align="left">
  <a href="https://github.com/willljp93/Luz-Isla/actions/workflows/android-ci.yml">
    <img src="https://github.com/willljp93/Luz-Isla/actions/workflows/android-ci.yml/badge.svg?branch=main" alt="Android CI">
  </a>
  <a href="https://github.com/willljp93/Luz-Isla/releases">
    <img src="https://img.shields.io/github/downloads/willljp93/Luz-Isla/total?label=descargas" alt="Descargas">
  </a>
  <a href="https://github.com/willljp93/Luz-Isla/releases/latest">
    <img src="https://img.shields.io/github/v/release/willljp93/Luz-Isla?display_name=tag&label=versión" alt="Última versión">
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0 o superior">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin y Jetpack Compose">
  <img src="https://img.shields.io/badge/Material%20Design-3-6750A4" alt="Material Design 3">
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
- Explorar líneas de tiempo y segmentos de servicio durante el día.
- Navegar entre fechas y consultar la programación de cada circuito.
- Visualizar grupos y ciclos de rotación.

### Administrar la programación
- Crear y editar circuitos, nombres, comentarios y favoritos.
- Definir **grupos rotativos** y ciclos con duración de servicio, duración sin servicio, referencia temporal y desfases.
- Configurar **horarios fijos** por días de la semana y rangos de vigencia.
- Añadir **excepciones manuales** para fechas concretas o períodos.
- Establecer relaciones entre circuitos, como mismo horario, horario inverso o dependiente.

### Sincronizar, importar y compartir
- Descargar configuraciones JSON mediante HTTPS.
- Importar y exportar archivos JSON.
- Compartir configuraciones mediante códigos compactos **LUZ1**.
- Crear respaldos locales antes de aplicar importaciones o sincronizaciones.
- Conservar datos personales como favoritos, Mi vivienda, nombres y comentarios al fusionar configuraciones compatibles.

### Recibir avisos y consultar widgets
- Configurar notificaciones locales relacionadas con los cambios de servicio programados.
- Elegir la anticipación de los avisos y si se aplican a todos los circuitos o solo a favoritos.
- Añadir widgets para consultar un circuito favorito o uno elegido por el usuario.
- Utilizar el icono dinámico del lanzador asociado al estado programado de Mi vivienda.

### Personalizar la experiencia
- Interfaz basada en **Material Design 3**.
- Tema claro, oscuro o del sistema.
- Colores dinámicos en dispositivos compatibles.
- Preferencias de zona horaria y formato de 12 o 24 horas.
- Pantallas adaptables a diferentes tamaños y resoluciones.

---

## Descargar e instalar

<a href="https://github.com/willljp93/Luz-Isla/releases/latest">
  <img src="https://img.shields.io/badge/Descargar_última_versión-2ea44f?style=for-the-badge&logo=android&logoColor=white" alt="Descargar última versión">
</a>

Todas las compilaciones publicadas están en **[GitHub Releases](https://github.com/willljp93/Luz-Isla/releases)**.

En cada versión encontrarás, cuando estén disponibles, estas variantes:

| Archivo | Dispositivo recomendado |
|---|---|
| `arm64-v8a.apk` | Teléfonos Android modernos de 64 bits. |
| `armeabi-v7a.apk` | Dispositivos ARM de 32 bits. |
| `universal.apk` | Instalador universal para las arquitecturas compatibles. |
| `sha256.txt` | Checksums para verificar la integridad de los APK. |

**Recomendación:** descarga `arm64-v8a` si tu teléfono es de 64 bits. Si no conoces la arquitectura, utiliza el APK universal.

También puedes consultar nuevas versiones desde **Ajustes → Actualizaciones y descargas** dentro de la aplicación.

## Compatibilidad

- **Android mínimo:** Android 7.0 (API 24).
- **Arquitecturas publicadas:** ARM de 32 bits (`armeabi-v7a`) y ARM de 64 bits (`arm64-v8a`), además del APK universal.
- La consulta de la programación guardada y los cálculos locales no requieren conexión permanente.
- La conexión se utiliza para tareas opcionales como descargar configuraciones, consultar información solar y comprobar nuevas versiones.

## Documentación

| Documento | Descripción |
|---|---|
| [Guía de uso](docs/GUIA_DE_USO.md) | Recorrido por Inicio, Calendario, Circuitos, Ajustes, notificaciones y widgets. |
| [Funciones y arquitectura](docs/FUNCIONES_Y_ARQUITECTURA.md) | Motor de horarios, prioridades de reglas, formatos de intercambio, sincronización y CI/CD. |
| [Changelog](CHANGELOG.md) | Historial de cambios del proyecto. |
| [Configuración comunitaria](ConfCircuitos/luz_isla_config.json) | JSON de configuración utilizado como fuente predeterminada de sincronización. |
| [Todas las versiones](https://github.com/willljp93/Luz-Isla/releases) | APK, checksums y notas de cada publicación. |

## Tecnologías

- **Kotlin** y **Jetpack Compose**.
- **Material Design 3**.
- Arquitectura **MVVM** y flujos reactivos con Coroutines / StateFlow.
- **Room** para persistencia local.
- **DataStore** para preferencias.
- **WorkManager** y alarmas para tareas y notificaciones programadas.
- **Gradle** y **GitHub Actions** para pruebas, compilaciones y publicaciones.

## Compilar desde el código fuente

### Requisitos
- JDK 21.
- Android SDK con las plataformas y herramientas requeridas por el proyecto.
- Gradle Wrapper incluido en el repositorio.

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

Generar APK separados por arquitectura (si se desea utilizar la configuración de ABI splits):

```bash
./gradlew :app:assembleRelease -PenableAbiSplits=true
```

El workflow de GitHub Actions automatiza las pruebas, la compilación, la comprobación de los metadatos internos de los APK y la publicación de Releases.

## Reportar problemas o sugerir mejoras

¿Encontraste un error, una diferencia en un horario o tienes una idea para mejorar Luz Isla?

- [Reportar un problema](https://github.com/willljp93/Luz-Isla/issues/new)
- [Consultar problemas existentes](https://github.com/willljp93/Luz-Isla/issues)
- [Proponer cambios mediante Pull Request](https://github.com/willljp93/Luz-Isla/pulls)

Al reportar una diferencia de programación, incluye el circuito, la fecha y la regla o configuración utilizada. No incluyas información personal sensible.

---

<p align="center">
  <b>Luz Isla</b><br>
  Una forma más clara de consultar los horarios eléctricos programados de la Isla de la Juventud.
</p>
