package com.example.domain.version

import kotlinx.serialization.Serializable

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

    const val GITHUB_CHANGELOG_LITE_URL = "https://raw.githubusercontent.com/willljp93/Luz-Isla/main/CHANGELOG_LITE.md"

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

    @Suppress("UNUSED_PARAMETER")
    fun bundledLiteHistory(currentAppVersion: String = AppVersionConfig.APP_VERSION_NAME): List<AppReleaseLiteSummary> = listOf(
        AppReleaseLiteSummary(
            version = "v2026.12.13.1",
            dateLabel = "13/12/2026",
            summary = "Filtro Solo vigentes, fecha mínima del calendario, duplicación y borrado de ciclos, y mejoras del motor."
        ),
        AppReleaseLiteSummary(
            version = "v2026.12.08.1",
            dateLabel = "08/12/2026",
            summary = "Actualización a Room 2.8.5 y Serialization 1.13.0, limpieza integral del proyecto y corrección del flujo Release."
        ),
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
