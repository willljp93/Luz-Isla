package com.example.domain.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

enum class ScheduleType {
    FIXED,
    ROTATING,
    CUSTOM,
    NONE
}

enum class ScheduledState {
    SERVICE_SCHEDULED,
    OUTAGE_SCHEDULED,
    UNKNOWN
}

enum class RuleSource {
    MANUAL_EXCEPTION,
    EXPLICIT_FORECAST,
    FIXED_RULE,
    ROTATING_GROUP,
    SYNCHRONIZED_RELATION,
    NONE
}

enum class RelationType {
    INFORMATIVA,
    MISMO_HORARIO,
    HORARIO_INVERSO,
    DEPENDIENTE,
    PERSONALIZADA
}

enum class CyclePhaseMode {
    AUTOMATIC,
    CUSTOM
}

enum class IntervalKind {
    SERVICE,
    OUTAGE
}

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

enum class HomeViewMode {
    WIDE,
    COMPACT,
    GRID_SQUARE
}

enum class WidgetTheme(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Oscuro")
}

enum class WidgetBackdrop(val label: String) {
    SOLID("Sólido"),
    ACRYLIC("Acrílico"),
    TRANSPARENT("Transparente")
}

@Serializable
data class WidgetContentOptions(
    val showCircuitName: Boolean = true,
    val showDetails: Boolean = true,
    val showStatusBadge: Boolean = true,
    val showRemainingTime: Boolean = true,
    val showNextChange: Boolean = true,
    val showCurrentPeriod: Boolean = true,
    val showUpdateTimeAndRefresh: Boolean = true,
    val showFavoriteNames: Boolean = true,
    val showFavoriteRemaining: Boolean = true,
    val showFavoritesHeaderTime: Boolean = true
)

@Serializable
data class WidgetInstanceConfig(
    val theme: WidgetTheme = WidgetTheme.SYSTEM,
    val backdrop: WidgetBackdrop = WidgetBackdrop.SOLID,
    val content: WidgetContentOptions = WidgetContentOptions()
)

enum class WidgetCardStyle(val label: String) {
    SYSTEM("Automático"),
    LIGHT("Claro"),
    DARK("Oscuro"),
    TRANSPARENT("Transparente");

    fun toThemeAndBackdrop(): Pair<WidgetTheme, WidgetBackdrop> = when (this) {
        SYSTEM -> WidgetTheme.SYSTEM to WidgetBackdrop.SOLID
        LIGHT -> WidgetTheme.LIGHT to WidgetBackdrop.SOLID
        DARK -> WidgetTheme.DARK to WidgetBackdrop.SOLID
        TRANSPARENT -> WidgetTheme.DARK to WidgetBackdrop.ACRYLIC
    }

    companion object {
        fun fromThemeAndBackdrop(theme: WidgetTheme, backdrop: WidgetBackdrop): WidgetCardStyle = when {
            backdrop == WidgetBackdrop.TRANSPARENT -> TRANSPARENT
            backdrop == WidgetBackdrop.ACRYLIC && theme == WidgetTheme.DARK -> TRANSPARENT
            theme == WidgetTheme.LIGHT -> LIGHT
            theme == WidgetTheme.DARK -> DARK
            else -> SYSTEM
        }
    }
}

enum class BottomBarBehavior(val label: String, val description: String) {
    AUTO(
        label = "Automático (scroll)",
        description = "Se oculta suavemente al desplazarte hacia abajo y reaparece al subir."
    ),
    PILL_HANDLE(
        label = "Píldora plegable",
        description = "Muestra una flecha para ocultarlo por completo sin dejar franja inferior."
    )
}

@Serializable
data class Circuit(
    val code: String,
    val customName: String = "",
    val comment: String = "",
    val groupId: String? = null,
    val scheduleType: ScheduleType = ScheduleType.NONE,
    val isActive: Boolean = true,
    val isFavorite: Boolean = false,
    val isPrimaryHome: Boolean = false,
    val displayOrder: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    fun displayTitle(): String = if (customName.isNotBlank()) "$code – $customName" else code
}

@Serializable
data class ScheduleGroup(
    val id: String,
    val name: String,
    val description: String = "",
    val serviceDurationMinutes: Int = 240,
    val outageDurationMinutes: Int = 720,
    val referenceEpochMillis: Long,
    val phaseOffsetMinutes: Int = 0,
    val isActive: Boolean = true,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val memberCodes: List<String> = emptyList()
)

@Serializable
data class FixedScheduleRule(
    val id: String,
    val circuitCode: String,
    val daysOfWeekMask: Int = 0b1111111, // bit 0 = Mon .. bit 6 = Sun
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int, // Supports >1440 or <= startMinuteOfDay for midnight crossing
    val validFromEpochDay: Long? = null,
    val validToEpochDay: Long? = null,
    val label: String = ""
)

@Serializable
data class ExplicitForecast(
    val id: String,
    val dateEpochDay: Long,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val circuitCodes: List<String>,
    val intervalKind: IntervalKind = IntervalKind.SERVICE,
    val notes: String = "",
    val isHistoricalTest: Boolean = false
)

@Serializable
data class ManualException(
    val id: String,
    val circuitCode: String,
    val dateEpochDay: Long,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val hasService: Boolean,
    val reason: String = "",
    val endDateEpochDay: Long? = null
) {
    fun effectiveEndEpochDay(): Long = (endDateEpochDay ?: dateEpochDay).coerceAtLeast(dateEpochDay)
    fun isMultiDay(): Boolean = effectiveEndEpochDay() > dateEpochDay
}

@Serializable
data class CircuitRelation(
    val id: String,
    val sourceCircuitCode: String,
    val targetCircuitCode: String,
    val relationType: RelationType = RelationType.INFORMATIVA,
    val syncRuleEnabled: Boolean = false,
    val notes: String = ""
)

@Serializable
data class RotationCycle(
    val id: String,
    val name: String,
    val description: String = "",
    val serviceDurationMinutes: Int = 240,
    val outageDurationMinutes: Int = 720,
    val referenceEpochMillis: Long,
    val orderedGroupIds: List<String> = emptyList(),
    val isActive: Boolean = true,
    // Desfase entre grupos: AUTOMATIC conserva el comportamiento histórico
    // (cada grupo entra al terminar el servicio del anterior). CUSTOM usa
    // customPhaseStepMinutes como paso base y customPhaseOffsetsMinutes,
    // alineado con orderedGroupIds, como desfase exacto de cada grupo. Así un
    // 6x6 escalonado cada 1 h puede tener un salto mayor donde lo publique la
    // Empresa Eléctrica sin que se reescriba a índice * servicio.
    // NEVER en los tres: un ciclo AUTOMATIC se codifica igual que antes de
    // existir el desfase personalizado, para no romper el sha256 legacy.
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val phaseMode: CyclePhaseMode = CyclePhaseMode.AUTOMATIC,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val customPhaseStepMinutes: Int? = null,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val customPhaseOffsetsMinutes: List<Int> = emptyList()
) {
    val isCustomPhase: Boolean
        get() = phaseMode == CyclePhaseMode.CUSTOM

    val phaseStepMinutes: Int
        get() = if (isCustomPhase) {
            (customPhaseStepMinutes ?: serviceDurationMinutes).coerceAtLeast(0)
        } else {
            serviceDurationMinutes.coerceAtLeast(0)
        }

    val totalCycleMinutes: Int
        get() = (serviceDurationMinutes + outageDurationMinutes).coerceAtLeast(1)

    val maxGroupsSupported: Int
        get() = if (isCustomPhase) {
            // Con desfase personalizado los grupos pueden solaparse en servicio;
            // la capacidad depende del paso elegido, no de la duración.
            if (phaseStepMinutes <= 0) {
                orderedGroupIds.size.coerceAtLeast(1)
            } else {
                (totalCycleMinutes / phaseStepMinutes).coerceAtLeast(1)
            }
        } else {
            (totalCycleMinutes / serviceDurationMinutes.coerceAtLeast(1)).coerceAtLeast(1)
        }

    val remainderMinutes: Int
        get() = if (isCustomPhase) {
            if (phaseStepMinutes <= 0) 0 else totalCycleMinutes % phaseStepMinutes
        } else {
            totalCycleMinutes % serviceDurationMinutes.coerceAtLeast(1)
        }

    val effectiveOutageMinutes: Int
        get() = if (isCustomPhase) {
            // Nunca estirar la afectación en modo personalizado: 6x6 sigue 6 h
            // aunque haya 7 grupos escalonados.
            outageDurationMinutes
        } else {
            maxOf(
                outageDurationMinutes,
                ((orderedGroupIds.size - 1).coerceAtLeast(0)) * serviceDurationMinutes
            )
        }

    fun phaseOffsetForGroup(index: Int): Int {
        val safeIndex = index.coerceAtLeast(0)
        return if (isCustomPhase) {
            customPhaseOffsetsMinutes.getOrNull(safeIndex)?.coerceAtLeast(0)
                ?: (safeIndex * phaseStepMinutes)
        } else {
            safeIndex * serviceDurationMinutes
        }
    }

    /** Limpia ids y deja los desfases personalizados alineados con los grupos. */
    fun normalized(): RotationCycle {
        val cleanedIds = orderedGroupIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return if (isCustomPhase) {
            val step = phaseStepMinutes
            copy(
                orderedGroupIds = cleanedIds,
                customPhaseStepMinutes = step,
                customPhaseOffsetsMinutes = cleanedIds.indices.map { index ->
                    // Los desfases vienen alineados con la lista original; si un
                    // id duplicado/vacío se quitó, se conserva por posición del
                    // id limpio en la lista original cuando sea posible.
                    val originalIndex = orderedGroupIds.indexOfFirst { it.trim() == cleanedIds[index] }
                    customPhaseOffsetsMinutes.getOrNull(originalIndex)?.coerceAtLeast(0)
                        ?: (index * step)
                }
            )
        } else {
            copy(
                orderedGroupIds = cleanedIds,
                customPhaseStepMinutes = null,
                customPhaseOffsetsMinutes = emptyList()
            )
        }
    }
}

data class ScheduleSnapshot(
    val circuits: List<Circuit>,
    val groups: List<ScheduleGroup>,
    val fixedRules: List<FixedScheduleRule>,
    val explicitForecasts: List<ExplicitForecast>,
    val manualExceptions: List<ManualException>,
    val relations: List<CircuitRelation>,
    val cycles: List<RotationCycle> = emptyList()
) {
    fun membersOfGroup(groupId: String): List<String> {
        val group = groups.firstOrNull { it.id == groupId } ?: return emptyList()
        val fromGroup = group.memberCodes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }
        val fromLegacyCircuit = circuits
            .filter { it.groupId == groupId }
            .map { it.code.trim().uppercase() }
            .filter { it.isNotEmpty() }
        return (fromGroup + fromLegacyCircuit).distinct()
    }

    fun circuitBelongsToGroup(circuitCode: String, groupId: String): Boolean {
        val normalized = circuitCode.trim().uppercase()
        if (normalized.isEmpty()) return false
        val group = groups.firstOrNull { it.id == groupId } ?: return false
        if (group.memberCodes.any { it.trim().equals(normalized, ignoreCase = true) }) return true
        return circuits.any { it.code.trim().equals(normalized, ignoreCase = true) && it.groupId == groupId }
    }

    fun groupsForCircuit(circuitCode: String): List<ScheduleGroup> {
        val normalized = circuitCode.trim().uppercase()
        if (normalized.isEmpty()) return emptyList()
        val legacyGroupId = circuits.firstOrNull { it.code.trim().equals(normalized, ignoreCase = true) }?.groupId
        return groups.filter { grp ->
            grp.id == legacyGroupId ||
                grp.memberCodes.any { it.trim().equals(normalized, ignoreCase = true) }
        }
    }

    fun parentCyclesForGroup(groupId: String): List<RotationCycle> =
        cycles.filter { groupId in it.orderedGroupIds }
}

data class TimelineSegment(
    val startMillis: Long,
    val endMillis: Long,
    val state: ScheduledState,
    val source: RuleSource,
    val label: String = "",
    val notes: String = "",
    val isHistoricalTest: Boolean = false
) {
    val durationMillis: Long get() = (endMillis - startMillis).coerceAtLeast(0L)
}

data class CircuitStatusEvaluation(
    val circuit: Circuit,
    val group: ScheduleGroup?,
    val state: ScheduledState,
    val ruleSource: RuleSource,
    val currentIntervalStartMillis: Long?,
    val currentIntervalEndMillis: Long?,
    val remainingMillis: Long?,
    val nextServiceStartMillis: Long?,
    val nextServiceEndMillis: Long?,
    val nextChangeMillis: Long?,
    val activeNotes: String,
    val isHistoricalTest: Boolean,
    val todaySegments: List<TimelineSegment>,
    val relations: List<CircuitRelation>
)
