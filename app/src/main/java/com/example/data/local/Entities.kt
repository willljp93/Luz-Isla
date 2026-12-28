package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.Circuit
import com.example.domain.model.CircuitRelation
import com.example.domain.model.ExplicitForecast
import com.example.domain.model.FixedScheduleRule
import com.example.domain.model.IntervalKind
import com.example.domain.model.ManualException
import com.example.domain.model.RelationType
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleType

enum class RecordOrigin {
    LOCAL,
    REMOTE,
    LEGACY;

    companion object {
        fun fromStored(raw: String?): RecordOrigin =
            raw?.let { value -> runCatching { valueOf(value) }.getOrNull() } ?: LOCAL
    }
}

@Entity(
    tableName = "circuits",
    indices = [Index(value = ["groupId"]), Index(value = ["displayOrder"])]
)
data class CircuitEntity(
    @PrimaryKey val code: String,
    val customName: String = "",
    val comment: String = "",
    val groupId: String? = null,
    val scheduleType: String = ScheduleType.NONE.name,
    val isActive: Boolean = true,
    val isFavorite: Boolean = false,
    val isPrimaryHome: Boolean = false,
    val displayOrder: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val dataOrigin: String = RecordOrigin.LOCAL.name
) {
    fun toDomain(): Circuit = Circuit(
        code = code,
        customName = customName,
        comment = comment,
        groupId = groupId,
        scheduleType = runCatching { ScheduleType.valueOf(scheduleType) }.getOrDefault(ScheduleType.NONE),
        isActive = isActive,
        isFavorite = isFavorite,
        isPrimaryHome = isPrimaryHome,
        displayOrder = displayOrder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(
            model: Circuit,
            origin: RecordOrigin = RecordOrigin.LOCAL
        ): CircuitEntity = CircuitEntity(
            code = model.code.trim().uppercase(),
            customName = model.customName,
            comment = model.comment,
            groupId = model.groupId,
            scheduleType = model.scheduleType.name,
            isActive = model.isActive,
            isFavorite = model.isFavorite,
            isPrimaryHome = model.isPrimaryHome,
            displayOrder = model.displayOrder,
            createdAt = model.createdAt,
            updatedAt = model.updatedAt,
            dataOrigin = origin.name
        )
    }
}

@Entity(tableName = "schedule_groups")
data class ScheduleGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val serviceDurationMinutes: Int = 240,
    val outageDurationMinutes: Int = 720,
    val referenceEpochMillis: Long,
    val phaseOffsetMinutes: Int = 0,
    val isActive: Boolean = true,
    val memberCodesCsv: String = "",
    val dataOrigin: String = RecordOrigin.LOCAL.name
) {
    fun toDomain(): ScheduleGroup = ScheduleGroup(
        id = id,
        name = name,
        description = description,
        serviceDurationMinutes = serviceDurationMinutes,
        outageDurationMinutes = outageDurationMinutes,
        referenceEpochMillis = referenceEpochMillis,
        phaseOffsetMinutes = phaseOffsetMinutes,
        isActive = isActive,
        memberCodes = memberCodesCsv.split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .distinct()
    )

    companion object {
        fun fromDomain(
            model: ScheduleGroup,
            origin: RecordOrigin = RecordOrigin.LOCAL
        ): ScheduleGroupEntity = ScheduleGroupEntity(
            id = model.id,
            name = model.name,
            description = model.description,
            serviceDurationMinutes = model.serviceDurationMinutes,
            outageDurationMinutes = model.outageDurationMinutes,
            referenceEpochMillis = model.referenceEpochMillis,
            phaseOffsetMinutes = model.phaseOffsetMinutes,
            isActive = model.isActive,
            memberCodesCsv = model.memberCodes
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(","),
            dataOrigin = origin.name
        )
    }
}

@Entity(
    tableName = "fixed_schedule_rules",
    indices = [Index(value = ["circuitCode"])]
)
data class FixedScheduleRuleEntity(
    @PrimaryKey val id: String,
    val circuitCode: String,
    val daysOfWeekMask: Int = 0b1111111,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val validFromEpochDay: Long? = null,
    val validToEpochDay: Long? = null,
    val label: String = "",
    val dataOrigin: String = RecordOrigin.LOCAL.name
) {
    fun toDomain(): FixedScheduleRule = FixedScheduleRule(
        id = id,
        circuitCode = circuitCode,
        daysOfWeekMask = daysOfWeekMask,
        startMinuteOfDay = startMinuteOfDay,
        endMinuteOfDay = endMinuteOfDay,
        validFromEpochDay = validFromEpochDay,
        validToEpochDay = validToEpochDay,
        label = label
    )

    companion object {
        fun fromDomain(
            model: FixedScheduleRule,
            origin: RecordOrigin = RecordOrigin.LOCAL
        ): FixedScheduleRuleEntity = FixedScheduleRuleEntity(
            id = model.id,
            circuitCode = model.circuitCode.trim().uppercase(),
            daysOfWeekMask = model.daysOfWeekMask,
            startMinuteOfDay = model.startMinuteOfDay,
            endMinuteOfDay = model.endMinuteOfDay,
            validFromEpochDay = model.validFromEpochDay,
            validToEpochDay = model.validToEpochDay,
            label = model.label,
            dataOrigin = origin.name
        )
    }
}

@Entity(
    tableName = "explicit_forecasts",
    indices = [Index(value = ["dateEpochDay"])]
)
data class ExplicitForecastEntity(
    @PrimaryKey val id: String,
    val dateEpochDay: Long,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val circuitCodesCsv: String,
    val intervalKind: String = IntervalKind.SERVICE.name,
    val notes: String = "",
    val isHistoricalTest: Boolean = false,
    val dataOrigin: String = RecordOrigin.LOCAL.name
) {
    fun toDomain(): ExplicitForecast = ExplicitForecast(
        id = id,
        dateEpochDay = dateEpochDay,
        startMinuteOfDay = startMinuteOfDay,
        endMinuteOfDay = endMinuteOfDay,
        circuitCodes = circuitCodesCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() },
        intervalKind = runCatching { IntervalKind.valueOf(intervalKind) }.getOrDefault(IntervalKind.SERVICE),
        notes = notes,
        isHistoricalTest = isHistoricalTest
    )

    companion object {
        fun fromDomain(
            model: ExplicitForecast,
            origin: RecordOrigin = RecordOrigin.LOCAL
        ): ExplicitForecastEntity = ExplicitForecastEntity(
            id = model.id,
            dateEpochDay = model.dateEpochDay,
            startMinuteOfDay = model.startMinuteOfDay,
            endMinuteOfDay = model.endMinuteOfDay,
            circuitCodesCsv = model.circuitCodes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.joinToString(","),
            intervalKind = model.intervalKind.name,
            notes = model.notes,
            isHistoricalTest = model.isHistoricalTest,
            dataOrigin = origin.name
        )
    }
}

@Entity(
    tableName = "manual_exceptions",
    indices = [Index(value = ["circuitCode"]), Index(value = ["dateEpochDay"])]
)
data class ManualExceptionEntity(
    @PrimaryKey val id: String,
    val circuitCode: String,
    val dateEpochDay: Long,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val hasService: Boolean,
    val reason: String = "",
    val endDateEpochDay: Long? = null,
    val dataOrigin: String = RecordOrigin.LOCAL.name
) {
    fun toDomain(): ManualException = ManualException(
        id = id,
        circuitCode = circuitCode,
        dateEpochDay = dateEpochDay,
        startMinuteOfDay = startMinuteOfDay,
        endMinuteOfDay = endMinuteOfDay,
        hasService = hasService,
        reason = reason,
        endDateEpochDay = endDateEpochDay
    )

    companion object {
        fun fromDomain(
            model: ManualException,
            origin: RecordOrigin = RecordOrigin.LOCAL
        ): ManualExceptionEntity = ManualExceptionEntity(
            id = model.id,
            circuitCode = model.circuitCode.trim().uppercase(),
            dateEpochDay = model.dateEpochDay,
            startMinuteOfDay = model.startMinuteOfDay,
            endMinuteOfDay = model.endMinuteOfDay,
            hasService = model.hasService,
            reason = model.reason,
            endDateEpochDay = model.endDateEpochDay,
            dataOrigin = origin.name
        )
    }
}

@Entity(
    tableName = "circuit_relations",
    indices = [Index(value = ["sourceCircuitCode"]), Index(value = ["targetCircuitCode"])]
)
data class CircuitRelationEntity(
    @PrimaryKey val id: String,
    val sourceCircuitCode: String,
    val targetCircuitCode: String,
    val relationType: String = RelationType.INFORMATIVA.name,
    val syncRuleEnabled: Boolean = false,
    val notes: String = "",
    val dataOrigin: String = RecordOrigin.LOCAL.name
) {
    fun toDomain(): CircuitRelation = CircuitRelation(
        id = id,
        sourceCircuitCode = sourceCircuitCode,
        targetCircuitCode = targetCircuitCode,
        relationType = runCatching { RelationType.valueOf(relationType) }.getOrDefault(RelationType.INFORMATIVA),
        syncRuleEnabled = syncRuleEnabled,
        notes = notes
    )

    companion object {
        fun fromDomain(
            model: CircuitRelation,
            origin: RecordOrigin = RecordOrigin.LOCAL
        ): CircuitRelationEntity = CircuitRelationEntity(
            id = model.id,
            sourceCircuitCode = model.sourceCircuitCode.trim().uppercase(),
            targetCircuitCode = model.targetCircuitCode.trim().uppercase(),
            relationType = model.relationType.name,
            syncRuleEnabled = model.syncRuleEnabled,
            notes = model.notes,
            dataOrigin = origin.name
        )
    }
}

@Entity(tableName = "config_backups")
data class ConfigBackupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAtMillis: Long,
    val reason: String,
    val payloadJson: String
)

@Entity(tableName = "rotation_cycles")
data class RotationCycleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val serviceDurationMinutes: Int = 240,
    val outageDurationMinutes: Int = 720,
    val referenceEpochMillis: Long,
    val orderedGroupIdsCsv: String = "",
    val isActive: Boolean = true,
    val phaseMode: String = com.example.domain.model.CyclePhaseMode.AUTOMATIC.name,
    val customPhaseStepMinutes: Int? = null,
    val customPhaseOffsetsCsv: String = "",
    val dataOrigin: String = RecordOrigin.LOCAL.name
) {
    fun toDomain(): com.example.domain.model.RotationCycle =
        com.example.domain.model.RotationCycle(
            id = id,
            name = name,
            description = description,
            serviceDurationMinutes = serviceDurationMinutes,
            outageDurationMinutes = outageDurationMinutes,
            referenceEpochMillis = referenceEpochMillis,
            orderedGroupIds = orderedGroupIdsCsv.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() },
            isActive = isActive,
            phaseMode = runCatching {
                com.example.domain.model.CyclePhaseMode.valueOf(phaseMode)
            }.getOrDefault(com.example.domain.model.CyclePhaseMode.AUTOMATIC),
            customPhaseStepMinutes = customPhaseStepMinutes,
            customPhaseOffsetsMinutes = customPhaseOffsetsCsv.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
        ).normalized()

    companion object {
        fun fromDomain(
            model: com.example.domain.model.RotationCycle,
            origin: RecordOrigin = RecordOrigin.LOCAL
        ): RotationCycleEntity =
            RotationCycleEntity(
                id = model.id,
                name = model.name,
                description = model.description,
                serviceDurationMinutes = model.serviceDurationMinutes,
                outageDurationMinutes = model.outageDurationMinutes,
                referenceEpochMillis = model.referenceEpochMillis,
                orderedGroupIdsCsv = model.normalized().orderedGroupIds.joinToString(","),
                isActive = model.isActive,
                phaseMode = model.phaseMode.name,
                customPhaseStepMinutes = model.normalized().customPhaseStepMinutes,
                customPhaseOffsetsCsv = model.normalized().customPhaseOffsetsMinutes.joinToString(","),
                dataOrigin = origin.name
            )
    }
}
