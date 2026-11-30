package com.example.domain.version

enum class ChangelogCategory(val label: String) {
    NUEVO("Nuevo"),
    MEJORADO("Mejorado"),
    ARREGLADO("Arreglado"),
    ELIMINADO("Eliminado")
}

data class ChangelogCategoryItems(
    val category: ChangelogCategory,
    val items: List<String>
)

data class AppReleaseSummary(
    val version: String,
    val dateLabel: String,
    val highlight: String,
    val categories: List<ChangelogCategoryItems>
)

object AppCreditsInfo {
    const val AUTHOR_HANDLE = "willljp93"
    const val PROJECT_NAME = "Luz Isla – Horarios Eléctricos"
    const val GITHUB_URL = "https://github.com/willljp93/Luz-Isla"
    const val TARGET_REGION = "Isla de la Juventud, Cuba"
    const val TECH_SUMMARY = "Kotlin • Jetpack Compose Material 3 • Room • DataStore • Offline-first"
}

object AppChangelogCatalog {

    fun releaseHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseSummary> = listOf(
        AppReleaseSummary(
            version = "v$currentAppVersion",
            dateLabel = "Actual",
            highlight = "Rediseño integral Material 3, notificaciones de actualización y detalle diario",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Aviso y notificación local automática al detectar una nueva versión en GitHub Releases con acceso directo a Actualizaciones.",
                        "Descarga directa del APK compatible desde la app (arm64-v8a / armeabi-v7a / universal) con etiqueta de arquitectura detectada.",
                        "Resumen diario de horas totales Con servicio y Sin servicio en Detalle del día y en la hoja de circuito.",
                        "Sección de créditos del autor e historial resumido de versiones en Acerca de Luz Isla."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Cabecera de Inicio ajustada para mostrar la fecha completa sin recortes y tarjetas compactas/grandes con mejor legibilidad.",
                        "Tarjetas de Rotativos y Fijos en Calendario con los circuitos destacados en nueva línea mediante etiquetas de color.",
                        "Rueda 3D continua adaptable automáticamente a modo Claro y Oscuro sin título redundante.",
                        "Chips de estilo de widgets en una sola línea, URL de sincronización más compacta y formularios de edición optimizados."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Corregido el recorte superior en la primera etiqueta de los diálogos compactos al editar circuitos.",
                        "Evitado el salto de línea en los rangos horarios (a.m./p.m.) dentro de Detalle del día.",
                        "Unificado Estado de la app y Comprobación unificada en Acerca de sin versiones repetidas.",
                        "Corregida la extracción completa del historial de commits al publicar notas de Release en GitHub Actions."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.11.26.1",
            dateLabel = "26/11/2026",
            highlight = "Versionado único y menús Material 3",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Menús desplegables Material 3 para antelación de avisos y frecuencia de sincronización HTTPS.",
                        "Incremento automático de compilación diaria y limpieza de archivos obsoletos en CI."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Cuadrícula 2×2 en Ajustes y fuente monoespaciada reservada para conteos regresivos en vivo."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Eliminada la franja residual inferior en modo píldora plegable y recortes en comprobación unificada."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.11.25.2",
            dateLabel = "25/11/2026",
            highlight = "Ruta ConfCircuitos, ticks horarios y limpieza de Releases",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Carpeta comunitaria ConfCircuitos/ y marcas cada 1 hora con contraste de medianoche en la línea 24h."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Contadores claros con Quedan / Faltan y nombres limpios de APK por arquitectura."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ELIMINADO,
                    items = listOf(
                        "Retirado el marcador de Google Play Store próximo para centrar descargas en GitHub Releases."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.11.24.1",
            dateLabel = "24/11/2026",
            highlight = "Ciclo solar real, excepciones por rango y ventana ±12h",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Excepciones por rango de fechas (Desde / Hasta), degradado solar con sunrisesunset.io y modo centrado ±12h."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Precedencia corregida de relaciones sincronizadas sobre grupos rotativos y reglas fijas."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v1.0.0",
            dateLabel = "Inicial",
            highlight = "Motor offline determinista y gestión completa de circuitos",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Catálogo inicial de circuitos, grupos rotativos, horarios fijos, excepciones, relaciones, widgets y códigos LUZ1-."
                    )
                )
            )
        )
    )
}
