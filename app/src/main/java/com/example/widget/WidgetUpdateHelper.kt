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
import android.os.Bundle
import android.text.TextPaint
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
    SMALL,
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
    val unknownAccent: Int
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
        effW >= 220 && effH >= 115 -> WidgetLayoutMode.LARGE_WIDE
        effW >= 220 && effH < 115 -> WidgetLayoutMode.WIDE_SHORT
        tier == WidgetSizeTier.LARGE -> WidgetLayoutMode.LARGE_TALL
        tier == WidgetSizeTier.COMPACT -> WidgetLayoutMode.COMPACT
        else -> WidgetLayoutMode.SMALL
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
                buildCircuitRemoteViews(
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
                buildCircuitRemoteViews(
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
                FavoritesWidgetRenderer.buildRemoteViews(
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
        val fontScale = context.resources.configuration.fontScale.coerceIn(0.85f, 1.6f)
        val tier = resolveWidgetSizeTier(effW, effH)
        val layoutMode = resolveCircuitLayoutMode(effW, effH, tier)

        val layoutId = when (layoutMode) {
            WidgetLayoutMode.SMALL -> R.layout.widget_circuit_small
            WidgetLayoutMode.WIDE_SHORT -> R.layout.widget_circuit_wide
            WidgetLayoutMode.COMPACT -> R.layout.widget_circuit_compact
            WidgetLayoutMode.LARGE_TALL -> R.layout.widget_circuit_large
            WidgetLayoutMode.LARGE_WIDE -> R.layout.widget_circuit_large_wide
        }
        val views = RemoteViews(context.packageName, layoutId)

        val palette = surfacePalette(surface)
        views.setInt(R.id.widget_root, "setBackgroundResource", palette.cardBgRes)
        views.setImageViewResource(R.id.widget_refresh_button, palette.refreshIconRes)
        views.setViewVisibility(
            R.id.widget_refresh_button,
            if (content.showUpdateTimeAndRefresh) View.VISIBLE else View.GONE
        )
        views.setTextColor(R.id.widget_circuit_title, palette.titleColor)
        views.setTextColor(R.id.widget_circuit_name, palette.titleColor)
        views.setTextColor(R.id.widget_circuit_subtitle, palette.mutedColor)
        views.setTextColor(R.id.widget_period_line, palette.secondaryColor)
        views.setTextColor(R.id.widget_next_change, palette.secondaryColor)
        views.setTextColor(R.id.widget_updated_at, palette.mutedColor)

        val padHDp = when (layoutMode) {
            WidgetLayoutMode.SMALL -> if (effW < 135) 8 else 9
            WidgetLayoutMode.WIDE_SHORT -> 11
            WidgetLayoutMode.COMPACT -> 11
            WidgetLayoutMode.LARGE_TALL,
            WidgetLayoutMode.LARGE_WIDE -> 13
        }
        val padVDp = when (layoutMode) {
            WidgetLayoutMode.SMALL -> if (effH < 78) 6 else 8
            WidgetLayoutMode.WIDE_SHORT -> if (effH < 84) 7 else 9
            WidgetLayoutMode.COMPACT -> if (effH < 105) 9 else 11
            WidgetLayoutMode.LARGE_TALL,
            WidgetLayoutMode.LARGE_WIDE -> 12
        }
        views.setViewPadding(
            R.id.widget_root,
            dpToPx(context, padHDp),
            dpToPx(context, padVDp),
            dpToPx(context, padHDp),
            dpToPx(context, padVDp)
        )

        val circuit = circuitCode?.let { code ->
            snapshot.circuits.firstOrNull { it.code.equals(code, ignoreCase = true) }
        }

        var hasSplitName = false
        var hasSubtitle = false

        if (circuit == null) {
            views.setTextViewText(R.id.widget_circuit_title, "Sin circuitos")
            views.setViewVisibility(R.id.widget_circuit_name, View.GONE)
            views.setViewVisibility(R.id.widget_circuit_subtitle, View.GONE)
            views.setViewVisibility(
                R.id.widget_status_badge,
                if (content.showStatusBadge) View.VISIBLE else View.GONE
            )
            views.setTextViewText(R.id.widget_status_badge, "SIN CONFIGURAR")
            views.setInt(R.id.widget_status_badge, "setBackgroundResource", palette.unknownPillRes)
            views.setViewVisibility(
                R.id.widget_remaining,
                if (content.showRemainingTime) View.VISIBLE else View.GONE
            )
            views.setTextColor(R.id.widget_remaining, palette.unknownAccent)
            views.setTextViewText(R.id.widget_remaining, "--")
            views.setViewVisibility(R.id.widget_period_line, View.GONE)
            views.setViewVisibility(
                R.id.widget_next_change,
                if (content.showNextChange) View.VISIBLE else View.GONE
            )
            views.setTextViewText(R.id.widget_next_change, "Toca para abrir Luz Isla")
            views.setViewVisibility(
                R.id.widget_updated_at,
                if (content.showUpdateTimeAndRefresh) View.VISIBLE else View.GONE
            )
            views.setTextViewText(R.id.widget_updated_at, "Sin conexión requerida")
        } else {
            val refreshWidthDp = if (!content.showUpdateTimeAndRefresh) {
                0
            } else {
                when (layoutMode) {
                    WidgetLayoutMode.SMALL -> 26
                    WidgetLayoutMode.WIDE_SHORT -> 28
                    WidgetLayoutMode.COMPACT -> 30
                    WidgetLayoutMode.LARGE_TALL -> 34
                    WidgetLayoutMode.LARGE_WIDE -> 36
                }
            }
            val headerWidthDp = when (layoutMode) {
                WidgetLayoutMode.WIDE_SHORT -> ((effW - (padHDp * 2)) * 0.54f).roundToInt().coerceAtLeast(80)
                WidgetLayoutMode.LARGE_WIDE -> {
                    val badgeReserve = if (content.showStatusBadge) 90 else 0
                    (effW - (padHDp * 2) - refreshWidthDp - badgeReserve - 12).coerceAtLeast(72)
                }
                else -> (effW - (padHDp * 2) - refreshWidthDp - 4).coerceAtLeast(54)
            }
            val baseTitleSp = when (layoutMode) {
                WidgetLayoutMode.SMALL -> if (effW < 135 || effH < 80) 12.5f else 13.5f
                WidgetLayoutMode.WIDE_SHORT -> if (effW >= 280) 15.5f else 14.5f
                WidgetLayoutMode.COMPACT -> if (effW >= 200) 15f else 14.5f
                WidgetLayoutMode.LARGE_TALL,
                WidgetLayoutMode.LARGE_WIDE -> 17f + ((effW - 240) / 80f).coerceIn(0f, 1.5f)
            }
            val (titleLine, splitNameLine) = if (content.showCircuitName) {
                resolveCircuitHeaderLines(
                    code = circuit.code,
                    customName = circuit.customName,
                    availableWidthDp = headerWidthDp,
                    titleTextSizeSp = baseTitleSp,
                    fontScale = fontScale
                )
            } else {
                circuit.code to null
            }
            views.setTextViewText(R.id.widget_circuit_title, titleLine)
            if (splitNameLine != null) {
                hasSplitName = true
                views.setViewVisibility(R.id.widget_circuit_name, View.VISIBLE)
                views.setTextViewText(R.id.widget_circuit_name, splitNameLine)
            } else {
                views.setViewVisibility(R.id.widget_circuit_name, View.GONE)
            }

            val showSubtitle = content.showDetails && circuit.comment.isNotBlank() && when (layoutMode) {
                WidgetLayoutMode.SMALL -> effH >= 88 || (!hasSplitName && effH >= 74)
                WidgetLayoutMode.WIDE_SHORT -> effH >= 76 || !hasSplitName
                WidgetLayoutMode.COMPACT -> effH >= 80
                WidgetLayoutMode.LARGE_TALL,
                WidgetLayoutMode.LARGE_WIDE -> true
            }
            if (showSubtitle) {
                hasSubtitle = true
                views.setViewVisibility(R.id.widget_circuit_subtitle, View.VISIBLE)
                views.setTextViewText(R.id.widget_circuit_subtitle, circuit.comment)
            } else {
                views.setViewVisibility(R.id.widget_circuit_subtitle, View.GONE)
            }

            val eval = ScheduleEngine.evaluateCircuit(circuit, snapshot, now, zoneId)
            val remainingTextSpEstimate = when (layoutMode) {
                WidgetLayoutMode.SMALL -> 12.5f
                WidgetLayoutMode.WIDE_SHORT -> 16f
                WidgetLayoutMode.COMPACT -> 15.5f
                WidgetLayoutMode.LARGE_TALL,
                WidgetLayoutMode.LARGE_WIDE -> 19.5f
            }
            val remainingBudgetDp = when (layoutMode) {
                WidgetLayoutMode.SMALL -> 0f // Always abbreviate in SMALL widgets
                WidgetLayoutMode.WIDE_SHORT -> ((effW - padHDp * 2) * 0.40f - refreshWidthDp - 8f).coerceAtLeast(48f)
                WidgetLayoutMode.COMPACT -> {
                    val badgeReserve = if (content.showStatusBadge) 84f else 0f
                    (effW - (padHDp * 2) - badgeReserve - 8f).coerceAtLeast(48f)
                }
                WidgetLayoutMode.LARGE_TALL -> (effW - padHDp * 2).toFloat().coerceAtLeast(90f)
                WidgetLayoutMode.LARGE_WIDE -> ((effW - padHDp * 2) * 0.48f - 10f).coerceAtLeast(90f)
            }
            val formattedRemaining = eval.remainingMillis?.let { remMillis ->
                val full = when (eval.state) {
                    ScheduledState.SERVICE_SCHEDULED -> "Quedan ${ScheduleEngine.formatDurationHms(remMillis)}"
                    ScheduledState.OUTAGE_SCHEDULED -> "Faltan ${ScheduleEngine.formatDurationHms(remMillis)}"
                    ScheduledState.UNKNOWN -> "Sin horario"
                }
                val abbreviated = formatAbbreviatedDuration(remMillis)
                if (layoutMode == WidgetLayoutMode.SMALL ||
                    measureTextWidthDp(full, remainingTextSpEstimate, fontScale) > remainingBudgetDp
                ) {
                    abbreviated
                } else {
                    full
                }
            }

            val (badgeText, pillRes, accentColor, remainingText) = when (eval.state) {
                ScheduledState.SERVICE_SCHEDULED -> QuadValue(
                    "CON SERVICIO",
                    palette.servicePillRes,
                    palette.serviceAccent,
                    formattedRemaining ?: "En servicio"
                )
                ScheduledState.OUTAGE_SCHEDULED -> QuadValue(
                    "SIN SERVICIO",
                    palette.outagePillRes,
                    palette.outageAccent,
                    formattedRemaining ?: "Afectado"
                )
                ScheduledState.UNKNOWN -> QuadValue(
                    "SIN INFO",
                    palette.unknownPillRes,
                    palette.unknownAccent,
                    "Sin info"
                )
            }

            views.setViewVisibility(
                R.id.widget_status_badge,
                if (content.showStatusBadge) View.VISIBLE else View.GONE
            )
            views.setTextViewText(R.id.widget_status_badge, badgeText)
            views.setInt(R.id.widget_status_badge, "setBackgroundResource", pillRes)

            views.setViewVisibility(
                R.id.widget_remaining,
                if (content.showRemainingTime) View.VISIBLE else View.GONE
            )
            views.setTextColor(R.id.widget_remaining, accentColor)
            views.setTextViewText(R.id.widget_remaining, remainingText)

            val useShortNextLabel = layoutMode == WidgetLayoutMode.SMALL ||
                layoutMode == WidgetLayoutMode.WIDE_SHORT ||
                effW < 210
            val nextLine = when {
                eval.state == ScheduledState.SERVICE_SCHEDULED && eval.currentIntervalEndMillis != null ->
                    if (useShortNextLabel) {
                        "Corte: ${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
                    } else {
                        "Próxima interrupción: ${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
                    }
                eval.nextServiceStartMillis != null ->
                    if (useShortNextLabel) {
                        "Próx: ${ScheduleEngine.formatTime(eval.nextServiceStartMillis, use24h, zoneId)}"
                    } else {
                        "Próximo servicio: ${ScheduleEngine.formatTime(eval.nextServiceStartMillis, use24h, zoneId)}"
                    }
                else -> if (useShortNextLabel) "Próx: Sin datos" else "Próximo cambio: Sin datos"
            }
            views.setViewVisibility(
                R.id.widget_next_change,
                if (content.showNextChange) View.VISIBLE else View.GONE
            )
            views.setTextViewText(R.id.widget_next_change, nextLine)

            val hideUpdatedAt = !content.showUpdateTimeAndRefresh || when (layoutMode) {
                WidgetLayoutMode.SMALL -> effH < 82 || ((hasSplitName || hasSubtitle) && effH < 104)
                WidgetLayoutMode.WIDE_SHORT -> effH < 72
                WidgetLayoutMode.COMPACT -> effH < 84
                WidgetLayoutMode.LARGE_TALL,
                WidgetLayoutMode.LARGE_WIDE -> false
            }
            if (hideUpdatedAt) {
                views.setViewVisibility(R.id.widget_updated_at, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_updated_at, View.VISIBLE)
                val updatedLabel = if (layoutMode == WidgetLayoutMode.SMALL || layoutMode == WidgetLayoutMode.WIDE_SHORT || effW < 210) {
                    "Act. ${ScheduleEngine.formatTime(now.toEpochMilli(), use24h, zoneId)}"
                } else {
                    "Programado • Act. ${ScheduleEngine.formatTime(now.toEpochMilli(), use24h, zoneId)}"
                }
                views.setTextViewText(R.id.widget_updated_at, updatedLabel)
            }

            val allowPeriodInLayout = when (layoutMode) {
                WidgetLayoutMode.LARGE_TALL,
                WidgetLayoutMode.LARGE_WIDE -> true
                WidgetLayoutMode.COMPACT -> effH >= 104
                WidgetLayoutMode.WIDE_SHORT -> effW >= 250
                WidgetLayoutMode.SMALL -> effH >= 112 && !hasSplitName && !hasSubtitle
            }
            if (content.showCurrentPeriod && allowPeriodInLayout &&
                eval.currentIntervalStartMillis != null && eval.currentIntervalEndMillis != null
            ) {
                views.setViewVisibility(R.id.widget_period_line, View.VISIBLE)
                val periodPrefix = if (layoutMode == WidgetLayoutMode.WIDE_SHORT || layoutMode == WidgetLayoutMode.SMALL) "" else "Período: "
                views.setTextViewText(
                    R.id.widget_period_line,
                    "$periodPrefix${ScheduleEngine.formatTime(eval.currentIntervalStartMillis, use24h, zoneId)} – ${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
                )
            } else {
                views.setViewVisibility(R.id.widget_period_line, View.GONE)
            }
        }

        applyResponsiveSizes(
            views = views,
            layoutMode = layoutMode,
            widthDp = effW,
            heightDp = effH,
            fontScale = fontScale,
            hasExtraHeaderLines = hasSplitName || hasSubtitle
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

    private fun applyResponsiveSizes(
        views: RemoteViews,
        layoutMode: WidgetLayoutMode,
        widthDp: Int,
        heightDp: Int,
        fontScale: Float,
        hasExtraHeaderLines: Boolean
    ) {
        val systemScaleCompensation = when {
            fontScale >= 1.4f -> 0.84f
            fontScale > 1.15f -> 0.90f
            else -> 1f
        }
        val linePenalty = if (hasExtraHeaderLines && heightDp < 120) 0.92f else 1f
        val factor = systemScaleCompensation * linePenalty

        when (layoutMode) {
            WidgetLayoutMode.SMALL -> {
                val tight = heightDp < 84 || widthDp < 135
                views.setTextViewTextSize(R.id.widget_circuit_title, TypedValue.COMPLEX_UNIT_SP, (if (tight) 12f else 13.5f) * factor)
                views.setTextViewTextSize(R.id.widget_circuit_name, TypedValue.COMPLEX_UNIT_SP, (if (tight) 11f else 12f) * factor)
                views.setTextViewTextSize(R.id.widget_circuit_subtitle, TypedValue.COMPLEX_UNIT_SP, (if (tight) 9.5f else 10f) * factor)
                views.setTextViewTextSize(R.id.widget_status_badge, TypedValue.COMPLEX_UNIT_SP, (if (tight) 8.5f else 9.5f) * factor)
                views.setTextViewTextSize(R.id.widget_remaining, TypedValue.COMPLEX_UNIT_SP, (if (tight) 12f else 13.5f) * factor)
                views.setTextViewTextSize(R.id.widget_period_line, TypedValue.COMPLEX_UNIT_SP, 9.5f * factor)
                views.setTextViewTextSize(R.id.widget_next_change, TypedValue.COMPLEX_UNIT_SP, (if (tight) 9.5f else 10.5f) * factor)
                views.setTextViewTextSize(R.id.widget_updated_at, TypedValue.COMPLEX_UNIT_SP, 8.5f * systemScaleCompensation)
            }
            WidgetLayoutMode.WIDE_SHORT -> {
                val wideBoost = if (widthDp >= 285) 1f else 0f
                views.setTextViewTextSize(R.id.widget_circuit_title, TypedValue.COMPLEX_UNIT_SP, (14.5f + wideBoost) * factor)
                views.setTextViewTextSize(R.id.widget_circuit_name, TypedValue.COMPLEX_UNIT_SP, (12.5f + wideBoost * 0.5f) * factor)
                views.setTextViewTextSize(R.id.widget_circuit_subtitle, TypedValue.COMPLEX_UNIT_SP, 10.5f * factor)
                views.setTextViewTextSize(R.id.widget_status_badge, TypedValue.COMPLEX_UNIT_SP, (9.5f + wideBoost * 0.5f) * factor)
                views.setTextViewTextSize(R.id.widget_remaining, TypedValue.COMPLEX_UNIT_SP, (16f + wideBoost * 1.5f) * factor)
                views.setTextViewTextSize(R.id.widget_period_line, TypedValue.COMPLEX_UNIT_SP, (10.5f + wideBoost * 0.5f) * factor)
                views.setTextViewTextSize(R.id.widget_next_change, TypedValue.COMPLEX_UNIT_SP, (11f + wideBoost * 0.5f) * factor)
                views.setTextViewTextSize(R.id.widget_updated_at, TypedValue.COMPLEX_UNIT_SP, 9f * systemScaleCompensation)
            }
            WidgetLayoutMode.COMPACT -> {
                val wideBoost = if (widthDp >= 200) 0.5f else 0f
                val tallBoost = if (heightDp >= 135) 1f else 0f
                views.setTextViewTextSize(R.id.widget_circuit_title, TypedValue.COMPLEX_UNIT_SP, (14.5f + wideBoost) * factor)
                views.setTextViewTextSize(R.id.widget_circuit_name, TypedValue.COMPLEX_UNIT_SP, (13f + wideBoost) * factor)
                views.setTextViewTextSize(R.id.widget_circuit_subtitle, TypedValue.COMPLEX_UNIT_SP, 10.5f * factor)
                views.setTextViewTextSize(R.id.widget_status_badge, TypedValue.COMPLEX_UNIT_SP, (10f + wideBoost * 0.5f) * factor)
                views.setTextViewTextSize(R.id.widget_remaining, TypedValue.COMPLEX_UNIT_SP, (15f + wideBoost + tallBoost) * factor)
                views.setTextViewTextSize(R.id.widget_period_line, TypedValue.COMPLEX_UNIT_SP, 11f * factor)
                views.setTextViewTextSize(R.id.widget_next_change, TypedValue.COMPLEX_UNIT_SP, 11.5f * factor)
                views.setTextViewTextSize(R.id.widget_updated_at, TypedValue.COMPLEX_UNIT_SP, 9.5f * systemScaleCompensation)
            }
            WidgetLayoutMode.LARGE_TALL,
            WidgetLayoutMode.LARGE_WIDE -> {
                val extraScale = ((widthDp - 240) / 80f).coerceIn(0f, 1.5f)
                views.setTextViewTextSize(R.id.widget_circuit_title, TypedValue.COMPLEX_UNIT_SP, (17f + extraScale) * systemScaleCompensation)
                views.setTextViewTextSize(R.id.widget_circuit_name, TypedValue.COMPLEX_UNIT_SP, (14.5f + extraScale * 0.5f) * systemScaleCompensation)
                views.setTextViewTextSize(R.id.widget_circuit_subtitle, TypedValue.COMPLEX_UNIT_SP, (11.5f + extraScale * 0.5f) * systemScaleCompensation)
                views.setTextViewTextSize(R.id.widget_status_badge, TypedValue.COMPLEX_UNIT_SP, (11f + extraScale * 0.5f) * systemScaleCompensation)
                views.setTextViewTextSize(R.id.widget_remaining, TypedValue.COMPLEX_UNIT_SP, (19.5f + extraScale * 1.5f) * systemScaleCompensation)
                views.setTextViewTextSize(R.id.widget_period_line, TypedValue.COMPLEX_UNIT_SP, (12f + extraScale * 0.5f) * systemScaleCompensation)
                views.setTextViewTextSize(R.id.widget_next_change, TypedValue.COMPLEX_UNIT_SP, (12f + extraScale * 0.5f) * systemScaleCompensation)
                views.setTextViewTextSize(R.id.widget_updated_at, TypedValue.COMPLEX_UNIT_SP, 10f * systemScaleCompensation)
            }
        }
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
            cardBgRes = R.drawable.widget_card_bg_full_transparent,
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
            unknownAccent = Color.parseColor("#E2E8F0")
        )
    }

    private data class QuadValue<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
