package com.example

import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.BottomBarBehavior
import com.example.domain.model.ThemeMode
import com.example.domain.model.WidgetBackdrop
import com.example.domain.model.WidgetCardStyle
import com.example.domain.model.WidgetContentOptions
import com.example.domain.model.WidgetInstanceConfig
import com.example.domain.model.WidgetTheme
import com.example.widget.ResolvedWidgetSurface
import com.example.widget.WidgetSizeTier
import com.example.widget.WidgetUpdateHelper
import com.example.sync.HttpsSyncManager
import com.example.ui.components.computeHourlySolarPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SolarAndWidgetUiTest {

    @Test
    fun `hourly solar palette transitions gradually across the day and reflects sunrise sunset`() {
        val zone = ZoneId.of("America/Havana")
        val date = LocalDate.of(2026, 11, 24)
        val sunrise = 6 * 60 + 30
        val sunset = 18 * 60 + 30

        val palettes = (0..23).map { hour ->
            val millis = date.atTime(LocalTime.of(hour, 15)).atZone(zone).toInstant().toEpochMilli()
            computeHourlySolarPalette(
                nowMillis = millis,
                zoneId = zone,
                sunriseMinutes = sunrise,
                sunsetMinutes = sunset,
                isDarkTheme = false
            )
        }

        // Hour-by-hour progression produces distinct tones across solar transitions
        val midnight = palettes[0]
        val preDawn = palettes[5]
        val sunriseHour = palettes[6]
        val morning = palettes[9]
        val noon = palettes[12]
        val goldenHour = palettes[17]
        val sunsetHour = palettes[18]
        val night = palettes[21]

        assertNotEquals(midnight.startColor, preDawn.startColor)
        assertNotEquals(preDawn.startColor, sunriseHour.startColor)
        assertNotEquals(sunriseHour.startColor, morning.startColor)
        assertNotEquals(morning.startColor, noon.startColor)
        assertNotEquals(noon.startColor, goldenHour.startColor)
        assertNotEquals(goldenHour.startColor, sunsetHour.startColor)
        assertNotEquals(sunsetHour.startColor, night.startColor)

        assertEquals("Madrugada", midnight.phaseLabel)
        assertEquals("Amanecer", sunriseHour.phaseLabel)
        assertEquals("Mediodía", noon.phaseLabel)
        assertEquals("Atardecer", sunsetHour.phaseLabel)
        assertEquals("Noche", night.phaseLabel)

        assertTrue(sunriseHour.isTwilightOrGolden)
        assertTrue(sunsetHour.isTwilightOrGolden)
    }

    @Test
    fun `widget size tier selects small, compact, and large layouts cleanly`() {
        assertEquals(WidgetSizeTier.SMALL, WidgetUpdateHelper.resolveWidgetSizeTier(120, 70))
        assertEquals(WidgetSizeTier.SMALL, WidgetUpdateHelper.resolveWidgetSizeTier(140, 110))
        assertEquals(WidgetSizeTier.COMPACT, WidgetUpdateHelper.resolveWidgetSizeTier(180, 110))
        assertEquals(WidgetSizeTier.COMPACT, WidgetUpdateHelper.resolveWidgetSizeTier(220, 130))
        assertEquals(WidgetSizeTier.LARGE, WidgetUpdateHelper.resolveWidgetSizeTier(260, 140))
        assertEquals(WidgetSizeTier.LARGE, WidgetUpdateHelper.resolveWidgetSizeTier(200, 170))
    }

    @Test
    fun `widget surface style resolves light, dark, transparent, and system themes accurately`() {
        assertEquals(
            ResolvedWidgetSurface.TRANSPARENT,
            WidgetUpdateHelper.resolveSurfaceStyle(WidgetCardStyle.TRANSPARENT, ThemeMode.LIGHT, false)
        )
        assertEquals(
            ResolvedWidgetSurface.DARK,
            WidgetUpdateHelper.resolveSurfaceStyle(WidgetCardStyle.DARK, ThemeMode.LIGHT, false)
        )
        assertEquals(
            ResolvedWidgetSurface.LIGHT,
            WidgetUpdateHelper.resolveSurfaceStyle(WidgetCardStyle.LIGHT, ThemeMode.DARK, true)
        )
        assertEquals(
            ResolvedWidgetSurface.DARK,
            WidgetUpdateHelper.resolveSurfaceStyle(WidgetCardStyle.SYSTEM, ThemeMode.SYSTEM, true)
        )
        assertEquals(
            ResolvedWidgetSurface.LIGHT,
            WidgetUpdateHelper.resolveSurfaceStyle(WidgetCardStyle.SYSTEM, ThemeMode.SYSTEM, false)
        )
    }

    @Test
    fun `preferences default to 6h sync, 10s banner auto-dismiss, auto bottom bar, and normalize intervals`() {
        val defaults = UserPreferences()
        assertEquals(6, defaults.syncIntervalHours)
        assertEquals(10, defaults.homeBannerAutoDismissSeconds)
        assertEquals(12, defaults.updateCheckIntervalHours)
        assertEquals(4, defaults.timelineHourStepHours)
        assertEquals(BottomBarBehavior.AUTO, defaults.bottomBarBehavior)
        assertTrue(defaults.autoSolarSyncEnabled)
        assertFalse(defaults.centerTimelineOnNow)
        assertTrue(defaults.autoSyncEnabled)
        assertEquals(HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL, defaults.syncUrl)

        assertEquals(0, UserPreferencesRepository.normalizeSyncInterval(0))
        assertEquals(1, UserPreferencesRepository.normalizeSyncInterval(1))
        assertEquals(3, UserPreferencesRepository.normalizeSyncInterval(3))
        assertEquals(6, UserPreferencesRepository.normalizeSyncInterval(6))
        assertEquals(12, UserPreferencesRepository.normalizeSyncInterval(12))
        assertEquals(24, UserPreferencesRepository.normalizeSyncInterval(24))
        assertEquals(6, UserPreferencesRepository.normalizeSyncInterval(99))

        assertEquals(0, UserPreferencesRepository.normalizeUpdateCheckInterval(0))
        assertEquals(6, UserPreferencesRepository.normalizeUpdateCheckInterval(6))
        assertEquals(12, UserPreferencesRepository.normalizeUpdateCheckInterval(12))
        assertEquals(24, UserPreferencesRepository.normalizeUpdateCheckInterval(24))
        assertEquals(48, UserPreferencesRepository.normalizeUpdateCheckInterval(48))
        assertEquals(12, UserPreferencesRepository.normalizeUpdateCheckInterval(99))

        assertEquals(5, UserPreferencesRepository.normalizeBannerAutoDismissSeconds(5))
        assertEquals(0, UserPreferencesRepository.normalizeBannerAutoDismissSeconds(0))
        assertEquals(10, UserPreferencesRepository.normalizeBannerAutoDismissSeconds(99))

        assertEquals(2, UserPreferencesRepository.normalizeTimelineHourStep(2))
        assertEquals(3, UserPreferencesRepository.normalizeTimelineHourStep(3))
        assertEquals(4, UserPreferencesRepository.normalizeTimelineHourStep(4))
        assertEquals(4, UserPreferencesRepository.normalizeTimelineHourStep(99))
    }

    @Test
    fun `widget resolveSurface maps all 6 theme and backdrop combinations accurately`() {
        assertEquals(
            ResolvedWidgetSurface.LIGHT,
            WidgetUpdateHelper.resolveSurface(WidgetTheme.LIGHT, WidgetBackdrop.SOLID, ThemeMode.DARK, true)
        )
        assertEquals(
            ResolvedWidgetSurface.DARK,
            WidgetUpdateHelper.resolveSurface(WidgetTheme.DARK, WidgetBackdrop.SOLID, ThemeMode.LIGHT, false)
        )
        assertEquals(
            ResolvedWidgetSurface.LIGHT_ACRYLIC,
            WidgetUpdateHelper.resolveSurface(WidgetTheme.LIGHT, WidgetBackdrop.ACRYLIC, ThemeMode.DARK, true)
        )
        assertEquals(
            ResolvedWidgetSurface.DARK_ACRYLIC,
            WidgetUpdateHelper.resolveSurface(WidgetTheme.DARK, WidgetBackdrop.ACRYLIC, ThemeMode.LIGHT, false)
        )
        assertEquals(
            ResolvedWidgetSurface.LIGHT_TRANSPARENT,
            WidgetUpdateHelper.resolveSurface(WidgetTheme.SYSTEM, WidgetBackdrop.TRANSPARENT, ThemeMode.LIGHT, true)
        )
        assertEquals(
            ResolvedWidgetSurface.TRANSPARENT,
            WidgetUpdateHelper.resolveSurface(WidgetTheme.SYSTEM, WidgetBackdrop.TRANSPARENT, ThemeMode.SYSTEM, true)
        )
    }

    @Test
    fun `legacy widget styles migrate cleanly into theme plus backdrop and instance config overrides globals`() {
        assertEquals(WidgetTheme.SYSTEM to WidgetBackdrop.SOLID, WidgetCardStyle.SYSTEM.toThemeAndBackdrop())
        assertEquals(WidgetTheme.LIGHT to WidgetBackdrop.SOLID, WidgetCardStyle.LIGHT.toThemeAndBackdrop())
        assertEquals(WidgetTheme.DARK to WidgetBackdrop.SOLID, WidgetCardStyle.DARK.toThemeAndBackdrop())
        assertEquals(WidgetTheme.DARK to WidgetBackdrop.ACRYLIC, WidgetCardStyle.TRANSPARENT.toThemeAndBackdrop())

        val prefs = UserPreferences(
            widgetTheme = WidgetTheme.LIGHT,
            widgetBackdrop = WidgetBackdrop.ACRYLIC,
            widgetDefaultContent = WidgetContentOptions(showDetails = false),
            widgetStyleMap = mapOf(12 to WidgetCardStyle.TRANSPARENT),
            widgetConfigMap = mapOf(
                24 to WidgetInstanceConfig(
                    theme = WidgetTheme.DARK,
                    backdrop = WidgetBackdrop.TRANSPARENT,
                    content = WidgetContentOptions(showCircuitName = false, showUpdateTimeAndRefresh = false)
                )
            )
        )

        // Fallback to global defaults when widgetId is absent
        val globalCfg = prefs.effectiveWidgetConfig(99)
        assertEquals(WidgetTheme.LIGHT, globalCfg.theme)
        assertEquals(WidgetBackdrop.ACRYLIC, globalCfg.backdrop)
        assertFalse(globalCfg.content.showDetails)

        // Legacy style map entry falls back gracefully when not yet in widgetConfigMap
        val legacyCfg = prefs.effectiveWidgetConfig(12)
        assertEquals(WidgetTheme.DARK, legacyCfg.theme)
        assertEquals(WidgetBackdrop.ACRYLIC, legacyCfg.backdrop)

        // Explicit per-instance config takes precedence
        val customCfg = prefs.effectiveWidgetConfig(24)
        assertEquals(WidgetTheme.DARK, customCfg.theme)
        assertEquals(WidgetBackdrop.TRANSPARENT, customCfg.backdrop)
        assertFalse(customCfg.content.showCircuitName)
        assertFalse(customCfg.content.showUpdateTimeAndRefresh)
    }
}
