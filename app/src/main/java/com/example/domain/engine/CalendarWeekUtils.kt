package com.example.domain.engine

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

enum class CalendarWeekStart(val label: String) {
    AUTOMATIC("Automático (Android)"),
    SUNDAY("Domingo"),
    MONDAY_ISO("Lunes (ISO 8601)")
}

data class CalendarWeekDefinition(
    val firstDayOfWeek: DayOfWeek,
    val minimalDaysInFirstWeek: Int,
    val weekFields: WeekFields,
    val preference: CalendarWeekStart,
    val appliedLocale: Locale
)

object CalendarWeekUtils {
    fun resolveWeekDefinition(
        preference: CalendarWeekStart,
        locale: Locale = Locale.getDefault()
    ): CalendarWeekDefinition {
        val weekFields = when (preference) {
            CalendarWeekStart.AUTOMATIC -> WeekFields.of(locale)
            CalendarWeekStart.SUNDAY -> WeekFields.of(DayOfWeek.SUNDAY, 1)
            CalendarWeekStart.MONDAY_ISO -> WeekFields.ISO
        }
        val firstDay = weekFields.firstDayOfWeek
        val minDays = weekFields.minimalDaysInFirstWeek
        return CalendarWeekDefinition(
            firstDayOfWeek = firstDay,
            minimalDaysInFirstWeek = minDays,
            weekFields = weekFields,
            preference = preference,
            appliedLocale = locale
        )
    }

    fun startOfWeek(date: LocalDate, definition: CalendarWeekDefinition): LocalDate {
        return date.with(definition.weekFields.dayOfWeek(), 1L)
    }

    fun endOfWeek(date: LocalDate, definition: CalendarWeekDefinition): LocalDate {
        val start = startOfWeek(date, definition)
        return start.plusDays(6)
    }

    fun weekNumber(date: LocalDate, definition: CalendarWeekDefinition): Int {
        return runCatching {
            date.get(definition.weekFields.weekOfWeekBasedYear())
        }.getOrDefault(1)
    }

    fun weekBasedYear(date: LocalDate, definition: CalendarWeekDefinition): Int {
        return runCatching {
            date.get(definition.weekFields.weekBasedYear())
        }.getOrDefault(date.year)
    }

    fun formatWeekRangeEs(start: LocalDate, end: LocalDate): String {
        val esLocale = Locale.forLanguageTag("es-ES")
        val startDayName = start.dayOfWeek.getDisplayName(TextStyle.SHORT, esLocale)
            .replace(".", "")
            .lowercase()
            .replaceFirstChar { it.uppercase() }
        val endDayName = end.dayOfWeek.getDisplayName(TextStyle.SHORT, esLocale)
            .replace(".", "")
            .lowercase()
            .replaceFirstChar { it.uppercase() }

        val startMonth = start.month.getDisplayName(TextStyle.SHORT, esLocale)
            .replace(".", "")
            .lowercase()
        val endMonth = end.month.getDisplayName(TextStyle.SHORT, esLocale)
            .replace(".", "")
            .lowercase()

        return when {
            start.year == end.year && start.month == end.month ->
                "$startDayName ${start.dayOfMonth} – $endDayName ${end.dayOfMonth} $endMonth ${end.year}"
            start.year == end.year ->
                "$startDayName ${start.dayOfMonth} $startMonth – $endDayName ${end.dayOfMonth} $endMonth ${end.year}"
            else ->
                "$startDayName ${start.dayOfMonth} $startMonth ${start.year} – $endDayName ${end.dayOfMonth} $endMonth ${end.year}"
        }
    }
}
