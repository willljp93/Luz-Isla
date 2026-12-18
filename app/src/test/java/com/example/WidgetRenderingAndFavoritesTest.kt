package com.example

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.Circuit
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.model.ThemeMode
import com.example.domain.model.WidgetCardStyle
import com.example.domain.model.WidgetContentOptions
import com.example.widget.FavoritesWidgetRenderer
import com.example.widget.PrimaryFavoriteWidgetProvider
import com.example.widget.ResolvedWidgetSurface
import com.example.widget.WidgetSizeTier
import com.example.widget.WidgetUpdateHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetRenderingAndFavoritesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val now = Instant.parse("2026-12-03T15:30:00Z")
    private val zoneId = ZoneId.of("America/Havana")

    private fun sampleSnapshot(): ScheduleSnapshot {
        val group = ScheduleGroup(
            id = "grp_1",
            name = "Grupo 1",
            serviceDurationMinutes = 240,
            outageDurationMinutes = 720,
            referenceEpochMillis = now.minusSeconds(3600).toEpochMilli(),
            phaseOffsetMinutes = 0,
            isActive = true
        )
        val circuits = listOf(
            Circuit(
                code = "A210",
                customName = "Micro 70 Residencial Norte",
                comment = "Zona hospital y reparto universitario",
                groupId = "grp_1",
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                isFavorite = true,
                isPrimaryHome = true
            ),
            Circuit(
                code = "A060",
                customName = "Centro Histórico",
                comment = "Boulevard y parque central",
                groupId = "grp_1",
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                isFavorite = true,
                isPrimaryHome = false
            ),
            Circuit(
                code = "B105",
                customName = "La Fe",
                comment = "",
                groupId = null,
                scheduleType = ScheduleType.NONE,
                isActive = true,
                isFavorite = true,
                isPrimaryHome = false
            ),
            Circuit(
                code = "C300",
                customName = "No favorito",
                comment = "Oculto del widget de favoritos",
                groupId = "grp_1",
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                isFavorite = false,
                isPrimaryHome = false
            )
        )
        return ScheduleSnapshot(
            circuits = circuits,
            groups = listOf(group),
            cycles = emptyList(),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )
    }

    @Test
    fun `single circuit widget RemoteViews apply cleanly across all tiers and surfaces without exceptions`() {
        val snapshot = sampleSnapshot()
        val sizes = listOf(
            120 to 72,   // SMALL
            180 to 112,  // COMPACT
            280 to 190   // LARGE
        )
        val surfaces = listOf(
            ResolvedWidgetSurface.LIGHT,
            ResolvedWidgetSurface.DARK,
            ResolvedWidgetSurface.LIGHT_ACRYLIC,
            ResolvedWidgetSurface.DARK_ACRYLIC,
            ResolvedWidgetSurface.LIGHT_TRANSPARENT,
            ResolvedWidgetSurface.TRANSPARENT
        )

        sizes.forEach { (w, h) ->
            surfaces.forEach { surface ->
                val options = Bundle().apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
                }
                val rv = WidgetUpdateHelper.buildCircuitRemoteViews(
                    context = context,
                    appWidgetId = 10 + w + surface.ordinal,
                    options = options,
                    surface = surface,
                    circuitCode = "A210",
                    snapshot = snapshot,
                    now = now,
                    zoneId = zoneId,
                    use24h = false,
                    providerClass = PrimaryFavoriteWidgetProvider::class.java
                )
                val parent = FrameLayout(context)
                val inflated = rv.apply(context, parent)
                assertNotNull(inflated.findViewById<View>(R.id.widget_root))
                assertNotNull(inflated.findViewById<View>(R.id.widget_refresh_button))
                val title = inflated.findViewById<TextView>(R.id.widget_circuit_title)
                assertNotNull(title)
                assertTrue(title.text.isNotBlank())
                val statusBadge = inflated.findViewById<TextView>(R.id.widget_status_badge)
                assertEquals("CON SERVICIO", statusBadge.text.toString())
            }
        }
    }

    @Test
    fun `resolveCircuitHeaderLines keeps code and short name on one line when wide and splits when narrow`() {
        val wide = WidgetUpdateHelper.resolveCircuitHeaderLines(
            code = "A210",
            customName = "Micro 70",
            availableWidthDp = 240,
            titleTextSizeSp = 15f,
            fontScale = 1f
        )
        assertEquals("A210 – Micro 70", wide.first)
        assertNull(wide.second)

        val narrow = WidgetUpdateHelper.resolveCircuitHeaderLines(
            code = "A210",
            customName = "Micro 70 Residencial Norte Extendido",
            availableWidthDp = 90,
            titleTextSizeSp = 15f,
            fontScale = 1.2f
        )
        assertEquals("A210", narrow.first)
        assertEquals("Micro 70 Residencial Norte Extendido", narrow.second)
    }

    @Test
    fun `narrow compact widget places code, name, and description on separate visible lines`() {
        val snapshot = sampleSnapshot()
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 130)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 130)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 120)
        }
        val rv = WidgetUpdateHelper.buildCircuitRemoteViews(
            context = context,
            appWidgetId = 55,
            options = options,
            surface = ResolvedWidgetSurface.DARK,
            circuitCode = "A210",
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = true,
            providerClass = PrimaryFavoriteWidgetProvider::class.java
        )
        val inflated = rv.apply(context, FrameLayout(context))
        val codeTv = inflated.findViewById<TextView>(R.id.widget_circuit_title)
        val nameTv = inflated.findViewById<TextView>(R.id.widget_circuit_name)
        val descTv = inflated.findViewById<TextView>(R.id.widget_circuit_subtitle)

        assertEquals("A210", codeTv.text.toString())
        assertEquals(View.VISIBLE, nameTv.visibility)
        assertEquals("Micro 70 Residencial Norte", nameTv.text.toString())
        assertEquals(View.VISIBLE, descTv.visibility)
        assertEquals("Zona hospital y reparto universitario", descTv.text.toString())
    }

    @Test
    fun `favorites summary widget renders all favorite circuits sorted with primary home first and applies cleanly`() {
        val snapshot = sampleSnapshot()
        val favorites = FavoritesWidgetRenderer.collectFavoriteCircuits(snapshot)
        assertEquals(listOf("A210", "A060", "B105"), favorites.map { it.code })

        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 220)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 150)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150)
        }
        val paletteSurface = WidgetUpdateHelper.resolveSurfaceStyle(
            WidgetCardStyle.LIGHT,
            ThemeMode.LIGHT,
            isSystemNightMode = false
        )
        assertEquals(ResolvedWidgetSurface.LIGHT, paletteSurface)

        val rv = FavoritesWidgetRenderer.buildRemoteViews(
            context = context,
            appWidgetId = 77,
            options = options,
            palette = com.example.widget.WidgetSurfacePalette(
                cardBgRes = R.drawable.widget_card_bg_light,
                servicePillRes = R.drawable.widget_pill_service,
                outagePillRes = R.drawable.widget_pill_outage,
                unknownPillRes = R.drawable.widget_pill_unknown,
                refreshIconRes = R.drawable.ic_widget_refresh_light,
                titleColor = android.graphics.Color.BLACK,
                secondaryColor = android.graphics.Color.DKGRAY,
                mutedColor = android.graphics.Color.GRAY,
                serviceAccent = android.graphics.Color.GREEN,
                outageAccent = android.graphics.Color.RED,
                unknownAccent = android.graphics.Color.GRAY
            ),
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = false
        )
        val inflated = rv.apply(context, FrameLayout(context))
        val header = inflated.findViewById<TextView>(R.id.widget_favorites_header)
        assertEquals("★ Favoritos (3)", header.text.toString())
        val listContainer = inflated.findViewById<LinearLayout>(R.id.widget_favorites_list)
        assertEquals(3, listContainer.childCount)
        assertEquals(View.GONE, inflated.findViewById<View>(R.id.widget_favorites_empty).visibility)

        val firstLabel = listContainer.getChildAt(0).findViewById<TextView>(R.id.widget_fav_label).text.toString()
        assertTrue(firstLabel.contains("A210"))
    }

    @Test
    fun `favorites summary widget shows empty message when no favorites exist and overflow footer when constrained`() {
        val emptySnapshot = sampleSnapshot().copy(
            circuits = sampleSnapshot().circuits.map { it.copy(isFavorite = false, isPrimaryHome = false) }
        )
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 90)
        }
        val palette = com.example.widget.WidgetSurfacePalette(
            cardBgRes = R.drawable.widget_card_bg_dark,
            servicePillRes = R.drawable.widget_pill_service,
            outagePillRes = R.drawable.widget_pill_outage,
            unknownPillRes = R.drawable.widget_pill_unknown,
            refreshIconRes = R.drawable.ic_widget_refresh_dark,
            titleColor = android.graphics.Color.WHITE,
            secondaryColor = android.graphics.Color.LTGRAY,
            mutedColor = android.graphics.Color.GRAY,
            serviceAccent = android.graphics.Color.GREEN,
            outageAccent = android.graphics.Color.RED,
            unknownAccent = android.graphics.Color.GRAY
        )
        val emptyRv = FavoritesWidgetRenderer.buildRemoteViews(
            context = context,
            appWidgetId = 88,
            options = options,
            palette = palette,
            snapshot = emptySnapshot,
            now = now,
            zoneId = zoneId,
            use24h = true
        )
        val emptyInflated = emptyRv.apply(context, FrameLayout(context))
        assertEquals(View.VISIBLE, emptyInflated.findViewById<View>(R.id.widget_favorites_empty).visibility)
        assertEquals(View.GONE, emptyInflated.findViewById<View>(R.id.widget_favorites_list).visibility)

        // Many favorites in tiny height -> adds compact "+N favoritos más" row without clipping
        val manyFavs = (1..8).map { idx ->
            Circuit(
                code = "F0$idx",
                customName = "Zona $idx",
                groupId = "grp_1",
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                isFavorite = true
            )
        }
        val crowdedRv = FavoritesWidgetRenderer.buildRemoteViews(
            context = context,
            appWidgetId = 89,
            options = options,
            palette = palette,
            snapshot = sampleSnapshot().copy(circuits = manyFavs),
            now = now,
            zoneId = zoneId,
            use24h = true
        )
        val crowdedInflated = crowdedRv.apply(context, FrameLayout(context))
        val list = crowdedInflated.findViewById<LinearLayout>(R.id.widget_favorites_list)
        assertTrue(list.childCount in 2..4)
        val lastRowText = list.getChildAt(list.childCount - 1)
            .findViewById<TextView>(R.id.widget_fav_label).text.toString()
        assertTrue(lastRowText.contains("favoritos más"))
    }

    @Test
    fun `resolveEffectiveDimensions adapts width and height for portrait vs landscape`() {
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 240)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 100)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)
        }
        assertEquals(160 to 180, WidgetUpdateHelper.resolveEffectiveDimensions(options, Configuration.ORIENTATION_PORTRAIT))
        assertEquals(240 to 100, WidgetUpdateHelper.resolveEffectiveDimensions(options, Configuration.ORIENTATION_LANDSCAPE))
        assertEquals(WidgetSizeTier.SMALL, WidgetUpdateHelper.resolveWidgetSizeTier(120, 70))
        assertEquals(WidgetSizeTier.LARGE, WidgetUpdateHelper.resolveWidgetSizeTier(160, 180))
    }

    @Test
    fun `single circuit and favorites widgets honor per-widget content visibility options and large fontScale`() {
        val snapshot = sampleSnapshot()
        val largeConfig = Configuration(context.resources.configuration).apply {
            fontScale = 1.5f
        }
        val scaledContext = context.createConfigurationContext(largeConfig)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 260)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)
        }
        val hiddenOptions = WidgetContentOptions(
            showCircuitName = false,
            showDetails = false,
            showStatusBadge = false,
            showRemainingTime = false,
            showNextChange = false,
            showCurrentPeriod = false,
            showUpdateTimeAndRefresh = false,
            showFavoriteNames = false,
            showFavoriteRemaining = false,
            showFavoritesHeaderTime = false
        )

        val circuitRv = WidgetUpdateHelper.buildCircuitRemoteViews(
            context = scaledContext,
            appWidgetId = 101,
            options = options,
            surface = ResolvedWidgetSurface.DARK_ACRYLIC,
            circuitCode = "A210",
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = false,
            providerClass = PrimaryFavoriteWidgetProvider::class.java,
            content = hiddenOptions
        )
        val inflatedCircuit = circuitRv.apply(scaledContext, FrameLayout(scaledContext))
        assertEquals("A210", inflatedCircuit.findViewById<TextView>(R.id.widget_circuit_title).text.toString())
        assertEquals(View.GONE, inflatedCircuit.findViewById<View>(R.id.widget_circuit_name).visibility)
        assertEquals(View.GONE, inflatedCircuit.findViewById<View>(R.id.widget_circuit_subtitle).visibility)
        assertEquals(View.GONE, inflatedCircuit.findViewById<View>(R.id.widget_status_badge).visibility)
        assertEquals(View.GONE, inflatedCircuit.findViewById<View>(R.id.widget_remaining).visibility)
        assertEquals(View.GONE, inflatedCircuit.findViewById<View>(R.id.widget_next_change).visibility)
        assertEquals(View.GONE, inflatedCircuit.findViewById<View>(R.id.widget_period_line).visibility)
        assertEquals(View.GONE, inflatedCircuit.findViewById<View>(R.id.widget_updated_at).visibility)
        assertEquals(View.GONE, inflatedCircuit.findViewById<View>(R.id.widget_refresh_button).visibility)

        val favRv = FavoritesWidgetRenderer.buildRemoteViews(
            context = scaledContext,
            appWidgetId = 102,
            options = options,
            palette = WidgetUpdateHelper.surfacePalette(ResolvedWidgetSurface.LIGHT_TRANSPARENT),
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = true,
            content = hiddenOptions
        )
        val inflatedFav = favRv.apply(scaledContext, FrameLayout(scaledContext))
        assertEquals(View.GONE, inflatedFav.findViewById<View>(R.id.widget_updated_at).visibility)
        assertEquals(View.GONE, inflatedFav.findViewById<View>(R.id.widget_refresh_button).visibility)
        val favList = inflatedFav.findViewById<LinearLayout>(R.id.widget_favorites_list)
        assertEquals(3, favList.childCount)
        val firstRow = favList.getChildAt(0)
        val firstRowLabel = firstRow.findViewById<TextView>(R.id.widget_fav_label).text.toString()
        assertTrue(firstRowLabel.contains("A210"))
        assertTrue(!firstRowLabel.contains("Micro 70"))
        assertEquals(View.GONE, firstRow.findViewById<View>(R.id.widget_fav_status).visibility)
    }

    @Test
    fun `small widget abbreviates countdown like 11m instead of Faltan 00 11`() {
        assertEquals("11m", WidgetUpdateHelper.formatAbbreviatedDuration(11L * 60_000L))
        assertEquals("2h 15m", WidgetUpdateHelper.formatAbbreviatedDuration((2 * 60 + 15) * 60_000L))
        assertEquals("3h", WidgetUpdateHelper.formatAbbreviatedDuration(3 * 60 * 60_000L))

        val baseTime = Instant.parse("2026-12-03T15:00:00Z")
        val outageGroup = ScheduleGroup(
            id = "grp_out",
            name = "Grupo Out",
            serviceDurationMinutes = 240,
            outageDurationMinutes = 720,
            // Service was 03:00..07:00 UTC, outage is 07:00..19:00 UTC -> at 18:49:00Z, 11m remain
            referenceEpochMillis = Instant.parse("2026-12-03T03:00:00Z").toEpochMilli(),
            phaseOffsetMinutes = 0,
            isActive = true
        )
        val snap = ScheduleSnapshot(
            circuits = listOf(
                Circuit(
                    code = "A210",
                    customName = "Micro 70",
                    groupId = "grp_out",
                    scheduleType = ScheduleType.ROTATING,
                    isActive = true,
                    isPrimaryHome = true
                )
            ),
            groups = listOf(outageGroup),
            cycles = emptyList(),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 125)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 125)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 76)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 76)
        }
        val testNow = Instant.parse("2026-12-03T18:49:00Z")
        val rv = WidgetUpdateHelper.buildCircuitRemoteViews(
            context = context,
            appWidgetId = 201,
            options = options,
            surface = ResolvedWidgetSurface.DARK,
            circuitCode = "A210",
            snapshot = snap,
            now = testNow,
            zoneId = zoneId,
            use24h = false,
            providerClass = PrimaryFavoriteWidgetProvider::class.java
        )
        val inflated = rv.apply(context, FrameLayout(context))
        val remainingText = inflated.findViewById<TextView>(R.id.widget_remaining).text.toString()
        assertEquals("11m", remainingText)
    }

    @Test
    fun `wide short and wide large widgets rearrange content side by side and favorites uses 2 columns when wide and crowded`() {
        val snapshot = sampleSnapshot()

        // Wide short (300x85) -> uses widget_circuit_wide (two-column horizontal layout)
        val wideShortOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 85)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 85)
        }
        val wideShortRv = WidgetUpdateHelper.buildCircuitRemoteViews(
            context = context,
            appWidgetId = 202,
            options = wideShortOpts,
            surface = ResolvedWidgetSurface.LIGHT,
            circuitCode = "A210",
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = false,
            providerClass = PrimaryFavoriteWidgetProvider::class.java
        )
        val wideShortInflated = wideShortRv.apply(context, FrameLayout(context))
        assertEquals(R.layout.widget_circuit_wide, wideShortRv.layoutId)
        assertEquals("CON SERVICIO", wideShortInflated.findViewById<TextView>(R.id.widget_status_badge).text.toString())
        assertEquals(View.VISIBLE, wideShortInflated.findViewById<View>(R.id.widget_period_line).visibility)

        // Wide large (280x190) -> uses widget_circuit_large_wide (two-column dashboard)
        val wideLargeOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 280)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 190)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 190)
        }
        val wideLargeRv = WidgetUpdateHelper.buildCircuitRemoteViews(
            context = context,
            appWidgetId = 203,
            options = wideLargeOpts,
            surface = ResolvedWidgetSurface.DARK_ACRYLIC,
            circuitCode = "A210",
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = true,
            providerClass = PrimaryFavoriteWidgetProvider::class.java
        )
        val wideLargeInflated = wideLargeRv.apply(context, FrameLayout(context))
        assertEquals(R.layout.widget_circuit_large_wide, wideLargeRv.layoutId)
        assertEquals(View.VISIBLE, wideLargeInflated.findViewById<View>(R.id.widget_next_change).visibility)

        // Wide favorites with 6 items in modest height -> 2-column pair rows
        val sixFavs = (1..6).map { idx ->
            Circuit(
                code = "F0$idx",
                customName = "Circuito $idx",
                groupId = "grp_1",
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                isFavorite = true
            )
        }
        val wideFavOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 280)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 115)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 115)
        }
        val favPairRv = FavoritesWidgetRenderer.buildRemoteViews(
            context = context,
            appWidgetId = 204,
            options = wideFavOpts,
            palette = WidgetUpdateHelper.surfacePalette(ResolvedWidgetSurface.LIGHT),
            snapshot = snapshot.copy(circuits = sixFavs),
            now = now,
            zoneId = zoneId,
            use24h = true
        )
        val favPairInflated = favPairRv.apply(context, FrameLayout(context))
        val favList = favPairInflated.findViewById<LinearLayout>(R.id.widget_favorites_list)
        assertEquals(3, favList.childCount)
        assertNotNull(favList.getChildAt(0).findViewById<View>(R.id.widget_favorite_pair_root))
        assertNotNull(favList.getChildAt(0).findViewById<TextView>(R.id.widget_fav_right_label))
    }
}
