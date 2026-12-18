package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.TextPaint
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduledState
import com.example.domain.model.ThemeMode
import com.example.domain.model.WidgetBackdrop
import com.example.domain.model.WidgetCardStyle
import com.example.domain.model.WidgetContentOptions
import com.example.domain.model.WidgetTheme
import com.example.notifications.ScheduleNotificationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

enum class WidgetSizeTier {
    SMALL,
    COMPACT,
    LARGE
}

internal enum class WidgetLayoutMode {
    MICRO_1X1,
    NARROW_TALL,
    WIDE_MICRO,
    WIDE_SHORT,
    COMPACT,
    LARGE_TALL,
    LARGE_WIDE
}

enum class ResolvedWidgetSurface {
    LIGHT,
    DARK,
    TRANSPARENT,
    LIGHT_ACRYLIC,
    DARK_ACRYLIC,
    LIGHT_TRANSPARENT
}

internal data class WidgetSurfacePalette(
    val cardBgRes: Int,
    val servicePillRes: Int,
    val outagePillRes: Int,
    val unknownPillRes: Int,
    val refreshIconRes: Int,
    val titleColor: Int,
    val secondaryColor: Int,
    val mutedColor: Int,
    val serviceAccent: Int,
    val outageAccent: Int,
    val unknownAccent: Int,
    val useShadowedLayout: Boolean = false
)

object WidgetUpdateHelper {

    const val ACTION_WIDGET_REFRESH = "com.example.ACTION_WIDGET_REFRESH"

    fun resolveWidgetSizeTier(minWidthDp: Int, minHeightDp: Int): WidgetSizeTier = when {
        minHeightDp > 0 && minHeightDp < 96 -> WidgetSizeTier.SMALL
        minWidthDp > 0 && minWidthDp < 152 -> WidgetSizeTier.SMALL
        minHeightDp >= 158 || (minWidthDp >= 250 && minHeightDp >= 120) -> WidgetSizeTier.LARGE
        else -> WidgetSizeTier.COMPACT
    }

    internal fun resolveCircuitLayoutMode(effW: Int, effH: Int, tier: WidgetSizeTier): WidgetLayoutMode = when {
        effW < 100 && effH < 92 -> WidgetLayoutMode.MICRO_1X1
        effW < 165 && effH >= 92 -> WidgetLayoutMode.NARROW_TALL
        effW < 215 && effH < 92 -> WidgetLayoutMode.WIDE_MICRO
        effW >= 215 && effH < 115 -> WidgetLayoutMode.WIDE_SHORT
        effW >= 215 && effH >= 115 -> WidgetLayoutMode.LARGE_WIDE
        tier == WidgetSizeTier.LARGE || effH >= 158 -> WidgetLayoutMode.LARGE_TALL
        else -> WidgetLayoutMode.COMPACT
    }

    fun formatAbbreviatedDuration(millis: Long): String {
        val totalMinutes = (millis.coerceAtLeast(0L) + 59_999L) / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun resolveEffectiveDimensions(options: Bundle, orientation: Int): Pair<Int, Int> {
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180).let { if (it > 0) it else 180 }
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110).let { if (it > 0) it else 110 }
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW).let { if (it > 0) it else minW }
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH).let { if (it > 0) it else minH }
        return if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            maxW to minH
        } else {
            minW to maxH
        }
    }

    internal fun measureTextWidthDp(
        text: String,
        textSizeSp: Float,
        fontScale: Float
    ): Float {
        val scaledSize = textSizeSp * fontScale.coerceIn(0.85f, 1.5f)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textSize = scaledSize
        }
        val measured = paint.measureText(text)
        val estimated = text.length * scaledSize * 0.56f
        return maxOf(measured, estimated)
    }

    internal fun fitTextSizeSp(
        text: String,
        preferredSp: Float,
        minSp: Float,
        availableWidthDp: Float,
        fontScale: Float,
        allowMultiLine: Boolean = false
    ): Float {
        if (text.isBlank() || availableWidthDp <= 0f) return preferredSp
        val target = if (allowMultiLine) {
            text.split(Regex("\\s+")).filter { it.isNotEmpty() }.maxByOrNull { it.length } ?: text
        } else {
            text
        }
        val low = minSp.coerceAtMost(preferredSp)
        var size = preferredSp
        val budget = availableWidthDp * 0.96f
        while (size > low && measureTextWidthDp(target, size, fontScale) > budget) {
            size = (size - 0.5f).coerceAtLeast(low)
        }
        return size
    }

    fun resolveCircuitHeaderLines(
        code: String,
        customName: String,
        availableWidthDp: Int,
        titleTextSizeSp: Float,
        fontScale: Float
    ): Pair<String, String?> {
        val cleanCode = code.trim()
        val cleanName = customName.trim()
        if (cleanName.isEmpty()) return cleanCode to null

        val combined = "$cleanCode – $cleanName"
        val textWidthDp = measureTextWidthDp(combined, titleTextSizeSp, fontScale)
        val safeBudget = (availableWidthDp * 0.94f).coerceAtLeast(36f)
        return if (textWidthDp <= safeBudget) {
            combined to null
        } else {
            cleanCode to cleanName
        }
    }

    internal fun resolvePeriodLine(
        startMillis: Long,
        endMillis: Long,
        use24h: Boolean,
        zoneId: ZoneId,
        availableWidthDp: Int,
        textSizeSp: Float,
        fontScale: Float,
        preferPrefix: Boolean
    ): String? {
        val startPrimary = ScheduleEngine.formatTime(startMillis, use24h, zoneId)
        val endPrimary = ScheduleEngine.formatTime(endMillis, use24h, zoneId)
        val candidates = buildList {
            if (preferPrefix) add("Período: $startPrimary – $endPrimary")
            add("$startPrimary – $endPrimary")
            if (!use24h) {
                val start24 = ScheduleEngine.formatTime24h(startMillis, zoneId)
                val end24 = ScheduleEngine.formatTime24h(endMillis, zoneId)
                add("$start24 – $end24")
            }
        }
        val safeBudget = availableWidthDp * 0.96f
        return candidates.firstOrNull { candidate ->
            measureTextWidthDp(candidate, textSizeSp, fontScale) <= safeBudget
        } ?: candidates.lastOrNull { candidate ->
            measureTextWidthDp(candidate, 8.5f, fontScale) <= safeBudget
        } ?: "$startPrimary – $endPrimary"
    }

    internal fun resolveNextChangeLine(
        isService: Boolean,
        targetMillis: Long?,
        use24h: Boolean,
        zoneId: ZoneId,
        availableWidthDp: Int,
        textSizeSp: Float,
        fontScale: Float,
        compactOnly: Boolean
    ): String? {
        if (targetMillis == null) {
            val fallback = if (compactOnly) "Próx.: --" else "Próx.: Sin datos"
            return if (measureTextWidthDp(fallback, 8.5f, fontScale) <= availableWidthDp) fallback else "Próx.: --"
        }
        val timePrimary = ScheduleEngine.formatTime(targetMillis, use24h, zoneId)
        val time24 = ScheduleEngine.formatTime24h(targetMillis, zoneId)
        val candidates = buildList {
            add("Próx.: $timePrimary")
            if (!use24h) add("Próx.: $time24")
        }
        val safeBudget = availableWidthDp * 0.96f
        return candidates.firstOrNull { candidate ->
            measureTextWidthDp(candidate, textSizeSp, fontScale) <= safeBudget
        } ?: candidates.lastOrNull { candidate ->
            measureTextWidthDp(candidate, 8.5f, fontScale) <= safeBudget
        } ?: "Próx.: $time24"
    }

    fun resolveSurfaceStyle(
        requestedStyle: WidgetCardStyle,
        appThemeMode: ThemeMode,
        isSystemNightMode: Boolean
    ): ResolvedWidgetSurface = when (requestedStyle) {
        WidgetCardStyle.LIGHT -> ResolvedWidgetSurface.LIGHT
        WidgetCardStyle.DARK -> ResolvedWidgetSurface.DARK
        WidgetCardStyle.TRANSPARENT -> ResolvedWidgetSurface.TRANSPARENT
        WidgetCardStyle.SYSTEM -> {
            val darkActive = when (appThemeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemNightMode
            }
            if (darkActive) ResolvedWidgetSurface.DARK else ResolvedWidgetSurface.LIGHT
        }
    }

    fun resolveSurface(
        widgetTheme: WidgetTheme,
        backdrop: WidgetBackdrop,
        appThemeMode: ThemeMode,
        isSystemNightMode: Boolean
    ): ResolvedWidgetSurface {
        val darkActive = when (widgetTheme) {
            WidgetTheme.LIGHT -> false
            WidgetTheme.DARK -> true
            WidgetTheme.SYSTEM -> when (appThemeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemNightMode
            }
        }
        return when (backdrop) {
            WidgetBackdrop.SOLID -> if (darkActive) ResolvedWidgetSurface.DARK else ResolvedWidgetSurface.LIGHT
            WidgetBackdrop.ACRYLIC -> if (darkActive) ResolvedWidgetSurface.DARK_ACRYLIC else ResolvedWidgetSurface.LIGHT_ACRYLIC
            WidgetBackdrop.TRANSPARENT -> if (darkActive) ResolvedWidgetSurface.TRANSPARENT else ResolvedWidgetSurface.LIGHT_TRANSPARENT
        }
    }

    suspend fun refreshAllWidgets(context: Context) = withContext(Dispatchers.IO) {
        val appWidgetManager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return@withContext
        val primaryIds = runCatching {
            appWidgetManager.getAppWidgetIds(ComponentName(context, PrimaryFavoriteWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
        val configurableIds = runCatching {
            appWidgetManager.getAppWidgetIds(ComponentName(context, ConfigurableCircuitWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
        val favoritesIds = runCatching {
            appWidgetManager.getAppWidgetIds(ComponentName(context, FavoritesSummaryWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))

        val loadedData = runCatching {
            val db = AppDatabase.getInstance(context)
            val prefsRepo = UserPreferencesRepository(context)
            val repo = LuzIslaRepository(db, prefsRepo)
            val prefs = prefsRepo.getSnapshot()
            val snapshot = repo.getCurrentSnapshot()
            prefs to snapshot
        }.getOrNull()

        if (loadedData == null) {
            primaryIds.forEach { widgetId ->
                appWidgetManager.updateAppWidget(
                    widgetId,
                    buildSafeFallbackRemoteViews(context, widgetId, PrimaryFavoriteWidgetProvider::class.java)
                )
            }
            configurableIds.forEach { widgetId ->
                appWidgetManager.updateAppWidget(
                    widgetId,
                    buildSafeFallbackRemoteViews(context, widgetId, ConfigurableCircuitWidgetProvider::class.java)
                )
            }
            favoritesIds.forEach { widgetId ->
                appWidgetManager.updateAppWidget(
                    widgetId,
                    buildSafeFallbackRemoteViews(
                        context,
                        widgetId,
                        FavoritesSummaryWidgetProvider::class.java,
                        isFavoritesSummary = true
                    )
                )
            }
            return@withContext
        }

        val (prefs, snapshot) = loadedData
        val now = Instant.now()
        val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
        val use24h = prefs.use24HourFormat
        val isSystemNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val activeCircuits = snapshot.circuits.filter { it.isActive }
        val primaryCircuit = activeCircuits.firstOrNull { it.isPrimaryHome }
            ?: activeCircuits.firstOrNull { it.isFavorite }
            ?: activeCircuits.firstOrNull()

        val primaryHomeCircuit = activeCircuits.firstOrNull { it.isPrimaryHome }
        val primaryHomeState = primaryHomeCircuit?.let {
            runCatching { ScheduleEngine.evaluateCircuit(it, snapshot, now, zoneId).state }.getOrNull()
        }
        runCatching {
            LauncherIconManager.syncLauncherIcon(
                context = context,
                dynamicEnabled = prefs.dynamicLauncherIconEnabled,
                primaryHomeState = primaryHomeState
            )
        }

        if (primaryIds.isEmpty() && configurableIds.isEmpty() && favoritesIds.isEmpty()) return@withContext

        primaryIds.forEach { widgetId ->
            val views = runCatching {
                val options = appWidgetManager.getAppWidgetOptions(widgetId)
                val instanceConfig = prefs.effectiveWidgetConfig(widgetId)
                val surface = resolveSurface(
                    widgetTheme = instanceConfig.theme,
                    backdrop = instanceConfig.backdrop,
                    appThemeMode = prefs.themeMode,
                    isSystemNightMode = isSystemNight
                )
                buildCircuitResponsiveRemoteViews(
                    context = context,
                    appWidgetId = widgetId,
                    options = options,
                    surface = surface,
                    circuitCode = primaryCircuit?.code,
                    snapshot = snapshot,
                    now = now,
                    zoneId = zoneId,
                    use24h = use24h,
                    providerClass = PrimaryFavoriteWidgetProvider::class.java,
                    content = instanceConfig.content
                )
            }.getOrElse {
                buildSafeFallbackRemoteViews(context, widgetId, PrimaryFavoriteWidgetProvider::class.java)
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }

        configurableIds.forEach { widgetId ->
            val views = runCatching {
                val selectedCode = prefs.widgetCircuitMap[widgetId] ?: primaryCircuit?.code
                val options = appWidgetManager.getAppWidgetOptions(widgetId)
                val instanceConfig = prefs.effectiveWidgetConfig(widgetId)
                val surface = resolveSurface(
                    widgetTheme = instanceConfig.theme,
                    backdrop = instanceConfig.backdrop,
                    appThemeMode = prefs.themeMode,
                    isSystemNightMode = isSystemNight
                )
                buildCircuitResponsiveRemoteViews(
                    context = context,
                    appWidgetId = widgetId,
                    options = options,
                    surface = surface,
                    circuitCode = selectedCode,
                    snapshot = snapshot,
                    now = now,
                    zoneId = zoneId,
                    use24h = use24h,
                    providerClass = ConfigurableCircuitWidgetProvider::class.java,
                    content = instanceConfig.content
                )
            }.getOrElse {
                buildSafeFallbackRemoteViews(context, widgetId, ConfigurableCircuitWidgetProvider::class.java)
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }

        favoritesIds.forEach { widgetId ->
            val views = runCatching {
                val options = appWidgetManager.getAppWidgetOptions(widgetId)
                val instanceConfig = prefs.effectiveWidgetConfig(widgetId)
                val surface = resolveSurface(
                    widgetTheme = instanceConfig.theme,
                    backdrop = instanceConfig.backdrop,
                    appThemeMode = prefs.themeMode,
                    isSystemNightMode = isSystemNight
                )
                FavoritesWidgetRenderer.buildResponsiveRemoteViews(
                    context = context,
                    appWidgetId = widgetId,
                    options = options,
                    palette = surfacePalette(surface),
                    snapshot = snapshot,
                    now = now,
                    zoneId = zoneId,
                    use24h = use24h,
                    content = instanceConfig.content
                )
            }.getOrElse {
                buildSafeFallbackRemoteViews(
                    context,
                    widgetId,
                    FavoritesSummaryWidgetProvider::class.java,
                    isFavoritesSummary = true
                )
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    internal val CIRCUIT_RESPONSIVE_BREAKPOINTS: List<Pair<Int, Int>> = listOf(
        56 to 52,
        118 to 56,
        155 to 64,
        96 to 155,
        122 to 220,
        152 to 122,
        230 to 66,
        320 to 72,
        168 to 215,
        230 to 132,
        320 to 145,
        250 to 215,
        330 to 235
    )

    internal fun buildCircuitResponsiveSizeMap(
        context: Context,
        appWidgetId: Int,
        options: Bundle,
        surface: ResolvedWidgetSurface,
        circuitCode: String?,
        snapshot: ScheduleSnapshot,
        now: Instant,
        zoneId: ZoneId,
        use24h: Boolean,
        providerClass: Class<*>,
        content: WidgetContentOptions = WidgetContentOptions()
    ): Map<SizeF, RemoteViews> {
        val orientation = context.resources.configuration.orientation
        val (currentW, currentH) = resolveEffectiveDimensions(options, orientation)
        val sizeCandidates = LinkedHashSet<Pair<Int, Int>>().apply {
            addAll(CIRCUIT_RESPONSIVE_BREAKPOINTS)
            if (CIRCUIT_RESPONSIVE_BREAKPOINTS.none { (bw, bh) ->
                    kotlin.math.abs(bw - currentW) <= 10 && kotlin.math.abs(bh - currentH) <= 10
                }
            ) {
                add(currentW to currentH)
            }
        }
        return buildMap {
            sizeCandidates.forEach { (w, h) ->
                put(
                    SizeF(w.toFloat(), h.toFloat()),
                    buildCircuitRemoteViewsForDimensions(
                        context = context,
                        appWidgetId = appWidgetId,
                        effW = w,
                        effH = h,
                        surface = surface,
                        circuitCode = circuitCode,
                        snapshot = snapshot,
                        now = now,
                        zoneId = zoneId,
                        use24h = use24h,
                        providerClass = providerClass,
                        content = content
                    )
                )
            }
        }
    }

    internal fun buildCircuitResponsiveRemoteViews(
        context: Context,
        appWidgetId: Int,
        options: Bundle,
        surface: ResolvedWidgetSurface,
        circuitCode: String?,
        snapshot: ScheduleSnapshot,
        now: Instant,
        zoneId: ZoneId,
        use24h: Boolean,
        providerClass: Class<*>,
        content: WidgetContentOptions = WidgetContentOptions()
    ): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizeMap = buildCircuitResponsiveSizeMap(
                context = context,
                appWidgetId = appWidgetId,
                options = options,
                surface = surface,
                circuitCode = circuitCode,
                snapshot = snapshot,
                now = now,
                zoneId = zoneId,
                use24h = use24h,
                providerClass = providerClass,
                content = content
            )
            if (sizeMap.isNotEmpty()) {
                return RemoteViews(sizeMap)
            }
        }
        return buildCircuitRemoteViews(
            context = context,
            appWidgetId = appWidgetId,
            options = options,
            surface = surface,
            circuitCode = circuitCode,
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = use24h,
            providerClass = providerClass,
            content = content
        )
    }

    internal fun buildCircuitRemoteViews(
        context: Context,
        appWidgetId: Int,
        options: Bundle,
        surface: ResolvedWidgetSurface,
        circuitCode: String?,
        snapshot: ScheduleSnapshot,
        now: Instant,
        zoneId: ZoneId,
        use24h: Boolean,
        providerClass: Class<*>,
        content: WidgetContentOptions = WidgetContentOptions()
    ): RemoteViews {
        val orientation = context.resources.configuration.orientation
        val (effW, effH) = resolveEffectiveDimensions(options, orientation)
        return buildCircuitRemoteViewsForDimensions(
            context = context,
            appWidgetId = appWidgetId,
            effW = effW,
            effH = effH,
            surface = surface,
            circuitCode = circuitCode,
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = use24h,
            providerClass = providerClass,
            content = content
        )
    }

    internal fun buildCircuitRemoteViewsForDimensions(
        context: Context,
        appWidgetId: Int,
        effW: Int,
        effH: Int,
        surface: ResolvedWidgetSurface,
        circuitCode: String?,
        snapshot: ScheduleSnapshot,
        now: Instant,
        zoneId: ZoneId,
        use24h: Boolean,
        providerClass: Class<*>,
        content: WidgetContentOptions = WidgetContentOptions()
    ): RemoteViews {
        val fontScale = context.resources.configuration.fontScale.coerceIn(0.85f, 1.6f)
        val tier = resolveWidgetSizeTier(effW, effH)
        val layoutMode = resolveCircuitLayoutMode(effW, effH, tier)
        val palette = surfacePalette(surface)

        val layoutId = selectCircuitLayoutId(layoutMode, palette.useShadowedLayout)
        val views = RemoteViews(context.packageName, layoutId)

        views.setInt(R.id.widget_root, "setBackgroundResource", palette.cardBgRes)
        views.setImageViewResource(R.id.widget_refresh_button, palette.refreshIconRes)

        val allowRefreshButton = content.showUpdateTimeAndRefresh
        views.setViewVisibility(
            R.id.widget_refresh_button,
            if (allowRefreshButton) View.VISIBLE else View.GONE
        )
        views.setTextColor(R.id.widget_circuit_title, palette.titleColor)
        views.setTextColor(R.id.widget_circuit_name, palette.titleColor)
        views.setTextColor(R.id.widget_circuit_subtitle, palette.mutedColor)
        views.setTextColor(R.id.widget_period_line, palette.secondaryColor)
        views.setTextColor(R.id.widget_next_change, palette.secondaryColor)
        views.setTextColor(R.id.widget_updated_at, palette.mutedColor)

        val padHDp = when (layoutMode) {
            WidgetLayoutMode.MICRO_1X1 -> 4
            WidgetLayoutMode.WIDE_MICRO -> 8
            WidgetLayoutMode.NARROW_TALL -> if (effW < 115) 7 else 9
            WidgetLayoutMode.WIDE_SHORT -> 10
            WidgetLayoutMode.COMPACT -> 10
            WidgetLayoutMode.LARGE_TALL,
            WidgetLayoutMode.LARGE_WIDE -> if (effW >= 280) 14 else 12
        }
        val padVDp = when (layoutMode) {
            WidgetLayoutMode.MICRO_1X1 -> 4
            WidgetLayoutMode.WIDE_MICRO -> if (effH < 64) 6 else 7
            WidgetLayoutMode.NARROW_TALL -> 9
            WidgetLayoutMode.WIDE_SHORT -> if (effH < 84) 7 else 9
            WidgetLayoutMode.COMPACT -> if (effH < 105) 9 else 11
            WidgetLayoutMode.LARGE_TALL,
            WidgetLayoutMode.LARGE_WIDE -> if (effH >= 200) 14 else 12
        }
        views.setViewPadding(
            R.id.widget_root,
            dpToPx(context, padHDp),
            dpToPx(context, padVDp),
            dpToPx(context, padHDp),
            dpToPx(context, padVDp)
        )

        val typography = computeResponsiveTypography(
            layoutMode = layoutMode,
            widthDp = effW,
            heightDp = effH,
            fontScale = fontScale
        )

        var usesDotOnly = layoutMode == WidgetLayoutMode.MICRO_1X1

        val circuit = circuitCode?.let { code ->
            snapshot.circuits.firstOrNull { it.code.equals(code, ignoreCase = true) }
        }

        var hasSplitName = false
        var hasSubtitle = false

        var titleTextForFit = ""
        var nameTextForFit = ""
        var subtitleTextForFit = ""
        var badgeTextForFit = "SIN CONFIGURAR"
        var remainingTextForFit = ""
        var periodTextForFit = ""
        var nextTextForFit = ""
        var updatedTextForFit = ""
        var headerAvailDp = (effW - (padHDp * 2)).toFloat()
        var innerAvailDp = (effW - (padHDp * 2)).toFloat()
        var remainingAvailDp = innerAvailDp
        var badgeAvailDp = innerAvailDp
        var periodAvailDp = innerAvailDp
        var nextAvailDp = innerAvailDp
        var updatedAvailDp = innerAvailDp

        val shortTime = ScheduleEngine.formatTime(now.toEpochMilli(), use24h, zoneId)
        val compactTime = ScheduleEngine.formatTime24h(now.toEpochMilli(), zoneId)
        val updatedLabel = when {
            layoutMode == WidgetLayoutMode.MICRO_1X1 -> compactTime
            effW < 185 -> compactTime
            effW >= 270 -> "Act. $shortTime"
            else -> shortTime
        }
        val showUpdatedAt = content.showUpdateTimeAndRefresh
        if (showUpdatedAt) {
            views.setViewVisibility(R.id.widget_updated_at, View.VISIBLE)
            views.setTextViewText(R.id.widget_updated_at, updatedLabel)
            updatedTextForFit = updatedLabel
        } else {
            views.setViewVisibility(R.id.widget_updated_at, View.GONE)
        }

        val refreshReserveDp = if (allowRefreshButton) {
            when (layoutMode) {
                WidgetLayoutMode.MICRO_1X1 -> 17f
                WidgetLayoutMode.WIDE_MICRO,
                WidgetLayoutMode.NARROW_TALL -> 23f
                WidgetLayoutMode.WIDE_SHORT,
                WidgetLayoutMode.COMPACT -> 26f
                else -> 30f
            }
        } else 0f
        val updatedReserveDp = if (showUpdatedAt) {
            measureTextWidthDp(updatedLabel, typography.updatedSp, fontScale) + 6f
        } else 0f
        updatedAvailDp = if (layoutMode == WidgetLayoutMode.MICRO_1X1) {
            (effW - padHDp * 2 - refreshReserveDp - 24f).coerceAtLeast(18f)
        } else {
            (effW - padHDp * 2 - refreshReserveDp - 44f).coerceAtLeast(28f)
        }

        if (circuit == null) {
            titleTextForFit = if (layoutMode == WidgetLayoutMode.MICRO_1X1) "--" else "Sin circuitos"
            views.setTextViewText(R.id.widget_circuit_title, titleTextForFit)
            views.setViewVisibility(R.id.widget_circuit_name, View.GONE)
            views.setViewVisibility(R.id.widget_circuit_subtitle, View.GONE)
            bindStatusViews(
                views = views,
                usesDotOnly = usesDotOnly,
                showBadge = content.showStatusBadge,
                state = ScheduledState.UNKNOWN,
                palette = palette,
                unconfigured = true
            )
            views.setViewVisibility(
                R.id.widget_remaining,
                if (content.showRemainingTime) View.VISIBLE else View.GONE
            )
            views.setTextColor(R.id.widget_remaining, palette.unknownAccent)
            views.setTextViewText(R.id.widget_remaining, "--")
            remainingTextForFit = "--"
            views.setViewVisibility(R.id.widget_period_line, View.GONE)
            views.setViewVisibility(
                R.id.widget_next_change,
                if (content.showNextChange && layoutMode != WidgetLayoutMode.MICRO_1X1) View.VISIBLE else View.GONE
            )
            nextTextForFit = "Toca para abrir Luz Isla"
            views.setTextViewText(R.id.widget_next_change, nextTextForFit)
        } else {
            val innerWidthDp = (effW - (padHDp * 2)).coerceAtLeast(42)
            innerAvailDp = innerWidthDp.toFloat()
            val topClusterReserveDp = if (layoutMode == WidgetLayoutMode.NARROW_TALL) {
                0f
            } else {
                refreshReserveDp + updatedReserveDp
            }
            val headerWidthDp = when (layoutMode) {
                WidgetLayoutMode.MICRO_1X1 -> (innerWidthDp - refreshReserveDp - updatedReserveDp - 2f).coerceAtLeast(20f).roundToInt()
                else -> (innerWidthDp - topClusterReserveDp).coerceAtLeast(44f).roundToInt()
            }
            headerAvailDp = if (layoutMode == WidgetLayoutMode.NARROW_TALL) innerWidthDp.toFloat() else headerWidthDp.toFloat()

            if (layoutMode == WidgetLayoutMode.MICRO_1X1) {
                titleTextForFit = circuit.code
                views.setTextViewText(R.id.widget_circuit_title, titleTextForFit)
                views.setViewVisibility(R.id.widget_circuit_name, View.GONE)
                views.setViewVisibility(R.id.widget_circuit_subtitle, View.GONE)
            } else {
                val (titleLine, splitNameLine) = if (content.showCircuitName) {
                    resolveCircuitHeaderLines(
                        code = circuit.code,
                        customName = circuit.customName,
                        availableWidthDp = headerAvailDp.roundToInt(),
                        titleTextSizeSp = typography.titleSp,
                        fontScale = fontScale
                    )
                } else {
                    circuit.code to null
                }
                titleTextForFit = titleLine
                views.setTextViewText(R.id.widget_circuit_title, titleTextForFit)
                if (splitNameLine != null) {
                    hasSplitName = true
                    nameTextForFit = splitNameLine
                    views.setViewVisibility(R.id.widget_circuit_name, View.VISIBLE)
                    views.setTextViewText(R.id.widget_circuit_name, nameTextForFit)
                } else {
                    views.setViewVisibility(R.id.widget_circuit_name, View.GONE)
                }

                val showSubtitle = content.showDetails && circuit.comment.isNotBlank() && when (layoutMode) {
                    WidgetLayoutMode.MICRO_1X1,
                    WidgetLayoutMode.WIDE_MICRO -> false
                    WidgetLayoutMode.NARROW_TALL -> effH >= 150 && effW >= 100
                    WidgetLayoutMode.WIDE_SHORT -> effH >= 80 && !hasSplitName
                    WidgetLayoutMode.COMPACT -> effH >= 102
                    WidgetLayoutMode.LARGE_TALL,
                    WidgetLayoutMode.LARGE_WIDE -> true
                }
                if (showSubtitle) {
                    hasSubtitle = true
                    subtitleTextForFit = circuit.comment
                    views.setViewVisibility(R.id.widget_circuit_subtitle, View.VISIBLE)
                    views.setTextViewText(R.id.widget_circuit_subtitle, subtitleTextForFit)
                } else {
                    views.setViewVisibility(R.id.widget_circuit_subtitle, View.GONE)
                }
            }

            val eval = ScheduleEngine.evaluateCircuit(circuit, snapshot, now, zoneId)
            val badgeLabel = when (eval.state) {
                ScheduledState.SERVICE_SCHEDULED -> "CON SERVICIO"
                ScheduledState.OUTAGE_SCHEDULED -> "SIN SERVICIO"
                ScheduledState.UNKNOWN -> "SIN INFO"
            }
            badgeTextForFit = badgeLabel
            val minBadgeSp = 8f
            val badgePadDp = 16f
            val fullRemCandidate = eval.remainingMillis?.let { remMillis ->
                when (eval.state) {
                    ScheduledState.SERVICE_SCHEDULED -> "Quedan ${ScheduleEngine.formatDurationHms(remMillis)}"
                    ScheduledState.OUTAGE_SCHEDULED -> "Faltan ${ScheduleEngine.formatDurationHms(remMillis)}"
                    ScheduledState.UNKNOWN -> "Sin info"
                }
            }
            val shortRemCandidate = eval.remainingMillis?.let { formatAbbreviatedDuration(it) }
            val fallbackRemLabel = when (eval.state) {
                ScheduledState.SERVICE_SCHEDULED -> "En servicio"
                ScheduledState.OUTAGE_SCHEDULED -> "Afectado"
                ScheduledState.UNKNOWN -> "Sin info"
            }
            val shortRemText = shortRemCandidate ?: fallbackRemLabel

            // Decide dynamically whether badge + remaining fit side-by-side; otherwise fall back to dot-only
            if (!usesDotOnly && content.showStatusBadge) {
                val minBadgeWidthDp = measureTextWidthDp(badgeLabel, minBadgeSp, fontScale) + badgePadDp
                if (layoutMode == WidgetLayoutMode.NARROW_TALL) {
                    if (minBadgeWidthDp > innerWidthDp * 0.96f) {
                        usesDotOnly = true
                    }
                } else if (content.showRemainingTime) {
                    val minRemWidthDp = measureTextWidthDp(shortRemText, 10f, fontScale) + 6f
                    val rowBudgetDp = if (layoutMode == WidgetLayoutMode.WIDE_SHORT) innerWidthDp * 0.62f else innerWidthDp.toFloat()
                    if (minBadgeWidthDp + minRemWidthDp > rowBudgetDp) {
                        usesDotOnly = true
                    }
                }
            }

            val badgeReserveDp = when {
                !content.showStatusBadge -> 0f
                usesDotOnly -> 14f
                else -> measureTextWidthDp(badgeLabel, typography.badgeSp, fontScale) + badgePadDp
            }
            badgeAvailDp = when {
                usesDotOnly -> 12f
                layoutMode == WidgetLayoutMode.NARROW_TALL -> innerWidthDp - badgePadDp
                layoutMode == WidgetLayoutMode.WIDE_SHORT -> (innerWidthDp * 0.44f - badgePadDp).coerceAtLeast(52f)
                else -> (innerWidthDp - (if (content.showRemainingTime) measureTextWidthDp(shortRemText, 12f, fontScale) + 8f else 0f) - badgePadDp).coerceAtLeast(52f)
            }
            remainingAvailDp = when (layoutMode) {
                WidgetLayoutMode.MICRO_1X1 -> (innerWidthDp - 14f).coerceAtLeast(24f)
                WidgetLayoutMode.NARROW_TALL -> innerWidthDp.toFloat()
                WidgetLayoutMode.WIDE_SHORT -> (innerWidthDp * 0.56f - badgeReserveDp - 6f).coerceAtLeast(36f)
                else -> (innerWidthDp - badgeReserveDp - 8f).coerceAtLeast(42f)
            }

            val remainingBudgetDp = when (layoutMode) {
                WidgetLayoutMode.MICRO_1X1,
                WidgetLayoutMode.WIDE_MICRO -> 0f // Always abbreviated ("11m", "2h 15m")
                WidgetLayoutMode.NARROW_TALL -> if (effW < 140) (innerWidthDp - 4f) else 0f
                WidgetLayoutMode.WIDE_SHORT -> 0f
                WidgetLayoutMode.COMPACT -> (innerWidthDp - badgeReserveDp - 10f).coerceAtLeast(44f)
                WidgetLayoutMode.LARGE_TALL,
                WidgetLayoutMode.LARGE_WIDE -> (innerWidthDp - badgeReserveDp - 14f).coerceAtLeast(70f)
            }
            val formattedRemaining = if (fullRemCandidate != null) {
                if (remainingBudgetDp <= 0f ||
                    measureTextWidthDp(fullRemCandidate, typography.remainingSp, fontScale) > remainingBudgetDp
                ) {
                    shortRemCandidate
                } else {
                    fullRemCandidate
                }
            } else {
                null
            }

            val (accentColor, remainingText) = when (eval.state) {
                ScheduledState.SERVICE_SCHEDULED -> palette.serviceAccent to (formattedRemaining ?: "En servicio")
                ScheduledState.OUTAGE_SCHEDULED -> palette.outageAccent to (formattedRemaining ?: "Afectado")
                ScheduledState.UNKNOWN -> palette.unknownAccent to "Sin info"
            }
            remainingTextForFit = remainingText

            bindStatusViews(
                views = views,
                usesDotOnly = usesDotOnly,
                showBadge = content.showStatusBadge,
                state = eval.state,
                palette = palette,
                unconfigured = false
            )

            views.setViewVisibility(
                R.id.widget_remaining,
                if (content.showRemainingTime) View.VISIBLE else View.GONE
            )
            views.setTextColor(R.id.widget_remaining, accentColor)
            views.setTextViewText(R.id.widget_remaining, remainingText)

            val detailAvailableWidthDp = when (layoutMode) {
                WidgetLayoutMode.WIDE_MICRO -> innerWidthDp
                WidgetLayoutMode.WIDE_SHORT -> (innerWidthDp * 0.42f).roundToInt().coerceAtLeast(64)
                WidgetLayoutMode.LARGE_WIDE -> (innerWidthDp * 0.48f).roundToInt().coerceAtLeast(90)
                else -> innerWidthDp
            }
            nextAvailDp = detailAvailableWidthDp.toFloat()

            val allowNextChange = content.showNextChange && when (layoutMode) {
                WidgetLayoutMode.MICRO_1X1 -> false
                WidgetLayoutMode.WIDE_MICRO -> effH >= 72 && effW >= 140
                WidgetLayoutMode.NARROW_TALL -> effH >= 135
                else -> true
            }
            val nextTargetMillis = when {
                eval.state == ScheduledState.SERVICE_SCHEDULED -> eval.currentIntervalEndMillis
                else -> eval.nextServiceStartMillis
            }
            val nextLine = if (allowNextChange) {
                resolveNextChangeLine(
                    isService = eval.state == ScheduledState.SERVICE_SCHEDULED,
                    targetMillis = nextTargetMillis,
                    use24h = use24h,
                    zoneId = zoneId,
                    availableWidthDp = detailAvailableWidthDp,
                    textSizeSp = typography.nextSp,
                    fontScale = fontScale,
                    compactOnly = layoutMode == WidgetLayoutMode.NARROW_TALL ||
                        layoutMode == WidgetLayoutMode.WIDE_MICRO ||
                        layoutMode == WidgetLayoutMode.WIDE_SHORT ||
                        effW < 210
                )
            } else {
                null
            }
            if (nextLine != null) {
                nextTextForFit = nextLine
                views.setViewVisibility(R.id.widget_next_change, View.VISIBLE)
                views.setTextViewText(R.id.widget_next_change, nextLine)
            } else {
                views.setViewVisibility(R.id.widget_next_change, View.GONE)
            }

            val allowPeriodInLayout = content.showCurrentPeriod && when (layoutMode) {
                WidgetLayoutMode.MICRO_1X1,
                WidgetLayoutMode.WIDE_MICRO -> false
                WidgetLayoutMode.NARROW_TALL -> effH >= 165
                WidgetLayoutMode.WIDE_SHORT -> effW >= 265 && effH >= 64
                WidgetLayoutMode.COMPACT -> effH >= 112
                WidgetLayoutMode.LARGE_TALL,
                WidgetLayoutMode.LARGE_WIDE -> true
            }
            val periodWidthDp = when (layoutMode) {
                WidgetLayoutMode.WIDE_SHORT -> (innerWidthDp * 0.40f).roundToInt().coerceAtLeast(60)
                WidgetLayoutMode.LARGE_WIDE -> (innerWidthDp * 0.48f).roundToInt().coerceAtLeast(85)
                else -> innerWidthDp
            }
            periodAvailDp = periodWidthDp.toFloat()
            val periodLine = if (allowPeriodInLayout &&
                eval.currentIntervalStartMillis != null &&
                eval.currentIntervalEndMillis != null
            ) {
                resolvePeriodLine(
                    startMillis = eval.currentIntervalStartMillis,
                    endMillis = eval.currentIntervalEndMillis,
                    use24h = use24h,
                    zoneId = zoneId,
                    availableWidthDp = periodWidthDp,
                    textSizeSp = typography.periodSp,
                    fontScale = fontScale,
                    preferPrefix = (layoutMode == WidgetLayoutMode.LARGE_TALL || layoutMode == WidgetLayoutMode.LARGE_WIDE) && effW >= 265
                )
            } else {
                null
            }
            if (periodLine != null) {
                periodTextForFit = periodLine
                views.setViewVisibility(R.id.widget_period_line, View.VISIBLE)
                views.setTextViewText(R.id.widget_period_line, periodLine)
            } else {
                views.setViewVisibility(R.id.widget_period_line, View.GONE)
            }
        }

        val linePenalty = if ((hasSplitName || hasSubtitle) && effH < 120) 0.94f else 1f
        val fittedTitleSp = fitTextSizeSp(
            text = titleTextForFit,
            preferredSp = typography.titleSp * linePenalty,
            minSp = if (layoutMode == WidgetLayoutMode.MICRO_1X1) 7.5f else 9.5f,
            availableWidthDp = headerAvailDp,
            fontScale = fontScale,
            allowMultiLine = layoutMode != WidgetLayoutMode.MICRO_1X1
        )
        val fittedNameSp = fitTextSizeSp(
            text = nameTextForFit,
            preferredSp = typography.nameSp * linePenalty,
            minSp = 9f,
            availableWidthDp = if (layoutMode == WidgetLayoutMode.WIDE_MICRO) innerAvailDp else headerAvailDp,
            fontScale = fontScale,
            allowMultiLine = true
        )
        val fittedSubtitleSp = fitTextSizeSp(
            text = subtitleTextForFit,
            preferredSp = typography.subtitleSp * linePenalty,
            minSp = 8.5f,
            availableWidthDp = innerAvailDp,
            fontScale = fontScale,
            allowMultiLine = true
        )
        val fittedBadgeSp = fitTextSizeSp(
            text = badgeTextForFit,
            preferredSp = typography.badgeSp * linePenalty,
            minSp = 7.5f,
            availableWidthDp = badgeAvailDp,
            fontScale = fontScale,
            allowMultiLine = false
        )
        val fittedRemainingSp = fitTextSizeSp(
            text = remainingTextForFit,
            preferredSp = typography.remainingSp * linePenalty,
            minSp = if (layoutMode == WidgetLayoutMode.MICRO_1X1) 10f else 11f,
            availableWidthDp = remainingAvailDp,
            fontScale = fontScale,
            allowMultiLine = false
        )
        val fittedPeriodSp = fitTextSizeSp(
            text = periodTextForFit,
            preferredSp = typography.periodSp * linePenalty,
            minSp = 8f,
            availableWidthDp = periodAvailDp,
            fontScale = fontScale,
            allowMultiLine = false
        )
        val fittedNextSp = fitTextSizeSp(
            text = nextTextForFit,
            preferredSp = typography.nextSp * linePenalty,
            minSp = 8f,
            availableWidthDp = nextAvailDp,
            fontScale = fontScale,
            allowMultiLine = false
        )
        val fittedUpdatedSp = fitTextSizeSp(
            text = updatedTextForFit,
            preferredSp = typography.updatedSp,
            minSp = if (layoutMode == WidgetLayoutMode.MICRO_1X1) 6.5f else 7.5f,
            availableWidthDp = updatedAvailDp,
            fontScale = fontScale,
            allowMultiLine = false
        )

        applyResponsiveSizes(
            views = views,
            typography = WidgetTypographySpec(
                titleSp = fittedTitleSp,
                nameSp = fittedNameSp,
                subtitleSp = fittedSubtitleSp,
                badgeSp = fittedBadgeSp,
                remainingSp = fittedRemainingSp,
                periodSp = fittedPeriodSp,
                nextSp = fittedNextSp,
                updatedSp = fittedUpdatedSp
            )
        )

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (circuit != null) {
                putExtra(ScheduleNotificationManager.EXTRA_CIRCUIT_CODE, circuit.code)
            }
        }
        val openPi = PendingIntent.getActivity(
            context,
            3000 + appWidgetId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openPi)

        val refreshIntent = Intent(context, providerClass).apply {
            action = ACTION_WIDGET_REFRESH
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val refreshPi = PendingIntent.getBroadcast(
            context,
            4000 + appWidgetId,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_refresh_button, refreshPi)

        return views
    }

    private fun selectCircuitLayoutId(layoutMode: WidgetLayoutMode, useTransparentShadowed: Boolean): Int =
        if (useTransparentShadowed) {
            when (layoutMode) {
                WidgetLayoutMode.MICRO_1X1 -> R.layout.widget_circuit_micro_1x1_transparent
                WidgetLayoutMode.NARROW_TALL -> R.layout.widget_circuit_narrow_tall_transparent
                WidgetLayoutMode.WIDE_MICRO -> R.layout.widget_circuit_wide_micro_transparent
                WidgetLayoutMode.WIDE_SHORT -> R.layout.widget_circuit_wide_transparent
                WidgetLayoutMode.COMPACT -> R.layout.widget_circuit_compact_transparent
                WidgetLayoutMode.LARGE_TALL -> R.layout.widget_circuit_large_transparent
                WidgetLayoutMode.LARGE_WIDE -> R.layout.widget_circuit_large_wide_transparent
            }
        } else {
            when (layoutMode) {
                WidgetLayoutMode.MICRO_1X1 -> R.layout.widget_circuit_micro_1x1
                WidgetLayoutMode.NARROW_TALL -> R.layout.widget_circuit_narrow_tall
                WidgetLayoutMode.WIDE_MICRO -> R.layout.widget_circuit_wide_micro
                WidgetLayoutMode.WIDE_SHORT -> R.layout.widget_circuit_wide
                WidgetLayoutMode.COMPACT -> R.layout.widget_circuit_compact
                WidgetLayoutMode.LARGE_TALL -> R.layout.widget_circuit_large
                WidgetLayoutMode.LARGE_WIDE -> R.layout.widget_circuit_large_wide
            }
        }

    private fun bindStatusViews(
        views: RemoteViews,
        usesDotOnly: Boolean,
        showBadge: Boolean,
        state: ScheduledState,
        palette: WidgetSurfacePalette,
        unconfigured: Boolean
    ) {
        val (dotRes, _, _, pillLabel, pillRes) = when {
            unconfigured -> StatusVisuals(
                R.drawable.widget_dot_unknown,
                palette.unknownAccent,
                "Sin config",
                "SIN CONFIGURAR",
                palette.unknownPillRes
            )
            state == ScheduledState.SERVICE_SCHEDULED -> StatusVisuals(
                R.drawable.widget_dot_service,
                palette.serviceAccent,
                "Con servicio",
                "CON SERVICIO",
                palette.servicePillRes
            )
            state == ScheduledState.OUTAGE_SCHEDULED -> StatusVisuals(
                R.drawable.widget_dot_outage,
                palette.outageAccent,
                "Sin servicio",
                "SIN SERVICIO",
                palette.outagePillRes
            )
            else -> StatusVisuals(
                R.drawable.widget_dot_unknown,
                palette.unknownAccent,
                "Sin info",
                "SIN INFO",
                palette.unknownPillRes
            )
        }

        if (usesDotOnly) {
            views.setViewVisibility(R.id.widget_status_dot, if (showBadge) View.VISIBLE else View.GONE)
            views.setImageViewResource(R.id.widget_status_dot, dotRes)
            views.setViewVisibility(R.id.widget_status_badge, View.GONE)
            views.setTextViewText(R.id.widget_status_badge, pillLabel)
            return
        }

        views.setViewVisibility(R.id.widget_status_dot, View.GONE)
        views.setViewVisibility(R.id.widget_status_badge, if (showBadge) View.VISIBLE else View.GONE)
        views.setInt(R.id.widget_status_badge, "setBackgroundResource", pillRes)
        views.setTextColor(R.id.widget_status_badge, Color.WHITE)
        views.setTextViewText(R.id.widget_status_badge, pillLabel)
    }

    private fun buildSafeFallbackRemoteViews(
        context: Context,
        appWidgetId: Int,
        providerClass: Class<*>,
        isFavoritesSummary: Boolean = false
    ): RemoteViews {
        val layoutId = if (isFavoritesSummary) {
            R.layout.widget_favorites_summary
        } else {
            R.layout.widget_circuit_compact
        }
        val views = RemoteViews(context.packageName, layoutId)
        val openPi = PendingIntent.getActivity(
            context,
            8000 + appWidgetId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openPi)
        val refreshPi = PendingIntent.getBroadcast(
            context,
            9000 + appWidgetId,
            Intent(context, providerClass).apply {
                action = ACTION_WIDGET_REFRESH
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_refresh_button, refreshPi)
        if (isFavoritesSummary) {
            views.setViewVisibility(R.id.widget_favorites_list, View.GONE)
            views.setViewVisibility(R.id.widget_favorites_empty, View.VISIBLE)
            views.setTextViewText(R.id.widget_favorites_empty, "Toca para abrir Luz Isla")
        } else {
            views.setTextViewText(R.id.widget_circuit_title, "Luz Isla")
            views.setTextViewText(R.id.widget_status_badge, "TOCA PARA ABRIR")
            views.setTextViewText(R.id.widget_remaining, "Cargando…")
            views.setTextViewText(R.id.widget_next_change, "Toca para actualizar")
        }
        return views
    }

    private fun computeResponsiveTypography(
        layoutMode: WidgetLayoutMode,
        widthDp: Int,
        heightDp: Int,
        fontScale: Float
    ): WidgetTypographySpec {
        val systemScaleCompensation = when {
            fontScale >= 1.4f -> 0.84f
            fontScale > 1.15f -> 0.90f
            else -> 1f
        }
        return when (layoutMode) {
            WidgetLayoutMode.MICRO_1X1 -> {
                val boost = ((widthDp - 54) / 36f).coerceIn(0f, 1.5f)
                WidgetTypographySpec(
                    titleSp = (10f + boost) * systemScaleCompensation,
                    nameSp = 9.5f * systemScaleCompensation,
                    subtitleSp = 8.5f * systemScaleCompensation,
                    badgeSp = 8.5f * systemScaleCompensation,
                    remainingSp = (13.5f + boost * 1.5f) * systemScaleCompensation,
                    periodSp = 9f * systemScaleCompensation,
                    nextSp = 9f * systemScaleCompensation,
                    updatedSp = (7f + boost * 0.5f) * systemScaleCompensation
                )
            }
            WidgetLayoutMode.WIDE_MICRO -> {
                val boost = ((widthDp - 115) / 70f).coerceIn(0f, 1.5f)
                WidgetTypographySpec(
                    titleSp = (13f + boost) * systemScaleCompensation,
                    nameSp = (11.5f + boost * 0.5f) * systemScaleCompensation,
                    subtitleSp = 10f * systemScaleCompensation,
                    badgeSp = (9f + boost * 0.4f) * systemScaleCompensation,
                    remainingSp = (16f + boost * 1.5f) * systemScaleCompensation,
                    periodSp = 10f * systemScaleCompensation,
                    nextSp = (10f + boost * 0.5f) * systemScaleCompensation,
                    updatedSp = 8.5f * systemScaleCompensation
                )
            }
            WidgetLayoutMode.NARROW_TALL -> {
                val wBoost = ((widthDp - 100) / 45f).coerceIn(0f, 1.5f)
                val hBoost = ((heightDp - 110) / 65f).coerceIn(0f, 2f)
                WidgetTypographySpec(
                    titleSp = (14.5f + wBoost) * systemScaleCompensation,
                    nameSp = (12.5f + wBoost * 0.5f) * systemScaleCompensation,
                    subtitleSp = (10.5f + wBoost * 0.5f) * systemScaleCompensation,
                    badgeSp = (9f + wBoost * 0.6f) * systemScaleCompensation,
                    remainingSp = (18f + wBoost + hBoost * 1.5f) * systemScaleCompensation,
                    periodSp = (10.5f + wBoost * 0.3f) * systemScaleCompensation,
                    nextSp = (11f + wBoost * 0.5f) * systemScaleCompensation,
                    updatedSp = (9f + wBoost * 0.3f) * systemScaleCompensation
                )
            }
            WidgetLayoutMode.WIDE_SHORT -> {
                val wideBoost = ((widthDp - 215) / 75f).coerceIn(0f, 1.8f)
                WidgetTypographySpec(
                    titleSp = (15.5f + wideBoost) * systemScaleCompensation,
                    nameSp = (13f + wideBoost * 0.5f) * systemScaleCompensation,
                    subtitleSp = 10.5f * systemScaleCompensation,
                    badgeSp = (10f + wideBoost * 0.5f) * systemScaleCompensation,
                    remainingSp = (17.5f + wideBoost * 1.5f) * systemScaleCompensation,
                    periodSp = (11f + wideBoost * 0.5f) * systemScaleCompensation,
                    nextSp = (11f + wideBoost * 0.5f) * systemScaleCompensation,
                    updatedSp = 9f * systemScaleCompensation
                )
            }
            WidgetLayoutMode.COMPACT -> {
                val wideBoost = ((widthDp - 150) / 50f).coerceIn(0f, 1.4f)
                val tallBoost = ((heightDp - 105) / 45f).coerceIn(0f, 1.5f)
                WidgetTypographySpec(
                    titleSp = (15f + wideBoost) * systemScaleCompensation,
                    nameSp = (13.5f + wideBoost * 0.5f) * systemScaleCompensation,
                    subtitleSp = 11f * systemScaleCompensation,
                    badgeSp = (10f + wideBoost * 0.5f) * systemScaleCompensation,
                    remainingSp = (17f + wideBoost + tallBoost) * systemScaleCompensation,
                    periodSp = (11f + wideBoost * 0.5f) * systemScaleCompensation,
                    nextSp = (11.5f + wideBoost * 0.5f) * systemScaleCompensation,
                    updatedSp = 9f * systemScaleCompensation
                )
            }
            WidgetLayoutMode.LARGE_TALL,
            WidgetLayoutMode.LARGE_WIDE -> {
                val wBoost = ((widthDp - 200) / 60f).coerceIn(0f, 2.0f)
                val hBoost = ((heightDp - 125) / 60f).coerceIn(0f, 2.0f)
                val scaleBoost = (wBoost + hBoost) * 0.5f
                WidgetTypographySpec(
                    titleSp = (18f + scaleBoost * 1.4f).coerceAtMost(21f) * systemScaleCompensation,
                    nameSp = (15f + scaleBoost * 1.1f).coerceAtMost(17.5f) * systemScaleCompensation,
                    subtitleSp = (12f + scaleBoost * 0.6f).coerceAtMost(13.5f) * systemScaleCompensation,
                    badgeSp = (11f + scaleBoost * 0.6f).coerceAtMost(12.5f) * systemScaleCompensation,
                    remainingSp = (21.5f + scaleBoost * 2.0f).coerceAtMost(26f) * systemScaleCompensation,
                    periodSp = (12f + scaleBoost * 0.7f).coerceAtMost(13.5f) * systemScaleCompensation,
                    nextSp = (12f + scaleBoost * 0.7f).coerceAtMost(13.5f) * systemScaleCompensation,
                    updatedSp = (9.5f + scaleBoost * 0.4f).coerceAtMost(10.5f) * systemScaleCompensation
                )
            }
        }
    }

    private fun applyResponsiveSizes(
        views: RemoteViews,
        typography: WidgetTypographySpec
    ) {
        views.setTextViewTextSize(R.id.widget_circuit_title, TypedValue.COMPLEX_UNIT_SP, typography.titleSp)
        views.setTextViewTextSize(R.id.widget_circuit_name, TypedValue.COMPLEX_UNIT_SP, typography.nameSp)
        views.setTextViewTextSize(R.id.widget_circuit_subtitle, TypedValue.COMPLEX_UNIT_SP, typography.subtitleSp)
        views.setTextViewTextSize(R.id.widget_status_badge, TypedValue.COMPLEX_UNIT_SP, typography.badgeSp)
        views.setTextViewTextSize(R.id.widget_remaining, TypedValue.COMPLEX_UNIT_SP, typography.remainingSp)
        views.setTextViewTextSize(R.id.widget_period_line, TypedValue.COMPLEX_UNIT_SP, typography.periodSp)
        views.setTextViewTextSize(R.id.widget_next_change, TypedValue.COMPLEX_UNIT_SP, typography.nextSp)
        views.setTextViewTextSize(R.id.widget_updated_at, TypedValue.COMPLEX_UNIT_SP, typography.updatedSp)
    }

    internal fun dpToPx(context: Context, dp: Int): Int {
        return (dp * context.resources.displayMetrics.density).roundToInt()
    }

    internal fun compareCodesNaturally(a: String, b: String): Int {
        val left = naturalTokens(a.trim())
        val right = naturalTokens(b.trim())
        val count = minOf(left.size, right.size)
        for (i in 0 until count) {
            val l = left[i]
            val r = right[i]
            val cmp = if (l is Int && r is Int) {
                l.compareTo(r)
            } else {
                l.toString().compareTo(r.toString(), ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return left.size.compareTo(right.size)
    }

    private fun naturalTokens(input: String): List<Any> {
        if (input.isEmpty()) return emptyList()
        val tokens = mutableListOf<Any>()
        var i = 0
        while (i < input.length) {
            val isDigit = input[i].isDigit()
            val start = i
            while (i < input.length && input[i].isDigit() == isDigit) {
                i++
            }
            val part = input.substring(start, i)
            if (isDigit) {
                tokens.add(part.toIntOrNull() ?: part)
            } else {
                tokens.add(part)
            }
        }
        return tokens
    }

    internal fun surfacePalette(surface: ResolvedWidgetSurface): WidgetSurfacePalette = when (surface) {
        ResolvedWidgetSurface.LIGHT -> WidgetSurfacePalette(
            cardBgRes = R.drawable.widget_card_bg_light,
            servicePillRes = R.drawable.widget_pill_service,
            outagePillRes = R.drawable.widget_pill_outage,
            unknownPillRes = R.drawable.widget_pill_unknown,
            refreshIconRes = R.drawable.ic_widget_refresh_light,
            titleColor = Color.parseColor("#0F1F1A"),
            secondaryColor = Color.parseColor("#31443D"),
            mutedColor = Color.parseColor("#60726B"),
            serviceAccent = Color.parseColor("#0B6E4F"),
            outageAccent = Color.parseColor("#C63D2F"),
            unknownAccent = Color.parseColor("#606D76")
        )
        ResolvedWidgetSurface.DARK -> WidgetSurfacePalette(
            cardBgRes = R.drawable.widget_card_bg_dark,
            servicePillRes = R.drawable.widget_pill_service,
            outagePillRes = R.drawable.widget_pill_outage,
            unknownPillRes = R.drawable.widget_pill_unknown,
            refreshIconRes = R.drawable.ic_widget_refresh_dark,
            titleColor = Color.parseColor("#F0F7F4"),
            secondaryColor = Color.parseColor("#C6D8D1"),
            mutedColor = Color.parseColor("#93ACA2"),
            serviceAccent = Color.parseColor("#5AE0A8"),
            outageAccent = Color.parseColor("#FF8F83"),
            unknownAccent = Color.parseColor("#B0C1BA")
        )
        ResolvedWidgetSurface.LIGHT_ACRYLIC -> WidgetSurfacePalette(
            cardBgRes = R.drawable.widget_card_bg_acrylic_light,
            servicePillRes = R.drawable.widget_pill_service_translucent,
            outagePillRes = R.drawable.widget_pill_outage_translucent,
            unknownPillRes = R.drawable.widget_pill_unknown_translucent,
            refreshIconRes = R.drawable.ic_widget_refresh_light,
            titleColor = Color.parseColor("#0F1F1A"),
            secondaryColor = Color.parseColor("#22332D"),
            mutedColor = Color.parseColor("#4A5D56"),
            serviceAccent = Color.parseColor("#0B6E4F"),
            outageAccent = Color.parseColor("#C63D2F"),
            unknownAccent = Color.parseColor("#475569")
        )
        ResolvedWidgetSurface.DARK_ACRYLIC -> WidgetSurfacePalette(
            cardBgRes = R.drawable.widget_card_bg_acrylic_dark,
            servicePillRes = R.drawable.widget_pill_service_translucent,
            outagePillRes = R.drawable.widget_pill_outage_translucent,
            unknownPillRes = R.drawable.widget_pill_unknown_translucent,
            refreshIconRes = R.drawable.ic_widget_refresh_transparent,
            titleColor = Color.parseColor("#FFFFFF"),
            secondaryColor = Color.parseColor("#E2E8F0"),
            mutedColor = Color.parseColor("#CBD5E1"),
            serviceAccent = Color.parseColor("#6EE7B7"),
            outageAccent = Color.parseColor("#FCA5A5"),
            unknownAccent = Color.parseColor("#E2E8F0")
        )
        ResolvedWidgetSurface.LIGHT_TRANSPARENT -> WidgetSurfacePalette(
            cardBgRes = R.drawable.widget_card_bg_light_transparent,
            servicePillRes = R.drawable.widget_pill_service_transparent,
            outagePillRes = R.drawable.widget_pill_outage_transparent,
            unknownPillRes = R.drawable.widget_pill_unknown_transparent,
            refreshIconRes = R.drawable.ic_widget_refresh_light,
            titleColor = Color.parseColor("#0B1411"),
            secondaryColor = Color.parseColor("#1E2D28"),
            mutedColor = Color.parseColor("#334740"),
            serviceAccent = Color.parseColor("#085C42"),
            outageAccent = Color.parseColor("#A92E22"),
            unknownAccent = Color.parseColor("#334155")
        )
        ResolvedWidgetSurface.TRANSPARENT -> WidgetSurfacePalette(
            cardBgRes = R.drawable.widget_card_bg_full_transparent,
            servicePillRes = R.drawable.widget_pill_service_transparent,
            outagePillRes = R.drawable.widget_pill_outage_transparent,
            unknownPillRes = R.drawable.widget_pill_unknown_transparent,
            refreshIconRes = R.drawable.ic_widget_refresh_transparent,
            titleColor = Color.parseColor("#FFFFFF"),
            secondaryColor = Color.parseColor("#F1F5F9"),
            mutedColor = Color.parseColor("#E2E8F0"),
            serviceAccent = Color.parseColor("#6EE7B7"),
            outageAccent = Color.parseColor("#FCA5A5"),
            unknownAccent = Color.parseColor("#E2E8F0"),
            useShadowedLayout = true
        )
    }

    private data class WidgetTypographySpec(
        val titleSp: Float,
        val nameSp: Float,
        val subtitleSp: Float,
        val badgeSp: Float,
        val remainingSp: Float,
        val periodSp: Float,
        val nextSp: Float,
        val updatedSp: Float
    )

    private data class StatusVisuals(
        val dotRes: Int,
        val accentColor: Int,
        val shortLabel: String,
        val pillLabel: String,
        val pillRes: Int
    )
}
