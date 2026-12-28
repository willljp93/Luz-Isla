package com.example.domain.version

import kotlinx.serialization.Serializable

@Serializable
data class AppReleaseLiteSection(
    val title: String,
    val items: List<String>
)

@Serializable
data class AppReleaseLiteSummary(
    val version: String,
    val dateLabel: String,
    val summary: String = "",
    val sections: List<AppReleaseLiteSection> = emptyList()
)

object AppCreditsInfo {
    const val AUTHOR_HANDLE = "William JP"
    const val PROJECT_NAME = "Luz Isla – Horarios Eléctricos"
    const val GITHUB_URL = "https://github.com/willljp93/Luz-Isla"
    const val TARGET_REGION = "Isla de la Juventud, Cuba"
    const val TECH_SUMMARY = "Kotlin • Jetpack Compose Material 3 Expressive • Room • DataStore • Offline-first"
}

object AppChangelogCatalog {

    const val GITHUB_CHANGELOG_LITE_URL = "https://raw.githubusercontent.com/willljp93/Luz-Isla/main/CHANGELOG_LITE.md"

    private val ALLOWED_SECTION_ORDER = listOf("Agregado", "Cambiado", "Corregido", "Eliminado")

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
            val bodyLines = clean.substring(startIndex, endIndex)
                .lines()
                .map { it.trim() }

            val parsedSections = parseSectionsFromLines(bodyLines)
            val versionLabel = if (rawVersion.startsWith("v", ignoreCase = true)) rawVersion else "v$rawVersion"

            if (parsedSections.isNotEmpty()) {
                results.add(
                    AppReleaseLiteSummary(
                        version = versionLabel,
                        dateLabel = dateLabel,
                        summary = "",
                        sections = parsedSections
                    )
                )
            } else {
                // Retrocompatibilidad con el formato anterior de una sola línea por versión
                val legacySummary = bodyLines
                    .filter { line ->
                        line.isNotBlank() &&
                            line != "---" &&
                            line != "--" &&
                            !line.startsWith("#")
                    }
                    .joinToString(" ") { cleanInlineMarkdown(it) }
                    .replace(Regex("""\s+"""), " ")
                    .trim()

                if (legacySummary.isBlank()) continue
                results.add(
                    AppReleaseLiteSummary(
                        version = versionLabel,
                        dateLabel = dateLabel,
                        summary = legacySummary,
                        sections = emptyList()
                    )
                )
            }
        }
        return results
    }

    private fun parseSectionsFromLines(lines: List<String>): List<AppReleaseLiteSection> {
        val buckets = linkedMapOf<String, MutableList<String>>()
        var currentHeading: String? = null
        val subHeadingRegex = Regex("""^###\s+(.+?)\s*$""")

        for (line in lines) {
            if (line.isBlank() || line == "---" || line == "--") continue
            val headingMatch = subHeadingRegex.find(line)
            if (headingMatch != null) {
                val rawTitle = headingMatch.groupValues[1].trim()
                val canonical = normalizeSectionTitle(rawTitle)
                currentHeading = canonical
                if (canonical != null) {
                    buckets.getOrPut(canonical) { mutableListOf() }
                }
                continue
            }
            if (currentHeading != null && line.startsWith("#").not()) {
                val cleaned = cleanInlineMarkdown(line)
                if (cleaned.isNotBlank()) {
                    buckets.getOrPut(currentHeading) { mutableListOf() }.add(cleaned)
                }
            }
        }

        val ordered = mutableListOf<AppReleaseLiteSection>()
        for (title in ALLOWED_SECTION_ORDER) {
            val items = buckets[title].orEmpty()
            if (items.isNotEmpty()) {
                ordered.add(AppReleaseLiteSection(title = title, items = items))
            }
        }
        // Mantener cualquier otra categoría válida inesperada al final
        for ((title, items) in buckets) {
            if (title !in ALLOWED_SECTION_ORDER && items.isNotEmpty()) {
                ordered.add(AppReleaseLiteSection(title = title, items = items))
            }
        }
        return ordered
    }

    private fun normalizeSectionTitle(raw: String): String? = when (raw.lowercase()) {
        "agregado", "añadido", "nuevo" -> "Agregado"
        "cambiado", "mejorado" -> "Cambiado"
        "corregido", "arreglado" -> "Corregido"
        "eliminado", "retirado" -> "Eliminado"
        else -> null
    }

    private fun cleanInlineMarkdown(raw: String): String =
        raw.replaceFirst(Regex("""^[-*•]\s*"""), "")
            .replace("**", "")
            .replace(Regex("""\*([^*]+)\*"""), "$1")
            .replace("`", "")
            .trim()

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

    @Suppress("UNUSED_PARAMETER")
    fun bundledLiteHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseLiteSummary> = listOf(
        AppReleaseLiteSummary(
            version = "v2026.12.28.1",
            dateLabel = "28/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Desfase personalizado en ciclos rotativos.",
                        "Configuración comunitaria 6×6 del: 18 circuitos, 20 grupos, 4 ciclos."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Filas de grupos legibles en el editor de ciclos."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Excepciones manuales y horarios por fecha visibles en el Calendario.",
                        "Pruebas de regresión."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.21.1",
            dateLabel = "21/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Diagnóstico automático más claro cuando fallan las revisiones.",
                        "Pruebas automáticas para el Modo Lite y la píldora plegable."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Píldora plegable con flecha integrada en el borde superior.",
                        "Modo Lite optimizado sin rebotes ni transparencias.",
                        "Rueda 3D y actualización en segundo plano más ligeras en Modo Lite.",
                        "Listas y barra de 24 horas más fluidas en ambos modos."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Mayor estabilidad en la prueba de inicio de semana del calendario.",
                        "Protección para evitar mensajes técnicos en inglés en las novedades."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.19.3",
            dateLabel = "19/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Historial de novedades actualizado con la versión 19.2 y sincronización automática mejorada."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.19.2",
            dateLabel = "19/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Historial de novedades organizado por categorías con etiquetas de color y puntos breves."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Sincronización automática del historial resumido al publicar nuevas versiones."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.19.1",
            dateLabel = "19/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Configuración base incluida en la app para usarla sin conexión desde el inicio.",
                        "Deslizamiento lateral en la barra inferior y entre Edición y Programación.",
                        "Ayudas rápidas en verde suave al mantener pulsados botones y filtros.",
                        "Resumen claro de cambios y aviso único de estado en Inicio."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Tarjetas de Edición y Programación con tuerquita y bandeja desplegable de acciones.",
                        "Filtro Personalizados y avisos inferiores en verde suave acordes al tema.",
                        "Formato de 24 horas por defecto en la app y en los widgets.",
                        "Widgets más legibles, sin textos recortados y con botón de actualizar arriba."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Mejoras de estabilidad en tareas en segundo plano y al actualizar la pantalla.",
                        "Correcciones de accesibilidad y textos en controles de filtro.",
                        "Mayor fluidez en pruebas y animaciones de desplazamiento."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Eliminado",
                    items = listOf(
                        "Archivos, recursos e importaciones sin uso para aligerar la aplicación."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.13.1",
            dateLabel = "13/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Interruptor Solo vigentes en Ciclos y Grupos para ocultar elementos antiguos.",
                        "Límite automático en el calendario para no retroceder antes del primer ciclo.",
                        "Opción para borrar grupos exclusivos al eliminar un ciclo no vigente.",
                        "Botones para duplicar ciclos y grupos sin modificar los originales."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Ciclos ordenados mostrando primero el vigente y guías de uso actualizadas."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Cálculos más precisos en cambios que cruzan la medianoche y en relaciones."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.08.1",
            dateLabel = "08/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Validación automática más rápida cuando solo cambia el número de versión."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Actualización de librerías internas y documentación lista para publicar."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Arreglado el flujo automático de publicación de nuevas versiones."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Eliminado",
                    items = listOf(
                        "Limpieza de componentes, archivos y recursos que ya no se usaban."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.07.2",
            dateLabel = "07/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Indicador del ciclo vigente en la barra de fechas del calendario."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Controles del calendario más limpios y claros en la vista de rotativos."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Rotativos muestra solo los grupos del ciclo activo en la fecha elegida."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.07.1",
            dateLabel = "07/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Semanas naturales configurables en el calendario (automático, domingo o lunes).",
                        "Modo Lite en Apariencia para ahorrar batería y mejorar fluidez.",
                        "Acceso directo al canal oficial de descarga en Apklis."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Ajustes reorganizados y etiquetas de estado en una sola línea legible."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Sincronización exacta del botón Hoy y la rueda de días en calendario.",
                        "Horarios diarios completos aunque esté activa la vista centrada."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.06.2",
            dateLabel = "06/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Revisión completa de textos para que sean más claros y cotidianos."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Los totales del día siempre calculan las 24 horas completas."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Mayor estabilidad al ejecutar las comprobaciones automáticas."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.06.1",
            dateLabel = "06/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Rediseño completo con estilo Material 3 Expressive y animaciones suaves.",
                        "Diálogos, menús y avisos con diseño unificado y botones más cómodos.",
                        "Un circuito puede pertenecer a grupos de ciclos diferentes.",
                        "Revisión previa al sincronizar para conservar o reemplazar nombres propios."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Fuente oficial simplificada como Dirección predeterminada en Ajustes.",
                        "Mejor adaptación visual en pantallas pequeñas y grandes."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Evitados solapamientos y recortes en ventanas con textos largos."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.03.2",
            dateLabel = "03/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Nuevo widget compacto para ver todos tus circuitos favoritos juntos."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Widgets más adaptables con saltos de línea para evitar recortes."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Solución al error de carga de los widgets tras actualizar la app."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.03.1",
            dateLabel = "03/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Orden predeterminado por código oficial en la lista de circuitos.",
                        "Historial resumido de novedades dentro de Acerca de Luz Isla."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Buscador y filtros más uniformes en Inicio y Circuitos.",
                        "Tarjeta de novedades más limpia con etiqueta de origen visible."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Totales diarios exactos de 24 horas al centrar la vista en la hora actual."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Eliminado",
                    items = listOf(
                        "Retirado el antiguo archivo auxiliar de historial."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.01.4",
            dateLabel = "01/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Ajuste del identificador oficial de la app para su publicación."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.01.3",
            dateLabel = "01/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Accesos directos a los canales oficiales de Telegram y WhatsApp."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Publicación de versiones más estable y mejor verificación de firmas."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.01.2",
            dateLabel = "01/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Enlaces activos a los canales oficiales de Telegram y WhatsApp."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Reforzada la verificación automática del instalador antes de publicar."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.01.1",
            dateLabel = "01/12/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Control independiente para horarios, ciclo solar y actualizaciones.",
                        "Opción para mostrar etiquetas de hora cada 2, 3 o 4 horas.",
                        "Selector para ordenar los circuitos por nombre, modalidad u orden manual.",
                        "Interruptor para activar o silenciar avisos de nuevas versiones."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Avisos más discretos en Inicio y punto indicador en Actualizaciones.",
                        "Etiquetas más compactas en Rotativos y Fijos dentro del calendario."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Corregido el desfase de 1 minuto en el resumen diario centrado.",
                        "Cambio seguro del ícono dinámico cuando la app pasa a segundo plano."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Eliminado",
                    items = listOf(
                        "Retirado el interruptor global antiguo de comprobación."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.27.16",
            dateLabel = "30/11/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Separación entre pruebas automáticas y publicación oficial de versiones.",
                        "Historial de novedades actualizado desde Internet con copia sin conexión."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Acerca de Luz Isla muestra origen, última consulta y botón de recarga."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.27.12",
            dateLabel = "29/11/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Aviso y notificación cuando hay una versión más reciente disponible.",
                        "Descarga directa del instalador compatible desde la app.",
                        "Resumen diario con el total de horas con y sin servicio.",
                        "Sección de créditos e historial de novedades en Ajustes."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Fecha completa sin recortes en la cabecera de Inicio.",
                        "Rueda de días adaptada automáticamente a tema claro y oscuro."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Corregidos recortes y saltos de línea en formularios y detalles del día."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.26.1",
            dateLabel = "26/11/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Menús desplegables claros para antelación de avisos y sincronización.",
                        "Mejoras automáticas en la publicación de instaladores oficiales."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Pestañas de Ajustes organizadas en cuadrícula 2×2 más cómoda.",
                        "Mejor contraste nocturno y contadores más fáciles de leer."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Eliminada la franja vacía al ocultar la barra inferior plegable."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.25.2",
            dateLabel = "25/11/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Carpeta comunitaria de horarios y guía completa de uso.",
                        "Marcas cada hora en la barra de 24 horas con cambio de día visible."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Contadores claros con Quedan cuando hay luz y Faltan cuando no hay.",
                        "Nombres de instaladores más simples y claros al descargar."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Retirada la opción duplicada de centrar la línea de tiempo."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Eliminado",
                    items = listOf(
                        "Ocultado temporalmente el enlace de tienda aún no disponible."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.25.1",
            dateLabel = "25/11/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Sincronización entre el selector de fecha y la rueda de días.",
                        "Barra de fechas fija en Circuitos y ayuda clara para cada relación.",
                        "Íconos sencillos en todos los filtros de la app."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Botón renombrado a Detalles y filtro simplificado a Todos."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Eliminada la franja negra superior en Circuitos y Ajustes."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.24.1",
            dateLabel = "24/11/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Cielo día/noche sincronizado con los horarios solares de Nueva Gerona.",
                        "Excepciones manuales por rango de fechas (Desde / Hasta).",
                        "Opción para centrar la vista de 24 horas en el momento actual.",
                        "Nuevos filtros con íconos en Calendario y chip Fijos en Circuitos."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Cambiado",
                    items = listOf(
                        "Ocultación automática de filtros vacíos en Inicio."
                    )
                ),
                AppReleaseLiteSection(
                    title = "Corregido",
                    items = listOf(
                        "Las relaciones sincronizadas tienen prioridad sobre grupos y horarios fijos."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v2026.11.23.1",
            dateLabel = "23/11/2026",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Sistema de versiones diarias y detección de actualizaciones disponibles.",
                        "Comprobación automática al abrir la app de horarios, ciclo solar y versión."
                    )
                )
            )
        ),
        AppReleaseLiteSummary(
            version = "v1.0.0",
            dateLabel = "Inicial",
            sections = listOf(
                AppReleaseLiteSection(
                    title = "Agregado",
                    items = listOf(
                        "Catálogo inicial de circuitos de la Isla de la Juventud y cálculo sin conexión.",
                        "Pantallas de Inicio, Calendario, Circuitos, Ajustes y guía inicial.",
                        "Exportación e importación de horarios con respaldo previo automático.",
                        "Alertas locales anticipadas, widgets e ícono dinámico para Mi vivienda."
                    )
                )
            )
        )
    )
}
