package com.example.ui.screens.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.CalendarWeekDefinition
import com.example.domain.engine.CalendarWeekStart
import com.example.domain.engine.CalendarWeekUtils
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.model.ScheduledState
import com.example.domain.model.TimelineSegment
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class CalendarViewMode(val label: String) {
    DAILY_COMPARATIVE("Diario"),
    WEEKLY_7_DAYS("Semanal"),
    BY_CIRCUIT("Detallado"),
    GROUPS("Rotativos"),
    FIXED("Fijos")
}

enum class CalendarCircuitFilter(val label: String) {
    ALL("Todos"),
    FAVORITES("Mis favoritos"),
    WITH_SERVICE("Con servicio"),
    OUTAGE("Sin servicio"),
    UNKNOWN("Sin info")
}

data class CircuitTimelineRow(
    val circuit: Circuit,
    val segments: List<TimelineSegment>,
    val fullDaySegments: List<TimelineSegment> = segments
)

data class GroupTimelineRow(
    val group: ScheduleGroup,
    val memberCodes: List<String>,
    val segments: List<TimelineSegment>,
    val cycleName: String? = null
)

data class FixedScheduleGroupRow(
    val key: String,
    val title: String,
    val subtitle: String,
    val circuits: List<Circuit>,
    val segments: List<TimelineSegment>
)

data class ActiveCycleBannerUi(
    val cycleId: String,
    val cycleName: String,
    val activationDate: LocalDate,
    val isActivationDay: Boolean,
    val weekActivationCycleName: String? = null,
    val weekActivationDate: LocalDate? = null
)

data class CalendarUiState(
    val isLoading: Boolean = true,
    val selectedDate: LocalDate = LocalDate.now(ScheduleEngine.HAVANA_ZONE),
    val nowMillis: Long = System.currentTimeMillis(),
    val windowStartMillis: Long? = null,
    val windowEndMillis: Long? = null,
    val centerTimelineOnNow: Boolean = false,
    val timelineHourStepHours: Int = 4,
    val viewMode: CalendarViewMode = CalendarViewMode.DAILY_COMPARATIVE,
    val selectedFilter: CalendarCircuitFilter = CalendarCircuitFilter.ALL,
    val filterCounts: Map<CalendarCircuitFilter, Int> = emptyMap(),
    val selectedCircuitCode: String? = null,
    val selectedSegment: TimelineSegment? = null,
    val selectedSegmentOwner: String = "",
    val activeCircuits: List<Circuit> = emptyList(),
    val filteredCircuits: List<Circuit> = emptyList(),
    val circuitTimelines: List<CircuitTimelineRow> = emptyList(),
    val groupTimelines: List<GroupTimelineRow> = emptyList(),
    val fixedTimelines: List<FixedScheduleGroupRow> = emptyList(),
    val weeklyTimeline: Map<LocalDate, List<TimelineSegment>> = emptyMap(),
    val calendarWeekStart: CalendarWeekStart = CalendarWeekStart.AUTOMATIC,
    val weekDefinition: CalendarWeekDefinition = CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.AUTOMATIC),
    val weekStart: LocalDate = LocalDate.now(ScheduleEngine.HAVANA_ZONE),
    val weekEnd: LocalDate = LocalDate.now(ScheduleEngine.HAVANA_ZONE).plusDays(6),
    val weekNumber: Int = 1,
    val weekYear: Int = 2026,
    val weekRangeText: String = "",
    val isCurrentWeek: Boolean = false,
    val minCalendarDate: LocalDate? = null,
    val canNavigatePrevious: Boolean = true,
    val activeCycleBanner: ActiveCycleBannerUi? = null,
    val hasAnyForecastOnSelectedDate: Boolean = false,
    val use24h: Boolean = false,
    val zoneId: ZoneId = ScheduleEngine.HAVANA_ZONE,
    val sunriseMinutes: Int = 6 * 60 + 30,
    val sunsetMinutes: Int = 18 * 60 + 30,
    val enableElectricAnimations: Boolean = true,
    val snapshot: ScheduleSnapshot = ScheduleSnapshot(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
)

class CalendarViewModel(
    private val repository: LuzIslaRepository,
    private val prefsRepo: UserPreferencesRepository
) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now(ScheduleEngine.HAVANA_ZONE))
    private val viewMode = MutableStateFlow(CalendarViewMode.DAILY_COMPARATIVE)
    private val selectedFilter = MutableStateFlow(CalendarCircuitFilter.ALL)
    private val selectedCircuitCode = MutableStateFlow<String?>(null)
    private val selectedSegment = MutableStateFlow<Pair<String, TimelineSegment>?>(null)

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(15_000L)
        }
    }

    private val controlsFlow = combine(
        selectedDate,
        viewMode,
        selectedFilter,
        selectedCircuitCode,
        selectedSegment
    ) { date, mode, filter, chosenCode, pickedSeg ->
        CalendarControls(date, mode, filter, chosenCode, pickedSeg)
    }

    @Volatile
    private var latestMinCalendarDate: LocalDate? = null

    @Volatile
    private var latestWeekDefinition: CalendarWeekDefinition =
        CalendarWeekUtils.resolveWeekDefinition(CalendarWeekStart.AUTOMATIC)

    private fun resolveMinCalendarDate(snapshot: ScheduleSnapshot, zoneId: ZoneId): LocalDate? {
        val earliestCycleDate = snapshot.cycles.minOfOrNull { cycle ->
            Instant.ofEpochMilli(cycle.referenceEpochMillis).atZone(zoneId).toLocalDate()
        } ?: return null
        val earliestDatedException = snapshot.manualExceptions.minOfOrNull { LocalDate.ofEpochDay(it.dateEpochDay) }
        val earliestDatedForecast = snapshot.explicitForecasts.minOfOrNull { LocalDate.ofEpochDay(it.dateEpochDay) }
        val earliestFixedFrom = snapshot.fixedRules.mapNotNull { it.validFromEpochDay }.minOfOrNull { LocalDate.ofEpochDay(it) }
        val earliestDatedRecord = listOfNotNull(
            earliestDatedException,
            earliestDatedForecast,
            earliestFixedFrom
        ).minOrNull()
        return if (earliestDatedRecord != null && earliestDatedRecord.isBefore(earliestCycleDate)) {
            earliestDatedRecord
        } else {
            earliestCycleDate
        }
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        repository.snapshotFlow,
        prefsRepo.preferencesFlow,
        controlsFlow,
        tickerFlow
    ) { snapshot, prefs, controls, nowMillis ->
        val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val minCalendarDate = resolveMinCalendarDate(snapshot, zoneId)
        latestMinCalendarDate = minCalendarDate
        val date = if (minCalendarDate != null && controls.date.isBefore(minCalendarDate)) {
            if (selectedDate.value != minCalendarDate) {
                selectedDate.value = minCalendarDate
            }
            minCalendarDate
        } else {
            controls.date
        }
        val isToday = date == today
        val centeredWindow = isToday && prefs.centerTimelineOnNow
        val centeredBounds = if (centeredWindow) ScheduleEngine.centeredWindowBounds(nowMillis) else null
        val windowStart = centeredBounds?.first
        val windowEnd = centeredBounds?.second

        val activeCircuits = snapshot.circuits.filter { it.isActive }

        // Evaluate full-day (and live `nowMillis` state when viewing Hoy) per circuit for consistent filtering
        val daySegmentsByCode = activeCircuits.associate { circuit ->
            circuit.code to ScheduleEngine.getTimelineForDay(circuit.code, snapshot, date, zoneId)
        }

        fun matchesFilter(circuit: Circuit, filter: CalendarCircuitFilter): Boolean {
            val daySegs = daySegmentsByCode[circuit.code].orEmpty()
            return when (filter) {
                CalendarCircuitFilter.ALL -> true
                CalendarCircuitFilter.FAVORITES -> circuit.isFavorite || circuit.isPrimaryHome
                CalendarCircuitFilter.WITH_SERVICE -> {
                    if (isToday) {
                        daySegs.firstOrNull { nowMillis in it.startMillis until it.endMillis }?.state == ScheduledState.SERVICE_SCHEDULED
                    } else {
                        daySegs.any { it.state == ScheduledState.SERVICE_SCHEDULED }
                    }
                }
                CalendarCircuitFilter.OUTAGE -> {
                    if (isToday) {
                        daySegs.firstOrNull { nowMillis in it.startMillis until it.endMillis }?.state == ScheduledState.OUTAGE_SCHEDULED
                    } else {
                        daySegs.any { it.state == ScheduledState.OUTAGE_SCHEDULED }
                    }
                }
                CalendarCircuitFilter.UNKNOWN -> {
                    if (isToday) {
                        val st = daySegs.firstOrNull { nowMillis in it.startMillis until it.endMillis }?.state
                        st == null || st == ScheduledState.UNKNOWN
                    } else {
                        daySegs.all { it.state == ScheduledState.UNKNOWN }
                    }
                }
            }
        }

        val counts = CalendarCircuitFilter.entries.associateWith { filter ->
            activeCircuits.count { circuit -> matchesFilter(circuit, filter) }
        }

        val modeUsesStatusFilter = controls.mode == CalendarViewMode.DAILY_COMPARATIVE
        val effectiveFilter = when {
            !modeUsesStatusFilter &&
                controls.filter != CalendarCircuitFilter.ALL &&
                controls.filter != CalendarCircuitFilter.FAVORITES -> CalendarCircuitFilter.ALL
            controls.filter == CalendarCircuitFilter.UNKNOWN &&
                (counts[CalendarCircuitFilter.UNKNOWN] ?: 0) == 0 -> {
                selectedFilter.value = CalendarCircuitFilter.ALL
                CalendarCircuitFilter.ALL
            }
            else -> controls.filter
        }

        val visibleCircuits = activeCircuits.filter { circuit ->
            matchesFilter(circuit, effectiveFilter)
        }

        val pickerCircuits = visibleCircuits.ifEmpty { activeCircuits }
        val effectiveCode = controls.chosenCode?.takeIf { code -> pickerCircuits.any { it.code == code } }
            ?: pickerCircuits.firstOrNull { it.isPrimaryHome }?.code
            ?: pickerCircuits.firstOrNull { it.isFavorite }?.code
            ?: pickerCircuits.firstOrNull()?.code

        val circuitRows = visibleCircuits.map { circuit ->
            val fullDaySegs = daySegmentsByCode[circuit.code].orEmpty()
            val segs = if (windowStart != null && windowEnd != null) {
                ScheduleEngine.buildTimelineForRange(
                    circuitCode = circuit.code,
                    snapshot = snapshot,
                    rangeStartMillis = windowStart,
                    rangeEndMillis = windowEnd,
                    zoneId = zoneId
                )
            } else {
                fullDaySegs
            }
            CircuitTimelineRow(
                circuit = circuit,
                segments = segs,
                fullDaySegments = fullDaySegs
            )
        }

        val activeCodeSet = activeCircuits.map { it.code.trim().uppercase() }.toSet()

        val governingCycleInfo = ScheduleEngine.resolveGoverningActiveCycleForDay(snapshot, date, zoneId)
        val groupRows = ScheduleEngine.resolveEffectiveGroupsForDay(snapshot, date, zoneId)
            .map { (group, governingCycle) ->
                val members = snapshot.membersOfGroup(group.id).filter { it in activeCodeSet }
                val segs = if (windowStart != null && windowEnd != null) {
                    ScheduleEngine.getGroupTimelineForRange(group, windowStart, windowEnd)
                } else {
                    ScheduleEngine.getGroupTimelineForDay(group, date, zoneId)
                }
                GroupTimelineRow(
                    group = group,
                    memberCodes = members,
                    segments = segs,
                    cycleName = governingCycle?.name
                )
            }

        val fixedCircuitEntries = activeCircuits
            .filter { it.scheduleType == ScheduleType.FIXED }
            .map { circuit ->
                val fullDaySegs = daySegmentsByCode[circuit.code].orEmpty()
                val visualSegs = if (windowStart != null && windowEnd != null) {
                    ScheduleEngine.buildTimelineForRange(
                        circuitCode = circuit.code,
                        snapshot = snapshot,
                        rangeStartMillis = windowStart,
                        rangeEndMillis = windowEnd,
                        zoneId = zoneId
                    )
                } else {
                    fullDaySegs
                }
                Triple(circuit, fullDaySegs, visualSegs)
            }

        val fixedRows = fixedCircuitEntries
            .groupBy { entry ->
                val fullDaySegs = entry.second
                fullDaySegs.joinToString("|") { "${it.startMillis}:${it.endMillis}:${it.state.name}" }
            }
            .entries
            .mapIndexed { idx, (signature, entries) ->
                val circuits = entries.map { it.first }
                val fullDaySegs = entries.first().second
                val visualSegs = entries.first().third
                val serviceSegs = fullDaySegs.filter { it.state == ScheduledState.SERVICE_SCHEDULED }
                val hasUnknown = fullDaySegs.any { it.state == ScheduledState.UNKNOWN }
                val prefixes = circuits.mapNotNull { c ->
                    val rules = snapshot.fixedRules.filter { it.circuitCode.equals(c.code, ignoreCase = true) }
                    val rawLabel = rules.firstOrNull { it.label.isNotBlank() }?.label
                        ?: c.comment.takeIf { it.isNotBlank() }
                    rawLabel?.substringBefore(" · ")?.trim()?.takeIf { it.isNotBlank() }
                }.distinct()
                val commonPrefix = prefixes.singleOrNull()
                val timeWindowText = if (serviceSegs.isNotEmpty()) {
                    serviceSegs.joinToString(", ") { seg ->
                        val startStr = ScheduleEngine.formatTime(seg.startMillis, prefs.use24HourFormat, zoneId)
                        val endStr = ScheduleEngine.formatTime(seg.endMillis, prefs.use24HourFormat, zoneId)
                        "$startStr – $endStr"
                    }
                } else {
                    null
                }
                val title = when {
                    timeWindowText != null && commonPrefix != null -> "$commonPrefix · $timeWindowText"
                    timeWindowText != null -> "Horario fijo · $timeWindowText"
                    hasUnknown && serviceSegs.isEmpty() && fullDaySegs.all { it.state == ScheduledState.UNKNOWN } ->
                        "Horario fijo sin programación"
                    else -> commonPrefix ?: "Sin servicio programado"
                }
                val circuitWord = if (circuits.size == 1) "Circuito" else "Circuitos (${circuits.size})"
                val subtitle = "$circuitWord: ${circuits.joinToString(", ") { it.displayTitle() }}"
                FixedScheduleGroupRow(
                    key = "fixed_${idx}_${circuits.joinToString("_") { it.code }}_${signature.hashCode()}",
                    title = title,
                    subtitle = subtitle,
                    circuits = circuits,
                    segments = visualSegs
                )
            }

        val weekDef = CalendarWeekUtils.resolveWeekDefinition(prefs.calendarWeekStart)
        latestWeekDefinition = weekDef
        val weekStart = CalendarWeekUtils.startOfWeek(date, weekDef)
        val weekEnd = CalendarWeekUtils.endOfWeek(date, weekDef)
        val weekNumber = CalendarWeekUtils.weekNumber(date, weekDef)
        val weekYear = CalendarWeekUtils.weekBasedYear(date, weekDef)
        val weekRangeText = CalendarWeekUtils.formatWeekRangeEs(weekStart, weekEnd)
        val currentWeekStart = CalendarWeekUtils.startOfWeek(today, weekDef)
        val isCurrentWeek = weekStart == currentWeekStart
        val canNavigatePrevious = if (minCalendarDate == null) {
            true
        } else if (controls.mode == CalendarViewMode.WEEKLY_7_DAYS) {
            weekStart.isAfter(minCalendarDate)
        } else {
            date.isAfter(minCalendarDate)
        }

        val activeCycleBanner = run {
            val activeCycles = snapshot.cycles.filter { it.isActive }
            val weekActivated = activeCycles
                .map { cyc ->
                    cyc to Instant.ofEpochMilli(cyc.referenceEpochMillis).atZone(zoneId).toLocalDate()
                }
                .filter { (_, actDate) -> !actDate.isBefore(weekStart) && !actDate.isAfter(weekEnd) }
                .maxWithOrNull(
                    compareBy<Pair<com.example.domain.model.RotationCycle, LocalDate>> { it.first.referenceEpochMillis }
                        .thenBy { it.first.id }
                )

            val primaryInfo = governingCycleInfo
                ?: ScheduleEngine.resolveGoverningActiveCycleForDay(snapshot, weekEnd, zoneId)

            primaryInfo?.let { info ->
                ActiveCycleBannerUi(
                    cycleId = info.cycle.id,
                    cycleName = info.cycle.name,
                    activationDate = info.activationDate,
                    isActivationDay = info.isActivationDay,
                    weekActivationCycleName = weekActivated?.first?.name,
                    weekActivationDate = weekActivated?.second
                )
            }
        }

        val weekly = if (effectiveCode != null) {
            ScheduleEngine.getTimelineForNextDays(effectiveCode, snapshot, weekStart, 7, zoneId)
        } else {
            emptyMap()
        }

        val hasData = circuitRows.any { row -> row.fullDaySegments.any { it.state != ScheduledState.UNKNOWN } }

        CalendarUiState(
            isLoading = false,
            selectedDate = date,
            nowMillis = nowMillis,
            windowStartMillis = windowStart,
            windowEndMillis = windowEnd,
            centerTimelineOnNow = centeredWindow,
            timelineHourStepHours = prefs.timelineHourStepHours,
            viewMode = controls.mode,
            selectedFilter = effectiveFilter,
            filterCounts = counts,
            selectedCircuitCode = effectiveCode,
            selectedSegment = controls.pickedSeg?.second,
            selectedSegmentOwner = controls.pickedSeg?.first.orEmpty(),
            activeCircuits = activeCircuits,
            filteredCircuits = visibleCircuits,
            circuitTimelines = circuitRows,
            groupTimelines = groupRows,
            fixedTimelines = fixedRows,
            weeklyTimeline = weekly,
            calendarWeekStart = prefs.calendarWeekStart,
            weekDefinition = weekDef,
            weekStart = weekStart,
            weekEnd = weekEnd,
            weekNumber = weekNumber,
            weekYear = weekYear,
            weekRangeText = weekRangeText,
            isCurrentWeek = isCurrentWeek,
            minCalendarDate = minCalendarDate,
            canNavigatePrevious = canNavigatePrevious,
            activeCycleBanner = activeCycleBanner,
            hasAnyForecastOnSelectedDate = hasData,
            use24h = prefs.use24HourFormat,
            zoneId = zoneId,
            sunriseMinutes = prefs.sunriseMinutes,
            sunsetMinutes = prefs.sunsetMinutes,
            enableElectricAnimations = prefs.enableElectricAnimations && !prefs.liteMode,
            snapshot = snapshot
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CalendarUiState()
    )

    private fun clampToMinimumDate(date: LocalDate): LocalDate {
        val minDate = latestMinCalendarDate ?: uiState.value.minCalendarDate
        return if (minDate != null && date.isBefore(minDate)) minDate else date
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = clampToMinimumDate(date)
        selectedSegment.value = null
    }

    fun shiftCalendarPeriod(delta: Long) {
        val current = clampToMinimumDate(selectedDate.value)
        if (viewMode.value == CalendarViewMode.WEEKLY_7_DAYS) {
            val minDate = latestMinCalendarDate ?: uiState.value.minCalendarDate
            val weekDef = latestWeekDefinition
            val currentWeekStart = CalendarWeekUtils.startOfWeek(current, weekDef)
            if (delta < 0 && minDate != null && !currentWeekStart.isAfter(minDate)) {
                return
            }
            selectedDate.value = clampToMinimumDate(current.plusWeeks(delta))
        } else {
            selectedDate.value = clampToMinimumDate(current.plusDays(delta))
        }
        selectedSegment.value = null
    }

    fun selectViewMode(mode: CalendarViewMode) {
        viewMode.value = mode
        if ((mode == CalendarViewMode.WEEKLY_7_DAYS || mode == CalendarViewMode.BY_CIRCUIT) &&
            selectedFilter.value != CalendarCircuitFilter.ALL &&
            selectedFilter.value != CalendarCircuitFilter.FAVORITES
        ) {
            selectedFilter.value = CalendarCircuitFilter.ALL
        }
        selectedSegment.value = null
    }

    fun selectFilter(filter: CalendarCircuitFilter) {
        selectedFilter.value = filter
        selectedSegment.value = null
    }

    fun selectCircuit(code: String) {
        selectedCircuitCode.value = code
        selectedSegment.value = null
    }

    fun selectSegment(owner: String, segment: TimelineSegment) {
        selectedSegment.value = owner to segment
    }

    private data class CalendarControls(
        val date: LocalDate,
        val mode: CalendarViewMode,
        val filter: CalendarCircuitFilter,
        val chosenCode: String?,
        val pickedSeg: Pair<String, TimelineSegment>?
    )

    class Factory(
        private val repository: LuzIslaRepository,
        private val prefsRepo: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CalendarViewModel(repository, prefsRepo) as T
        }
    }
}
