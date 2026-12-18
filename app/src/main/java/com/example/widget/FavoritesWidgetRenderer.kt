package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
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

internal object FavoritesWidgetRenderer {

    private const val MAX_DISPLAYED_FAVORITES = 16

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
        headerHeightDp: Int = 24,
        verticalPaddingDp: Int = 18
    ): FavoritesLayoutMetrics {
        val availableListDp = (effHeightDp - headerHeightDp - verticalPaddingDp - 4).coerceAtLeast(24)
        val comfortableRowDp = 26
        val comfortableCapacity = (availableListDp / comfortableRowDp).coerceAtLeast(1)

        return if (favoriteCount <= comfortableCapacity && effHeightDp >= 95) {
            FavoritesLayoutMetrics(
                maxRows = comfortableCapacity.coerceAtMost(MAX_DISPLAYED_FAVORITES),
                labelTextSizeSp = 12f,
                statusTextSizeSp = 11.5f,
                rowPadVerticalDp = 3,
                dotSizeDp = 8,
                compactMode = false
            )
        } else {
            val tightRowDp = 20
            val tightCapacity = (availableListDp / tightRowDp).coerceAtLeast(1)
            FavoritesLayoutMetrics(
                maxRows = tightCapacity.coerceAtMost(MAX_DISPLAYED_FAVORITES),
                labelTextSizeSp = if (effHeightDp < 84) 10.5f else 11f,
                statusTextSizeSp = if (effHeightDp < 84) 10f else 10.5f,
                rowPadVerticalDp = 1,
                dotSizeDp = 7,
                compactMode = true
            )
        }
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
        val fontScale = context.resources.configuration.fontScale.coerceIn(0.85f, 1.6f)
        val fontCompensation = if (fontScale >= 1.35f) 0.88f else if (fontScale > 1.15f) 0.93f else 1f
        val views = RemoteViews(context.packageName, R.layout.widget_favorites_summary)

        val padHDp = if (effW < 150) 8 else 10
        val padVDp = if (effH < 84) 7 else 9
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
        val headerText = if (favorites.isNotEmpty() && effW >= 165) {
            "★ Favoritos (${favorites.size})"
        } else {
            "★ Favoritos"
        }
        views.setTextViewText(R.id.widget_favorites_header, headerText)
        views.setTextViewTextSize(
            R.id.widget_favorites_header,
            TypedValue.COMPLEX_UNIT_SP,
            (if (effW < 150) 11.5f else 12.5f) * fontCompensation
        )

        if (!content.showFavoritesHeaderTime || effW < 150) {
            views.setViewVisibility(R.id.widget_updated_at, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_updated_at, View.VISIBLE)
            views.setTextViewText(R.id.widget_updated_at, ScheduleEngine.formatTime(now.toEpochMilli(), use24h, zoneId))
            views.setTextViewTextSize(R.id.widget_updated_at, TypedValue.COMPLEX_UNIT_SP, 9.5f * fontCompensation)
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
            verticalPaddingDp = padVDp * 2
        )

        val useTwoColumnPairs = effW >= 240 && favorites.size > metrics.maxRows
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

            favorites.take(visibleCount).chunked(2).forEachIndexed { rowIdx, pair ->
                val pairRow = RemoteViews(context.packageName, R.layout.widget_favorite_pair_row)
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
                val moreRow = RemoteViews(context.packageName, R.layout.widget_favorite_item_row)
                moreRow.setImageViewResource(R.id.widget_fav_dot, R.drawable.widget_dot_unknown)
                moreRow.setTextViewText(R.id.widget_fav_label, "+$remaining favoritos más")
                moreRow.setTextColor(R.id.widget_fav_label, palette.mutedColor)
                moreRow.setTextViewTextSize(R.id.widget_fav_label, TypedValue.COMPLEX_UNIT_SP, (metrics.labelTextSizeSp - 0.5f).coerceAtLeast(9.5f))
                moreRow.setViewVisibility(R.id.widget_fav_next, View.GONE)
                moreRow.setTextViewText(R.id.widget_fav_status, "Ver")
                moreRow.setTextColor(R.id.widget_fav_status, palette.secondaryColor)
                moreRow.setTextViewTextSize(R.id.widget_fav_status, TypedValue.COMPLEX_UNIT_SP, (metrics.statusTextSizeSp - 0.5f).coerceAtLeast(9.5f))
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

        val narrowRow = effW < 180
        val showNextHint = effW >= 240 && content.showFavoriteRemaining
        val statusReserveDp = if (content.showFavoriteRemaining) {
            if (showNextHint) 136 else 72
        } else {
            16
        }
        val availableRowLabelDp = (effW - (padHDp * 2) - statusReserveDp).coerceAtLeast(52)

        favorites.take(visibleCount).forEachIndexed { index, circuit ->
            val eval = ScheduleEngine.evaluateCircuit(circuit, snapshot, now, zoneId)
            val row = RemoteViews(context.packageName, R.layout.widget_favorite_item_row)
            val rowPadPx = WidgetUpdateHelper.dpToPx(context, metrics.rowPadVerticalDp)
            row.setViewPadding(R.id.widget_favorite_row_root, 0, rowPadPx, 0, rowPadPx)

            val (dotRes, statusColor, statusLabel) = when (eval.state) {
                ScheduledState.SERVICE_SCHEDULED -> Triple(
                    R.drawable.widget_dot_service,
                    palette.serviceAccent,
                    eval.remainingMillis?.let {
                        val dur = formatCompactDuration(it)
                        if (narrowRow) dur else "Quedan $dur"
                    } ?: "Con luz"
                )
                ScheduledState.OUTAGE_SCHEDULED -> Triple(
                    R.drawable.widget_dot_outage,
                    palette.outageAccent,
                    eval.remainingMillis?.let {
                        val dur = formatCompactDuration(it)
                        if (narrowRow) dur else "Faltan $dur"
                    } ?: "Sin luz"
                )
                ScheduledState.UNKNOWN -> Triple(
                    R.drawable.widget_dot_unknown,
                    palette.unknownAccent,
                    "Sin info"
                )
            }

            row.setImageViewResource(R.id.widget_fav_dot, dotRes)
            val baseTitle = if (content.showFavoriteNames) circuit.displayTitle() else circuit.code
            val prefix = if (circuit.isPrimaryHome && favorites.size > 1) "⌂ " else ""
            val candidate = "$prefix$baseTitle"
            val labelTextSp = metrics.labelTextSizeSp * fontCompensation
            val formattedLabel = if (content.showFavoriteNames && circuit.customName.isNotBlank() &&
                WidgetUpdateHelper.measureTextWidthDp(candidate, labelTextSp, fontScale) > availableRowLabelDp
            ) {
                "$prefix${circuit.code}\n${circuit.customName}"
            } else {
                candidate
            }

            row.setTextViewText(R.id.widget_fav_label, formattedLabel)
            row.setTextColor(R.id.widget_fav_label, palette.titleColor)
            row.setTextViewTextSize(R.id.widget_fav_label, TypedValue.COMPLEX_UNIT_SP, labelTextSp)

            if (showNextHint && eval.state != ScheduledState.UNKNOWN) {
                val nextText = when {
                    eval.state == ScheduledState.SERVICE_SCHEDULED && eval.currentIntervalEndMillis != null ->
                        "Corte ${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
                    eval.nextServiceStartMillis != null ->
                        "Próx. ${ScheduleEngine.formatTime(eval.nextServiceStartMillis, use24h, zoneId)}"
                    else -> null
                }
                if (nextText != null) {
                    row.setViewVisibility(R.id.widget_fav_next, View.VISIBLE)
                    row.setTextViewText(R.id.widget_fav_next, nextText)
                    row.setTextColor(R.id.widget_fav_next, palette.mutedColor)
                    row.setTextViewTextSize(R.id.widget_fav_next, TypedValue.COMPLEX_UNIT_SP, 9.5f * fontCompensation)
                } else {
                    row.setViewVisibility(R.id.widget_fav_next, View.GONE)
                }
            } else {
                row.setViewVisibility(R.id.widget_fav_next, View.GONE)
            }

            if (content.showFavoriteRemaining) {
                row.setViewVisibility(R.id.widget_fav_status, View.VISIBLE)
                row.setTextViewText(R.id.widget_fav_status, statusLabel)
                row.setTextColor(R.id.widget_fav_status, statusColor)
                row.setTextViewTextSize(R.id.widget_fav_status, TypedValue.COMPLEX_UNIT_SP, metrics.statusTextSizeSp * fontCompensation)
            } else {
                row.setViewVisibility(R.id.widget_fav_status, View.GONE)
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
            val moreRow = RemoteViews(context.packageName, R.layout.widget_favorite_item_row)
            moreRow.setImageViewResource(R.id.widget_fav_dot, R.drawable.widget_dot_unknown)
            moreRow.setTextViewText(R.id.widget_fav_label, "+$remaining favoritos más")
            moreRow.setTextColor(R.id.widget_fav_label, palette.mutedColor)
            moreRow.setTextViewTextSize(R.id.widget_fav_label, TypedValue.COMPLEX_UNIT_SP, (metrics.labelTextSizeSp - 0.5f).coerceAtLeast(9.5f))
            moreRow.setViewVisibility(R.id.widget_fav_next, View.GONE)
            moreRow.setTextViewText(R.id.widget_fav_status, "Ver")
            moreRow.setTextColor(R.id.widget_fav_status, palette.secondaryColor)
            moreRow.setTextViewTextSize(R.id.widget_fav_status, TypedValue.COMPLEX_UNIT_SP, (metrics.statusTextSizeSp - 0.5f).coerceAtLeast(9.5f))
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
                eval.remainingMillis?.let { formatCompactDuration(it) } ?: "Luz"
            )
            ScheduledState.OUTAGE_SCHEDULED -> Triple(
                R.drawable.widget_dot_outage,
                palette.outageAccent,
                eval.remainingMillis?.let { formatCompactDuration(it) } ?: "Sin luz"
            )
            ScheduledState.UNKNOWN -> Triple(
                R.drawable.widget_dot_unknown,
                palette.unknownAccent,
                "Sin info"
            )
        }
        row.setImageViewResource(dotId, dotRes)
        val prefix = if (circuit.isPrimaryHome && favoritesSize > 1) "⌂ " else ""
        val label = if (content.showFavoriteNames && circuit.customName.isNotBlank()) {
            "$prefix${circuit.code} · ${circuit.customName}"
        } else {
            "$prefix${circuit.code}"
        }
        row.setTextViewText(labelId, label)
        row.setTextColor(labelId, palette.titleColor)
        row.setTextViewTextSize(labelId, TypedValue.COMPLEX_UNIT_SP, labelTextSp)
        if (content.showFavoriteRemaining) {
            row.setViewVisibility(statusId, View.VISIBLE)
            row.setTextViewText(statusId, statusLabel)
            row.setTextColor(statusId, statusColor)
            row.setTextViewTextSize(statusId, TypedValue.COMPLEX_UNIT_SP, statusTextSp)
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
        val compactMode: Boolean
    )
}
