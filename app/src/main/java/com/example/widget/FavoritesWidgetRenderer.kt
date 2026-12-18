package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduledState
import com.example.domain.model.WidgetContentOptions
import com.example.notifications.ScheduleNotificationManager
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

internal object FavoritesWidgetRenderer {

    private const val MAX_DISPLAYED_FAVORITES = 16

    internal val FAVORITES_RESPONSIVE_BREAKPOINTS: List<Pair<Int, Int>> = listOf(
        56 to 56,
        118 to 64,
        120 to 160,
        155 to 120,
        220 to 120,
        220 to 205,
        310 to 95,
        310 to 160,
        325 to 235
    )

    fun collectFavoriteCircuits(snapshot: ScheduleSnapshot): List<Circuit> {
        return snapshot.circuits
            .asSequence()
            .filter { it.isActive && (it.isFavorite || it.isPrimaryHome) }
            .distinctBy { it.code.uppercase(Locale.ROOT) }
            .sortedWith(
                Comparator { a, b ->
                    val homeCmp = b.isPrimaryHome.compareTo(a.isPrimaryHome)
                    if (homeCmp != 0) homeCmp else WidgetUpdateHelper.compareCodesNaturally(a.code, b.code)
                }
            )
            .toList()
    }

    fun formatCompactDuration(millis: Long): String {
        val totalMinutes = (millis.coerceAtLeast(0L) + 59_999L) / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun computeRowCapacity(
        effHeightDp: Int,
        favoriteCount: Int,
        effWidthDp: Int = 200,
        headerHeightDp: Int = 24,
        verticalPaddingDp: Int = 18
    ): FavoritesLayoutMetrics {
        val availableListDp = (effHeightDp - headerHeightDp - verticalPaddingDp - 6).coerceAtLeast(22)
        val comfortableRowDp = 23
        val comfortableCapacity = (availableListDp / comfortableRowDp).coerceAtLeast(1)
        val widthBoostSp = ((effWidthDp - 175) / 75f).coerceIn(0f, 3f)

        return if (favoriteCount <= comfortableCapacity && effHeightDp >= 84) {
            val safeCount = favoriteCount.coerceAtLeast(1)
            val targetRowDp = (availableListDp / safeCount).coerceIn(22, 50)
            val extraRowDp = (targetRowDp - 22).coerceIn(0, 28)
            val heightBoostSp = (extraRowDp / 10f).coerceIn(0f, 2.5f)
            val combinedBoost = maxOf(widthBoostSp, heightBoostSp * 0.85f).coerceAtMost(2.8f)
            val rowPad = (2 + (extraRowDp * 0.22f).roundToInt()).coerceIn(2, 6)
            val labelSp = (12f + combinedBoost).coerceAtMost(15.5f)
            val estLineDp = labelSp * 1.25f
            val clampedPad = ((targetRowDp - estLineDp) * 0.38f).roundToInt().coerceIn(2, rowPad)
            FavoritesLayoutMetrics(
                maxRows = comfortableCapacity.coerceAtMost(MAX_DISPLAYED_FAVORITES),
                labelTextSizeSp = labelSp,
                statusTextSizeSp = (11.5f + combinedBoost).coerceAtMost(15f),
                rowPadVerticalDp = clampedPad,
                dotSizeDp = if (combinedBoost >= 1.5f) 10 else 9,
                compactMode = false,
                allowTwoLineLabels = targetRowDp >= 38
            )
        } else {
            val tightRowDp = 18
            val tightCapacity = (availableListDp / tightRowDp).coerceAtLeast(1)
            FavoritesLayoutMetrics(
                maxRows = tightCapacity.coerceAtMost(MAX_DISPLAYED_FAVORITES),
                labelTextSizeSp = (if (effHeightDp < 84) 10.5f else 11.2f) + (widthBoostSp * 0.45f),
                statusTextSizeSp = (if (effHeightDp < 84) 10f else 10.8f) + (widthBoostSp * 0.45f),
                rowPadVerticalDp = if (effHeightDp >= 120) 2 else 1,
                dotSizeDp = 8,
                compactMode = true,
                allowTwoLineLabels = false
            )
        }
    }

    fun buildResponsiveSizeMap(
        context: Context,
        appWidgetId: Int,
        options: Bundle,
        palette: WidgetSurfacePalette,
        snapshot: ScheduleSnapshot,
        now: Instant,
        zoneId: ZoneId,
        use24h: Boolean,
        content: WidgetContentOptions = WidgetContentOptions()
    ): Map<SizeF, RemoteViews> {
        val orientation = context.resources.configuration.orientation
        val (currentW, currentH) = WidgetUpdateHelper.resolveEffectiveDimensions(options, orientation)
        val candidates = LinkedHashSet<Pair<Int, Int>>().apply {
            addAll(FAVORITES_RESPONSIVE_BREAKPOINTS)
            if (FAVORITES_RESPONSIVE_BREAKPOINTS.none { (bw, bh) ->
                    kotlin.math.abs(bw - currentW) <= 10 && kotlin.math.abs(bh - currentH) <= 10
                }
            ) {
                add(currentW to currentH)
            }
        }
        return buildMap {
            candidates.forEach { (w, h) ->
                put(
                    SizeF(w.toFloat(), h.toFloat()),
                    buildRemoteViewsForDimensions(
                        context = context,
                        appWidgetId = appWidgetId,
                        effW = w,
                        effH = h,
                        palette = palette,
                        snapshot = snapshot,
                        now = now,
                        zoneId = zoneId,
                        use24h = use24h,
                        content = content
                    )
                )
            }
        }
    }

    fun buildResponsiveRemoteViews(
        context: Context,
        appWidgetId: Int,
        options: Bundle,
        palette: WidgetSurfacePalette,
        snapshot: ScheduleSnapshot,
        now: Instant,
        zoneId: ZoneId,
        use24h: Boolean,
        content: WidgetContentOptions = WidgetContentOptions()
    ): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizeMap = buildResponsiveSizeMap(
                context = context,
                appWidgetId = appWidgetId,
                options = options,
                palette = palette,
                snapshot = snapshot,
                now = now,
                zoneId = zoneId,
                use24h = use24h,
                content = content
            )
            if (sizeMap.isNotEmpty()) {
                return RemoteViews(sizeMap)
            }
        }
        return buildRemoteViews(
            context = context,
            appWidgetId = appWidgetId,
            options = options,
            palette = palette,
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = use24h,
            content = content
        )
    }

    fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        options: Bundle,
        palette: WidgetSurfacePalette,
        snapshot: ScheduleSnapshot,
        now: Instant,
        zoneId: ZoneId,
        use24h: Boolean,
        content: WidgetContentOptions = WidgetContentOptions()
    ): RemoteViews {
        val orientation = context.resources.configuration.orientation
        val (effW, effH) = WidgetUpdateHelper.resolveEffectiveDimensions(options, orientation)
        return buildRemoteViewsForDimensions(
            context = context,
            appWidgetId = appWidgetId,
            effW = effW,
            effH = effH,
            palette = palette,
            snapshot = snapshot,
            now = now,
            zoneId = zoneId,
            use24h = use24h,
            content = content
        )
    }

    private fun buildRemoteViewsForDimensions(
        context: Context,
        appWidgetId: Int,
        effW: Int,
        effH: Int,
        palette: WidgetSurfacePalette,
        snapshot: ScheduleSnapshot,
        now: Instant,
        zoneId: ZoneId,
        use24h: Boolean,
        content: WidgetContentOptions = WidgetContentOptions()
    ): RemoteViews {
        val fontScale = context.resources.configuration.fontScale.coerceIn(0.85f, 1.6f)
        val fontCompensation = if (fontScale >= 1.35f) 0.88f else if (fontScale > 1.15f) 0.93f else 1f
        val shadowed = palette.useShadowedLayout
        val rootLayoutId = if (shadowed) {
            R.layout.widget_favorites_summary_transparent
        } else {
            R.layout.widget_favorites_summary
        }
        val itemRowLayoutId = if (shadowed) {
            R.layout.widget_favorite_item_row_transparent
        } else {
            R.layout.widget_favorite_item_row
        }
        val mergedRowLayoutId = if (shadowed) {
            R.layout.widget_favorite_merged_row_transparent
        } else {
            R.layout.widget_favorite_merged_row
        }
        val pairRowLayoutId = if (shadowed) {
            R.layout.widget_favorite_pair_row_transparent
        } else {
            R.layout.widget_favorite_pair_row
        }
        val views = RemoteViews(context.packageName, rootLayoutId)

        val padHDp = when {
            effW < 120 -> 6
            effW >= 260 -> 12
            else -> 9
        }
        val padVDp = when {
            effH < 84 -> 6
            effH >= 170 -> 11
            else -> 8
        }
        val innerWidthDp = (effW - (padHDp * 2)).coerceAtLeast(44)
        views.setViewPadding(
            R.id.widget_root,
            WidgetUpdateHelper.dpToPx(context, padHDp),
            WidgetUpdateHelper.dpToPx(context, padVDp),
            WidgetUpdateHelper.dpToPx(context, padHDp),
            WidgetUpdateHelper.dpToPx(context, padVDp)
        )

        views.setInt(R.id.widget_root, "setBackgroundResource", palette.cardBgRes)
        views.setImageViewResource(R.id.widget_refresh_button, palette.refreshIconRes)
        views.setViewVisibility(
            R.id.widget_refresh_button,
            if (content.showFavoritesHeaderTime) View.VISIBLE else View.GONE
        )
        views.setTextColor(R.id.widget_favorites_header, palette.titleColor)
        views.setTextColor(R.id.widget_updated_at, palette.mutedColor)
        views.setTextColor(R.id.widget_favorites_empty, palette.mutedColor)

        val favorites = collectFavoriteCircuits(snapshot)
        val headerBoost = ((effW - 180) / 90f).coerceIn(0f, 2.0f)
        val preferredHeaderSp = ((if (effW < 135) 10.5f else 12.5f) + headerBoost) * fontCompensation
        val preferredUpdatedSp = (if (effW < 135) 7.5f else 9f + headerBoost * 0.35f).coerceAtMost(10.5f) * fontCompensation

        val updatedText = if (effW < 185) {
            ScheduleEngine.formatTime24h(now.toEpochMilli(), zoneId)
        } else {
            ScheduleEngine.formatTime(now.toEpochMilli(), use24h, zoneId)
        }
        val refreshReserveDp = if (content.showFavoritesHeaderTime) 24f else 0f
        val updatedReserveDp = if (content.showFavoritesHeaderTime) {
            WidgetUpdateHelper.measureTextWidthDp(updatedText, preferredUpdatedSp, fontScale) + 5f
        } else 0f
        val headerAvailDp = (innerWidthDp - refreshReserveDp - updatedReserveDp - 4f).coerceAtLeast(28f)

        val headerCandidates = buildList {
            if (favorites.isNotEmpty()) add("★ Favoritos (${favorites.size})")
            add("★ Favoritos")
            if (favorites.isNotEmpty()) add("★ (${favorites.size})")
            add("★")
        }
        val headerText = headerCandidates.firstOrNull {
            WidgetUpdateHelper.measureTextWidthDp(it, preferredHeaderSp, fontScale) <= headerAvailDp
        } ?: headerCandidates.last()
        val fittedHeaderSp = WidgetUpdateHelper.fitTextSizeSp(
            text = headerText,
            preferredSp = preferredHeaderSp,
            minSp = 8.5f,
            availableWidthDp = headerAvailDp,
            fontScale = fontScale,
            allowMultiLine = false
        )
        views.setTextViewText(R.id.widget_favorites_header, headerText)
        views.setTextViewTextSize(R.id.widget_favorites_header, TypedValue.COMPLEX_UNIT_SP, fittedHeaderSp)

        if (!content.showFavoritesHeaderTime) {
            views.setViewVisibility(R.id.widget_updated_at, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_updated_at, View.VISIBLE)
            views.setTextViewText(R.id.widget_updated_at, updatedText)
            val updatedAvailDp = (innerWidthDp - refreshReserveDp - 24f).coerceAtLeast(22f)
            val fittedUpdatedSp = WidgetUpdateHelper.fitTextSizeSp(
                text = updatedText,
                preferredSp = preferredUpdatedSp,
                minSp = 7f,
                availableWidthDp = updatedAvailDp,
                fontScale = fontScale,
                allowMultiLine = false
            )
            views.setTextViewTextSize(R.id.widget_updated_at, TypedValue.COMPLEX_UNIT_SP, fittedUpdatedSp)
        }

        val openAppPi = PendingIntent.getActivity(
            context,
            5000 + appWidgetId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppPi)

        val refreshPi = PendingIntent.getBroadcast(
            context,
            6000 + appWidgetId,
            Intent(context, FavoritesSummaryWidgetProvider::class.java).apply {
                action = WidgetUpdateHelper.ACTION_WIDGET_REFRESH
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_refresh_button, refreshPi)

        views.removeAllViews(R.id.widget_favorites_list)

        if (favorites.isEmpty()) {
            views.setViewVisibility(R.id.widget_favorites_list, View.GONE)
            views.setViewVisibility(R.id.widget_favorites_empty, View.VISIBLE)
            return views
        }

        views.setViewVisibility(R.id.widget_favorites_empty, View.GONE)
        views.setViewVisibility(R.id.widget_favorites_list, View.VISIBLE)

        val metrics = computeRowCapacity(
            effHeightDp = effH,
            favoriteCount = favorites.size,
            effWidthDp = effW,
            verticalPaddingDp = padVDp * 2
        )

        val useTwoColumnPairs = effW >= 245 && favorites.size > metrics.maxRows
        if (useTwoColumnPairs) {
            val pairCapacity = metrics.maxRows * 2
            val hasOverflow = favorites.size > pairCapacity
            val visibleCount = if (hasOverflow && metrics.maxRows > 1) {
                (metrics.maxRows - 1) * 2
            } else {
                favorites.size.coerceAtMost(pairCapacity)
            }
            val labelTextSp = (metrics.labelTextSizeSp - 0.5f).coerceAtLeast(10f) * fontCompensation
            val statusTextSp = (metrics.statusTextSizeSp - 0.5f).coerceAtLeast(9.5f) * fontCompensation
            val cellWidthDp = (innerWidthDp / 2f - 6f).coerceAtLeast(48f)

            favorites.take(visibleCount).chunked(2).forEachIndexed { rowIdx, pair ->
                val pairRow = RemoteViews(context.packageName, pairRowLayoutId)
                val rowPadPx = WidgetUpdateHelper.dpToPx(context, metrics.rowPadVerticalDp)
                pairRow.setViewPadding(R.id.widget_favorite_pair_root, 0, rowPadPx, 0, rowPadPx)

                bindPairCell(
                    context = context,
                    appWidgetId = appWidgetId,
                    row = pairRow,
                    cellIndex = rowIdx * 2,
                    circuit = pair[0],
                    favoritesSize = favorites.size,
                    snapshot = snapshot,
                    now = now,
                    zoneId = zoneId,
                    palette = palette,
                    content = content,
                    labelTextSp = labelTextSp,
                    statusTextSp = statusTextSp,
                    cellWidthDp = cellWidthDp,
                    fontScale = fontScale,
                    containerId = R.id.widget_fav_left_container,
                    dotId = R.id.widget_fav_left_dot,
                    labelId = R.id.widget_fav_left_label,
                    statusId = R.id.widget_fav_left_status
                )

                val second = pair.getOrNull(1)
                if (second != null) {
                    pairRow.setViewVisibility(R.id.widget_fav_right_container, View.VISIBLE)
                    bindPairCell(
                        context = context,
                        appWidgetId = appWidgetId,
                        row = pairRow,
                        cellIndex = rowIdx * 2 + 1,
                        circuit = second,
                        favoritesSize = favorites.size,
                        snapshot = snapshot,
                        now = now,
                        zoneId = zoneId,
                        palette = palette,
                        content = content,
                        labelTextSp = labelTextSp,
                        statusTextSp = statusTextSp,
                        cellWidthDp = cellWidthDp,
                        fontScale = fontScale,
                        containerId = R.id.widget_fav_right_container,
                        dotId = R.id.widget_fav_right_dot,
                        labelId = R.id.widget_fav_right_label,
                        statusId = R.id.widget_fav_right_status
                    )
                } else {
                    pairRow.setViewVisibility(R.id.widget_fav_right_container, View.INVISIBLE)
                }
                views.addView(R.id.widget_favorites_list, pairRow)
            }

            if (hasOverflow) {
                val remaining = favorites.size - visibleCount
                val moreRow = RemoteViews(context.packageName, itemRowLayoutId)
                moreRow.setImageViewResource(R.id.widget_fav_dot, R.drawable.widget_dot_unknown)
                moreRow.setTextViewText(R.id.widget_fav_label, "+$remaining favoritos más")
                moreRow.setTextColor(R.id.widget_fav_label, palette.mutedColor)
                moreRow.setTextViewTextSize(R.id.widget_fav_label, TypedValue.COMPLEX_UNIT_SP, (metrics.labelTextSizeSp - 0.5f).coerceAtLeast(10f))
                moreRow.setViewVisibility(R.id.widget_fav_next, View.GONE)
                moreRow.setTextViewText(R.id.widget_fav_status, "Ver")
                moreRow.setTextColor(R.id.widget_fav_status, palette.secondaryColor)
                moreRow.setTextViewTextSize(R.id.widget_fav_status, TypedValue.COMPLEX_UNIT_SP, (metrics.statusTextSizeSp - 0.5f).coerceAtLeast(10f))
                moreRow.setOnClickPendingIntent(R.id.widget_favorite_row_root, openAppPi)
                views.addView(R.id.widget_favorites_list, moreRow)
            }
            return views
        }

        val hasOverflow = favorites.size > metrics.maxRows
        val visibleCount = if (hasOverflow && metrics.maxRows > 1) {
            metrics.maxRows - 1
        } else {
            favorites.size.coerceAtMost(metrics.maxRows)
        }

        // Use Excel-style merged-cell rows when height allows comfortable stacked code+name with vertically centered remaining time
        val usePrefixCountdown = effW >= 265
        val showNextHint = effW >= 300 && content.showFavoriteRemaining
        val useMergedRows = metrics.allowTwoLineLabels && content.showFavoriteNames

        favorites.take(visibleCount).forEachIndexed { index, circuit ->
            val eval = ScheduleEngine.evaluateCircuit(circuit, snapshot, now, zoneId)
            val (dotRes, statusColor, statusLabel) = when (eval.state) {
                ScheduledState.SERVICE_SCHEDULED -> Triple(
                    R.drawable.widget_dot_service,
                    palette.serviceAccent,
                    eval.remainingMillis?.let {
                        val dur = formatCompactDuration(it)
                        if (usePrefixCountdown) "Quedan $dur" else dur
                    } ?: "Con serv."
                )
                ScheduledState.OUTAGE_SCHEDULED -> Triple(
                    R.drawable.widget_dot_outage,
                    palette.outageAccent,
                    eval.remainingMillis?.let {
                        val dur = formatCompactDuration(it)
                        if (usePrefixCountdown) "Faltan $dur" else dur
                    } ?: "Sin serv."
                )
                ScheduledState.UNKNOWN -> Triple(
                    R.drawable.widget_dot_unknown,
                    palette.unknownAccent,
                    "Sin info"
                )
            }

            val prefix = if (circuit.isPrimaryHome && favorites.size > 1 && effW >= 135) "⌂ " else ""
            val rowPadPx = WidgetUpdateHelper.dpToPx(context, metrics.rowPadVerticalDp)
            val nextText = if (showNextHint && eval.state != ScheduledState.UNKNOWN) {
                val targetMs = if (eval.state == ScheduledState.SERVICE_SCHEDULED) {
                    eval.currentIntervalEndMillis
                } else {
                    eval.nextServiceStartMillis
                }
                targetMs?.let { "Próx.: ${ScheduleEngine.formatTime(it, use24h, zoneId)}" }
            } else null

            val prefStatusSp = metrics.statusTextSizeSp * fontCompensation
            val statusWidthDp = if (content.showFavoriteRemaining) {
                val nextWidth = if (nextText != null) {
                    WidgetUpdateHelper.measureTextWidthDp(nextText, (metrics.statusTextSizeSp - 2f).coerceAtLeast(9f) * fontCompensation, fontScale)
                } else 0f
                maxOf(
                    WidgetUpdateHelper.measureTextWidthDp(statusLabel, prefStatusSp, fontScale),
                    nextWidth
                ) + 8f
            } else 0f
            val rowLabelAvailDp = (innerWidthDp - 16f - statusWidthDp - 6f).coerceAtLeast(36f)

            val row = if (useMergedRows) {
                RemoteViews(context.packageName, mergedRowLayoutId).also { merged ->
                    merged.setViewPadding(R.id.widget_favorite_row_root, 0, rowPadPx, 0, rowPadPx)
                    merged.setImageViewResource(R.id.widget_fav_dot, dotRes)

                    val codeText = "$prefix${circuit.code}"
                    val prefCodeSp = metrics.labelTextSizeSp * fontCompensation
                    val fittedCodeSp = WidgetUpdateHelper.fitTextSizeSp(
                        text = codeText,
                        preferredSp = prefCodeSp,
                        minSp = 9.5f,
                        availableWidthDp = rowLabelAvailDp,
                        fontScale = fontScale,
                        allowMultiLine = false
                    )
                    merged.setTextViewText(R.id.widget_fav_code, codeText)
                    merged.setTextColor(R.id.widget_fav_code, palette.titleColor)
                    merged.setTextViewTextSize(R.id.widget_fav_code, TypedValue.COMPLEX_UNIT_SP, fittedCodeSp)

                    if (circuit.customName.isNotBlank()) {
                        merged.setViewVisibility(R.id.widget_fav_name, View.VISIBLE)
                        merged.setTextViewText(R.id.widget_fav_name, circuit.customName)
                        merged.setTextColor(R.id.widget_fav_name, palette.secondaryColor)
                        val fittedNameSp = WidgetUpdateHelper.fitTextSizeSp(
                            text = circuit.customName,
                            preferredSp = (prefCodeSp - 1.5f).coerceAtLeast(9.5f),
                            minSp = 8.5f,
                            availableWidthDp = rowLabelAvailDp,
                            fontScale = fontScale,
                            allowMultiLine = true
                        )
                        merged.setTextViewTextSize(R.id.widget_fav_name, TypedValue.COMPLEX_UNIT_SP, fittedNameSp)
                    } else {
                        merged.setViewVisibility(R.id.widget_fav_name, View.GONE)
                    }

                    if (nextText != null) {
                        merged.setViewVisibility(R.id.widget_fav_next, View.VISIBLE)
                        merged.setTextViewText(R.id.widget_fav_next, nextText)
                        merged.setTextColor(R.id.widget_fav_next, palette.mutedColor)
                        merged.setTextViewTextSize(
                            R.id.widget_fav_next,
                            TypedValue.COMPLEX_UNIT_SP,
                            (metrics.statusTextSizeSp - 2.5f).coerceAtLeast(8.5f) * fontCompensation
                        )
                    } else {
                        merged.setViewVisibility(R.id.widget_fav_next, View.GONE)
                    }

                    if (content.showFavoriteRemaining) {
                        merged.setViewVisibility(R.id.widget_fav_status, View.VISIBLE)
                        merged.setTextViewText(R.id.widget_fav_status, statusLabel)
                        merged.setTextColor(R.id.widget_fav_status, statusColor)
                        val fittedStatusSp = WidgetUpdateHelper.fitTextSizeSp(
                            text = statusLabel,
                            preferredSp = prefStatusSp,
                            minSp = 9.5f,
                            availableWidthDp = (innerWidthDp * 0.42f).coerceAtLeast(44f),
                            fontScale = fontScale,
                            allowMultiLine = false
                        )
                        merged.setTextViewTextSize(R.id.widget_fav_status, TypedValue.COMPLEX_UNIT_SP, fittedStatusSp)
                    } else {
                        merged.setViewVisibility(R.id.widget_fav_status, View.GONE)
                    }
                }
            } else {
                RemoteViews(context.packageName, itemRowLayoutId).also { single ->
                    single.setViewPadding(R.id.widget_favorite_row_root, 0, rowPadPx, 0, rowPadPx)
                    single.setImageViewResource(R.id.widget_fav_dot, dotRes)

                    val prefLabelSp = metrics.labelTextSizeSp * fontCompensation
                    val fullCandidate = if (content.showFavoriteNames && circuit.customName.isNotBlank()) {
                        "$prefix${circuit.code} – ${circuit.customName}"
                    } else {
                        "$prefix${circuit.code}"
                    }
                    val chosenLabel = if (content.showFavoriteNames &&
                        circuit.customName.isNotBlank() &&
                        WidgetUpdateHelper.measureTextWidthDp(fullCandidate, 9f, fontScale) <= rowLabelAvailDp
                    ) {
                        fullCandidate
                    } else {
                        "$prefix${circuit.code}"
                    }
                    val fittedLabelSp = WidgetUpdateHelper.fitTextSizeSp(
                        text = chosenLabel,
                        preferredSp = prefLabelSp,
                        minSp = 8.5f,
                        availableWidthDp = rowLabelAvailDp,
                        fontScale = fontScale,
                        allowMultiLine = false
                    )
                    single.setInt(R.id.widget_fav_label, "setMaxLines", 1)
                    single.setTextViewText(R.id.widget_fav_label, chosenLabel)
                    single.setTextColor(R.id.widget_fav_label, palette.titleColor)
                    single.setTextViewTextSize(R.id.widget_fav_label, TypedValue.COMPLEX_UNIT_SP, fittedLabelSp)

                    if (nextText != null) {
                        single.setViewVisibility(R.id.widget_fav_next, View.VISIBLE)
                        single.setTextViewText(R.id.widget_fav_next, nextText)
                        single.setTextColor(R.id.widget_fav_next, palette.mutedColor)
                        single.setTextViewTextSize(
                            R.id.widget_fav_next,
                            TypedValue.COMPLEX_UNIT_SP,
                            (metrics.statusTextSizeSp - 2f).coerceAtLeast(8.5f) * fontCompensation
                        )
                    } else {
                        single.setViewVisibility(R.id.widget_fav_next, View.GONE)
                    }

                    if (content.showFavoriteRemaining) {
                        single.setViewVisibility(R.id.widget_fav_status, View.VISIBLE)
                        single.setTextViewText(R.id.widget_fav_status, statusLabel)
                        single.setTextColor(R.id.widget_fav_status, statusColor)
                        val fittedStatusSp = WidgetUpdateHelper.fitTextSizeSp(
                            text = statusLabel,
                            preferredSp = prefStatusSp,
                            minSp = 9f,
                            availableWidthDp = (innerWidthDp * 0.44f).coerceAtLeast(40f),
                            fontScale = fontScale,
                            allowMultiLine = false
                        )
                        single.setTextViewTextSize(R.id.widget_fav_status, TypedValue.COMPLEX_UNIT_SP, fittedStatusSp)
                    } else {
                        single.setViewVisibility(R.id.widget_fav_status, View.GONE)
                    }
                }
            }

            val circuitPi = PendingIntent.getActivity(
                context,
                7000 + (appWidgetId * 32) + index,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(ScheduleNotificationManager.EXTRA_CIRCUIT_CODE, circuit.code)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            row.setOnClickPendingIntent(R.id.widget_favorite_row_root, circuitPi)
            views.addView(R.id.widget_favorites_list, row)
        }

        if (hasOverflow) {
            val remaining = favorites.size - visibleCount
            val moreRow = RemoteViews(context.packageName, itemRowLayoutId)
            moreRow.setImageViewResource(R.id.widget_fav_dot, R.drawable.widget_dot_unknown)
            moreRow.setInt(R.id.widget_fav_label, "setMaxLines", 1)
            moreRow.setTextViewText(R.id.widget_fav_label, "+$remaining favoritos más")
            moreRow.setTextColor(R.id.widget_fav_label, palette.mutedColor)
            moreRow.setTextViewTextSize(R.id.widget_fav_label, TypedValue.COMPLEX_UNIT_SP, (metrics.labelTextSizeSp - 0.5f).coerceAtLeast(10f))
            moreRow.setViewVisibility(R.id.widget_fav_next, View.GONE)
            moreRow.setTextViewText(R.id.widget_fav_status, "Ver")
            moreRow.setTextColor(R.id.widget_fav_status, palette.secondaryColor)
            moreRow.setTextViewTextSize(R.id.widget_fav_status, TypedValue.COMPLEX_UNIT_SP, (metrics.statusTextSizeSp - 0.5f).coerceAtLeast(10f))
            moreRow.setOnClickPendingIntent(R.id.widget_favorite_row_root, openAppPi)
            views.addView(R.id.widget_favorites_list, moreRow)
        }

        return views
    }

    private fun bindPairCell(
        context: Context,
        appWidgetId: Int,
        row: RemoteViews,
        cellIndex: Int,
        circuit: Circuit,
        favoritesSize: Int,
        snapshot: ScheduleSnapshot,
        now: Instant,
        zoneId: ZoneId,
        palette: WidgetSurfacePalette,
        content: WidgetContentOptions,
        labelTextSp: Float,
        statusTextSp: Float,
        cellWidthDp: Float,
        fontScale: Float,
        containerId: Int,
        dotId: Int,
        labelId: Int,
        statusId: Int
    ) {
        val eval = ScheduleEngine.evaluateCircuit(circuit, snapshot, now, zoneId)
        val (dotRes, statusColor, statusLabel) = when (eval.state) {
            ScheduledState.SERVICE_SCHEDULED -> Triple(
                R.drawable.widget_dot_service,
                palette.serviceAccent,
                eval.remainingMillis?.let { formatCompactDuration(it) } ?: "Con serv."
            )
            ScheduledState.OUTAGE_SCHEDULED -> Triple(
                R.drawable.widget_dot_outage,
                palette.outageAccent,
                eval.remainingMillis?.let { formatCompactDuration(it) } ?: "Sin serv."
            )
            ScheduledState.UNKNOWN -> Triple(
                R.drawable.widget_dot_unknown,
                palette.unknownAccent,
                "Sin info"
            )
        }
        row.setImageViewResource(dotId, dotRes)
        val statusWidthDp = if (content.showFavoriteRemaining) {
            WidgetUpdateHelper.measureTextWidthDp(statusLabel, statusTextSp, fontScale) + 6f
        } else 0f
        val availLabelDp = (cellWidthDp - 14f - 10f - statusWidthDp).coerceAtLeast(24f)
        val prefix = if (circuit.isPrimaryHome && favoritesSize > 1) "⌂ " else ""
        val withName = if (content.showFavoriteNames && circuit.customName.isNotBlank()) {
            "$prefix${circuit.code} · ${circuit.customName}"
        } else {
            "$prefix${circuit.code}"
        }
        val label = if (content.showFavoriteNames &&
            circuit.customName.isNotBlank() &&
            WidgetUpdateHelper.measureTextWidthDp(withName, 9f, fontScale) <= availLabelDp
        ) {
            withName
        } else {
            "$prefix${circuit.code}"
        }
        val fittedLabelSp = WidgetUpdateHelper.fitTextSizeSp(
            text = label,
            preferredSp = labelTextSp,
            minSp = 8.5f,
            availableWidthDp = availLabelDp,
            fontScale = fontScale,
            allowMultiLine = false
        )
        row.setTextViewText(labelId, label)
        row.setTextColor(labelId, palette.titleColor)
        row.setTextViewTextSize(labelId, TypedValue.COMPLEX_UNIT_SP, fittedLabelSp)
        if (content.showFavoriteRemaining) {
            row.setViewVisibility(statusId, View.VISIBLE)
            row.setTextViewText(statusId, statusLabel)
            row.setTextColor(statusId, statusColor)
            val fittedStatusSp = WidgetUpdateHelper.fitTextSizeSp(
                text = statusLabel,
                preferredSp = statusTextSp,
                minSp = 8.5f,
                availableWidthDp = (cellWidthDp * 0.48f).coerceAtLeast(28f),
                fontScale = fontScale,
                allowMultiLine = false
            )
            row.setTextViewTextSize(statusId, TypedValue.COMPLEX_UNIT_SP, fittedStatusSp)
        } else {
            row.setViewVisibility(statusId, View.GONE)
        }
        val circuitPi = PendingIntent.getActivity(
            context,
            7000 + (appWidgetId * 32) + cellIndex,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(ScheduleNotificationManager.EXTRA_CIRCUIT_CODE, circuit.code)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        row.setOnClickPendingIntent(containerId, circuitPi)
    }

    internal data class FavoritesLayoutMetrics(
        val maxRows: Int,
        val labelTextSizeSp: Float,
        val statusTextSizeSp: Float,
        val rowPadVerticalDp: Int,
        val dotSizeDp: Int,
        val compactMode: Boolean,
        val allowTwoLineLabels: Boolean = false
    )
}
