package com.example.domain.version

import kotlinx.serialization.Serializable

@Serializable
enum class ChangelogCategory(val label: String) {
    NUEVO("Nuevo"),
    MEJORADO("Mejorado"),
    ARREGLADO("Arreglado"),
    ELIMINADO("Eliminado")
}

@Serializable
data class ChangelogCategoryItems(
    val category: ChangelogCategory,
    val items: List<String>
)

@Serializable
data class AppReleaseSummary(
    val version: String,
    val dateLabel: String,
    val highlight: String,
    val categories: List<ChangelogCategoryItems>
)

@Serializable
data class AppReleaseLiteSummary(
    val version: String,
    val dateLabel: String,
    val summary: String
)

object AppCreditsInfo {
    const val AUTHOR_HANDLE = "William JP"
    const val PROJECT_NAME = "Luz Isla – Horarios Eléctricos"
    const val GITHUB_URL = "https://github.com/willljp93/Luz-Isla"
    const val TARGET_REGION = "Isla de la Juventud, Cuba"
    const val TECH_SUMMARY = "Kotlin • Jetpack Compose Material 3 Expressive • Room • DataStore • Offline-first"
}

object AppChangelogCatalog {

    const val GITHUB_CHANGELOG_URL = "https://raw.githubusercontent.com/willljp93/Luz-Isla/main/CHANGELOG.md"
    const val GITHUB_CHANGELOG_LITE_URL = "https://raw.githubusercontent.com/willljp93/Luz-Isla/main/CHANGELOG_LITE.md"

    fun releaseHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseSummary> {
        return bundledReleaseHistory(currentAppVersion)
    }

    fun liteHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseLiteSummary> {
        return bundledLiteHistory(currentAppVersion)
    }

    fun parseChangelogLiteMarkdown(
        markdown: String,
        currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME
    ): List<AppReleaseLiteSummary> {
        if (markdown.isBlank()) return emptyList()

        val clean = markdown.replace(Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL), "")
        val sectionRegex = Regex("""(?m)^##\s+\[(.*?)\](?:[^\S\n]*-[^\S\n]*(.*?))?[^\S\n]*$""")
        val matches = sectionRegex.findAll(clean).toList()
        if (matches.isEmpty()) return emptyList()

        val results = mutableListOf<AppReleaseLiteSummary>()
        for (i in matches.indices) {
            val currentMatch = matches[i]
            val rawVersion = currentMatch.groupValues[1].trim()
            if (rawVersion.equals("Unreleased", ignoreCase = true) || rawVersion.isBlank()) {
                continue
            }

            val rawDate = currentMatch.groupValues.getOrNull(2).orEmpty()
                .replace(Regex("""\s*\(`?Build[^)]*`?\)\s*"""), "")
                .trim()
            val dateLabel = formatLiteDateLabel(rawDate)

            val startIndex = currentMatch.range.last + 1
            val endIndex = if (i + 1 < matches.size) matches[i + 1].range.first else clean.length
            val rawBlock = clean.substring(startIndex, endIndex)
                .lines()
                .map { it.trim() }
                .filter { line ->
                    line.isNotBlank() &&
                        line != "---" &&
                        line != "--" &&
                        !line.startsWith("#")
                }
                .joinToString(" ") { line ->
                    line.replaceFirst(Regex("""^[-*•]\s*"""), "")
                        .replace("**", "")
                        .replace(Regex("""\*([^*]+)\*"""), "$1")
                        .replace("`", "")
                        .trim()
                }
                .replace(Regex("""\s+"""), " ")
                .trim()

            if (rawBlock.isBlank()) continue

            val versionLabel = if (rawVersion.startsWith("v", ignoreCase = true)) rawVersion else "v$rawVersion"
            results.add(
                AppReleaseLiteSummary(
                    version = versionLabel,
                    dateLabel = dateLabel,
                    summary = rawBlock
                )
            )
        }
        return results
    }

    private fun formatLiteDateLabel(rawDate: String): String {
        val trimmed = rawDate.trim()
        if (trimmed.isBlank()) return "Lanzamiento"
        if (trimmed.equals("Lanzamiento inicial", ignoreCase = true) ||
            trimmed.equals("Inicial", ignoreCase = true)
        ) {
            return "Inicial"
        }
        val isoMatch = Regex("""^([0-9]{4})[-/.]([0-9]{1,2})[-/.]([0-9]{1,2})$""").find(trimmed)
        return if (isoMatch != null) {
            val year = isoMatch.groupValues[1]
            val month = isoMatch.groupValues[2].padStart(2, '0')
            val day = isoMatch.groupValues[3].padStart(2, '0')
            "$day/$month/$year"
        } else {
            trimmed
        }
    }

    fun parseChangelogMarkdown(
        markdown: String,
        currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME
    ): List<AppReleaseSummary> {
        if (markdown.isBlank()) return emptyList()

        // Strip HTML comments
        val clean = markdown.replace(Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL), "")
        val sectionRegex = Regex("""(?m)^##\s+\[(.*?)\][^\n]*\n""")
        val matches = sectionRegex.findAll(clean).toList()
        if (matches.isEmpty()) return emptyList()

        val results = mutableListOf<AppReleaseSummary>()

        for (i in matches.indices) {
            val currentMatch = matches[i]
            val headerLine = currentMatch.value.trim()
            val rawVersion = currentMatch.groupValues[1].trim()

            if (rawVersion.equals("Unreleased", ignoreCase = true) || rawVersion.isBlank()) {
                continue
            }

            val startIndex = currentMatch.range.last + 1
            val endIndex = if (i + 1 < matches.size) matches[i + 1].range.first else clean.length
            val block = clean.substring(startIndex, endIndex).trim()

            val dateMatch = Regex("""-\s*([0-9]{4}[-/.][0-9]{1,2}[-/.][0-9]{1,2})""").find(headerLine)
            val dateLabel = if (dateMatch != null) {
                val d = dateMatch.groupValues[1].trim()
                val parts = d.split("-", "/", ".")
                if (parts.size == 3 && parts[0].length == 4) {
                    "${parts[2]}/${parts[1]}/${parts[0]}"
                } else {
                    d
                }
            } else {
                "Lanzamiento"
            }

            val versionLabel = if (rawVersion.startsWith("v", ignoreCase = true)) rawVersion else "v$rawVersion"

            val categoryRegex = Regex("""(?m)^###\s+(.*?)$""")
            val catMatches = categoryRegex.findAll(block).toList()
            val categoryItemsList = mutableListOf<ChangelogCategoryItems>()

            for (cIdx in catMatches.indices) {
                val catMatch = catMatches[cIdx]
                val catName = catMatch.groupValues[1].trim().lowercase()
                val category = when {
                    "nuevo" in catName || "agregado" in catName || "añadido" in catName || "novedad" in catName ->
                        ChangelogCategory.NUEVO
                    "cambiado" in catName || "mejorado" in catName || "modificado" in catName || "actualizado" in catName ->
                        ChangelogCategory.MEJORADO
                    "corregido" in catName || "arreglado" in catName || "reparado" in catName || "fix" in catName ->
                        ChangelogCategory.ARREGLADO
                    "eliminado" in catName || "retirado" in catName || "deprecado" in catName || "borrado" in catName ->
                        ChangelogCategory.ELIMINADO
                    else -> ChangelogCategory.MEJORADO
                }

                val cStart = catMatch.range.last + 1
                val cEnd = if (cIdx + 1 < catMatches.size) catMatches[cIdx + 1].range.first else block.length
                val catText = block.substring(cStart, cEnd)

                val items = catText.lines()
                    .map { it.trim() }
                    .filter { it.startsWith("-") || it.startsWith("*") }
                    .map { line ->
                        line.replaceFirst(Regex("""^[-*]\s*"""), "")
                            .replace(Regex("""^\*\*([^*]+)\*\*:\s*"""), "$1: ")
                            .replace("**", "")
                            .replace(Regex("""\*([^*]+)\*"""), "$1")
                            .replace("`", "")
                            .trim()
                    }
                    .filter { it.isNotBlank() }

                if (items.isNotEmpty()) {
                    categoryItemsList.add(ChangelogCategoryItems(category, items))
                }
            }

            val firstItem = categoryItemsList.firstOrNull()?.items?.firstOrNull().orEmpty()
            val highlight = if (firstItem.isNotBlank()) {
                if (firstItem.contains(":")) firstItem.substringBefore(":").trim()
                else if (firstItem.length > 70) firstItem.take(67) + "..."
                else firstItem
            } else {
                "Actualización de funcionalidades y mejoras"
            }

            if (categoryItemsList.isNotEmpty()) {
                results.add(
                    AppReleaseSummary(
                        version = versionLabel,
                        dateLabel = dateLabel,
                        highlight = highlight,
                        categories = categoryItemsList
                    )
                )
            }
        }

        return results
    }

    @Suppress("UNUSED_PARAMETER")
    fun bundledReleaseHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseSummary> = listOf(
        AppReleaseSummary(
            version = "v2026.12.07.2",
            dateLabel = "07/12/2026",
            highlight = "Grupos por ciclo vigente en Rotativos e indicador de ciclo en fecha",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Indicador permanente del ciclo vigente en la barra superior de fecha, destacando con insignia los días y semanas de activación de un nuevo ciclo."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Eliminada la etiqueta redundante «Modo de vista» en Calendario y mejorados los mensajes de estado vacío en Rotativos."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Calendario / Rotativos filtra únicamente los grupos del ciclo activo vigente en la fecha seleccionada (solo el ciclo nuevo en el día de cambio)."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.12.07.1",
            dateLabel = "07/12/2026",
            highlight = "Semanas reales configurables, Modo Lite y canal oficial en Apklis",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Calendario semanal por semanas naturales configurables (Automático de Android, Domingo o Lunes ISO 8601) con numeración anual.",
                        "Modo Lite (rendimiento) en Ajustes > Apariencia e interfaz para desactivar animaciones, rebotes y desenfoques en dispositivos de bajos recursos.",
                        "Canal oficial de descargas en Apklis activo desde Ajustes > Actualizaciones y descargas."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Inicio de semana ubicado en Zona horaria y formato, cabecera de Ajustes limpia y vista Semanal más compacta y legible.",
                        "Etiquetas Con servicio y Sin servicio optimizadas en una sola línea con adaptación automática en fuentes grandes."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Botón Hoy sincronizado exactamente con la rueda 3D en Calendario Detallado.",
                        "Horarios diarios completos en Detallado sin alterarse por la vista centrada ±12 h."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.12.06.2",
            dateLabel = "06/12/2026",
            highlight = "Separación visual de la línea de tiempo y auditoría de textos UX",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Auditoría y mejora integral de textos UX Writing (Microcopy) en pantallas, menús y Ajustes."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Independencia de la vista centrada ±12 h frente a los totales diarios y cálculo de intervalos."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Estabilidad offline de pruebas Robolectric en GitHub Actions."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.12.06.1",
            dateLabel = "06/12/2026",
            highlight = "Rediseño integral a Material 3 Expressive, grupos por ciclo y sincronización por URL",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Rediseño integral a Material 3 Expressive con física de resortes, escala táctil, insignias Squircle, tipografía modular y profundidad tonal.",
                        "Diálogos, pop-ups, selectores, menús desplegables y snackbars unificados bajo componentes Material 3 Expressive con áreas táctiles de 48 dp.",
                        "Membresía de grupos rotativos por ciclo (Room v7) que permite reutilizar circuitos en distintos ciclos rotativos sin duplicarlos dentro del mismo ciclo.",
                        "Revisión unificada al sincronizar manualmente por URL con opción para reemplazar nombres y descripciones personalizadas manteniendo favoritos."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Fuente comunitaria oficial presentada como Dirección predeterminada en Ajustes > Sincronización con restauración rápida en un toque.",
                        "Actualización de Compose BOM 2026.06.01 y adaptabilidad en pantallas compactas y expandidas."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Prevención de recortes y solapamientos en diálogos compactos mediante disposición adaptable FlowRow y encabezados accesibles."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.12.03.2",
            dateLabel = "03/12/2026",
            highlight = "Corrección de widgets, ajuste responsivo de texto y widget Todos los favoritos",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Nuevo widget compacto Luz Isla (Todos los favoritos) para consultar todos los favoritos en una sola tarjeta."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Widgets responsivos con salto de línea automático para código, nombre y descripción cuando el texto se acorta."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Corregido el fallo Problema al cargar el widget tras recompilar o actualizar la aplicación."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.12.03.1",
            dateLabel = "03/12/2026",
            highlight = "Buscador unificado, orden por código oficial, historial Lite y totales 24 h exactos",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Orden predeterminado por Código oficial (A–Z) con ordenamiento alfanumérico natural en Circuitos > Edición.",
                        "Historial resumido CHANGELOG_LITE.md sincronizado automáticamente desde CHANGELOG.md para lectura limpia en la app.",
                        "Exclusión de ConfCircuitos/** en Android CI para evitar compilaciones innecesarias al ajustar horarios comunitarios."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Fila unificada de controles y buscador adaptativo (48 dp) en Inicio y Circuitos.",
                        "Tarjeta renovada de Historial de novedades en Acerca de Luz Isla usando CHANGELOG_LITE.md."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Totales del período calculados siempre sobre el día completo de 24 h aunque esté activa la ventana centrada ±12 h."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.12.01.4",
            dateLabel = "01/12/2026",
            highlight = "Alineación de Package ID para Google Play Console",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Restablecido el applicationId com.aistudio.luzisla.ijvapp para publicación directa en Google Play Console."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.12.01.3",
            dateLabel = "01/12/2026",
            highlight = "Manejo resiliente de Pull Requests y verificación robusta de firmas APK",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Activados y verificados los canales oficiales de Telegram (t.me/Luz_Isla) y WhatsApp en Ajustes y documentación."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Manejo no bloqueante de permisos de Pull Request en el workflow de Release oficial con enlace manual en 1 clic.",
                        "Compatibilidad completa de verificación de firmas con Android SDK Build-Tools 37.0.0."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.12.01.2",
            dateLabel = "01/12/2026",
            highlight = "Canales oficiales en Telegram y WhatsApp y verificación APK reforzada",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Activados los canales oficiales de Luz Isla en Telegram (t.me/Luz_Isla) y WhatsApp dentro de Ajustes > Actualizaciones y descargas."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Reforzada la verificación de certificados APK en CI/Release para compatibilidad total con Android SDK build-tools 37.0.0."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.12.01.1",
            dateLabel = "01/12/2026",
            highlight = "Fuentes independientes, paso horario configurable, totales ±12 h exactos e ícono seguro",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Control independiente de fuentes externas: Configuración JSON, Horarios solares de Nueva Gerona y Actualizaciones en GitHub Releases con políticas y cachés propias.",
                        "Paso configurable de etiquetas horarias (2 h, 3 h o 4 h) en Ajustes > Apariencia e interfaz con ajuste tipográfico automático.",
                        "Selector de ordenamiento en Circuitos > Edición por Orden manual, Nombre o Modalidad.",
                        "Interruptor en Ajustes > Notificaciones para desactivar todas las notificaciones y avisos de nuevas versiones."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Avisos compactos en línea en Inicio para errores de sincronización y nuevas versiones, y punto discreto en Actualizaciones y descargas.",
                        "Etiquetas de circuitos reducidas en un 50 % dentro de las tarjetas Rotativos y Fijos en Calendario.",
                        "Lectura directa de version.properties restaurada en app/build.gradle.kts y créditos actualizados a William JP."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ARREGLADO,
                    items = listOf(
                        "Corregido el desfase de 1 minuto (23 h 59 m) en Totales del período al usar la ventana centrada ±12 h.",
                        "Diferido el cambio del ícono dinámico del lanzador hasta segundo plano para evitar cierres mientras se usa la app."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.ELIMINADO,
                    items = listOf(
                        "Retirada la comprobación global unificada en favor del resumen Estado de las fuentes en Acerca de Luz Isla."
                    )
                )
            )
        ),
        AppReleaseSummary(
            version = "v2026.11.27.16",
            dateLabel = "30/11/2026",
            highlight = "Workflows duales CI/Release y sincronización dinámica del historial desde GitHub",
            categories = listOf(
                ChangelogCategoryItems(
                    category = ChangelogCategory.NUEVO,
                    items = listOf(
                        "Separación de workflows de GitHub Actions: Android CI automático sin releases y Release Oficial manual con incremento de versión.",
                        "Lectura y sincronización dinámica del historial de novedades directamente desde CHANGELOG.md en GitHub con caché local sin conexión."
                    )
                ),
                ChangelogCategoryItems(
                    category = ChangelogCategory.MEJORADO,
                    items = listOf(
                        "Tarjeta de Historial de novedades en Acerca de Luz Isla con etiqueta de origen en vivo, fecha de sincronización y botón de recarga manual."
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

    @Suppress("UNUSED_PARAMETER")
    fun bundledLiteHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseLiteSummary> = listOf(
        AppReleaseLiteSummary(
            version = "v2026.12.07.2",
            dateLabel = "07/12/2026",
            summary = "Grupos filtrados por ciclo vigente en Rotativos, indicador de ciclo en fecha y barra de vistas más limpia."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.07.1",
            dateLabel = "07/12/2026",
            summary = "Semanas reales configurables en Calendario, Modo Lite de rendimiento y canal oficial en Apklis."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.06.2",
            dateLabel = "06/12/2026",
            summary = "Separación visual de la línea de tiempo, estabilidad offline en CI de Robolectric y auditoría integral de textos UX."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.06.1",
            dateLabel = "06/12/2026",
            summary = "Rediseño integral a Material 3 Expressive, grupos rotativos por ciclo y sincronización por URL mejorada."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.03.2",
            dateLabel = "03/12/2026",
            summary = "Corrección de carga de widgets, ajuste automático de texto y tamaño y nuevo widget de Todos los favoritos."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.03.1",
            dateLabel = "03/12/2026",
            summary = "Buscador unificado, orden por código oficial, historial Lite, totales 24 h exactos y CI optimizado."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.01.4",
            dateLabel = "01/12/2026",
            summary = "Alineación del identificador Android para publicar la aplicación en Google Play."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.01.3",
            dateLabel = "01/12/2026",
            summary = "Canales oficiales de Telegram y WhatsApp y mejoras en la publicación y verificación de firmas."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.01.2",
            dateLabel = "01/12/2026",
            summary = "Incorporación de los canales oficiales en Telegram y WhatsApp y refuerzo de validación APK."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.01.1",
            dateLabel = "01/12/2026",
            summary = "Fuentes externas independientes, paso horario configurable, orden en Circuitos y avisos discretos."
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.27.16",
            dateLabel = "30/11/2026",
            summary = "Flujos separados de compilación y lanzamiento e historial dinámico con caché sin conexión."
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.27.12",
            dateLabel = "29/11/2026",
            summary = "Avisos de actualización, descarga directa del instalador, resumen diario de horas y rueda 3D."
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.26.1",
            dateLabel = "26/11/2026",
            summary = "Menús desplegables Material 3, ajustes en cuadrícula 2×2 y conteos regresivos más legibles."
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.25.2",
            dateLabel = "25/11/2026",
            summary = "Nueva ruta comunitaria de horarios, marcas cada hora en la barra de 24 h y conteos Quedan/Faltan."
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.25.1",
            dateLabel = "25/11/2026",
            summary = "Sincronización entre calendario y rueda 3D, barra fija en Circuitos y detalle en relaciones."
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.24.1",
            dateLabel = "24/11/2026",
            summary = "Ciclo solar real de Nueva Gerona, excepciones por rango de fechas, filtros y modo ±12 h."
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.23.1",
            dateLabel = "23/11/2026",
            summary = "Versionado diario unificado y detección de nuevas versiones disponibles en GitHub."
        ),
        AppReleaseLiteSummary(
            version = "v1.0.0",
            dateLabel = "Inicial",
            summary = "Catálogo inicial de circuitos, grupos rotativos, horarios fijos, excepciones, alertas y widgets."
        )
    )
}
