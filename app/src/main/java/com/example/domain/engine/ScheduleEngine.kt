package com.example.domain.engine

import com.example.domain.model.Circuit
import com.example.domain.model.CircuitRelation
import com.example.domain.model.CircuitStatusEvaluation
import com.example.domain.model.IntervalKind
import com.example.domain.model.RelationType
import com.example.domain.model.RotationCycle
import com.example.domain.model.RuleSource
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.model.ScheduledState
import com.example.domain.model.TimelineSegment
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Arrays
import java.util.Locale
import java.util.PriorityQueue
import kotlin.math.abs

object ScheduleEngine {

    val HAVANA_ZONE: ZoneId = ZoneId.of("America/Havana")
    const val MILLIS_PER_MINUTE = 60_000L
    private const val MINUTES_PER_DAY = 1440
    private const val LOOKBACK_DAYS = 7L
    private const val LOOKAHEAD_DAYS = 14L

    private const val PRIORITY_MANUAL_EXCEPTION = 1
    private const val PRIORITY_EXPLICIT_FORECAST = 2
    private const val PRIORITY_SYNCHRONIZED_RELATION = 3
    private const val PRIORITY_FIXED_SERVICE = 3
    private const val PRIORITY_ROTATING_GROUP = 3
    private const val PRIORITY_FIXED_OUTAGE_BASE = 4

    private val GMT_OFFSET_REGEX = Regex("^(?:GMT|UTC)?\\s*([+-]?\\d{1,2})(?::(\\d{2}))?$", RegexOption.IGNORE_CASE)

    data class TimezonePreset(
        val zoneId: String,
        val displayName: String,
        val regionLabel: String,
        val standardOffsetHours: Int
    )

    val gmtOffsetOptions: List<String> = (-12..14).map { formatHourOffsetId(it) }

    val realTimezonePresets: List<TimezonePreset> = listOf(
        TimezonePreset("GMT-12", "Línea Int. Oeste (Baker)", "Pacífico", -12),
        TimezonePreset("Pacific/Pago_Pago", "Pago Pago (Samoa Amer.)", "Oceanía", -11),
        TimezonePreset("Pacific/Honolulu", "Honolulu (Hawái)", "Oceanía", -10),
        TimezonePreset("America/Anchorage", "Anchorage (Alaska)", "Norteamérica", -9),
        TimezonePreset("America/Los_Angeles", "Los Ángeles / Tijuana", "Norteamérica", -8),
        TimezonePreset("America/Denver", "Denver / Chihuahua", "Norteamérica", -7),
        TimezonePreset("America/Mexico_City", "Ciudad de México / Centroamérica", "América", -6),
        TimezonePreset("America/Havana", "La Habana / Nueva Gerona (Cuba)", "Caribe", -5),
        TimezonePreset("America/New_York", "Nueva York / Miami", "Norteamérica", -5),
        TimezonePreset("America/Bogota", "Bogotá / Lima / Panamá", "Sudamérica", -5),
        TimezonePreset("America/Santo_Domingo", "Santo Domingo / San Juan", "Caribe", -4),
        TimezonePreset("America/Caracas", "Caracas (Venezuela)", "Sudamérica", -4),
        TimezonePreset("America/Santiago", "Santiago (Chile)", "Sudamérica", -4),
        TimezonePreset("America/Argentina/Buenos_Aires", "Buenos Aires / Montevideo", "Sudamérica", -3),
        TimezonePreset("America/Sao_Paulo", "São Paulo / Brasilia", "Sudamérica", -3),
        TimezonePreset("Atlantic/South_Georgia", "Atlántico Sur (Georgias)", "Atlántico", -2),
        TimezonePreset("Atlantic/Azores", "Azores / Cabo Verde", "Atlántico", -1),
        TimezonePreset("Europe/London", "Londres / Lisboa", "Europa", 0),
        TimezonePreset("UTC", "Tiempo Universal (UTC)", "Estándar", 0),
        TimezonePreset("Europe/Madrid", "Madrid / París / Roma / Berlín", "Europa", 1),
        TimezonePreset("Europe/Athens", "Atenas / El Cairo / Johannesburgo", "Europa/África", 2),
        TimezonePreset("Europe/Moscow", "Moscú / Estambul / Riad", "Europa/Asia", 3),
        TimezonePreset("Asia/Dubai", "Dubái / Bakú", "Asia", 4),
        TimezonePreset("Asia/Karachi", "Karachi / Taskent", "Asia", 5),
        TimezonePreset("Asia/Dhaka", "Daca / Almaty", "Asia", 6),
        TimezonePreset("Asia/Bangkok", "Bangkok / Yakarta", "Asia", 7),
        TimezonePreset("Asia/Shanghai", "Pekín / Singapur / Manila", "Asia", 8),
        TimezonePreset("Asia/Tokyo", "Tokio / Seúl", "Asia", 9),
        TimezonePreset("Australia/Sydney", "Sídney / Guam", "Oceanía", 10),
        TimezonePreset("Pacific/Noumea", "Numea / Islas Salomón", "Oceanía", 11),
        TimezonePreset("Pacific/Auckland", "Auckland / Fiyi", "Oceanía", 12),
        TimezonePreset("Pacific/Tongatapu", "Nukualofa (Tonga)", "Oceanía", 13),
        TimezonePreset("Pacific/Kiritimati", "Kiritimati (Islas de la Línea)", "Oceanía", 14)
    )

    fun formatHourOffsetId(hour: Int): String = if (hour >= 0) "GMT+$hour" else "GMT$hour"

    fun parseGmtOffsetHours(raw: String): Int? {
        val match = GMT_OFFSET_REGEX.matchEntire(raw.trim()) ?: return null
        val h = match.groupValues[1].toIntOrNull() ?: return null
        return h.takeIf { it in -12..14 }
    }

    fun representativePresetForOffset(
        offsetHours: Int,
        atInstant: Instant = Instant.now()
    ): TimezonePreset {
        val targetSeconds = offsetHours * 3600
        // 1. Prefer America/Havana when its current offset matches
        val havana = realTimezonePresets.first { it.zoneId == HAVANA_ZONE.id }
        val havanaOffset = runCatching { HAVANA_ZONE.rules.getOffset(atInstant).totalSeconds }.getOrNull()
        if (havanaOffset == targetSeconds) return havana

        // 2. Match a preset whose live offset at `atInstant` equals targetSeconds
        val liveMatch = realTimezonePresets.firstOrNull { preset ->
            val z = runCatching { ZoneId.of(preset.zoneId) }.getOrNull() ?: return@firstOrNull false
            runCatching { z.rules.getOffset(atInstant).totalSeconds }.getOrNull() == targetSeconds
        }
        if (liveMatch != null) return liveMatch

        // 3. Fallback to standard offset catalog or fixed GMT
        return realTimezonePresets.firstOrNull { it.standardOffsetHours == offsetHours }
            ?: TimezonePreset(
                zoneId = formatHourOffsetId(offsetHours),
                displayName = "Huso fijo ${formatHourOffsetId(offsetHours)}",
                regionLabel = "Estándar",
                standardOffsetHours = offsetHours
            )
    }

    fun representativeZoneIdForOffset(
        offsetHours: Int,
        atInstant: Instant = Instant.now()
    ): String {
        val targetSeconds = offsetHours * 3600
        val preset = representativePresetForOffset(offsetHours, atInstant)
        val liveSeconds = runCatching {
            ZoneId.of(preset.zoneId).rules.getOffset(atInstant).totalSeconds
        }.getOrNull()
        return if (liveSeconds == targetSeconds) {
            preset.zoneId
        } else {
            formatHourOffsetId(offsetHours)
        }
    }

    fun isTechnicalOffsetZoneId(rawId: String): Boolean {
        val id = rawId.trim()
        return id.startsWith("Etc/", ignoreCase = true) ||
            id.startsWith("SystemV/", ignoreCase = true) ||
            GMT_OFFSET_REGEX.matches(id) ||
            id.equals("Z", ignoreCase = true)
    }

    fun presetLabelForZone(zoneId: ZoneId): String? {
        val id = zoneId.id
        return realTimezonePresets.firstOrNull { it.zoneId.equals(id, ignoreCase = true) }?.displayName
            ?: id.substringAfter('/').replace('_', ' ').takeIf { id.contains('/') && !isTechnicalOffsetZoneId(id) }
    }

    fun formatZoneSummary(
        rawZoneId: String,
        atInstant: Instant = Instant.now()
    ): String {
        val zone = parseManualZoneId(rawZoneId)
        return formatZoneSummary(zone, atInstant)
    }

    fun formatZoneSummary(
        zoneId: ZoneId,
        atInstant: Instant = Instant.now()
    ): String {
        val gmt = formatGmtOffset(zoneId, atInstant)
        val id = zoneId.id
        return if ((id.contains('/') && !isTechnicalOffsetZoneId(id)) || id.equals("UTC", ignoreCase = true)) {
            "$id ($gmt)"
        } else {
            gmt
        }
    }

    fun formatReadableZoneTitle(
        zoneId: ZoneId,
        atInstant: Instant = Instant.now()
    ): String {
        val gmt = formatGmtOffset(zoneId, atInstant)
        val presetName = presetLabelForZone(zoneId)
        return when {
            !presetName.isNullOrBlank() -> "$presetName ($gmt)"
            isTechnicalOffsetZoneId(zoneId.id) -> "Huso horario $gmt"
            else -> formatZoneSummary(zoneId, atInstant)
        }
    }

    fun parseManualZoneId(raw: String): ZoneId {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return HAVANA_ZONE
        val match = GMT_OFFSET_REGEX.matchEntire(trimmed)
        if (match != null) {
            val hours = match.groupValues[1].toIntOrNull()
            val mins = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            if (hours != null && hours in -18..18 && mins in 0..59) {
                val signedMins = if (hours < 0) -mins else mins
                return runCatching {
                    ZoneId.ofOffset("GMT", ZoneOffset.ofHoursMinutes(hours, signedMins))
                }.getOrDefault(HAVANA_ZONE)
            }
        }
        return runCatching { ZoneId.of(trimmed) }.getOrDefault(HAVANA_ZONE)
    }

    fun formatGmtOffset(zoneId: ZoneId, atInstant: Instant = Instant.now()): String {
        val totalSeconds = runCatching { zoneId.rules.getOffset(atInstant).totalSeconds }.getOrDefault(0)
        if (totalSeconds == 0) return "GMT+0"
        val sign = if (totalSeconds >= 0) "+" else "-"
        val absSeconds = abs(totalSeconds)
        val hours = absSeconds / 3600
        val mins = (absSeconds % 3600) / 60
        return if (mins == 0) {
            "GMT$sign$hours"
        } else {
            String.format(Locale.US, "GMT%s%d:%02d", sign, hours, mins)
        }
    }

    fun effectiveZone(useSystemTimezone: Boolean, manualTimezoneId: String): ZoneId {
        if (useSystemTimezone) return ZoneId.systemDefault()
        return parseManualZoneId(manualTimezoneId)
    }

    fun isDaytime(
        nowMillis: Long,
        sunriseMinutes: Int,
        sunsetMinutes: Int,
        zoneId: ZoneId = HAVANA_ZONE
    ): Boolean {
        val lt = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalTime()
        val nowMin = lt.hour * 60 + lt.minute
        val sr = sunriseMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        val ss = sunsetMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        return if (sr < ss) {
            nowMin in sr until ss
        } else {
            nowMin >= sr || nowMin < ss
        }
    }

    private data class CandidateInterval(
        val startMillis: Long,
        val endMillis: Long,
        val state: ScheduledState,
        val source: RuleSource,
        val label: String,
        val notes: String,
        val isHistoricalTest: Boolean,
        val priority: Int
    )

    fun evaluateCircuit(
        circuit: Circuit,
        snapshot: ScheduleSnapshot,
        atInstant: Instant = Instant.now(),
        zoneId: ZoneId = HAVANA_ZONE
    ): CircuitStatusEvaluation {
        val nowMillis = atInstant.toEpochMilli()
        val zdt = atInstant.atZone(zoneId)
        val today = zdt.toLocalDate()
        val todayStart = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val todayEnd = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val lookbackStart = today.minusDays(LOOKBACK_DAYS).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val lookaheadEnd = today.plusDays(LOOKAHEAD_DAYS).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val fullTimeline = buildTimelineForRange(
            circuitCode = circuit.code,
            snapshot = snapshot,
            rangeStartMillis = lookbackStart,
            rangeEndMillis = lookaheadEnd,
            visitedCircuits = emptySet(),
            zoneId = zoneId
        )

        val todaySegments = clipSegments(fullTimeline, todayStart, todayEnd)
        val currentSeg = fullTimeline.firstOrNull { nowMillis >= it.startMillis && nowMillis < it.endMillis }

        val currentState = currentSeg?.state ?: ScheduledState.UNKNOWN
        val currentSource = currentSeg?.source ?: RuleSource.NONE
        val currentStart = currentSeg?.startMillis
        val currentEnd = currentSeg?.endMillis
        val remaining = currentEnd?.let { (it - nowMillis).coerceAtLeast(0L) }

        val nextServiceSeg = when (currentState) {
            ScheduledState.SERVICE_SCHEDULED -> {
                fullTimeline.firstOrNull {
                    it.state == ScheduledState.SERVICE_SCHEDULED && it.startMillis > (currentEnd ?: nowMillis)
                }
            }
            else -> {
                fullTimeline.firstOrNull {
                    it.state == ScheduledState.SERVICE_SCHEDULED && it.startMillis >= nowMillis
                }
            }
        }

        val nextChange = currentSeg?.let { cur ->
            val following = fullTimeline.firstOrNull { it.startMillis >= cur.endMillis && it.state != cur.state }
            following?.startMillis ?: cur.endMillis.takeIf { it < lookaheadEnd }
        }

        val group = resolveEffectiveGroupAt(circuit, snapshot, nowMillis, zoneId)
        val relations = snapshot.relations.filter {
            it.sourceCircuitCode.equals(circuit.code, ignoreCase = true) ||
                it.targetCircuitCode.equals(circuit.code, ignoreCase = true)
        }

        return CircuitStatusEvaluation(
            circuit = circuit,
            group = group,
            state = currentState,
            ruleSource = currentSource,
            currentIntervalStartMillis = currentStart,
            currentIntervalEndMillis = currentEnd,
            remainingMillis = remaining,
            nextServiceStartMillis = nextServiceSeg?.startMillis,
            nextServiceEndMillis = nextServiceSeg?.endMillis,
            nextChangeMillis = nextChange,
            activeNotes = currentSeg?.notes.orEmpty(),
            isHistoricalTest = currentSeg?.isHistoricalTest ?: false,
            todaySegments = todaySegments,
            relations = relations
        )
    }

    fun getTimelineForDay(
        circuitCode: String,
        snapshot: ScheduleSnapshot,
        date: LocalDate,
        zoneId: ZoneId = HAVANA_ZONE
    ): List<TimelineSegment> {
        val startMillis = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return buildTimelineForRange(
            circuitCode = circuitCode,
            snapshot = snapshot,
            rangeStartMillis = startMillis,
            rangeEndMillis = endMillis,
            visitedCircuits = emptySet(),
            zoneId = zoneId
        )
    }

    fun getTimelineForRange(
        circuitCode: String,
        snapshot: ScheduleSnapshot,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
        zoneId: ZoneId = HAVANA_ZONE
    ): List<TimelineSegment> {
        return buildTimelineForRange(
            circuitCode = circuitCode,
            snapshot = snapshot,
            rangeStartMillis = rangeStartMillis,
            rangeEndMillis = rangeEndMillis,
            visitedCircuits = emptySet(),
            zoneId = zoneId
        )
    }

    fun getTimelineForNextDays(
        circuitCode: String,
        snapshot: ScheduleSnapshot,
        startDate: LocalDate,
        days: Int = 7,
        zoneId: ZoneId = HAVANA_ZONE
    ): Map<LocalDate, List<TimelineSegment>> {
        val safeDays = days.coerceIn(1, 31)
        val rangeStart = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val rangeEnd = startDate.plusDays(safeDays.toLong()).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val merged = buildTimelineForRange(
            circuitCode = circuitCode,
            snapshot = snapshot,
            rangeStartMillis = rangeStart,
            rangeEndMillis = rangeEnd,
            visitedCircuits = emptySet(),
            zoneId = zoneId
        )
        return (0 until safeDays).associate { offset ->
            val day = startDate.plusDays(offset.toLong())
            val dStart = day.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val dEnd = day.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            day to clipSegments(merged, dStart, dEnd)
        }
    }

    fun getGroupTimelineForDay(
        group: ScheduleGroup,
        date: LocalDate,
        zoneId: ZoneId = HAVANA_ZONE
    ): List<TimelineSegment> {
        val startMillis = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return getGroupTimelineForRange(group, startMillis, endMillis)
    }

    fun getGroupTimelineForRange(
        group: ScheduleGroup,
        rangeStartMillis: Long,
        rangeEndMillis: Long
    ): List<TimelineSegment> {
        if (rangeEndMillis <= rangeStartMillis) return emptyList()
        val candidates = generateRotatingCandidates(group, rangeStartMillis, rangeEndMillis)
        return resolveCandidatesToSegments(candidates, rangeStartMillis, rangeEndMillis)
    }

    fun buildTimelineForRange(
        circuitCode: String,
        snapshot: ScheduleSnapshot,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
        visitedCircuits: Set<String> = emptySet(),
        zoneId: ZoneId = HAVANA_ZONE
    ): List<TimelineSegment> {
        if (rangeEndMillis <= rangeStartMillis) return emptyList()
        val normalizedCode = circuitCode.trim().uppercase()
        if (normalizedCode in visitedCircuits) return emptyList()
        val nextVisited = visitedCircuits + normalizedCode

        val circuit = snapshot.circuits.firstOrNull {
            it.code.equals(normalizedCode, ignoreCase = true)
        } ?: return listOf(
            TimelineSegment(
                startMillis = rangeStartMillis,
                endMillis = rangeEndMillis,
                state = ScheduledState.UNKNOWN,
                source = RuleSource.NONE
            )
        )

        val candidates = mutableListOf<CandidateInterval>()

        val startDate = Instant.ofEpochMilli(rangeStartMillis).atZone(zoneId).toLocalDate().minusDays(1)
        val endDate = Instant.ofEpochMilli(rangeEndMillis).atZone(zoneId).toLocalDate().plusDays(1)

        // Priority 1: Manual Exceptions (single day or date range)
        snapshot.manualExceptions
            .filter { it.circuitCode.equals(circuit.code, ignoreCase = true) }
            .forEach { ex ->
                val exStart = LocalDate.ofEpochDay(ex.dateEpochDay)
                val exEnd = LocalDate.ofEpochDay(ex.effectiveEndEpochDay())
                var cursor = if (exStart.isBefore(startDate)) startDate else exStart
                val limit = if (exEnd.isAfter(endDate)) endDate else exEnd
                while (!cursor.isAfter(limit)) {
                    val (s, e) = resolveDateMinuteSpan(cursor, ex.startMinuteOfDay, ex.endMinuteOfDay, zoneId)
                    if (e > rangeStartMillis && s < rangeEndMillis) {
                        candidates += CandidateInterval(
                            startMillis = maxOf(s, rangeStartMillis),
                            endMillis = minOf(e, rangeEndMillis),
                            state = if (ex.hasService) ScheduledState.SERVICE_SCHEDULED else ScheduledState.OUTAGE_SCHEDULED,
                            source = RuleSource.MANUAL_EXCEPTION,
                            label = if (ex.hasService) "Excepción: Con servicio" else "Excepción: Sin servicio",
                            notes = ex.reason,
                            isHistoricalTest = false,
                            priority = PRIORITY_MANUAL_EXCEPTION
                        )
                    }
                    cursor = cursor.plusDays(1)
                }
            }

        // Priority 2: Explicit Forecasts
        snapshot.explicitForecasts
            .filter { forecast -> forecast.circuitCodes.any { it.equals(circuit.code, ignoreCase = true) } }
            .forEach { fc ->
                val fcDate = LocalDate.ofEpochDay(fc.dateEpochDay)
                if (!fcDate.isBefore(startDate) && !fcDate.isAfter(endDate)) {
                    val (s, e) = resolveDateMinuteSpan(fcDate, fc.startMinuteOfDay, fc.endMinuteOfDay, zoneId)
                    if (e > rangeStartMillis && s < rangeEndMillis) {
                        val isService = fc.intervalKind == IntervalKind.SERVICE
                        candidates += CandidateInterval(
                            startMillis = maxOf(s, rangeStartMillis),
                            endMillis = minOf(e, rangeEndMillis),
                            state = if (isService) ScheduledState.SERVICE_SCHEDULED else ScheduledState.OUTAGE_SCHEDULED,
                            source = RuleSource.EXPLICIT_FORECAST,
                            label = if (isService) "Programado: Con servicio" else "Programado: Sin servicio",
                            notes = fc.notes,
                            isHistoricalTest = fc.isHistoricalTest,
                            priority = PRIORITY_EXPLICIT_FORECAST
                        )
                    }
                }
            }

        // Priority 3: Synchronized Relation overrides rotating group / fixed rule when enabled
        val syncRelation = snapshot.relations
            .filter {
                it.sourceCircuitCode.equals(circuit.code, ignoreCase = true) &&
                    it.syncRuleEnabled &&
                    it.relationType != RelationType.INFORMATIVA
            }
            .minWithOrNull(
                compareBy<CircuitRelation> { relationSyncPrecedence(it.relationType) }
                    .thenBy { it.targetCircuitCode.trim().uppercase() }
                    .thenBy { it.id }
            )
        if (syncRelation != null) {
            val targetSegments = buildTimelineForRange(
                circuitCode = syncRelation.targetCircuitCode,
                snapshot = snapshot,
                rangeStartMillis = rangeStartMillis,
                rangeEndMillis = rangeEndMillis,
                visitedCircuits = nextVisited,
                zoneId = zoneId
            )
            targetSegments.forEach { seg ->
                val mappedState = mapRelationState(seg.state, syncRelation.relationType)
                if (mappedState != ScheduledState.UNKNOWN) {
                    val relationLabel = when (syncRelation.relationType) {
                        RelationType.HORARIO_INVERSO -> "Horario inverso de ${syncRelation.targetCircuitCode}"
                        RelationType.DEPENDIENTE -> "Dependiente de ${syncRelation.targetCircuitCode}"
                        RelationType.MISMO_HORARIO, RelationType.PERSONALIZADA, RelationType.INFORMATIVA ->
                            "Sincronizado con ${syncRelation.targetCircuitCode}"
                    }
                    candidates += CandidateInterval(
                        startMillis = seg.startMillis,
                        endMillis = seg.endMillis,
                        state = mappedState,
                        source = RuleSource.SYNCHRONIZED_RELATION,
                        label = relationLabel,
                        notes = syncRelation.notes.ifBlank { relationLabel },
                        isHistoricalTest = seg.isHistoricalTest,
                        priority = PRIORITY_SYNCHRONIZED_RELATION
                    )
                }
            }
        } else {
            // Priority 4: Fixed or Rotating recurring schedules
            when (circuit.scheduleType) {
                ScheduleType.FIXED -> {
                    val rules = snapshot.fixedRules.filter { it.circuitCode.equals(circuit.code, ignoreCase = true) }
                    if (rules.isNotEmpty()) {
                        var cursor = startDate
                        while (!cursor.isAfter(endDate)) {
                            val dayIndex = cursor.dayOfWeek.toZeroBasedMondayIndex()
                            val epochDay = cursor.toEpochDay()
                            val matchingRules = rules.filter { rule ->
                                val matchesDay = (rule.daysOfWeekMask and (1 shl dayIndex)) != 0
                                val afterStart = rule.validFromEpochDay == null || epochDay >= rule.validFromEpochDay
                                val beforeEnd = rule.validToEpochDay == null || epochDay <= rule.validToEpochDay
                                matchesDay && afterStart && beforeEnd
                            }
                            if (matchingRules.isNotEmpty()) {
                                val dayStart = cursor.atStartOfDay(zoneId).toInstant().toEpochMilli()
                                val dayEnd = cursor.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                                if (dayEnd > rangeStartMillis && dayStart < rangeEndMillis) {
                                    candidates += CandidateInterval(
                                        startMillis = maxOf(dayStart, rangeStartMillis),
                                        endMillis = minOf(dayEnd, rangeEndMillis),
                                        state = ScheduledState.OUTAGE_SCHEDULED,
                                        source = RuleSource.FIXED_RULE,
                                        label = "Horario fijo: Fuera de servicio",
                                        notes = "",
                                        isHistoricalTest = false,
                                        priority = PRIORITY_FIXED_OUTAGE_BASE
                                    )
                                }
                                matchingRules.forEach { rule ->
                                    val (s, e) = resolveDateMinuteSpan(cursor, rule.startMinuteOfDay, rule.endMinuteOfDay, zoneId)
                                    if (e > rangeStartMillis && s < rangeEndMillis) {
                                        candidates += CandidateInterval(
                                            startMillis = maxOf(s, rangeStartMillis),
                                            endMillis = minOf(e, rangeEndMillis),
                                            state = ScheduledState.SERVICE_SCHEDULED,
                                            source = RuleSource.FIXED_RULE,
                                            label = rule.label.ifBlank { "Horario fijo" },
                                            notes = rule.label,
                                            isHistoricalTest = false,
                                            priority = PRIORITY_FIXED_SERVICE
                                        )
                                    }
                                }
                            }
                            cursor = cursor.plusDays(1)
                        }
                    }
                }

                ScheduleType.ROTATING -> {
                    val rotatingCandidates = resolveCandidateRotatingGroups(circuit, snapshot)
                    if (rotatingCandidates.isNotEmpty()) {
                        val splitPoints = sortedSetOf(rangeStartMillis, rangeEndMillis)
                        val cycleCandidates = rotatingCandidates.mapNotNull { it.cycle }
                        cycleCandidates
                            .map { it.referenceEpochMillis }
                            .filter { it in (rangeStartMillis + 1L) until rangeEndMillis }
                            .forEach { splitPoints += it }
                        cycleCandidates
                            .minWithOrNull(compareBy<RotationCycle> { it.referenceEpochMillis }.thenBy { it.id })
                            ?.let { earliest ->
                                val earliestDayStart = Instant.ofEpochMilli(earliest.referenceEpochMillis)
                                    .atZone(zoneId)
                                    .toLocalDate()
                                    .atStartOfDay(zoneId)
                                    .toInstant()
                                    .toEpochMilli()
                                if (earliestDayStart in (rangeStartMillis + 1L) until rangeEndMillis) {
                                    splitPoints += earliestDayStart
                                }
                            }

                        val orderedPoints = splitPoints.toList()
                        for (i in 0 until orderedPoints.size - 1) {
                            val subStart = orderedPoints[i]
                            val subEnd = orderedPoints[i + 1]
                            if (subEnd <= subStart) continue
                            val group = selectEffectiveRotatingGroupAt(rotatingCandidates, subStart, zoneId) ?: continue
                            candidates += generateRotatingCandidates(group, subStart, subEnd)
                        }
                    }
                }

                ScheduleType.CUSTOM, ScheduleType.NONE -> Unit
            }
        }

        return resolveCandidatesToSegments(candidates, rangeStartMillis, rangeEndMillis)
    }

    data class RotatingGroupCandidate(
        val group: ScheduleGroup,
        val cycle: RotationCycle?
    )

    fun resolveCandidateRotatingGroups(
        circuit: Circuit,
        snapshot: ScheduleSnapshot
    ): List<RotatingGroupCandidate> {
        val matchingGroups = snapshot.groupsForCircuit(circuit.code)
        if (matchingGroups.isEmpty()) return emptyList()

        val result = mutableListOf<RotatingGroupCandidate>()
        for (group in matchingGroups) {
            val parentCycles = snapshot.parentCyclesForGroup(group.id)
            if (parentCycles.isEmpty()) {
                if (group.isActive) {
                    result += RotatingGroupCandidate(group = group, cycle = null)
                }
            } else {
                // Option A: Only active cycles (and active groups) participate in schedule resolution.
                parentCycles
                    .filter { it.isActive && group.isActive }
                    .forEach { cycle ->
                        result += RotatingGroupCandidate(group = group, cycle = cycle)
                    }
            }
        }
        return result
    }

    fun selectEffectiveRotatingGroupAt(
        candidates: List<RotatingGroupCandidate>,
        atMillis: Long,
        zoneId: ZoneId = HAVANA_ZONE
    ): ScheduleGroup? {
        if (candidates.isEmpty()) return null
        val cycleCandidates = candidates.filter { it.cycle != null }
        if (cycleCandidates.isNotEmpty()) {
            // Option B: Among active cycles containing this circuit, pick the started cycle
            // with the most recent referenceEpochMillis at `atMillis`.
            val started = cycleCandidates.filter { it.cycle!!.referenceEpochMillis <= atMillis }
            if (started.isNotEmpty()) {
                return started.maxWithOrNull(
                    compareBy<RotatingGroupCandidate> { it.cycle!!.referenceEpochMillis }
                        .thenBy { it.cycle!!.id }
                        .thenBy { it.group.id }
                )?.group
            }
            // If no cycle has reached its exact timestamp yet, align with resolveGoverningActiveCycleForDay:
            // activate the earliest cycle starting at 00:00 of its activation calendar day; dates before
            // that activation day remain UNKNOWN.
            val earliest = cycleCandidates.minWithOrNull(
                compareBy<RotatingGroupCandidate> { it.cycle!!.referenceEpochMillis }
                    .thenBy { it.cycle!!.id }
                    .thenBy { it.group.id }
            ) ?: return null
            val earliestDayStart = Instant.ofEpochMilli(earliest.cycle!!.referenceEpochMillis)
                .atZone(zoneId)
                .toLocalDate()
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
            return if (atMillis >= earliestDayStart) earliest.group else null
        }
        return candidates.firstOrNull()?.group
    }

    fun resolveEffectiveGroupAt(
        circuit: Circuit,
        snapshot: ScheduleSnapshot,
        atMillis: Long,
        zoneId: ZoneId = HAVANA_ZONE
    ): ScheduleGroup? {
        val activeChoice = selectEffectiveRotatingGroupAt(
            candidates = resolveCandidateRotatingGroups(circuit, snapshot),
            atMillis = atMillis,
            zoneId = zoneId
        )
        if (activeChoice != null) return activeChoice
        return circuit.groupId?.let { gid -> snapshot.groups.firstOrNull { it.id == gid } }
            ?: snapshot.groupsForCircuit(circuit.code).firstOrNull()
    }

    fun isGroupEffectiveInRange(
        group: ScheduleGroup,
        snapshot: ScheduleSnapshot,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
        zoneId: ZoneId = HAVANA_ZONE
    ): Boolean {
        if (!group.isActive) return false
        val parentCycles = snapshot.parentCyclesForGroup(group.id)
        if (parentCycles.isNotEmpty() && parentCycles.none { it.isActive }) {
            return false
        }
        val activeParentCycles = parentCycles.filter { it.isActive }
        if (activeParentCycles.isEmpty()) return true

        val activeCircuits = snapshot.circuits.filter { it.isActive }
        val memberCodes = snapshot.membersOfGroup(group.id)
            .filter { code -> activeCircuits.any { it.code.equals(code, ignoreCase = true) } }

        val checkPoints = sortedSetOf(
            rangeStartMillis,
            rangeStartMillis + (rangeEndMillis - rangeStartMillis) / 2L
        )
        snapshot.cycles.filter { it.isActive }.forEach { cyc ->
            if (cyc.referenceEpochMillis in rangeStartMillis until rangeEndMillis) {
                checkPoints += cyc.referenceEpochMillis
            }
        }

        if (memberCodes.isNotEmpty()) {
            return memberCodes.any { code ->
                val circuit = activeCircuits.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: return@any false
                val cands = resolveCandidateRotatingGroups(circuit, snapshot)
                checkPoints.any { t -> selectEffectiveRotatingGroupAt(cands, t, zoneId)?.id == group.id }
            }
        }

        val allActiveCycles = snapshot.cycles.filter { it.isActive }
        val earliestCycle = allActiveCycles.minWithOrNull(
            compareBy<RotationCycle> { it.referenceEpochMillis }.thenBy { it.id }
        )
        val earliestDayStart = earliestCycle?.let {
            Instant.ofEpochMilli(it.referenceEpochMillis)
                .atZone(zoneId)
                .toLocalDate()
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
        }
        return activeParentCycles.any { cyc ->
            checkPoints.any { t ->
                val started = allActiveCycles.filter { it.referenceEpochMillis <= t }
                val effective = if (started.isNotEmpty()) {
                    started.maxWithOrNull(
                        compareBy<RotationCycle> { it.referenceEpochMillis }.thenBy { it.id }
                    )
                } else if (earliestCycle != null && earliestDayStart != null && t >= earliestDayStart) {
                    earliestCycle
                } else {
                    null
                }
                effective?.id == cyc.id
            }
        }
    }

    data class GoverningCycleInfo(
        val cycle: RotationCycle,
        val activationDate: LocalDate,
        val isActivationDay: Boolean
    )

    fun resolveGoverningActiveCycleForDay(
        snapshot: ScheduleSnapshot,
        date: LocalDate,
        zoneId: ZoneId = HAVANA_ZONE
    ): GoverningCycleInfo? {
        val activeCycles = snapshot.cycles.filter { it.isActive }
        if (activeCycles.isEmpty()) return null

        val dayEndMillis = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val startedByDayEnd = activeCycles.filter { it.referenceEpochMillis < dayEndMillis }
        val governing = startedByDayEnd.maxWithOrNull(
            compareBy<RotationCycle> { it.referenceEpochMillis }.thenBy { it.id }
        ) ?: return null

        val activationDate = Instant.ofEpochMilli(governing.referenceEpochMillis)
            .atZone(zoneId)
            .toLocalDate()

        return GoverningCycleInfo(
            cycle = governing,
            activationDate = activationDate,
            isActivationDay = activationDate == date
        )
    }

    fun resolveEffectiveGroupsForDay(
        snapshot: ScheduleSnapshot,
        date: LocalDate,
        zoneId: ZoneId = HAVANA_ZONE
    ): List<Pair<ScheduleGroup, RotationCycle?>> {
        val activeCycles = snapshot.cycles.filter { it.isActive }
        if (activeCycles.isNotEmpty()) {
            val governing = resolveGoverningActiveCycleForDay(snapshot, date, zoneId)?.cycle
                ?: return emptyList()
            val activeGroupById = snapshot.groups
                .filter { it.isActive }
                .associateBy { it.id }
            return governing.orderedGroupIds
                .distinct()
                .mapNotNull { gid -> activeGroupById[gid]?.let { it to governing } }
        }

        if (snapshot.cycles.isNotEmpty()) {
            return emptyList()
        }
        return snapshot.groups
            .filter { it.isActive }
            .map { it to null }
    }

    private fun relationSyncPrecedence(type: RelationType): Int = when (type) {
        RelationType.DEPENDIENTE -> 0
        RelationType.HORARIO_INVERSO -> 1
        RelationType.MISMO_HORARIO -> 2
        RelationType.PERSONALIZADA -> 3
        RelationType.INFORMATIVA -> 4
    }

    /**
     * Equal-priority tie-breaker: favors OUTAGE_SCHEDULED over SERVICE_SCHEDULED for user safety,
     * and confirmed states over UNKNOWN.
     */
    private fun statePrecedenceRank(state: ScheduledState): Int = when (state) {
        ScheduledState.OUTAGE_SCHEDULED -> 0
        ScheduledState.SERVICE_SCHEDULED -> 1
        ScheduledState.UNKNOWN -> 2
    }

    private fun mapRelationState(targetState: ScheduledState, type: RelationType): ScheduledState {
        return when (type) {
            RelationType.MISMO_HORARIO, RelationType.PERSONALIZADA -> targetState
            RelationType.DEPENDIENTE -> if (targetState == ScheduledState.SERVICE_SCHEDULED) {
                ScheduledState.SERVICE_SCHEDULED
            } else {
                ScheduledState.OUTAGE_SCHEDULED
            }
            RelationType.HORARIO_INVERSO -> when (targetState) {
                ScheduledState.SERVICE_SCHEDULED -> ScheduledState.OUTAGE_SCHEDULED
                ScheduledState.OUTAGE_SCHEDULED -> ScheduledState.SERVICE_SCHEDULED
                ScheduledState.UNKNOWN -> ScheduledState.UNKNOWN
            }
            RelationType.INFORMATIVA -> ScheduledState.UNKNOWN
        }
    }

    private fun generateRotatingCandidates(
        group: ScheduleGroup,
        rangeStartMillis: Long,
        rangeEndMillis: Long
    ): List<CandidateInterval> {
        val serviceMin = group.serviceDurationMinutes.coerceAtLeast(1)
        val outageMin = group.outageDurationMinutes.coerceAtLeast(1)
        val cycleMin = (serviceMin + outageMin).toLong()
        val cycleMillis = cycleMin * MILLIS_PER_MINUTE
        val serviceMillis = serviceMin.toLong() * MILLIS_PER_MINUTE

        val effectiveRefMillis = group.referenceEpochMillis + group.phaseOffsetMinutes * MILLIS_PER_MINUTE
        val startOffsetFromRef = rangeStartMillis - effectiveRefMillis
        val firstCycleIndex = startOffsetFromRef.floorDiv(cycleMillis) - 1L
        val endOffsetFromRef = rangeEndMillis - effectiveRefMillis
        val lastCycleIndex = endOffsetFromRef.floorDiv(cycleMillis) + 1L

        val result = mutableListOf<CandidateInterval>()
        var idx = firstCycleIndex
        while (idx <= lastCycleIndex) {
            val cycleStart = effectiveRefMillis + idx * cycleMillis
            val serviceEnd = cycleStart + serviceMillis
            val cycleEnd = cycleStart + cycleMillis

            if (serviceEnd > rangeStartMillis && cycleStart < rangeEndMillis) {
                result += CandidateInterval(
                    startMillis = maxOf(cycleStart, rangeStartMillis),
                    endMillis = minOf(serviceEnd, rangeEndMillis),
                    state = ScheduledState.SERVICE_SCHEDULED,
                    source = RuleSource.ROTATING_GROUP,
                    label = "${group.name} (Con servicio)",
                    notes = group.description,
                    isHistoricalTest = false,
                    priority = PRIORITY_ROTATING_GROUP
                )
            }
            if (cycleEnd > rangeStartMillis && serviceEnd < rangeEndMillis) {
                result += CandidateInterval(
                    startMillis = maxOf(serviceEnd, rangeStartMillis),
                    endMillis = minOf(cycleEnd, rangeEndMillis),
                    state = ScheduledState.OUTAGE_SCHEDULED,
                    source = RuleSource.ROTATING_GROUP,
                    label = "${group.name} (Sin servicio)",
                    notes = group.description,
                    isHistoricalTest = false,
                    priority = PRIORITY_ROTATING_GROUP
                )
            }
            idx++
        }
        return result
    }

    private class IndexedCandidate(
        val startMillis: Long,
        val endMillis: Long,
        val orderIndex: Int,
        val candidate: CandidateInterval
    )

    private fun resolveCandidatesToSegments(
        candidates: List<CandidateInterval>,
        rangeStartMillis: Long,
        rangeEndMillis: Long
    ): List<TimelineSegment> {
        if (rangeEndMillis <= rangeStartMillis) return emptyList()

        val bounded = ArrayList<IndexedCandidate>(candidates.size)
        for (i in candidates.indices) {
            val c = candidates[i]
            val s = maxOf(c.startMillis, rangeStartMillis)
            val e = minOf(c.endMillis, rangeEndMillis)
            if (e > s) {
                bounded += IndexedCandidate(startMillis = s, endMillis = e, orderIndex = i, candidate = c)
            }
        }
        if (bounded.isEmpty()) {
            return listOf(
                TimelineSegment(
                    startMillis = rangeStartMillis,
                    endMillis = rangeEndMillis,
                    state = ScheduledState.UNKNOWN,
                    source = RuleSource.NONE
                )
            )
        }

        val rawPoints = LongArray(bounded.size * 2 + 2)
        var pointCount = 0
        rawPoints[pointCount++] = rangeStartMillis
        rawPoints[pointCount++] = rangeEndMillis
        for (item in bounded) {
            rawPoints[pointCount++] = item.startMillis
            rawPoints[pointCount++] = item.endMillis
        }
        Arrays.sort(rawPoints, 0, pointCount)
        var uniqueCount = 0
        for (i in 0 until pointCount) {
            if (uniqueCount == 0 || rawPoints[i] != rawPoints[uniqueCount - 1]) {
                rawPoints[uniqueCount++] = rawPoints[i]
            }
        }

        val byStart = bounded.sortedWith(compareBy<IndexedCandidate> { it.startMillis }.thenBy { it.orderIndex })
        val activeQueue = PriorityQueue<IndexedCandidate>(
            compareBy<IndexedCandidate> { it.candidate.priority }
                .thenBy { statePrecedenceRank(it.candidate.state) }
                .thenBy { it.orderIndex }
        )

        val rawSegments = ArrayList<TimelineSegment>(uniqueCount - 1)
        var cursor = 0
        for (i in 0 until uniqueCount - 1) {
            val segStart = rawPoints[i]
            val segEnd = rawPoints[i + 1]
            if (segEnd <= segStart) continue

            while (cursor < byStart.size && byStart[cursor].startMillis <= segStart) {
                val item = byStart[cursor]
                if (item.endMillis > segStart) {
                    activeQueue.add(item)
                }
                cursor++
            }
            while (true) {
                val top = activeQueue.peek() ?: break
                if (top.endMillis <= segStart) {
                    activeQueue.poll()
                } else {
                    break
                }
            }

            val active = activeQueue.peek()?.candidate
            val segment = if (active != null) {
                TimelineSegment(
                    startMillis = segStart,
                    endMillis = segEnd,
                    state = active.state,
                    source = active.source,
                    label = active.label,
                    notes = active.notes,
                    isHistoricalTest = active.isHistoricalTest
                )
            } else {
                TimelineSegment(
                    startMillis = segStart,
                    endMillis = segEnd,
                    state = ScheduledState.UNKNOWN,
                    source = RuleSource.NONE
                )
            }
            rawSegments += segment
        }

        return mergeConsecutiveSegments(rawSegments)
    }

    private fun mergeConsecutiveSegments(segments: List<TimelineSegment>): List<TimelineSegment> {
        if (segments.isEmpty()) return emptyList()
        val merged = mutableListOf<TimelineSegment>()
        var current = segments.first()
        for (i in 1 until segments.size) {
            val next = segments[i]
            val sameGroup = current.endMillis == next.startMillis &&
                current.state == next.state &&
                current.source == next.source &&
                current.label == next.label &&
                current.notes == next.notes &&
                current.isHistoricalTest == next.isHistoricalTest
            if (sameGroup) {
                current = current.copy(endMillis = next.endMillis)
            } else {
                merged += current
                current = next
            }
        }
        merged += current
        return merged
    }

    private fun clipSegments(
        segments: List<TimelineSegment>,
        rangeStartMillis: Long,
        rangeEndMillis: Long
    ): List<TimelineSegment> {
        val clipped = segments.mapNotNull { seg ->
            val s = maxOf(seg.startMillis, rangeStartMillis)
            val e = minOf(seg.endMillis, rangeEndMillis)
            if (e > s) seg.copy(startMillis = s, endMillis = e) else null
        }
        return mergeConsecutiveSegments(clipped)
    }

    fun resolveDateMinuteSpan(
        date: LocalDate,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int,
        zoneId: ZoneId = HAVANA_ZONE
    ): Pair<Long, Long> {
        val clampedStart = startMinuteOfDay.coerceIn(0, MINUTES_PER_DAY - 1)
        val startZdt = date.atTime(LocalTime.of(clampedStart / 60, clampedStart % 60)).atZone(zoneId)

        val endZdt: ZonedDateTime = when {
            endMinuteOfDay > MINUTES_PER_DAY -> {
                val extraDays = endMinuteOfDay / MINUTES_PER_DAY
                val remMin = endMinuteOfDay % MINUTES_PER_DAY
                date.plusDays(extraDays.toLong())
                    .atTime(LocalTime.of(remMin / 60, remMin % 60))
                    .atZone(zoneId)
            }
            endMinuteOfDay == MINUTES_PER_DAY -> {
                date.plusDays(1).atStartOfDay(zoneId)
            }
            endMinuteOfDay <= clampedStart -> {
                val safeEnd = endMinuteOfDay.coerceIn(0, MINUTES_PER_DAY - 1)
                date.plusDays(1)
                    .atTime(LocalTime.of(safeEnd / 60, safeEnd % 60))
                    .atZone(zoneId)
            }
            else -> {
                date.atTime(LocalTime.of(endMinuteOfDay / 60, endMinuteOfDay % 60)).atZone(zoneId)
            }
        }
        return startZdt.toInstant().toEpochMilli() to endZdt.toInstant().toEpochMilli()
    }

    private fun DayOfWeek.toZeroBasedMondayIndex(): Int = when (this) {
        DayOfWeek.MONDAY -> 0
        DayOfWeek.TUESDAY -> 1
        DayOfWeek.WEDNESDAY -> 2
        DayOfWeek.THURSDAY -> 3
        DayOfWeek.FRIDAY -> 4
        DayOfWeek.SATURDAY -> 5
        DayOfWeek.SUNDAY -> 6
    }

    private val unicodeSpaceRegex = Regex("[\\s\\u00A0\\u202F]+")
    private val amPmSpacingRegex = Regex(
        "[\\s\\u00A0\\u202F]+(a\\.?[\\s\\u00A0\\u202F]*m\\.?|p\\.?[\\s\\u00A0\\u202F]*m\\.?)",
        RegexOption.IGNORE_CASE
    )
    private val esCuLocale: Locale = Locale.forLanguageTag("es-CU")
    private val time12Formatter = DateTimeFormatter.ofPattern("hh:mm a", esCuLocale)
    private val time24Formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val dateFormatter = DateTimeFormatter.ofPattern("EEE d 'de' MMM, yyyy", esCuLocale)
    private val heroDateFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", esCuLocale)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US)
    private val dateTime12Formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", esCuLocale)
    private val dateTime24Formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.US)

    fun keepAmPmTogether(formatted: String): String =
        amPmSpacingRegex.replace(formatted) { match ->
            "\u00A0" + match.groupValues[1].replace(unicodeSpaceRegex, "\u00A0")
        }

    fun formatTime(epochMillis: Long, use24h: Boolean, zoneId: ZoneId = HAVANA_ZONE): String =
        if (use24h) formatTime24h(epochMillis, zoneId) else formatTime12h(epochMillis, zoneId)

    fun formatTime12h(epochMillis: Long, zoneId: ZoneId = HAVANA_ZONE): String =
        keepAmPmTogether(Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(time12Formatter))

    fun formatTime24h(epochMillis: Long, zoneId: ZoneId = HAVANA_ZONE): String =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(time24Formatter)

    fun formatDateTimeReadable(epochMillis: Long, use24h: Boolean, zoneId: ZoneId = HAVANA_ZONE): String {
        val raw = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
            .format(if (use24h) dateTime24Formatter else dateTime12Formatter)
        return if (use24h) raw else keepAmPmTogether(raw)
    }

    fun formatDateEs(date: LocalDate): String =
        date.format(dateFormatter).replaceFirstChar { it.uppercase() }

    fun formatHeroDateEs(date: LocalDate): String =
        date.format(heroDateFormatter)
            .replace(".", "")
            .replaceFirstChar { it.uppercase() }

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatMinuteOfDay(minuteOfDay: Int, use24h: Boolean): String =
        if (use24h) formatMinuteOfDay24h(minuteOfDay) else formatMinuteOfDay12h(minuteOfDay)

    fun formatMinuteOfDay12h(minuteOfDay: Int): String {
        val norm = ((minuteOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val t = LocalTime.of(norm / 60, norm % 60)
        return keepAmPmTogether(t.format(time12Formatter))
    }

    fun formatMinuteOfDay24h(minuteOfDay: Int): String {
        val norm = ((minuteOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        return String.format(Locale.US, "%02d:%02d", norm / 60, norm % 60)
    }

    fun formatDurationHms(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatDurationHuman(millis: Long): String {
        val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    data class DayDurationSummary(
        val serviceMillis: Long,
        val outageMillis: Long,
        val unknownMillis: Long
    ) {
        val totalMillis: Long
            get() = serviceMillis + outageMillis + unknownMillis
    }

    fun centeredWindowBounds(
        nowMillis: Long,
        halfWindowMillis: Long = 12L * 60L * MILLIS_PER_MINUTE
    ): Pair<Long, Long> {
        val minuteAnchorMillis = Math.floorDiv(nowMillis, MILLIS_PER_MINUTE) * MILLIS_PER_MINUTE
        return (minuteAnchorMillis - halfWindowMillis) to (minuteAnchorMillis + halfWindowMillis)
    }

    fun summarizeTimelineDurations(segments: List<TimelineSegment>): DayDurationSummary {
        var service = 0L
        var outage = 0L
        var unknown = 0L
        for (seg in segments) {
            val dur = seg.durationMillis.coerceAtLeast(0L)
            when (seg.state) {
                ScheduledState.SERVICE_SCHEDULED -> service += dur
                ScheduledState.OUTAGE_SCHEDULED -> outage += dur
                ScheduledState.UNKNOWN -> unknown += dur
            }
        }
        return DayDurationSummary(
            serviceMillis = service,
            outageMillis = outage,
            unknownMillis = unknown
        )
    }
}
