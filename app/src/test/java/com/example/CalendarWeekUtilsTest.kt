package com.example

import com.example.domain.engine.CalendarWeekStart
import com.example.domain.engine.CalendarWeekUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

class CalendarWeekUtilsTest {

    @Test
    fun testSundayStartDefinition() {
        val def = CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.SUNDAY, Locale.US)
        assertEquals(DayOfWeek.SUNDAY, def.firstDayOfWeek)
        assertEquals(1, def.minimalDaysInFirstWeek)

        // Wednesday Dec 9, 2026
        val date = LocalDate.of(2026, 12, 9)
        val start = CalendarWeekUtils.startOfWeek(date, def)
        val end = CalendarWeekUtils.endOfWeek(date, def)

        assertEquals(LocalDate.of(2026, 12, 6), start) // Sunday
        assertEquals(LocalDate.of(2026, 12, 12), end) // Saturday
    }

    @Test
    fun testMondayIsoStartDefinition() {
        val def = CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.MONDAY_ISO, Locale.US)
        assertEquals(DayOfWeek.MONDAY, def.firstDayOfWeek)
        assertEquals(4, def.minimalDaysInFirstWeek)

        // Wednesday Dec 9, 2026
        val date = LocalDate.of(2026, 12, 9)
        val start = CalendarWeekUtils.startOfWeek(date, def)
        val end = CalendarWeekUtils.endOfWeek(date, def)

        assertEquals(LocalDate.of(2026, 12, 7), start) // Monday
        assertEquals(LocalDate.of(2026, 12, 13), end) // Sunday
    }

    @Test
    fun testAutomaticLocaleResolutions() {
        val defUs = CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.AUTOMATIC, Locale.US)
        assertEquals(DayOfWeek.SUNDAY, defUs.firstDayOfWeek)

        val defEs = CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.AUTOMATIC, Locale("es", "ES"))
        assertEquals(DayOfWeek.MONDAY, defEs.firstDayOfWeek)

        val defCu = CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.AUTOMATIC, Locale("es", "CU"))
        assertTrue(defCu.firstDayOfWeek == DayOfWeek.SUNDAY || defCu.firstDayOfWeek == DayOfWeek.MONDAY)
    }

    @Test
    fun testWeekNumberAndYearBoundariesIso() {
        val def = CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.MONDAY_ISO, Locale.US)

        // Jan 1, 2026 is Thursday -> belongs to W01-2026 in ISO
        val jan1_2026 = LocalDate.of(2026, 1, 1)
        assertEquals(1, CalendarWeekUtils.weekNumber(jan1_2026, def))
        assertEquals(2026, CalendarWeekUtils.weekBasedYear(jan1_2026, def))

        // Dec 7, 2026 is Monday
        val dec7_2026 = LocalDate.of(2026, 12, 7)
        assertEquals(50, CalendarWeekUtils.weekNumber(dec7_2026, def))
        assertEquals(2026, CalendarWeekUtils.weekBasedYear(dec7_2026, def))

        // Dec 31, 2026 is Thursday -> belongs to W53-2026 in ISO
        val dec31_2026 = LocalDate.of(2026, 12, 31)
        assertEquals(53, CalendarWeekUtils.weekNumber(dec31_2026, def))
        assertEquals(2026, CalendarWeekUtils.weekBasedYear(dec31_2026, def))

        // Jan 1, 2027 is Friday -> in same week as Dec 31, 2026 (W53-2026)
        val jan1_2027 = LocalDate.of(2027, 1, 1)
        assertEquals(53, CalendarWeekUtils.weekNumber(jan1_2027, def))
        assertEquals(2026, CalendarWeekUtils.weekBasedYear(jan1_2027, def))

        // Jan 3, 2027 is Sunday -> also W53-2026
        val jan3_2027 = LocalDate.of(2027, 1, 3)
        assertEquals(53, CalendarWeekUtils.weekNumber(jan3_2027, def))
        assertEquals(2026, CalendarWeekUtils.weekBasedYear(jan3_2027, def))

        // Jan 4, 2027 is Monday -> W01-2027
        val jan4_2027 = LocalDate.of(2027, 1, 4)
        assertEquals(1, CalendarWeekUtils.weekNumber(jan4_2027, def))
        assertEquals(2027, CalendarWeekUtils.weekBasedYear(jan4_2027, def))
    }

    @Test
    fun testWeekNumberAndYearBoundariesSunday() {
        val def = CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.SUNDAY, Locale.US)

        // Jan 1, 2026 is Thursday -> week 1 of 2026 in Sunday/1 rule
        val jan1_2026 = LocalDate.of(2026, 1, 1)
        assertEquals(1, CalendarWeekUtils.weekNumber(jan1_2026, def))
        assertEquals(2026, CalendarWeekUtils.weekBasedYear(jan1_2026, def))

        // Dec 6, 2026 is Sunday
        val dec6_2026 = LocalDate.of(2026, 12, 6)
        val wkDec6 = CalendarWeekUtils.weekNumber(dec6_2026, def)
        assertTrue(wkDec6 >= 49)

        // Jan 1, 2027 is Friday
        val jan1_2027 = LocalDate.of(2027, 1, 1)
        assertEquals(1, CalendarWeekUtils.weekNumber(jan1_2027, def))
        assertEquals(2027, CalendarWeekUtils.weekBasedYear(jan1_2027, def))
    }

    @Test
    fun testLeapYearDates() {
        val def = CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.MONDAY_ISO, Locale.US)
        // 2024 is a leap year (Feb 29 exists)
        val feb29_2024 = LocalDate.of(2024, 2, 29) // Thursday
        val start = CalendarWeekUtils.startOfWeek(feb29_2024, def)
        val end = CalendarWeekUtils.endOfWeek(feb29_2024, def)

        assertEquals(LocalDate.of(2024, 2, 26), start) // Monday
        assertEquals(LocalDate.of(2024, 3, 3), end) // Sunday
    }

    @Test
    fun testFormatWeekRangeEs() {
        val startSameMonth = LocalDate.of(2026, 12, 6)
        val endSameMonth = LocalDate.of(2026, 12, 12)
        assertEquals("Dom 6 – Sáb 12 dic 2026", CalendarWeekUtils.formatWeekRangeEs(startSameMonth, endSameMonth))

        val startCrossMonth = LocalDate.of(2026, 11, 29)
        val endCrossMonth = LocalDate.of(2026, 12, 5)
        assertEquals("Dom 29 nov – Sáb 5 dic 2026", CalendarWeekUtils.formatWeekRangeEs(startCrossMonth, endCrossMonth))

        val startCrossYear = LocalDate.of(2026, 12, 28)
        val endCrossYear = LocalDate.of(2027, 1, 3)
        assertEquals("Lun 28 dic 2026 – Dom 3 ene 2027", CalendarWeekUtils.formatWeekRangeEs(startCrossYear, endCrossYear))
    }
}

