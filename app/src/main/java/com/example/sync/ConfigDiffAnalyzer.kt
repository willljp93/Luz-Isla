package com.example.sync

import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.CircuitRelation
import com.example.domain.model.ExplicitForecast
import com.example.domain.model.FixedScheduleRule
import com.example.domain.model.ManualException
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.model.ScheduledState
import com.example.domain.model.TimelineSegment
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data class CircuitScheduleDiff(
    val code: String,
    val displayName: String = "",
    val isPrimaryHome: Boolean = false,
    val isFavorite: Boolean = false,
    val groupBefore: String = "",
    val groupAfter: String = "",
    val summaryText: String
) {
    val isImportantForUser: Boolean
        get() = isPrimaryHome || isFavorite
}

@Serializable
data class CircuitRenameDiff(
    val code: String,
    val previousName: String,
    val newName: String,
    val isPrimaryHome: Boolean = false,
    val isFavorite: Boolean = false
) {
    val isImportantForUser: Boolean
        get() = isPrimaryHome || isFavorite
}

@Serializable
data class CircuitIdentityDiff(
    val code: String,
    val name: String = "",
    val groupLabel: String = "",
    val isPrimaryHome: Boolean = false,
    val isFavorite: Boolean = false
) {
    val isImportantForUser: Boolean
        get() = isPrimaryHome || isFavorite
}

@Serializable
data class ConfigChangeSummary(
    val previousVersion: Int = 0,
    val previousVersionName: String = "",
    val newVersion: Int = 0,
    val newVersionName: String = "",
    val generatedAtMillis: Long = 0L,
    val recordedAtMillis: Long = 0L,
    val hasMaterialChanges: Boolean = false,
    val scheduleChangedCircuits: List<CircuitScheduleDiff> = emptyList(),
    val renamedCircuits: List<CircuitRenameDiff> = emptyList(),
    val addedCircuits: List<CircuitIdentityDiff> = emptyList(),
    val removedCircuits: List<CircuitIdentityDiff> = emptyList(),
    val generalNotes: List<String> = emptyList()
) {
    val totalChangedCount: Int
        get() = scheduleChangedCircuits.size +
            renamedCircuits.size +
            addedCircuits.size +
            removedCircuits.size

    val affectedImportantCodes: Set<String>
        get() = buildSet {
            scheduleChangedCircuits.filter { it.isImportantForUser }.forEach { add(it.code) }
            renamedCircuits.filter { it.isImportantForUser }.forEach { add(it.code) }
            addedCircuits.filter { it.isImportantForUser }.forEach { add(it.code) }
            removedCircuits.filter { it.isImportantForUser }.forEach { add(it.code) }
        }

    fun versionTransitionLabel(): String {
        val prev = previousVersionName.trim().ifBlank {
            if (previousVersion > 0) previousVersion.toString() else "local"
        }
        val next = newVersionName.trim().ifBlank {
            if (newVersion > 0) newVersion.toString() else "nueva"
        }
        val prevFmt = if (prev == "local" || prev.startsWith("v", ignoreCase = true)) prev else "v$prev"
        val nextFmt = if (next == "nueva" || next.startsWith("v", ignoreCase = true)) next else "v$next"
        return "$prevFmt → $nextFmt"
    }

    fun notificationHeadline(): String {
        val parts = mutableListOf<String>()
        if (scheduleChangedCircuits.isNotEmpty()) {
            val n = scheduleChangedCircuits.size
            parts += if (n == 1) "1 horario cambió" else "$n horarios cambiaron"
        }
        if (addedCircuits.isNotEmpty()) {
            val n = addedCircuits.size
            parts += if (n == 1) "1 circuito nuevo" else "$n circuitos nuevos"
        }
        if (removedCircuits.isNotEmpty()) {
            val n = removedCircuits.size
            parts += if (n == 1) "1 circuito eliminado" else "$n circuitos eliminados"
        }
        if (renamedCircuits.isNotEmpty() && parts.size < 2) {
            val n = renamedCircuits.size
            parts += if (n == 1) "1 renombrado" else "$n renombrados"
        }
        return when {
            parts.isNotEmpty() -> "Circuitos actualizados: ${parts.joinToString(", ")}"
            generalNotes.isNotEmpty() -> "Circuitos actualizados · ${newVersionTag()}"
            else -> "Circuitos actualizados · ${newVersionTag()}"
        }
    }

    fun notificationBody(): String {
        val important = affectedImportantCodes
        val firstSchedule = scheduleChangedCircuits.firstOrNull()
        return when {
            important.isNotEmpty() -> {
                val focus = important.sorted().joinToString(", ")
                val detail = firstSchedule?.summaryText
                if (!detail.isNullOrBlank()) {
                    "Afecta tu vivienda o favoritos ($focus). $detail"
                } else {
                    "Incluye cambios en tu vivienda o favoritos ($focus). Toca para ver el detalle."
                }
            }
            firstSchedule != null -> firstSchedule.summaryText
            generalNotes.isNotEmpty() -> generalNotes.first()
            else -> "Actualización ${versionTransitionLabel()}. Toca para ver el resumen de cambios."
        }
    }

    fun newVersionTag(): String {
        val clean = newVersionName.trim().ifBlank {
            if (newVersion > 0) newVersion.toString() else ""
        }
        return when {
            clean.isBlank() -> ""
            clean.startsWith("v", ignoreCase = true) -> clean
            else -> "v$clean"
        }
    }

    fun toJson(): String = summaryJson.encodeToString(this)

    companion object {
        private val summaryJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun fromJson(raw: String?): ConfigChangeSummary? {
            if (raw.isNullOrBlank()) return null
            return runCatching { summaryJson.decodeFromString<ConfigChangeSummary>(raw) }.getOrNull()
        }
    }
}

object ConfigDiffAnalyzer {

    private val esCuLocale = Locale.forLanguageTag("es-CU")
    private val compactHour12Formatter = DateTimeFormatter.ofPattern("h:mm", Locale.US)
    private val amPm12Formatter = DateTimeFormatter.ofPattern("a", esCuLocale)

    fun analyze(
        before: ScheduleSnapshot,
        after: ScheduleSnapshot,
        previousVersion: Int,
        previousVersionName: String,
        newVersion: Int,
        newVersionName: String,
        generatedAtMillis: Long,
        zoneId: ZoneId = ScheduleEngine.HAVANA_ZONE,
        use24h: Boolean = false,
        referenceInstant: Instant = Instant.now(),
        recordedAtMillis: Long = System.currentTimeMillis()
    ): ConfigChangeSummary {
        if (areSnapshotsSemanticallyEqual(before, after)) {
            return ConfigChangeSummary(
                previousVersion = previousVersion,
                previousVersionName = previousVersionName,
                newVersion = newVersion,
                newVersionName = newVersionName,
                generatedAtMillis = generatedAtMillis,
                recordedAtMillis = recordedAtMillis,
                hasMaterialChanges = false
            )
        }

        val beforeByCode = before.circuits.associateBy { it.code.trim().uppercase() }
        val afterByCode = after.circuits.associateBy { it.code.trim().uppercase() }

        val refMillis = referenceInstant.toEpochMilli()
        val refDate = referenceInstant.atZone(zoneId).toLocalDate()
        val window24Start = refDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val window24End = refDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val compare7dEnd = refDate.plusDays(7).atStartOfDay(zoneId).toInstant().toEpochMilli()

        val addedCircuits = mutableListOf<CircuitIdentityDiff>()
        val removedCircuits = mutableListOf<CircuitIdentityDiff>()
        val renamedCircuits = mutableListOf<CircuitRenameDiff>()
        val scheduleChangedCircuits = mutableListOf<CircuitScheduleDiff>()

        afterByCode.forEach { (code, inc) ->
            if (code !in beforeByCode) {
                val grpLabel = resolveGroupLabel(inc, after, refMillis, zoneId)
                addedCircuits += CircuitIdentityDiff(
                    code = code,
                    name = inc.customName.trim(),
                    groupLabel = grpLabel,
                    isPrimaryHome = inc.isPrimaryHome,
                    isFavorite = inc.isFavorite
                )
            }
        }

        beforeByCode.forEach { (code, prev) ->
            if (code !in afterByCode) {
                val grpLabel = resolveGroupLabel(prev, before, refMillis, zoneId)
                removedCircuits += CircuitIdentityDiff(
                    code = code,
                    name = prev.customName.trim(),
                    groupLabel = grpLabel,
                    isPrimaryHome = prev.isPrimaryHome,
                    isFavorite = prev.isFavorite
                )
            }
        }

        afterByCode.forEach { (code, afterCircuit) ->
            val beforeCircuit = beforeByCode[code] ?: return@forEach

            val prevName = beforeCircuit.customName.trim()
            val newName = afterCircuit.customName.trim()
            if (prevName != newName) {
                renamedCircuits += CircuitRenameDiff(
                    code = code,
                    previousName = prevName,
                    newName = newName,
                    isPrimaryHome = afterCircuit.isPrimaryHome || beforeCircuit.isPrimaryHome,
                    isFavorite = afterCircuit.isFavorite || beforeCircuit.isFavorite
                )
            }

            val groupBefore = resolveGroupLabel(beforeCircuit, before, refMillis, zoneId)
            val groupAfter = resolveGroupLabel(afterCircuit, after, refMillis, zoneId)

            val beforeTimeline7d = ScheduleEngine.getTimelineForRange(
                circuitCode = code,
                snapshot = before,
                rangeStartMillis = window24Start,
                rangeEndMillis = compare7dEnd,
                zoneId = zoneId
            ).map { it.startMillis to it.endMillis to it.state }

            val afterTimeline7d = ScheduleEngine.getTimelineForRange(
                circuitCode = code,
                snapshot = after,
                rangeStartMillis = window24Start,
                rangeEndMillis = compare7dEnd,
                zoneId = zoneId
            ).map { it.startMillis to it.endMillis to it.state }

            val ruleConfigChanged =
                beforeCircuit.scheduleType != afterCircuit.scheduleType ||
                    beforeCircuit.isActive != afterCircuit.isActive ||
                    groupSignatureForCircuit(beforeCircuit, before) != groupSignatureForCircuit(afterCircuit, after) ||
                    before.fixedRules.filter { it.circuitCode.equals(code, ignoreCase = true) }.normalizedFixed() !=
                    after.fixedRules.filter { it.circuitCode.equals(code, ignoreCase = true) }.normalizedFixed() ||
                    before.manualExceptions.filter { it.circuitCode.equals(code, ignoreCase = true) }.normalizedExceptions() !=
                    after.manualExceptions.filter { it.circuitCode.equals(code, ignoreCase = true) }.normalizedExceptions() ||
                    before.explicitForecasts.filter { fc -> fc.circuitCodes.any { it.equals(code, ignoreCase = true) } }.normalizedForecasts() !=
                    after.explicitForecasts.filter { fc -> fc.circuitCodes.any { it.equals(code, ignoreCase = true) } }.normalizedForecasts() ||
                    before.relations.filter { it.sourceCircuitCode.equals(code, ignoreCase = true) }.normalizedRelations() !=
                    after.relations.filter { it.sourceCircuitCode.equals(code, ignoreCase = true) }.normalizedRelations()

            if (beforeTimeline7d != afterTimeline7d || ruleConfigChanged) {
                val beforeOutagesDay = ScheduleEngine.getTimelineForRange(
                    circuitCode = code,
                    snapshot = before,
                    rangeStartMillis = window24Start,
                    rangeEndMillis = window24End,
                    zoneId = zoneId
                ).filter { it.state == ScheduledState.OUTAGE_SCHEDULED }

                val afterOutagesDay = ScheduleEngine.getTimelineForRange(
                    circuitCode = code,
                    snapshot = after,
                    rangeStartMillis = window24Start,
                    rangeEndMillis = window24End,
                    zoneId = zoneId
                ).filter { it.state == ScheduledState.OUTAGE_SCHEDULED }

                val beforeOutageText = formatOutageWindows(beforeOutagesDay, refDate, zoneId, use24h)
                val afterOutageText = formatOutageWindows(afterOutagesDay, refDate, zoneId, use24h)

                val displayHeader = buildString {
                    append(code)
                    if (groupAfter.isNotBlank()) {
                        append(" · ")
                        append(groupAfter)
                    }
                }

                val summaryText = when {
                    afterOutageText.isNotBlank() && beforeOutageText.isNotBlank() && afterOutageText != beforeOutageText ->
                        "$displayHeader — apagones $afterOutageText (antes $beforeOutageText)"
                    afterOutageText.isNotBlank() && beforeOutageText.isBlank() ->
                        "$displayHeader — apagones $afterOutageText (antes sin apagones programados hoy)"
                    afterOutageText.isBlank() && beforeOutageText.isNotBlank() ->
                        "$displayHeader — sin apagones hoy (antes $beforeOutageText)"
                    groupBefore != groupAfter && groupAfter.isNotBlank() ->
                        "$displayHeader — pasó de ${groupBefore.ifBlank { "sin grupo" }} a $groupAfter"
                    beforeCircuit.isActive != afterCircuit.isActive ->
                        if (afterCircuit.isActive) "$displayHeader — circuito activado" else "$displayHeader — circuito desactivado"
                    else ->
                        "$displayHeader — horario o ciclo actualizado"
                }

                scheduleChangedCircuits += CircuitScheduleDiff(
                    code = code,
                    displayName = afterCircuit.customName.trim(),
                    isPrimaryHome = afterCircuit.isPrimaryHome || beforeCircuit.isPrimaryHome,
                    isFavorite = afterCircuit.isFavorite || beforeCircuit.isFavorite,
                    groupBefore = groupBefore,
                    groupAfter = groupAfter,
                    summaryText = summaryText
                )
            }
        }

        val generalNotes = mutableListOf<String>()
        if (scheduleChangedCircuits.isEmpty() &&
            renamedCircuits.isEmpty() &&
            addedCircuits.isEmpty() &&
            removedCircuits.isEmpty()
        ) {
            if (before.cycles.normalizedCycles() != after.cycles.normalizedCycles()) {
                generalNotes += "Se actualizaron los ciclos de rotación generales."
            }
            if (before.groups.normalizedGroups() != after.groups.normalizedGroups()) {
                generalNotes += "Se ajustaron parámetros de grupos horarios."
            }
            if (generalNotes.isEmpty()) {
                generalNotes += "Se actualizaron reglas de programación o relaciones."
            }
        }

        val sortedSchedules = scheduleChangedCircuits.sortedWith(
            compareByDescending<CircuitScheduleDiff> { it.isPrimaryHome }
                .thenByDescending { it.isFavorite }
                .thenBy { it.code }
        )
        val sortedRenames = renamedCircuits.sortedWith(
            compareByDescending<CircuitRenameDiff> { it.isPrimaryHome }
                .thenByDescending { it.isFavorite }
                .thenBy { it.code }
        )
        val sortedAdded = addedCircuits.sortedWith(
            compareByDescending<CircuitIdentityDiff> { it.isPrimaryHome }
                .thenByDescending { it.isFavorite }
                .thenBy { it.code }
        )
        val sortedRemoved = removedCircuits.sortedWith(
            compareByDescending<CircuitIdentityDiff> { it.isPrimaryHome }
                .thenByDescending { it.isFavorite }
                .thenBy { it.code }
        )

        return ConfigChangeSummary(
            previousVersion = previousVersion,
            previousVersionName = previousVersionName,
            newVersion = newVersion,
            newVersionName = newVersionName,
            generatedAtMillis = generatedAtMillis,
            recordedAtMillis = recordedAtMillis,
            hasMaterialChanges = true,
            scheduleChangedCircuits = sortedSchedules,
            renamedCircuits = sortedRenames,
            addedCircuits = sortedAdded,
            removedCircuits = sortedRemoved,
            generalNotes = generalNotes
        )
    }

    fun areSnapshotsSemanticallyEqual(a: ScheduleSnapshot, b: ScheduleSnapshot): Boolean {
        return a.circuits.normalizedCircuits() == b.circuits.normalizedCircuits() &&
            a.groups.normalizedGroups() == b.groups.normalizedGroups() &&
            a.cycles.normalizedCycles() == b.cycles.normalizedCycles() &&
            a.fixedRules.normalizedFixed() == b.fixedRules.normalizedFixed() &&
            a.explicitForecasts.normalizedForecasts() == b.explicitForecasts.normalizedForecasts() &&
            a.manualExceptions.normalizedExceptions() == b.manualExceptions.normalizedExceptions() &&
            a.relations.normalizedRelations() == b.relations.normalizedRelations()
    }

    private fun resolveGroupLabel(
        circuit: Circuit,
        snapshot: ScheduleSnapshot,
        atMillis: Long,
        zoneId: ZoneId
    ): String {
        val group = ScheduleEngine.resolveEffectiveGroupAt(circuit, snapshot, atMillis, zoneId)
        return when {
            group != null -> group.name.trim()
            circuit.scheduleType == ScheduleType.FIXED -> "Horario fijo"
            circuit.scheduleType == ScheduleType.CUSTOM -> "Personalizado"
            else -> ""
        }
    }

    private fun groupSignatureForCircuit(circuit: Circuit, snapshot: ScheduleSnapshot): List<String> {
        return snapshot.groupsForCircuit(circuit.code)
            .sortedBy { it.id }
            .map { grp ->
                "${grp.id}:${grp.name}:${grp.serviceDurationMinutes}:${grp.outageDurationMinutes}:${grp.referenceEpochMillis}:${grp.phaseOffsetMinutes}:${grp.isActive}"
            }
    }

    private fun formatOutageWindows(
        segments: List<TimelineSegment>,
        date: LocalDate,
        zoneId: ZoneId,
        use24h: Boolean
    ): String {
        if (segments.isEmpty()) return ""
        val dayStart = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return segments.joinToString(", ") { seg ->
            val s = maxOf(seg.startMillis, dayStart)
            val e = minOf(seg.endMillis, dayEnd)
            formatCompactTimeRange(s, e, use24h, zoneId)
        }
    }

    private fun formatCompactTimeRange(
        startMillis: Long,
        endMillis: Long,
        use24h: Boolean,
        zoneId: ZoneId
    ): String {
        if (use24h) {
            val s = ScheduleEngine.formatTime24h(startMillis, zoneId)
            val e = ScheduleEngine.formatTime24h(endMillis, zoneId)
            return "$s–$e"
        }
        val sZdt = Instant.ofEpochMilli(startMillis).atZone(zoneId)
        val eZdt = Instant.ofEpochMilli(endMillis).atZone(zoneId)
        val sHour = sZdt.format(compactHour12Formatter)
        val eHour = eZdt.format(compactHour12Formatter)
        val sPeriod = ScheduleEngine.keepAmPmTogether(sZdt.format(amPm12Formatter).lowercase(esCuLocale))
        val ePeriod = ScheduleEngine.keepAmPmTogether(eZdt.format(amPm12Formatter).lowercase(esCuLocale))
        return if (sPeriod == ePeriod) {
            "$sHour–$eHour $ePeriod"
        } else {
            "$sHour $sPeriod–$eHour $ePeriod"
        }
    }

    private data class NormalizedCircuit(
        val code: String,
        val customName: String,
        val comment: String,
        val groupId: String?,
        val scheduleType: ScheduleType,
        val isActive: Boolean,
        val isFavorite: Boolean,
        val isPrimaryHome: Boolean
    )

    private fun List<Circuit>.normalizedCircuits(): List<NormalizedCircuit> =
        map {
            NormalizedCircuit(
                code = it.code.trim().uppercase(),
                customName = it.customName.trim(),
                comment = it.comment.trim(),
                groupId = it.groupId?.trim()?.ifEmpty { null },
                scheduleType = it.scheduleType,
                isActive = it.isActive,
                isFavorite = it.isFavorite,
                isPrimaryHome = it.isPrimaryHome
            )
        }.sortedBy { it.code }

    private fun List<ScheduleGroup>.normalizedGroups(): List<ScheduleGroup> =
        map {
            it.copy(
                id = it.id.trim(),
                name = it.name.trim(),
                description = it.description.trim(),
                memberCodes = it.memberCodes.map { m -> m.trim().uppercase() }.filter { m -> m.isNotEmpty() }.distinct().sorted()
            )
        }.sortedBy { it.id }

    private fun List<RotationCycle>.normalizedCycles(): List<RotationCycle> =
        map {
            it.copy(
                id = it.id.trim(),
                name = it.name.trim(),
                description = it.description.trim(),
                orderedGroupIds = it.orderedGroupIds.map { gid -> gid.trim() }
            )
        }.sortedBy { it.id }

    private fun List<FixedScheduleRule>.normalizedFixed(): List<FixedScheduleRule> =
        map {
            it.copy(
                id = it.id.trim(),
                circuitCode = it.circuitCode.trim().uppercase(),
                label = it.label.trim()
            )
        }.sortedBy { it.id }

    private fun List<ExplicitForecast>.normalizedForecasts(): List<ExplicitForecast> =
        map {
            it.copy(
                id = it.id.trim(),
                circuitCodes = it.circuitCodes.map { c -> c.trim().uppercase() }.filter { c -> c.isNotEmpty() }.distinct().sorted(),
                notes = it.notes.trim()
            )
        }.sortedBy { it.id }

    private fun List<ManualException>.normalizedExceptions(): List<ManualException> =
        map {
            it.copy(
                id = it.id.trim(),
                circuitCode = it.circuitCode.trim().uppercase(),
                reason = it.reason.trim()
            )
        }.sortedBy { it.id }

    private fun List<CircuitRelation>.normalizedRelations(): List<CircuitRelation> =
        map {
            it.copy(
                id = it.id.trim(),
                sourceCircuitCode = it.sourceCircuitCode.trim().uppercase(),
                targetCircuitCode = it.targetCircuitCode.trim().uppercase(),
                notes = it.notes.trim()
            )
        }.sortedBy { it.id }
}
