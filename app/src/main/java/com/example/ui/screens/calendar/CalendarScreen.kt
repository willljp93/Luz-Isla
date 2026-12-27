package com.example.ui.screens.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.RuleSource
import com.example.domain.model.ScheduledState
import com.example.ui.components.AdaptiveScreenHeader
import com.example.ui.components.AllFavoritesSegmentedSwitch
import com.example.ui.components.Continuous3DTickerTimeline
import com.example.ui.components.ScreenLoadingCard
import com.example.ui.components.SingleLineScrollableRow
import com.example.ui.components.StateNoticeCard
import com.example.ui.components.Timeline24hBar
import com.example.ui.components.TimelineDailyHoursSummaryCard
import com.example.ui.components.TimelineIntervalsSummaryList
import com.example.ui.components.TimelineSegmentDetailCard
import com.example.ui.components.TimelineSegmentLegend
import com.example.ui.components.UnifiedCompactPill
import com.example.ui.screens.circuits.CircuitSelectorDialog
import com.example.ui.theme.LocalAtmosphericBlurSupported
import com.example.ui.theme.LocalBottomOverlayPadding
import com.example.ui.theme.LocalElectricStatusColors
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.LuzIslaMotion
import com.example.ui.theme.asTabularNumeric
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.expressiveSurfaceOverlayColor
import java.time.LocalDate

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusColors = LocalElectricStatusColors.current
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val isDark = LocalIsDarkTheme.current
    val liteMode = LocalLiteMode.current
    val blurSupported = LocalAtmosphericBlurSupported.current
    val today = remember(state.nowMillis, state.zoneId) {
        java.time.Instant.ofEpochMilli(state.nowMillis).atZone(state.zoneId).toLocalDate()
    }
    val nowMillis = remember(state.selectedDate, today, state.nowMillis) {
        if (state.selectedDate == today) state.nowMillis else null
    }
    var showCircuitPickerDialog by remember { mutableStateOf(false) }
    var wheelSnapToNowTrigger by remember { mutableIntStateOf(0) }
    val circuitByCode = remember(state.activeCircuits) {
        state.activeCircuits.associateBy { it.code.uppercase() }
    }

    val bottomOverlayPadding = LocalBottomOverlayPadding.current
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("calendar_lazy_column"),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 12.dp,
                end = 16.dp,
                bottom = 16.dp + bottomOverlayPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "calendar_title") {
                AdaptiveScreenHeader(
                    title = "Calendario y Línea de Tiempo",
                    subtitle = "Explora horarios por día, semana, circuito, rotativos o fijos."
                )
            }

            stickyHeader(key = "calendar_date_bar") {
                Surface(
                    color = expressiveSurfaceOverlayColor(
                        base = MaterialTheme.colorScheme.background,
                        isDark = isDark,
                        blurSupported = blurSupported,
                        liteMode = liteMode
                    ),
                    tonalElevation = if (liteMode) 0.dp else 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            val isWeeklyMode = state.viewMode == CalendarViewMode.WEEKLY_7_DAYS
                            val isCurrentPeriod = if (isWeeklyMode) state.isCurrentWeek else state.selectedDate == today
                            val periodInteraction = remember { MutableInteractionSource() }
                            val periodBg by animateColorAsState(
                                targetValue = if (isCurrentPeriod) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                animationSpec = LuzIslaMotion.snappySpring(motionEnabled),
                                label = "calendar_period_bg"
                            )
                            val periodBorder by animateColorAsState(
                                targetValue = if (isCurrentPeriod) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                animationSpec = LuzIslaMotion.snappySpring(motionEnabled),
                                label = "calendar_period_border"
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = periodBg,
                                border = BorderStroke(1.dp, periodBorder),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .expressivePressScale(periodInteraction, pressedScale = 0.95f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(
                                        interactionSource = periodInteraction,
                                        indication = ripple()
                                    ) {
                                        viewModel.selectDate(today)
                                        if (state.viewMode == CalendarViewMode.BY_CIRCUIT) {
                                            wheelSnapToNowTrigger++
                                        }
                                    }
                                    .testTag(if (isWeeklyMode) "calendar_current_week_button" else "calendar_today_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isWeeklyMode) Icons.Filled.DateRange else Icons.Filled.CalendarToday,
                                        contentDescription = if (isWeeklyMode) "Ir a esta semana" else "Ir a hoy",
                                        tint = if (isCurrentPeriod) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Hoy",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isCurrentPeriod) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                                ) {
                                    IconButton(
                                        onClick = { viewModel.shiftCalendarPeriod(-1) },
                                        enabled = state.canNavigatePrevious,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag(if (isWeeklyMode) "calendar_prev_week" else "calendar_prev_day")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = if (isWeeklyMode) "Semana anterior" else "Día anterior"
                                        )
                                    }

                                    if (isWeeklyMode) {
                                        AnimatedContent(
                                            targetState = Triple(state.weekStart, state.weekEnd, state.activeCycleBanner),
                                            transitionSpec = {
                                                fadeIn(LuzIslaMotion.effectTween(motionEnabled, 180)) togetherWith
                                                    fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140))
                                            },
                                            label = "calendar_week_title",
                                            modifier = Modifier.weight(1f)
                                        ) { (_, _, cycleBanner) ->
                                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                                val fontScale = LocalDensity.current.fontScale
                                                val badgeText = if (maxWidth < 115.dp || fontScale >= 1.35f) {
                                                    "S${state.weekNumber} · ${state.weekYear}"
                                                } else {
                                                    "Sem. ${state.weekNumber} · ${state.weekYear}"
                                                }
                                                val rangeFontSize = when {
                                                    maxWidth >= 180.dp -> 13.sp
                                                    maxWidth >= 145.dp -> 11.5.sp
                                                    else -> 10.5.sp
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 2.dp)
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                                        modifier = Modifier.testTag("calendar_week_number")
                                                    ) {
                                                        Text(
                                                            text = badgeText,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 10.5.sp,
                                                                lineHeight = 12.sp,
                                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                                            ).asTabularNumeric(),
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = state.weekRangeText,
                                                        style = MaterialTheme.typography.titleSmall.copy(
                                                            fontSize = rangeFontSize,
                                                            lineHeight = (rangeFontSize.value + 3f).sp,
                                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                                        ),
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = if (fontScale >= 1.35f) 2 else 1,
                                                        softWrap = fontScale >= 1.35f,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.testTag("calendar_week_range")
                                                    )
                                                    if (cycleBanner != null) {
                                                        val weekActivationName = cycleBanner.weekActivationCycleName
                                                        val weekActivationDate = cycleBanner.weekActivationDate
                                                        val hasWeekActivation = weekActivationName != null && weekActivationDate != null
                                                        val label = if (hasWeekActivation) {
                                                            val shortDay = ScheduleEngine.formatShortDate(weekActivationDate)
                                                            "${formatCycleIndicatorText(weekActivationName, isActivation = true)} ($shortDay)"
                                                        } else {
                                                            formatCycleIndicatorText(cycleBanner.cycleName, isActivation = false)
                                                        }
                                                        CalendarCycleIndicator(
                                                            text = label,
                                                            isActivationHighlighted = hasWeekActivation
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        AnimatedContent(
                                            targetState = state.selectedDate to state.activeCycleBanner,
                                            transitionSpec = {
                                                fadeIn(LuzIslaMotion.effectTween(motionEnabled, 180)) togetherWith
                                                    fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140))
                                            },
                                            label = "calendar_date_title",
                                            modifier = Modifier.weight(1f)
                                        ) { (targetDate, cycleBanner) ->
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 2.dp)
                                            ) {
                                                val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                                                Text(
                                                    text = ScheduleEngine.formatDateEs(targetDate),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = if (largeFontScale) 2 else 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (cycleBanner != null) {
                                                    CalendarCycleIndicator(
                                                        text = formatCycleIndicatorText(
                                                            cycleName = cycleBanner.cycleName,
                                                            isActivation = cycleBanner.isActivationDay
                                                        ),
                                                        isActivationHighlighted = cycleBanner.isActivationDay
                                                    )
                                                } else if (targetDate == LocalDate.of(2026, 11, 19) ||
                                                    targetDate == LocalDate.of(2026, 11, 20)
                                                ) {
                                                    Text(
                                                        text = "Histórico de prueba",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = statusColors.favorite,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = { viewModel.shiftCalendarPeriod(1) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag(if (isWeeklyMode) "calendar_next_week" else "calendar_next_day")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = if (isWeeklyMode) "Semana siguiente" else "Día siguiente"
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    }
                }
            }

            item(key = "calendar_header_controls") {
                val hasUnknownInCurrentView = remember(
                    state.viewMode,
                    state.circuitTimelines,
                    state.filterCounts,
                    state.weeklyTimeline,
                    state.selectedCircuitCode,
                    state.selectedDate,
                    state.groupTimelines,
                    state.fixedTimelines
                ) {
                    when (state.viewMode) {
                        CalendarViewMode.DAILY_COMPARATIVE -> {
                            state.circuitTimelines.any { row ->
                                row.segments.any { it.state == ScheduledState.UNKNOWN }
                            } || (state.filterCounts[CalendarCircuitFilter.UNKNOWN] ?: 0) > 0
                        }
                        CalendarViewMode.WEEKLY_7_DAYS -> {
                            state.weeklyTimeline.values.any { segs ->
                                segs.any { it.state == ScheduledState.UNKNOWN }
                            }
                        }
                        CalendarViewMode.BY_CIRCUIT -> {
                            val activeRow = state.circuitTimelines.firstOrNull {
                                it.circuit.code == state.selectedCircuitCode
                            } ?: state.activeCircuits.firstOrNull {
                                it.code == state.selectedCircuitCode
                            }?.let {
                                CircuitTimelineRow(it, state.weeklyTimeline[state.selectedDate].orEmpty())
                            }
                            activeRow?.segments?.any { it.state == ScheduledState.UNKNOWN } == true
                        }
                        CalendarViewMode.GROUPS -> {
                            state.groupTimelines.any { row ->
                                row.segments.any { it.state == ScheduledState.UNKNOWN }
                            }
                        }
                        CalendarViewMode.FIXED -> {
                            state.fixedTimelines.any { row ->
                                row.segments.any { it.state == ScheduledState.UNKNOWN }
                            }
                        }
                    }
                }
                val hasOverrideInCurrentView = remember(
                    state.viewMode,
                    state.circuitTimelines,
                    state.weeklyTimeline,
                    state.selectedCircuitCode,
                    state.selectedDate,
                    state.fixedTimelines
                ) {
                    fun isOverride(src: RuleSource) =
                        src == RuleSource.MANUAL_EXCEPTION || src == RuleSource.EXPLICIT_FORECAST
                    when (state.viewMode) {
                        CalendarViewMode.DAILY_COMPARATIVE -> {
                            state.circuitTimelines.any { row ->
                                row.segments.any { isOverride(it.source) }
                            }
                        }
                        CalendarViewMode.WEEKLY_7_DAYS -> {
                            state.weeklyTimeline.values.any { segs ->
                                segs.any { isOverride(it.source) }
                            }
                        }
                        CalendarViewMode.BY_CIRCUIT -> {
                            val activeRow = state.circuitTimelines.firstOrNull {
                                it.circuit.code == state.selectedCircuitCode
                            } ?: state.activeCircuits.firstOrNull {
                                it.code == state.selectedCircuitCode
                            }?.let {
                                CircuitTimelineRow(it, state.weeklyTimeline[state.selectedDate].orEmpty())
                            }
                            activeRow?.let { row ->
                                row.segments.any { isOverride(it.source) } ||
                                    row.fullDaySegments.any { isOverride(it.source) }
                            } == true
                        }
                        CalendarViewMode.GROUPS -> false
                        CalendarViewMode.FIXED -> {
                            state.fixedTimelines.any { row ->
                                row.segments.any { isOverride(it.source) }
                            }
                        }
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 0.dp)
                    ) {
                        SingleLineScrollableRow(
                            spacing = 6.dp,
                            selectedKey = state.viewMode
                        ) {
                            CalendarViewMode.entries.forEach { mode ->
                                val selected = state.viewMode == mode
                                val modeIcon = when (mode) {
                                    CalendarViewMode.DAILY_COMPARATIVE -> Icons.AutoMirrored.Filled.ViewList
                                    CalendarViewMode.WEEKLY_7_DAYS -> Icons.Filled.DateRange
                                    CalendarViewMode.BY_CIRCUIT -> Icons.Filled.Timeline
                                    CalendarViewMode.GROUPS -> Icons.Filled.Groups
                                    CalendarViewMode.FIXED -> Icons.Filled.Schedule
                                }
                                UnifiedCompactPill(
                                    selected = selected,
                                    icon = modeIcon,
                                    label = mode.label,
                                    onClick = { viewModel.selectViewMode(mode) },
                                    modifier = Modifier
                                        .scrollableItemKey(mode)
                                        .testTag("calendar_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        when (state.viewMode) {
                            CalendarViewMode.DAILY_COMPARATIVE -> {
                                val statusFilters = listOf(
                                    CalendarCircuitFilter.WITH_SERVICE,
                                    CalendarCircuitFilter.OUTAGE,
                                    CalendarCircuitFilter.UNKNOWN
                                ).filter { filter ->
                                    val count = state.filterCounts[filter] ?: 0
                                    if (filter == CalendarCircuitFilter.UNKNOWN) {
                                        count > 0
                                    } else {
                                        state.selectedFilter == filter || count > 0
                                    }
                                }

                                SingleLineScrollableRow(
                                    spacing = 6.dp,
                                    selectedKey = state.selectedFilter
                                ) {
                                    AllFavoritesSegmentedSwitch(
                                        allSelected = state.selectedFilter == CalendarCircuitFilter.ALL,
                                        favoritesSelected = state.selectedFilter == CalendarCircuitFilter.FAVORITES,
                                        onSelectAll = { viewModel.selectFilter(CalendarCircuitFilter.ALL) },
                                        onSelectFavorites = { viewModel.selectFilter(CalendarCircuitFilter.FAVORITES) },
                                        allTestTag = "calendar_filter_all",
                                        favoritesTestTag = "calendar_filter_favorites",
                                        segmentWidth = 32.dp,
                                        visualHeight = 32.dp,
                                        allModifier = Modifier.scrollableItemKey(CalendarCircuitFilter.ALL),
                                        favoritesModifier = Modifier.scrollableItemKey(CalendarCircuitFilter.FAVORITES)
                                    )

                                    statusFilters.forEach { filter ->
                                        val selected = state.selectedFilter == filter
                                        val badgeColor = when (filter) {
                                            CalendarCircuitFilter.WITH_SERVICE -> statusColors.service
                                            CalendarCircuitFilter.OUTAGE -> statusColors.outage
                                            CalendarCircuitFilter.UNKNOWN -> statusColors.unknown
                                            else -> MaterialTheme.colorScheme.primary
                                        }
                                        val filterIcon = when (filter) {
                                            CalendarCircuitFilter.WITH_SERVICE -> Icons.Filled.Bolt
                                            CalendarCircuitFilter.OUTAGE -> Icons.Filled.PowerOff
                                            CalendarCircuitFilter.UNKNOWN -> Icons.AutoMirrored.Filled.HelpOutline
                                            else -> Icons.AutoMirrored.Filled.ViewList
                                        }
                                        UnifiedCompactPill(
                                            selected = selected,
                                            icon = filterIcon,
                                            label = filter.label,
                                            selectedAccentColor = badgeColor,
                                            useBadgeIconCircle = true,
                                            onClick = {
                                                val next = if (selected) CalendarCircuitFilter.ALL else filter
                                                viewModel.selectFilter(next)
                                            },
                                            modifier = Modifier
                                                .scrollableItemKey(filter)
                                                .testTag("calendar_filter_${filter.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            CalendarViewMode.WEEKLY_7_DAYS,
                            CalendarViewMode.BY_CIRCUIT -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    TimelineSegmentLegend(
                                        showUnknown = hasUnknownInCurrentView,
                                        showOverride = hasOverrideInCurrentView,
                                        compact = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    AllFavoritesSegmentedSwitch(
                                        allSelected = state.selectedFilter == CalendarCircuitFilter.ALL,
                                        favoritesSelected = state.selectedFilter == CalendarCircuitFilter.FAVORITES,
                                        onSelectAll = { viewModel.selectFilter(CalendarCircuitFilter.ALL) },
                                        onSelectFavorites = { viewModel.selectFilter(CalendarCircuitFilter.FAVORITES) },
                                        allTestTag = "calendar_filter_all",
                                        favoritesTestTag = "calendar_filter_favorites",
                                        segmentWidth = 32.dp,
                                        visualHeight = 32.dp
                                    )
                                }
                            }

                            CalendarViewMode.GROUPS,
                            CalendarViewMode.FIXED -> {
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 40.dp)
                                        .padding(vertical = 8.dp)
                                ) {
                                    TimelineSegmentLegend(
                                        showUnknown = hasUnknownInCurrentView,
                                        showOverride = hasOverrideInCurrentView,
                                        compact = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.isLoading) {
                item(key = "calendar_loading") {
                    ScreenLoadingCard(
                        title = "Cargando calendario…",
                        subtitle = "Preparando líneas de tiempo y bloques de rotación.",
                        testTag = "calendar_loading_card"
                    )
                }
            } else {
                when (state.viewMode) {
                    CalendarViewMode.DAILY_COMPARATIVE -> {
                        if (state.circuitTimelines.isEmpty()) {
                            item(key = "calendar_empty_filter") {
                                if (state.activeCircuits.isNotEmpty()) {
                                    StateNoticeCard(
                                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                                        title = "Sin circuitos en este filtro",
                                        subtitle = "Ningún circuito coincide con el filtro seleccionado para esta fecha.",
                                        actionLabel = "Ver todos",
                                        onAction = { viewModel.selectFilter(CalendarCircuitFilter.ALL) },
                                        testTag = "calendar_empty_filtered_card"
                                    )
                                } else {
                                    StateNoticeCard(
                                        icon = Icons.Filled.EventBusy,
                                        title = "Sin circuitos activos",
                                        subtitle = "Activa o agrega circuitos en la pestaña Circuitos para ver sus horarios.",
                                        testTag = "calendar_empty_catalog_card"
                                    )
                                }
                            }
                        } else {
                            if (!state.hasAnyForecastOnSelectedDate) {
                                item(key = "no_forecast_banner") {
                                    NoForecastNoticeCard(date = state.selectedDate)
                                }
                            }
                            items(
                                items = state.circuitTimelines,
                                key = { it.circuit.code },
                                contentType = { "circuit_timeline" }
                            ) { row ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (row.circuit.isPrimaryHome) {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    border = BorderStroke(
                                        width = if (row.circuit.isPrimaryHome) 1.6.dp else 1.dp,
                                        color = if (row.circuit.isPrimaryHome) statusColors.favorite else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectCircuit(row.circuit.code)
                                            viewModel.selectViewMode(CalendarViewMode.BY_CIRCUIT)
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                if (row.circuit.isPrimaryHome) {
                                                    Icon(
                                                        Icons.Filled.Home,
                                                        contentDescription = "Mi vivienda",
                                                        tint = statusColors.favorite,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Text(
                                                    text = row.circuit.displayTitle(),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = if (LocalDensity.current.fontScale >= 1.25f) 2 else 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (row.circuit.isFavorite) {
                                                    Icon(
                                                        Icons.Filled.Star,
                                                        contentDescription = "Favorito",
                                                        tint = statusColors.favorite,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "Detalles",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        Timeline24hBar(
                                            date = state.selectedDate,
                                            segments = row.segments,
                                            barHeight = 28.dp,
                                            currentTimeMillis = nowMillis,
                                            windowStartMillis = state.windowStartMillis,
                                            windowEndMillis = state.windowEndMillis,
                                            use24h = state.use24h,
                                            zoneId = state.zoneId,
                                            sunriseMinutes = state.sunriseMinutes,
                                            sunsetMinutes = state.sunsetMinutes,
                                            hourStepHours = state.timelineHourStepHours,
                                            enableElectricAnimations = state.enableElectricAnimations,
                                            onSegmentTap = {
                                                viewModel.selectCircuit(row.circuit.code)
                                                viewModel.selectViewMode(CalendarViewMode.BY_CIRCUIT)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CalendarViewMode.BY_CIRCUIT -> {
                        val pickerCircuits = state.filteredCircuits.ifEmpty { state.activeCircuits }
                        item(key = "circuit_selector") {
                            CircuitDropdownStepperBar(
                                circuits = pickerCircuits,
                                selectedCode = state.selectedCircuitCode,
                                favoriteColor = statusColors.favorite,
                                onSelectCode = viewModel::selectCircuit,
                                onOpenPicker = { showCircuitPickerDialog = true }
                            )
                        }
                        val selectedRow = state.circuitTimelines.firstOrNull { it.circuit.code == state.selectedCircuitCode }
                            ?: state.activeCircuits.firstOrNull { it.code == state.selectedCircuitCode }?.let { c ->
                                CircuitTimelineRow(c, state.weeklyTimeline[state.selectedDate].orEmpty())
                            }
                        if (selectedRow == null) {
                            item(key = "no_circuit_selected") {
                                StateNoticeCard(
                                    icon = Icons.Filled.EventBusy,
                                    title = "No hay circuito seleccionado",
                                    subtitle = "Agrega o activa un circuito para ver su línea de tiempo detallada."
                                )
                            }
                        } else {
                            item(key = "continuous_3d_wheel") {
                                val initialWheelMillis = remember(selectedRow.circuit.code) {
                                    if (state.selectedDate == today) {
                                        state.nowMillis
                                    } else {
                                        state.selectedDate.atTime(12, 0).atZone(state.zoneId).toInstant().toEpochMilli()
                                    }
                                }
                                val minWheelMillis = remember(state.minCalendarDate, state.zoneId) {
                                    state.minCalendarDate?.atStartOfDay(state.zoneId)?.toInstant()?.toEpochMilli()
                                }
                                Continuous3DTickerTimeline(
                                    circuitCode = selectedRow.circuit.code,
                                    snapshot = state.snapshot,
                                    nowMillis = state.nowMillis,
                                    use24h = state.use24h,
                                    zoneId = state.zoneId,
                                    initialFocusMillis = initialWheelMillis,
                                    targetDate = state.selectedDate,
                                    snapToNowTrigger = wheelSnapToNowTrigger,
                                    onFocusedDateChanged = { focusedDate ->
                                        if (focusedDate != state.selectedDate) {
                                            viewModel.selectDate(focusedDate)
                                        }
                                    },
                                    minMillis = minWheelMillis
                                )
                            }
                            item(key = "individual_timeline_card") {
                                AnimatedContent(
                                    targetState = state.selectedDate to selectedRow,
                                    transitionSpec = {
                                        fadeIn(LuzIslaMotion.effectTween(motionEnabled, 180)) togetherWith
                                            fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140))
                                    },
                                    label = "calendar_day_detail"
                                ) { (targetDate, dayRow) ->
                                    Surface(
                                        shape = MaterialTheme.shapes.large,
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "Detalle del día: ${dayRow.circuit.displayTitle()}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (state.centerTimelineOnNow && targetDate == today) {
                                                    Text(
                                                        text = "Gráfico centrado en la hora actual (±12h)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            val activeSelectedSegment = state.selectedSegment?.takeIf { sel ->
                                                dayRow.segments.any {
                                                    it.startMillis == sel.startMillis &&
                                                        it.endMillis == sel.endMillis &&
                                                        it.state == sel.state &&
                                                        it.source == sel.source
                                                } || dayRow.fullDaySegments.any {
                                                    it.startMillis == sel.startMillis &&
                                                        it.endMillis == sel.endMillis &&
                                                        it.state == sel.state &&
                                                        it.source == sel.source
                                                }
                                            }
                                            Timeline24hBar(
                                                date = targetDate,
                                                segments = dayRow.segments,
                                                barHeight = 40.dp,
                                                currentTimeMillis = if (targetDate == today) state.nowMillis else null,
                                                windowStartMillis = state.windowStartMillis,
                                                windowEndMillis = state.windowEndMillis,
                                                use24h = state.use24h,
                                                zoneId = state.zoneId,
                                                sunriseMinutes = state.sunriseMinutes,
                                                sunsetMinutes = state.sunsetMinutes,
                                                hourStepHours = state.timelineHourStepHours,
                                                enableElectricAnimations = state.enableElectricAnimations,
                                                selectedSegment = activeSelectedSegment,
                                                onSegmentTap = { seg ->
                                                    viewModel.selectSegment(dayRow.circuit.displayTitle(), seg)
                                                }
                                            )
                                            if (activeSelectedSegment != null) {
                                                TimelineSegmentDetailCard(
                                                    segment = activeSelectedSegment,
                                                    use24h = state.use24h,
                                                    zoneId = state.zoneId,
                                                    modifier = Modifier.testTag("calendar_selected_segment_detail")
                                                )
                                            }
                                            TimelineDailyHoursSummaryCard(
                                                segments = dayRow.fullDaySegments,
                                                testTag = "calendar_day_hours_summary"
                                            )
                                            TimelineIntervalsSummaryList(
                                                segments = dayRow.fullDaySegments,
                                                selectedSegment = activeSelectedSegment,
                                                use24h = state.use24h,
                                                zoneId = state.zoneId,
                                                onSelect = { seg ->
                                                    viewModel.selectSegment(dayRow.circuit.displayTitle(), seg)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CalendarViewMode.WEEKLY_7_DAYS -> {
                        val pickerCircuits = state.filteredCircuits.ifEmpty { state.activeCircuits }
                        item(key = "weekly_circuit_picker") {
                            CircuitDropdownStepperBar(
                                circuits = pickerCircuits,
                                selectedCode = state.selectedCircuitCode,
                                favoriteColor = statusColors.favorite,
                                onSelectCode = viewModel::selectCircuit,
                                onOpenPicker = { showCircuitPickerDialog = true }
                            )
                        }
                        if (state.weeklyTimeline.isEmpty()) {
                            item(key = "weekly_empty") {
                                StateNoticeCard(
                                    icon = Icons.Filled.EventBusy,
                                    title = "Sin vista semanal disponible",
                                    subtitle = "Selecciona o activa un circuito para ver los próximos 7 días."
                                )
                            }
                        } else {
                            items(
                                items = state.weeklyTimeline.entries.toList(),
                                key = { it.key.toEpochDay() },
                                contentType = { "weekly_day" }
                            ) { (day, segments) ->
                                val isDayToday = day == today
                                val isBeforeMinDate = state.minCalendarDate != null && day.isBefore(state.minCalendarDate)

                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (isDayToday) {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    border = BorderStroke(
                                        width = if (isDayToday) 1.4.dp else 1.dp,
                                        color = if (isDayToday) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("calendar_week_day_$day")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                                        FlowRow(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = ScheduleEngine.formatDateEs(day),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (isDayToday) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (isBeforeMinDate) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = if (largeFontScale) 2 else 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.align(Alignment.CenterVertically)
                                            )

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.align(Alignment.CenterVertically)
                                            ) {
                                                if (isDayToday) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            text = "Hoy",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (isBeforeMinDate) {
                                                    Text(
                                                        text = "Previo al 1.er ciclo",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = if (largeFontScale) 2 else 1,
                                                        softWrap = largeFontScale,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                } else {
                                                    Text(
                                                        text = "Detalle",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        softWrap = largeFontScale,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .clickable {
                                                                viewModel.selectDate(day)
                                                                viewModel.selectViewMode(CalendarViewMode.BY_CIRCUIT)
                                                            }
                                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Timeline24hBar(
                                            date = day,
                                            segments = segments,
                                            barHeight = 26.dp,
                                            currentTimeMillis = if (day == today) state.nowMillis else null,
                                            use24h = state.use24h,
                                            zoneId = state.zoneId,
                                            sunriseMinutes = state.sunriseMinutes,
                                            sunsetMinutes = state.sunsetMinutes,
                                            hourStepHours = state.timelineHourStepHours,
                                            enableElectricAnimations = state.enableElectricAnimations,
                                            onSegmentTap = {
                                                if (!isBeforeMinDate) {
                                                    viewModel.selectDate(day)
                                                    viewModel.selectViewMode(CalendarViewMode.BY_CIRCUIT)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CalendarViewMode.GROUPS -> {
                        if (state.groupTimelines.isEmpty()) {
                            item(key = "no_groups") {
                                val hasActiveCycles = state.snapshot.cycles.any { it.isActive }
                                val hasAnyCycles = state.snapshot.cycles.isNotEmpty()
                                val (emptyTitle, emptySubtitle) = when {
                                    hasActiveCycles ->
                                        "Sin ciclo vigente para esta fecha" to
                                            "Los grupos rotativos solo se muestran en fechas dentro de un ciclo activo."
                                    hasAnyCycles ->
                                        "No hay ciclos rotativos activos" to
                                            "Activa un ciclo en Circuitos > Programación para visualizar sus grupos aquí."
                                    else ->
                                        "No hay grupos rotativos" to
                                            "Crea grupos en la pestaña Circuitos para visualizar sus turnos rotativos aquí."
                                }
                                StateNoticeCard(
                                    icon = Icons.Filled.Groups,
                                    title = emptyTitle,
                                    subtitle = emptySubtitle,
                                    testTag = "calendar_no_groups_notice"
                                )
                            }
                        } else {
                            items(
                                items = state.groupTimelines,
                                key = { it.group.id },
                                contentType = { "group_timeline" }
                            ) { row ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = row.group.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val svcText = ScheduleEngine.formatDurationHuman(row.group.serviceDurationMinutes * 60_000L)
                                        val outText = ScheduleEngine.formatDurationHuman(row.group.outageDurationMinutes * 60_000L)
                                        val cyclePrefix = row.cycleName?.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()
                                        Text(
                                            text = "${cyclePrefix}${svcText} servicio / ${outText} sin servicio",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = if (row.memberCodes.isEmpty()) "Circuitos" else "Circuitos (${row.memberCodes.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (row.memberCodes.isEmpty()) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                                ) {
                                                    Text(
                                                        text = "Ninguno asignado",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 9.5.sp,
                                                            lineHeight = 11.5.sp,
                                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            } else {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    row.memberCodes.forEach { code ->
                                                        val c = circuitByCode[code.uppercase()]
                                                        ProminentCircuitTagChip(
                                                            code = code,
                                                            label = c?.displayTitle() ?: code,
                                                            isPrimaryHome = c?.isPrimaryHome == true,
                                                            isFavorite = c?.isFavorite == true,
                                                            onClick = {
                                                                viewModel.selectCircuit(code)
                                                                viewModel.selectViewMode(CalendarViewMode.BY_CIRCUIT)
                                                            },
                                                            tagName = "rotativo_circuit_tag_${code}"
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Timeline24hBar(
                                            date = state.selectedDate,
                                            segments = row.segments,
                                            barHeight = 28.dp,
                                            currentTimeMillis = nowMillis,
                                            windowStartMillis = state.windowStartMillis,
                                            windowEndMillis = state.windowEndMillis,
                                            use24h = state.use24h,
                                            zoneId = state.zoneId,
                                            sunriseMinutes = state.sunriseMinutes,
                                            sunsetMinutes = state.sunsetMinutes,
                                            hourStepHours = state.timelineHourStepHours,
                                            enableElectricAnimations = state.enableElectricAnimations
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CalendarViewMode.FIXED -> {
                        if (state.fixedTimelines.isEmpty()) {
                            item(key = "no_fixed_circuits") {
                                StateNoticeCard(
                                    icon = Icons.Filled.Schedule,
                                    title = "No hay circuitos con horario fijo",
                                    subtitle = "Asigna horario fijo a circuitos en la pestaña Circuitos para visualizarlos aquí."
                                )
                            }
                        } else {
                            items(
                                items = state.fixedTimelines,
                                key = { it.key },
                                contentType = { "fixed_timeline" }
                            ) { row ->
                                val hasPrimary = row.circuits.any { it.isPrimaryHome }
                                val hasFavorite = row.circuits.any { it.isFavorite }
                                val targetCircuit = row.circuits.firstOrNull { it.isPrimaryHome }
                                    ?: row.circuits.firstOrNull { it.isFavorite }
                                    ?: row.circuits.firstOrNull()

                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (hasPrimary) {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    border = BorderStroke(
                                        width = if (hasPrimary) 1.6.dp else 1.dp,
                                        color = if (hasPrimary) statusColors.favorite else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = targetCircuit != null) {
                                            if (targetCircuit != null) {
                                                viewModel.selectCircuit(targetCircuit.code)
                                                viewModel.selectViewMode(CalendarViewMode.BY_CIRCUIT)
                                            }
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                if (hasPrimary) {
                                                    Icon(
                                                        Icons.Filled.Home,
                                                        contentDescription = "Mi vivienda",
                                                        tint = statusColors.favorite,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Text(
                                                    text = row.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (hasFavorite) {
                                                    Icon(
                                                        Icons.Filled.Star,
                                                        contentDescription = "Favorito",
                                                        tint = statusColors.favorite,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "Detalles",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = if (row.circuits.size == 1) "Circuito" else "Circuitos (${row.circuits.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                row.circuits.forEach { circuit ->
                                                    ProminentCircuitTagChip(
                                                        code = circuit.code,
                                                        label = circuit.displayTitle(),
                                                        isPrimaryHome = circuit.isPrimaryHome,
                                                        isFavorite = circuit.isFavorite,
                                                        onClick = {
                                                            viewModel.selectCircuit(circuit.code)
                                                            viewModel.selectViewMode(CalendarViewMode.BY_CIRCUIT)
                                                        },
                                                        tagName = "fixed_circuit_tag_${circuit.code}"
                                                    )
                                                }
                                            }
                                        }
                                        Timeline24hBar(
                                            date = state.selectedDate,
                                            segments = row.segments,
                                            barHeight = 28.dp,
                                            currentTimeMillis = nowMillis,
                                            windowStartMillis = state.windowStartMillis,
                                            windowEndMillis = state.windowEndMillis,
                                            use24h = state.use24h,
                                            zoneId = state.zoneId,
                                            sunriseMinutes = state.sunriseMinutes,
                                            sunsetMinutes = state.sunsetMinutes,
                                            hourStepHours = state.timelineHourStepHours,
                                            enableElectricAnimations = state.enableElectricAnimations,
                                            onSegmentTap = {
                                                if (targetCircuit != null) {
                                                    viewModel.selectCircuit(targetCircuit.code)
                                                    viewModel.selectViewMode(CalendarViewMode.BY_CIRCUIT)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCircuitPickerDialog) {
        CircuitSelectorDialog(
            title = "Seleccionar circuito",
            circuits = state.activeCircuits,
            selectedCode = state.selectedCircuitCode.orEmpty(),
            onSelect = { code ->
                viewModel.selectCircuit(code)
                showCircuitPickerDialog = false
            },
            onDismiss = { showCircuitPickerDialog = false }
        )
    }
}

@Composable
private fun CircuitDropdownStepperBar(
    circuits: List<Circuit>,
    selectedCode: String?,
    favoriteColor: androidx.compose.ui.graphics.Color,
    onSelectCode: (String) -> Unit,
    onOpenPicker: () -> Unit
) {
    val currentIndex = circuits.indexOfFirst { it.code.equals(selectedCode, ignoreCase = true) }
    val selectedCircuit = circuits.getOrNull(currentIndex) ?: circuits.firstOrNull()

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = {
                    if (circuits.isNotEmpty()) {
                        val prev = if (currentIndex <= 0) circuits.lastIndex else currentIndex - 1
                        onSelectCode(circuits[prev].code)
                    }
                },
                enabled = circuits.size > 1,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("calendar_prev_circuit")
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Circuito anterior")
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = circuits.isNotEmpty(), onClick = onOpenPicker)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .testTag("calendar_circuit_picker_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedCircuit?.displayTitle() ?: "Sin circuitos",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (circuits.size > 1 && currentIndex >= 0) {
                        Text(
                            text = "Circuito ${currentIndex + 1} de ${circuits.size} • Toca para buscar",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (selectedCircuit?.isFavorite == true) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "Favorito",
                        tint = favoriteColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Icon(
                    Icons.Filled.ArrowDropDown,
                    contentDescription = "Buscar circuito",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = {
                    if (circuits.isNotEmpty()) {
                        val next = if (currentIndex < 0 || currentIndex >= circuits.lastIndex) 0 else currentIndex + 1
                        onSelectCode(circuits[next].code)
                    }
                },
                enabled = circuits.size > 1,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("calendar_next_circuit")
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Siguiente circuito")
            }
        }
    }
}

@Composable
private fun ProminentCircuitTagChip(
    code: String,
    label: String,
    isPrimaryHome: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    tagName: String
) {
    val statusColors = LocalElectricStatusColors.current
    val containerColor = when {
        isPrimaryHome -> statusColors.favoriteContainer
        isFavorite -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
    }
    val contentColor = when {
        isPrimaryHome -> statusColors.onFavoriteContainer
        isFavorite -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val borderColor = when {
        isPrimaryHome -> statusColors.favorite.copy(alpha = 0.55f)
        isFavorite -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        border = BorderStroke(0.8.dp, borderColor),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(tagName)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            if (isPrimaryHome) {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = "Mi vivienda",
                    tint = statusColors.favorite,
                    modifier = Modifier.size(9.dp)
                )
            } else if (isFavorite) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = "Favorito",
                    tint = statusColors.favorite,
                    modifier = Modifier.size(9.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(9.dp)
                )
            }
            Text(
                text = label.ifBlank { code },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    lineHeight = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NoForecastNoticeCard(date: LocalDate) {
    StateNoticeCard(
        icon = Icons.Filled.EventBusy,
        title = "Sin programación para el ${ScheduleEngine.formatShortDate(date)}",
        subtitle = "Los circuitos sin regla fija o grupo rotativo aparecen sin información. La aplicación no inventa horarios.",
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        centered = false,
        testTag = "calendar_no_forecast_notice"
    )
}

private fun formatCycleIndicatorText(cycleName: String, isActivation: Boolean): String {
    val trimmed = cycleName.trim()
    if (trimmed.isEmpty()) return ""
    return when {
        isActivation -> "Nuevo ciclo: $trimmed"
        trimmed.startsWith("ciclo", ignoreCase = true) -> trimmed
        else -> "Ciclo: $trimmed"
    }
}

@Composable
private fun CalendarCycleIndicator(
    text: String,
    isActivationHighlighted: Boolean,
    modifier: Modifier = Modifier
) {
    if (text.isBlank()) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.testTag("calendar_active_cycle_indicator")
    ) {
        if (isActivationHighlighted) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("calendar_cycle_activation_badge")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Autorenew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Autorenew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
