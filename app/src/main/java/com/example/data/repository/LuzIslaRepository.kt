package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.CircuitEntity
import com.example.data.local.CircuitRelationEntity
import com.example.data.local.ConfigBackupEntity
import com.example.data.local.ExplicitForecastEntity
import com.example.data.local.FixedScheduleRuleEntity
import com.example.data.local.ManualExceptionEntity
import com.example.data.local.RecordOrigin
import com.example.data.local.RotationCycleEntity
import com.example.data.local.ScheduleGroupEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.model.Circuit
import com.example.domain.model.CircuitRelation
import com.example.domain.model.ExplicitForecast
import com.example.domain.model.FixedScheduleRule
import com.example.domain.model.ManualException
import com.example.domain.model.RelationType
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.version.AppVersionConfig
import com.example.transfer.ConfigCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

enum class ImportMergeMode {
    MERGE_KEEP_PERSONAL,
    REPLACE_SCHEDULE_KEEP_PERSONAL,
    REPLACE_ALL_INCLUDING_PERSONAL
}

class LuzIslaRepository(
    private val database: AppDatabase,
    private val prefsRepo: UserPreferencesRepository
) {
    private val circuitDao = database.circuitDao()
    private val groupDao = database.scheduleGroupDao()
    private val fixedDao = database.fixedScheduleRuleDao()
    private val forecastDao = database.explicitForecastDao()
    private val exceptionDao = database.manualExceptionDao()
    private val relationDao = database.circuitRelationDao()
    private val backupDao = database.configBackupDao()
    private val cycleDao = database.rotationCycleDao()

    private val baseEntitiesFlow = combine(
        circuitDao.observeAll().map { list -> list.map { it.toDomain() } },
        groupDao.observeAll().map { list -> list.map { it.toDomain() } },
        fixedDao.observeAll().map { list -> list.map { it.toDomain() } },
        forecastDao.observeAll().map { list -> list.map { it.toDomain() } },
        exceptionDao.observeAll().map { list -> list.map { it.toDomain() } }
    ) { circuits, groups, fixed, forecasts, exceptions ->
        ScheduleSnapshot(
            circuits = circuits,
            groups = groups,
            fixedRules = fixed,
            explicitForecasts = forecasts,
            manualExceptions = exceptions,
            relations = emptyList(),
            cycles = emptyList()
        )
    }

    val snapshotFlow: Flow<ScheduleSnapshot> = combine(
        baseEntitiesFlow,
        relationDao.observeAll().map { list -> list.map { it.toDomain() } },
        cycleDao.observeAll().map { list -> list.map { it.toDomain() } }
    ) { base, relations, cycles ->
        base.copy(
            relations = relations,
            cycles = cycles
        )
    }

    val backupsFlow: Flow<List<ConfigBackupEntity>> = backupDao.observeRecent()

    suspend fun ensureSeeded() {
        AppDatabase.seedIfEmpty(
            database = database,
            context = AppDatabase.attachedContext(database),
            prefsRepo = prefsRepo
        )
    }

    suspend fun getCurrentSnapshot(): ScheduleSnapshot {
        ensureSeeded()
        return ScheduleSnapshot(
            circuits = circuitDao.getAllOnce().map { it.toDomain() },
            groups = groupDao.getAllOnce().map { it.toDomain() },
            fixedRules = fixedDao.getAllOnce().map { it.toDomain() },
            explicitForecasts = forecastDao.getAllOnce().map { it.toDomain() },
            manualExceptions = exceptionDao.getAllOnce().map { it.toDomain() },
            relations = relationDao.getAllOnce().map { it.toDomain() },
            cycles = cycleDao.getAllOnce().map { it.toDomain() }
        )
    }

    suspend fun upsertCircuit(circuit: Circuit) {
        val now = System.currentTimeMillis()
        val normalizedCode = circuit.code.trim().uppercase()
        database.withTransaction {
            val existing = circuitDao.getByCode(normalizedCode)
            val scheduleChanged = existing != null && (
                existing.groupId != circuit.groupId ||
                    existing.scheduleType != circuit.scheduleType.name ||
                    existing.isActive != circuit.isActive
                )
            val resolvedOrigin = when {
                existing == null -> RecordOrigin.LOCAL
                scheduleChanged -> RecordOrigin.LOCAL
                else -> RecordOrigin.fromStored(existing.dataOrigin)
            }
            val normalized = circuit.copy(
                code = normalizedCode,
                createdAt = existing?.createdAt?.takeIf { it > 0L } ?: circuit.createdAt.takeIf { it > 0L } ?: now,
                updatedAt = now
            )
            if (normalized.isPrimaryHome) {
                val demoted = circuitDao.getAllOnce().filter {
                    it.code != normalized.code && it.isPrimaryHome
                }.map { it.copy(isPrimaryHome = false) }
                if (demoted.isNotEmpty()) {
                    circuitDao.updateAll(demoted)
                }
            }
            circuitDao.upsert(CircuitEntity.fromDomain(normalized, resolvedOrigin))
        }
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun toggleFavorite(code: String) {
        val existing = circuitDao.getByCode(code.trim().uppercase()) ?: return
        circuitDao.upsert(
            existing.copy(
                isFavorite = !existing.isFavorite,
                isPrimaryHome = if (existing.isFavorite) false else existing.isPrimaryHome,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun setPrimaryHome(code: String) {
        val targetCode = code.trim().uppercase()
        database.withTransaction {
            val updated = circuitDao.getAllOnce().mapNotNull { item ->
                if (item.code == targetCode) {
                    item.copy(
                        isPrimaryHome = !item.isPrimaryHome,
                        isFavorite = if (!item.isPrimaryHome) true else item.isFavorite,
                        updatedAt = System.currentTimeMillis()
                    )
                } else if (item.isPrimaryHome) {
                    item.copy(isPrimaryHome = false)
                } else {
                    null
                }
            }
            if (updated.isNotEmpty()) {
                circuitDao.updateAll(updated)
            }
        }
    }

    suspend fun toggleCircuitActive(code: String) {
        val existing = circuitDao.getByCode(code.trim().uppercase()) ?: return
        circuitDao.upsert(
            existing.copy(
                isActive = !existing.isActive,
                updatedAt = System.currentTimeMillis(),
                dataOrigin = RecordOrigin.LOCAL.name
            )
        )
    }

    suspend fun moveCircuitOrder(code: String, moveUp: Boolean) {
        val all = circuitDao.getAllOnce().sortedBy { it.displayOrder }
        val index = all.indexOfFirst { it.code.equals(code, ignoreCase = true) }
        if (index < 0) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in all.indices) return

        val reordered = all.toMutableList()
        val moved = reordered.removeAt(index)
        reordered.add(targetIndex, moved)
        val normalized = reordered.mapIndexed { idx, entity -> entity.copy(displayOrder = idx) }
        circuitDao.updateAll(normalized)
    }

    suspend fun deleteCircuit(code: String) {
        val normalized = code.trim().uppercase()
        if (normalized.isEmpty()) return
        database.withTransaction {
            circuitDao.deleteByCode(normalized)
            fixedDao.deleteByCircuitCode(normalized)
            exceptionDao.deleteByCircuitCode(normalized)
            relationDao.deleteByCircuitCode(normalized)

            forecastDao.getAllOnce().forEach { forecast ->
                val tokens = forecast.circuitCodesCsv
                    .split(",")
                    .map { it.trim().uppercase() }
                    .filter { it.isNotEmpty() }
                if (normalized in tokens) {
                    val remaining = tokens.filterNot { it == normalized }
                    if (remaining.isEmpty()) {
                        forecastDao.deleteById(forecast.id)
                    } else {
                        forecastDao.upsert(
                            forecast.copy(circuitCodesCsv = remaining.joinToString(","))
                        )
                    }
                }
            }

            val updatedGroups = groupDao.getAllOnce().mapNotNull { grp ->
                val members = parseMemberCodes(grp.memberCodesCsv)
                if (normalized in members) {
                    grp.copy(
                        memberCodesCsv = members.filterNot { it == normalized }.joinToString(","),
                        dataOrigin = RecordOrigin.LOCAL.name
                    )
                } else {
                    null
                }
            }
            if (updatedGroups.isNotEmpty()) {
                groupDao.upsertAll(updatedGroups)
            }
        }
        prefsRepo.removeWidgetsForCircuit(normalized)
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun upsertCircuitWithGroups(circuit: Circuit, selectedGroupIds: Set<String>) {
        val now = System.currentTimeMillis()
        val normalizedCode = circuit.code.trim().uppercase()
        database.withTransaction {
            val allGroups = groupDao.getAllOnce()
            val validGroupIds = allGroups.map { it.id }.toSet()
            val allCycles = cycleDao.getAllOnce().map { it.toDomain() }

            // Enforce at most 1 group per cycle (and at most 1 unlinked group if any)
            val chosenByBucket = linkedMapOf<String, String>()
            selectedGroupIds.map { it.trim() }.filter { it in validGroupIds }.forEach { gid ->
                val parentCycle = allCycles.firstOrNull { gid in it.orderedGroupIds }
                val bucket = parentCycle?.id ?: "__UNLINKED__"
                chosenByBucket[bucket] = gid
            }
            val finalGroupIds = chosenByBucket.values.toSet()

            val preferredGroupId = finalGroupIds.firstOrNull { gid ->
                val cyc = allCycles.firstOrNull { gid in it.orderedGroupIds }
                cyc?.isActive == true
            } ?: finalGroupIds.firstOrNull()

            val existing = circuitDao.getByCode(normalizedCode)
            val normalizedCircuit = circuit.copy(
                code = normalizedCode,
                customName = circuit.customName.trim(),
                comment = circuit.comment.trim(),
                groupId = preferredGroupId,
                isFavorite = circuit.isFavorite || circuit.isPrimaryHome,
                createdAt = existing?.createdAt ?: circuit.createdAt.takeIf { it > 0L } ?: now,
                updatedAt = now
            )
            circuitDao.upsert(CircuitEntity.fromDomain(normalizedCircuit, RecordOrigin.LOCAL))

            val updatedGroups = allGroups.mapNotNull { grp ->
                val currentMembers = parseMemberCodes(grp.memberCodesCsv).toMutableSet()
                val shouldBeMember = grp.id in finalGroupIds
                val changed = if (shouldBeMember) currentMembers.add(normalizedCode) else currentMembers.remove(normalizedCode)
                if (changed) {
                    grp.copy(
                        memberCodesCsv = currentMembers.sorted().joinToString(","),
                        dataOrigin = RecordOrigin.LOCAL.name
                    )
                } else {
                    null
                }
            }
            if (updatedGroups.isNotEmpty()) {
                groupDao.upsertAll(updatedGroups)
            }
        }
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun upsertGroup(group: ScheduleGroup) {
        groupDao.upsert(ScheduleGroupEntity.fromDomain(group, RecordOrigin.LOCAL))
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun saveGroupWithCycle(
        group: ScheduleGroup,
        selectedCircuitCodes: Set<String>,
        targetCycleId: String?
    ) {
        val normalizedSelected = selectedCircuitCodes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
        val now = System.currentTimeMillis()
        val cleanTargetCycleId = targetCycleId?.trim()?.takeIf { it.isNotEmpty() }

        database.withTransaction {
            val existingGroups = groupDao.getAllOnce().associateBy { it.id }
            val existingCycles = cycleDao.getAllOnce().map { it.toDomain() }

            var resolvedGroup = group.copy(memberCodes = normalizedSelected.sorted())
            val cyclesToSave = mutableListOf<RotationCycleEntity>()
            val groupsToSave = mutableListOf<ScheduleGroupEntity>()

            existingCycles.forEach { cyc ->
                val currentlyContains = resolvedGroup.id in cyc.orderedGroupIds
                if (cyc.id == cleanTargetCycleId) {
                    val nextIds = if (currentlyContains) cyc.orderedGroupIds else cyc.orderedGroupIds + resolvedGroup.id
                    val updatedCycle = if (cyc.isCustomPhase && !currentlyContains) {
                        // Grupo nuevo en ciclo personalizado: entra tras el
                        // último desfase + paso, sin mover a los demás.
                        val nextOffset = (cyc.customPhaseOffsetsMinutes.maxOrNull() ?: -cyc.phaseStepMinutes) +
                            cyc.phaseStepMinutes
                        cyc.copy(
                            orderedGroupIds = nextIds,
                            customPhaseOffsetsMinutes = cyc.customPhaseOffsetsMinutes + nextOffset
                        ).normalized()
                    } else {
                        cyc.copy(orderedGroupIds = nextIds).normalized()
                    }
                    val effectiveOutage = updatedCycle.effectiveOutageMinutes
                    val idx = nextIds.indexOf(resolvedGroup.id).coerceAtLeast(0)
                    resolvedGroup = resolvedGroup.copy(
                        serviceDurationMinutes = updatedCycle.serviceDurationMinutes,
                        outageDurationMinutes = effectiveOutage,
                        referenceEpochMillis = updatedCycle.referenceEpochMillis,
                        phaseOffsetMinutes = updatedCycle.phaseOffsetForGroup(idx),
                        isActive = updatedCycle.isActive
                    )
                    if (!currentlyContains) {
                        cyclesToSave += RotationCycleEntity.fromDomain(updatedCycle, RecordOrigin.LOCAL)
                        // Also sync effectiveOutage on sibling groups in this cycle if needed
                        nextIds.forEachIndexed { siblingIdx, siblingId ->
                            if (siblingId != resolvedGroup.id) {
                                existingGroups[siblingId]?.let { sibling ->
                                    val nextPhase = updatedCycle.phaseOffsetForGroup(siblingIdx)
                                    if (
                                        sibling.outageDurationMinutes != effectiveOutage ||
                                        sibling.serviceDurationMinutes != updatedCycle.serviceDurationMinutes ||
                                        sibling.referenceEpochMillis != updatedCycle.referenceEpochMillis ||
                                        sibling.phaseOffsetMinutes != nextPhase ||
                                        sibling.isActive != updatedCycle.isActive
                                    ) {
                                        groupsToSave += sibling.copy(
                                            serviceDurationMinutes = updatedCycle.serviceDurationMinutes,
                                            outageDurationMinutes = effectiveOutage,
                                            referenceEpochMillis = updatedCycle.referenceEpochMillis,
                                            phaseOffsetMinutes = nextPhase,
                                            isActive = updatedCycle.isActive,
                                            dataOrigin = RecordOrigin.LOCAL.name
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (currentlyContains) {
                    val remainingPairs = cyc.orderedGroupIds.withIndex()
                        .filter { it.value != resolvedGroup.id }
                    cyclesToSave += RotationCycleEntity.fromDomain(
                        cyc.copy(
                            orderedGroupIds = remainingPairs.map { it.value },
                            customPhaseOffsetsMinutes = remainingPairs.map { cyc.phaseOffsetForGroup(it.index) }
                        ).normalized(),
                        RecordOrigin.LOCAL
                    )
                }
            }

            groupDao.upsert(ScheduleGroupEntity.fromDomain(resolvedGroup, RecordOrigin.LOCAL))
            if (groupsToSave.isNotEmpty()) {
                groupDao.upsertAll(groupsToSave)
            }
            if (cyclesToSave.isNotEmpty()) {
                cycleDao.upsertAll(cyclesToSave)
            }

            applyGroupMembersInTransaction(resolvedGroup.id, normalizedSelected, now)
        }
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun updateGroupMembers(groupId: String, selectedCircuitCodes: Set<String>) {
        val normalizedSelected = selectedCircuitCodes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
        val now = System.currentTimeMillis()
        database.withTransaction {
            applyGroupMembersInTransaction(groupId, normalizedSelected, now)
        }
        prefsRepo.markForecastUpdatedNow()
    }

    private suspend fun applyGroupMembersInTransaction(
        groupId: String,
        normalizedSelected: Set<String>,
        now: Long
    ) {
        val allGroups = groupDao.getAllOnce()
        val allCycles = cycleDao.getAllOnce().map { it.toDomain() }
        val allCircuits = circuitDao.getAllOnce()

        // Hydrate full membership map (persisted CSV + legacy circuit.groupId)
        val membersByGroup = linkedMapOf<String, LinkedHashSet<String>>()
        allGroups.forEach { grp ->
            membersByGroup[grp.id] = LinkedHashSet(parseMemberCodes(grp.memberCodesCsv))
        }
        allCircuits.forEach { c ->
            val gid = c.groupId?.trim()
            if (!gid.isNullOrEmpty() && gid in membersByGroup) {
                membersByGroup.getValue(gid).add(c.code.trim().uppercase())
            }
        }

        // Only remove selected circuits from conflicting groups inside the SAME cycle
        // (or other cycle-less groups if this group has no parent cycle).
        val parentCycle = allCycles.firstOrNull { groupId in it.orderedGroupIds }
        val assignedGroupIds = allCycles.flatMap { it.orderedGroupIds }.toSet()
        val conflictGroupIds = if (parentCycle != null) {
            parentCycle.orderedGroupIds.filter { it != groupId }.toSet()
        } else {
            allGroups.map { it.id }.filter { it != groupId && it !in assignedGroupIds }.toSet()
        }

        conflictGroupIds.forEach { conflictId ->
            membersByGroup[conflictId]?.removeAll(normalizedSelected)
        }
        if (groupId in membersByGroup) {
            membersByGroup[groupId] = LinkedHashSet(normalizedSelected.sorted())
        }

        val updatedGroups = allGroups.mapNotNull { grp ->
            val desiredCsv = membersByGroup[grp.id].orEmpty().joinToString(",")
            if (grp.memberCodesCsv != desiredCsv) {
                grp.copy(
                    memberCodesCsv = desiredCsv,
                    dataOrigin = RecordOrigin.LOCAL.name
                )
            } else {
                null
            }
        }
        if (updatedGroups.isNotEmpty()) {
            groupDao.upsertAll(updatedGroups)
        }

        val updatedCircuits = allCircuits.mapNotNull { entity ->
            val code = entity.code.trim().uppercase()
            when {
                code in normalizedSelected -> {
                    val keepCycleBoundGroup = parentCycle == null &&
                        entity.groupId != null &&
                        entity.groupId in assignedGroupIds &&
                        entity.scheduleType == ScheduleType.ROTATING.name
                    if (keepCycleBoundGroup || (entity.groupId == groupId && entity.scheduleType == ScheduleType.ROTATING.name)) {
                        null
                    } else {
                        entity.copy(
                            groupId = groupId,
                            scheduleType = ScheduleType.ROTATING.name,
                            updatedAt = now,
                            dataOrigin = RecordOrigin.LOCAL.name
                        )
                    }
                }
                entity.groupId == groupId -> {
                    val remainingGroupId = membersByGroup.entries
                        .firstOrNull { (gid, codes) -> gid != groupId && code in codes }
                        ?.key
                    if (remainingGroupId != null) {
                        entity.copy(
                            groupId = remainingGroupId,
                            scheduleType = ScheduleType.ROTATING.name,
                            updatedAt = now,
                            dataOrigin = RecordOrigin.LOCAL.name
                        )
                    } else {
                        val nextType = if (entity.scheduleType == ScheduleType.ROTATING.name) {
                            ScheduleType.CUSTOM.name
                        } else {
                            entity.scheduleType
                        }
                        entity.copy(
                            groupId = null,
                            scheduleType = nextType,
                            updatedAt = now,
                            dataOrigin = RecordOrigin.LOCAL.name
                        )
                    }
                }
                else -> null
            }
        }
        if (updatedCircuits.isNotEmpty()) {
            circuitDao.updateAll(updatedCircuits)
        }
    }

    suspend fun deleteGroup(groupId: String) {
        val targetGroupId = groupId.trim()
        if (targetGroupId.isEmpty()) return
        val now = System.currentTimeMillis()
        database.withTransaction {
            deleteGroupInTransaction(targetGroupId, now)
        }
        prefsRepo.markForecastUpdatedNow()
    }

    private suspend fun deleteGroupInTransaction(targetGroupId: String, now: Long) {
        val remainingGroups = groupDao.getAllOnce().filter { it.id != targetGroupId }
        val remainingCycleGroupIds = cycleDao.getAllOnce()
            .flatMap { cyc ->
                cyc.orderedGroupIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }
            .toSet()
        val affectedCircuits = circuitDao.getByGroupId(targetGroupId).map { entity ->
            val code = entity.code.trim().uppercase()
            val candidates = remainingGroups.filter { grp ->
                code in parseMemberCodes(grp.memberCodesCsv)
            }
            val fallbackGroup = candidates.firstOrNull { it.id in remainingCycleGroupIds }
                ?: candidates.firstOrNull()
            if (fallbackGroup != null) {
                entity.copy(
                    groupId = fallbackGroup.id,
                    scheduleType = ScheduleType.ROTATING.name,
                    updatedAt = now
                )
            } else {
                val nextType = if (entity.scheduleType == ScheduleType.ROTATING.name) {
                    ScheduleType.CUSTOM.name
                } else {
                    entity.scheduleType
                }
                entity.copy(
                    groupId = null,
                    scheduleType = nextType,
                    updatedAt = now
                )
            }
        }
        if (affectedCircuits.isNotEmpty()) {
            circuitDao.updateAll(affectedCircuits)
        }

        val updatedCycles = cycleDao.getAllOnce().mapNotNull { cycle ->
            val rawIds = cycle.orderedGroupIdsCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (targetGroupId in rawIds) {
                val domain = cycle.toDomain()
                val remainingPairs = domain.orderedGroupIds.withIndex()
                    .filter { it.value != targetGroupId }
                RotationCycleEntity.fromDomain(
                    domain.copy(
                        orderedGroupIds = remainingPairs.map { it.value },
                        customPhaseOffsetsMinutes = remainingPairs.map { domain.phaseOffsetForGroup(it.index) }
                    ).normalized(),
                    RecordOrigin.fromStored(cycle.dataOrigin)
                )
            } else {
                null
            }
        }
        if (updatedCycles.isNotEmpty()) {
            cycleDao.upsertAll(updatedCycles)
        }

        groupDao.deleteById(targetGroupId)
    }

    suspend fun toggleCycleActive(cycleId: String) {
        database.withTransaction {
            val existing = cycleDao.getAllOnce().firstOrNull { it.id == cycleId } ?: return@withTransaction
            val nextActive = !existing.isActive
            cycleDao.upsert(
                existing.copy(
                    isActive = nextActive,
                    dataOrigin = RecordOrigin.LOCAL.name
                )
            )
            val groupIds = existing.orderedGroupIdsCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            if (groupIds.isNotEmpty()) {
                val updatedGroups = groupDao.getAllOnce()
                    .filter { it.id in groupIds && it.isActive != nextActive }
                    .map {
                        it.copy(
                            isActive = nextActive,
                            dataOrigin = RecordOrigin.LOCAL.name
                        )
                    }
                if (updatedGroups.isNotEmpty()) {
                    groupDao.upsertAll(updatedGroups)
                }
            }
        }
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun upsertCycle(cycle: RotationCycle) {
        val normalizedCycle = cycle.normalized()
        val cleanedIds = normalizedCycle.orderedGroupIds
        val effectiveOutage = normalizedCycle.effectiveOutageMinutes

        database.withTransaction {
            cycleDao.upsert(RotationCycleEntity.fromDomain(normalizedCycle, RecordOrigin.LOCAL))
            if (cleanedIds.isNotEmpty()) {
                val existingGroups = groupDao.getAllOnce().associateBy { it.id }
                val syncedGroups = cleanedIds.mapIndexedNotNull { index, gid ->
                    existingGroups[gid]?.let { existing ->
                        val nextPhase = normalizedCycle.phaseOffsetForGroup(index)
                        if (
                            existing.serviceDurationMinutes == normalizedCycle.serviceDurationMinutes &&
                            existing.outageDurationMinutes == effectiveOutage &&
                            existing.referenceEpochMillis == normalizedCycle.referenceEpochMillis &&
                            existing.phaseOffsetMinutes == nextPhase &&
                            existing.isActive == normalizedCycle.isActive
                        ) {
                            null
                        } else {
                            existing.copy(
                                serviceDurationMinutes = normalizedCycle.serviceDurationMinutes,
                                outageDurationMinutes = effectiveOutage,
                                referenceEpochMillis = normalizedCycle.referenceEpochMillis,
                                phaseOffsetMinutes = nextPhase,
                                isActive = normalizedCycle.isActive,
                                dataOrigin = RecordOrigin.LOCAL.name
                            )
                        }
                    }
                }
                if (syncedGroups.isNotEmpty()) {
                    groupDao.upsertAll(syncedGroups)
                }
            }
        }
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun saveCycleWithClonedGroups(
        cycle: RotationCycle,
        clonedGroups: List<ScheduleGroup>
    ) {
        val normalizedCycle = cycle.normalized()
        val cleanedIds = normalizedCycle.orderedGroupIds
        val effectiveOutage = normalizedCycle.effectiveOutageMinutes
        val clonedById = clonedGroups.associateBy { it.id }

        database.withTransaction {
            if (clonedById.isNotEmpty()) {
                val clonedEntities = cleanedIds.mapIndexedNotNull { index, gid ->
                    clonedById[gid]?.let { grp ->
                        val nextPhase = normalizedCycle.phaseOffsetForGroup(index)
                        ScheduleGroupEntity.fromDomain(
                            grp.copy(
                                serviceDurationMinutes = normalizedCycle.serviceDurationMinutes,
                                outageDurationMinutes = effectiveOutage,
                                referenceEpochMillis = normalizedCycle.referenceEpochMillis,
                                phaseOffsetMinutes = nextPhase,
                                isActive = normalizedCycle.isActive
                            ),
                            RecordOrigin.LOCAL
                        )
                    }
                }
                if (clonedEntities.isNotEmpty()) {
                    groupDao.upsertAll(clonedEntities)
                }
            }

            cycleDao.upsert(RotationCycleEntity.fromDomain(normalizedCycle, RecordOrigin.LOCAL))

            if (cleanedIds.isNotEmpty()) {
                val existingGroups = groupDao.getAllOnce().associateBy { it.id }
                val syncedGroups = cleanedIds.mapIndexedNotNull { index, gid ->
                    existingGroups[gid]?.let { existing ->
                        val nextPhase = normalizedCycle.phaseOffsetForGroup(index)
                        if (
                            existing.serviceDurationMinutes == normalizedCycle.serviceDurationMinutes &&
                            existing.outageDurationMinutes == effectiveOutage &&
                            existing.referenceEpochMillis == normalizedCycle.referenceEpochMillis &&
                            existing.phaseOffsetMinutes == nextPhase &&
                            existing.isActive == normalizedCycle.isActive
                        ) {
                            null
                        } else {
                            existing.copy(
                                serviceDurationMinutes = normalizedCycle.serviceDurationMinutes,
                                outageDurationMinutes = effectiveOutage,
                                referenceEpochMillis = normalizedCycle.referenceEpochMillis,
                                phaseOffsetMinutes = nextPhase,
                                isActive = normalizedCycle.isActive,
                                dataOrigin = RecordOrigin.LOCAL.name
                            )
                        }
                    }
                }
                if (syncedGroups.isNotEmpty()) {
                    groupDao.upsertAll(syncedGroups)
                }
            }
        }
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun deleteCycle(cycleId: String, deleteExclusiveGroups: Boolean = false) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val allCycles = cycleDao.getAllOnce()
            val targetCycle = allCycles.firstOrNull { it.id == cycleId }
            val candidateGroupIds = targetCycle?.orderedGroupIdsCsv
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                .orEmpty()
            val otherCyclesGroupIds = allCycles
                .filter { it.id != cycleId }
                .flatMap { cyc ->
                    cyc.orderedGroupIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                }
                .toSet()
            val exclusiveGroupIds = candidateGroupIds.filter { it !in otherCyclesGroupIds }

            if (deleteExclusiveGroups && targetCycle != null && exclusiveGroupIds.isNotEmpty()) {
                val snapshotBeforeDelete = ScheduleSnapshot(
                    circuits = circuitDao.getAllOnce().map { it.toDomain() },
                    groups = groupDao.getAllOnce().map { it.toDomain() },
                    fixedRules = fixedDao.getAllOnce().map { it.toDomain() },
                    explicitForecasts = forecastDao.getAllOnce().map { it.toDomain() },
                    manualExceptions = exceptionDao.getAllOnce().map { it.toDomain() },
                    relations = relationDao.getAllOnce().map { it.toDomain() },
                    cycles = allCycles.map { it.toDomain() }
                )
                val backupPayload = ConfigCodec.snapshotToPayload(
                    snapshot = snapshotBeforeDelete,
                    configVersion = AppVersionConfig.APP_VERSION_CODE,
                    configVersionName = AppVersionConfig.APP_VERSION_NAME,
                    includePersonalData = true,
                    sourceName = "Respaldo previo a eliminar ciclo"
                )
                backupDao.insert(
                    ConfigBackupEntity(
                        createdAtMillis = now,
                        reason = "Antes de eliminar ciclo \"${targetCycle.name}\" y ${exclusiveGroupIds.size} grupo(s) exclusivo(s)",
                        payloadJson = ConfigCodec.encodeToJson(backupPayload, pretty = false)
                    )
                )
                backupDao.pruneOldBackups()
            }

            cycleDao.deleteById(cycleId)

            if (deleteExclusiveGroups && exclusiveGroupIds.isNotEmpty()) {
                exclusiveGroupIds.forEach { gid ->
                    deleteGroupInTransaction(gid, now)
                }
            }
        }
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun upsertFixedRule(rule: FixedScheduleRule) {
        fixedDao.upsert(FixedScheduleRuleEntity.fromDomain(rule, RecordOrigin.LOCAL))
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun deleteFixedRule(ruleId: String) {
        fixedDao.deleteById(ruleId)
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun upsertExplicitForecast(forecast: ExplicitForecast) {
        forecastDao.upsert(ExplicitForecastEntity.fromDomain(forecast, RecordOrigin.LOCAL))
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun upsertManualException(exception: ManualException) {
        exceptionDao.upsert(ManualExceptionEntity.fromDomain(exception, RecordOrigin.LOCAL))
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun deleteManualException(exceptionId: String) {
        exceptionDao.deleteById(exceptionId)
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun upsertRelation(relation: CircuitRelation) {
        val normalized = relation.copy(
            sourceCircuitCode = relation.sourceCircuitCode.trim().uppercase(),
            targetCircuitCode = relation.targetCircuitCode.trim().uppercase(),
            syncRuleEnabled = relation.syncRuleEnabled && relation.relationType != RelationType.INFORMATIVA
        )
        database.withTransaction {
            if (normalized.syncRuleEnabled) {
                val conflicting = relationDao.getAllOnce().filter { existing ->
                    existing.id != normalized.id &&
                        existing.sourceCircuitCode.equals(normalized.sourceCircuitCode, ignoreCase = true) &&
                        existing.syncRuleEnabled &&
                        existing.relationType != RelationType.INFORMATIVA.name
                }
                if (conflicting.isNotEmpty()) {
                    relationDao.upsertAll(
                        conflicting.map {
                            it.copy(
                                syncRuleEnabled = false,
                                dataOrigin = RecordOrigin.LOCAL.name
                            )
                        }
                    )
                }
            }
            relationDao.upsert(CircuitRelationEntity.fromDomain(normalized, RecordOrigin.LOCAL))
        }
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun deleteRelation(relationId: String) {
        relationDao.deleteById(relationId)
        prefsRepo.markForecastUpdatedNow()
    }

    suspend fun saveBackup(reason: String, payloadJson: String) {
        backupDao.insert(
            ConfigBackupEntity(
                createdAtMillis = System.currentTimeMillis(),
                reason = reason,
                payloadJson = payloadJson
            )
        )
        backupDao.pruneOldBackups()
    }

    suspend fun getLatestBackup(): ConfigBackupEntity? = backupDao.getLatest()

    suspend fun applyImportedSnapshot(
        incoming: ScheduleSnapshot,
        mode: ImportMergeMode,
        includePersonalFromIncoming: Boolean,
        replaceNamesAndDescriptions: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        val removedWidgetCodes = mutableListOf<String>()
        var anyDataMutated = false

        database.withTransaction {
            val existingCircuits = circuitDao.getAllOnce()
            val existingCircuitsByCode = existingCircuits.associateBy { it.code.trim().uppercase() }

            when (mode) {
                ImportMergeMode.MERGE_KEEP_PERSONAL -> {
                    anyDataMutated = reconcileGroups(incoming.groups) || anyDataMutated
                    anyDataMutated = reconcileCycles(incoming.cycles) || anyDataMutated
                    val circuitOutcome = reconcileCircuits(
                        incomingCircuits = incoming.circuits,
                        existingByCode = existingCircuitsByCode,
                        includePersonalFromIncoming = includePersonalFromIncoming,
                        replaceNamesAndDescriptions = replaceNamesAndDescriptions,
                        nowMillis = now
                    )
                    anyDataMutated = circuitOutcome.changed || anyDataMutated
                    removedWidgetCodes.addAll(circuitOutcome.deletedCodes)

                    anyDataMutated = reconcileFixedRules(incoming.fixedRules) || anyDataMutated
                    anyDataMutated = reconcileExplicitForecasts(incoming.explicitForecasts) || anyDataMutated
                    anyDataMutated = reconcileManualExceptions(incoming.manualExceptions) || anyDataMutated
                    anyDataMutated = reconcileRelations(incoming.relations) || anyDataMutated
                    anyDataMutated = enforceRelationalIntegrity(nowMillis = now) || anyDataMutated
                }

                ImportMergeMode.REPLACE_SCHEDULE_KEEP_PERSONAL,
                ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL -> {
                    val keepPersonal = mode == ImportMergeMode.REPLACE_SCHEDULE_KEEP_PERSONAL && !includePersonalFromIncoming
                    val keepCustomNamesAndComments = keepPersonal && !replaceNamesAndDescriptions
                    val replacedOrigin = if (mode == ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL) {
                        RecordOrigin.LOCAL
                    } else {
                        RecordOrigin.REMOTE
                    }
                    groupDao.deleteAll()
                    cycleDao.deleteAll()
                    fixedDao.deleteAll()
                    forecastDao.deleteAll()
                    exceptionDao.deleteAll()
                    relationDao.deleteAll()
                    circuitDao.deleteAll()

                    val dedupGroups = incoming.groups.associateBy { it.id }.values.map {
                        ScheduleGroupEntity.fromDomain(it, replacedOrigin)
                    }
                    val dedupCycles = incoming.cycles.associateBy { it.id }.values.map {
                        RotationCycleEntity.fromDomain(it, replacedOrigin)
                    }
                    val dedupCircuits = incoming.circuits.associateBy { it.code.trim().uppercase() }
                    var primaryAssigned = false
                    val replacedCircuits = dedupCircuits.values.mapIndexed { idx, inc ->
                        val code = inc.code.trim().uppercase()
                        val local = existingCircuitsByCode[code]
                        val desiredPrimary = if (keepPersonal) (local?.isPrimaryHome ?: false) else inc.isPrimaryHome
                        val resolvedPrimary = desiredPrimary && !primaryAssigned
                        if (resolvedPrimary) primaryAssigned = true
                        val resolvedFav = if (keepPersonal) (local?.isFavorite ?: false) else inc.isFavorite
                        CircuitEntity(
                            code = code,
                            customName = if (keepCustomNamesAndComments && local != null && local.customName.isNotBlank()) {
                                local.customName
                            } else {
                                inc.customName
                            },
                            comment = if (keepCustomNamesAndComments && local != null && local.comment.isNotBlank()) {
                                local.comment
                            } else {
                                inc.comment
                            },
                            groupId = inc.groupId,
                            scheduleType = inc.scheduleType.name,
                            isActive = inc.isActive,
                            isFavorite = resolvedFav || resolvedPrimary,
                            isPrimaryHome = resolvedPrimary,
                            displayOrder = local?.displayOrder ?: idx,
                            createdAt = local?.createdAt ?: inc.createdAt.takeIf { it > 0L } ?: now,
                            updatedAt = now,
                            dataOrigin = replacedOrigin.name
                        )
                    }

                    groupDao.upsertAll(dedupGroups)
                    cycleDao.upsertAll(dedupCycles)
                    circuitDao.upsertAll(replacedCircuits)
                    fixedDao.upsertAll(incoming.fixedRules.associateBy { it.id }.values.map {
                        FixedScheduleRuleEntity.fromDomain(it, replacedOrigin)
                    })
                    forecastDao.upsertAll(incoming.explicitForecasts.associateBy { it.id }.values.map {
                        ExplicitForecastEntity.fromDomain(it, replacedOrigin)
                    })
                    exceptionDao.upsertAll(incoming.manualExceptions.associateBy { it.id }.values.map {
                        ManualExceptionEntity.fromDomain(it, replacedOrigin)
                    })
                    relationDao.upsertAll(incoming.relations.associateBy { it.id }.values.map {
                        CircuitRelationEntity.fromDomain(it, replacedOrigin)
                    })

                    enforceRelationalIntegrity(nowMillis = now)
                    val remainingCodes = circuitDao.getAllOnce().map { it.code.trim().uppercase() }.toSet()
                    existingCircuitsByCode.keys.filterNot { it in remainingCodes }.forEach {
                        removedWidgetCodes.add(it)
                    }
                    anyDataMutated = true
                }
            }
        }

        removedWidgetCodes.distinct().forEach { code ->
            prefsRepo.removeWidgetsForCircuit(code)
        }
        if (anyDataMutated) {
            prefsRepo.markForecastUpdatedNow()
        }
    }

    private suspend fun reconcileGroups(incoming: List<ScheduleGroup>): Boolean {
        val existingList = groupDao.getAllOnce()
        val existingById = existingList.associateBy { it.id }
        val incomingById = incoming.associateBy { it.id }
        var changed = false

        existingList.filter {
            RecordOrigin.fromStored(it.dataOrigin) == RecordOrigin.REMOTE && it.id !in incomingById
        }.forEach { obsolete ->
            groupDao.deleteById(obsolete.id)
            changed = true
        }

        val toUpsert = incomingById.values.mapNotNull { model ->
            val candidate = ScheduleGroupEntity.fromDomain(model, RecordOrigin.REMOTE)
            val existing = existingById[candidate.id]
            when {
                existing == null -> candidate
                RecordOrigin.fromStored(existing.dataOrigin) == RecordOrigin.LOCAL -> null
                existing != candidate -> candidate
                else -> null
            }
        }
        if (toUpsert.isNotEmpty()) {
            groupDao.upsertAll(toUpsert)
            changed = true
        }
        return changed
    }

    private suspend fun reconcileCycles(incoming: List<RotationCycle>): Boolean {
        val existingList = cycleDao.getAllOnce()
        val existingById = existingList.associateBy { it.id }
        val incomingById = incoming.associateBy { it.id }
        var changed = false

        existingList.filter {
            RecordOrigin.fromStored(it.dataOrigin) == RecordOrigin.REMOTE && it.id !in incomingById
        }.forEach { obsolete ->
            cycleDao.deleteById(obsolete.id)
            changed = true
        }

        val toUpsert = incomingById.values.mapNotNull { model ->
            val candidate = RotationCycleEntity.fromDomain(model, RecordOrigin.REMOTE)
            val existing = existingById[candidate.id]
            when {
                existing == null -> candidate
                RecordOrigin.fromStored(existing.dataOrigin) == RecordOrigin.LOCAL -> null
                existing != candidate -> candidate
                else -> null
            }
        }
        if (toUpsert.isNotEmpty()) {
            cycleDao.upsertAll(toUpsert)
            changed = true
        }
        return changed
    }

    private data class CircuitReconcileOutcome(
        val changed: Boolean,
        val deletedCodes: List<String>
    )

    private suspend fun reconcileCircuits(
        incomingCircuits: List<Circuit>,
        existingByCode: Map<String, CircuitEntity>,
        includePersonalFromIncoming: Boolean,
        replaceNamesAndDescriptions: Boolean,
        nowMillis: Long
    ): CircuitReconcileOutcome {
        val incomingByCode = incomingCircuits
            .map { it.copy(code = it.code.trim().uppercase()) }
            .filter { it.code.isNotEmpty() }
            .associateBy { it.code }

        var nextDisplayOrder = (existingByCode.values.maxOfOrNull { it.displayOrder } ?: -1) + 1
        var changed = false
        val deletedCodes = mutableListOf<String>()
        val toUpsert = mutableListOf<CircuitEntity>()

        // 1. Reconciliar circuitos remotos que ya no existen en la configuración remota
        existingByCode.values.forEach { existing ->
            val code = existing.code.trim().uppercase()
            if (code !in incomingByCode && RecordOrigin.fromStored(existing.dataOrigin) == RecordOrigin.REMOTE) {
                val hasPersonalData = existing.isFavorite ||
                    existing.isPrimaryHome ||
                    existing.customName.isNotBlank() ||
                    existing.comment.isNotBlank()
                if (hasPersonalData) {
                    toUpsert += existing.copy(
                        groupId = null,
                        scheduleType = ScheduleType.NONE.name,
                        dataOrigin = RecordOrigin.LOCAL.name,
                        updatedAt = nowMillis
                    )
                    changed = true
                } else {
                    circuitDao.deleteByCode(code)
                    fixedDao.deleteByCircuitCode(code)
                    exceptionDao.deleteByCircuitCode(code)
                    relationDao.deleteByCircuitCode(code)
                    deletedCodes += code
                    changed = true
                }
            }
        }

        // 2. Insertar o actualizar circuitos entrantes conservando datos personales y programación LOCAL
        incomingByCode.values.forEach { inc ->
            val code = inc.code
            val local = existingByCode[code]
            if (local == null) {
                val hasExistingPrimary = existingByCode.values.any { it.isPrimaryHome } ||
                    toUpsert.any { it.isPrimaryHome }
                val allowIncomingPrimary = includePersonalFromIncoming && inc.isPrimaryHome && !hasExistingPrimary
                val candidate = CircuitEntity.fromDomain(
                    model = inc.copy(
                        code = code,
                        isFavorite = if (includePersonalFromIncoming) (inc.isFavorite || allowIncomingPrimary) else false,
                        isPrimaryHome = allowIncomingPrimary,
                        displayOrder = nextDisplayOrder++,
                        createdAt = inc.createdAt.takeIf { it > 0L } ?: nowMillis,
                        updatedAt = nowMillis
                    ),
                    origin = RecordOrigin.REMOTE
                )
                toUpsert += candidate
                changed = true
            } else {
                val localOrigin = RecordOrigin.fromStored(local.dataOrigin)
                val resolvedCustomName = when {
                    replaceNamesAndDescriptions -> inc.customName
                    includePersonalFromIncoming && inc.customName.isNotBlank() -> inc.customName
                    else -> local.customName.ifBlank { inc.customName }
                }
                val resolvedComment = when {
                    replaceNamesAndDescriptions -> inc.comment
                    includePersonalFromIncoming && inc.comment.isNotBlank() -> inc.comment
                    else -> local.comment.ifBlank { inc.comment }
                }
                val resolvedFavorite = if (includePersonalFromIncoming) inc.isFavorite else local.isFavorite
                val resolvedPrimaryHome = if (includePersonalFromIncoming) inc.isPrimaryHome else local.isPrimaryHome

                val candidate = if (localOrigin == RecordOrigin.LOCAL) {
                    // Programación modificada/creada localmente: conservar reglas y estado local
                    local.copy(
                        customName = resolvedCustomName,
                        comment = resolvedComment,
                        isFavorite = resolvedFavorite,
                        isPrimaryHome = resolvedPrimaryHome
                    )
                } else {
                    local.copy(
                        customName = resolvedCustomName,
                        comment = resolvedComment,
                        groupId = inc.groupId,
                        scheduleType = inc.scheduleType.name,
                        isActive = inc.isActive,
                        isFavorite = resolvedFavorite,
                        isPrimaryHome = resolvedPrimaryHome,
                        dataOrigin = RecordOrigin.REMOTE.name
                    )
                }

                if (candidate.copy(updatedAt = local.updatedAt) != local) {
                    toUpsert += candidate.copy(updatedAt = nowMillis)
                    changed = true
                }
            }
        }

        if (toUpsert.isNotEmpty()) {
            circuitDao.upsertAll(toUpsert)
        }
        return CircuitReconcileOutcome(changed = changed, deletedCodes = deletedCodes)
    }

    private suspend fun reconcileFixedRules(incoming: List<FixedScheduleRule>): Boolean {
        val existingList = fixedDao.getAllOnce()
        val existingById = existingList.associateBy { it.id }
        val incomingById = incoming.associateBy { it.id }
        var changed = false

        existingList.filter {
            RecordOrigin.fromStored(it.dataOrigin) == RecordOrigin.REMOTE && it.id !in incomingById
        }.forEach { obsolete ->
            fixedDao.deleteById(obsolete.id)
            changed = true
        }

        val toUpsert = incomingById.values.mapNotNull { model ->
            val candidate = FixedScheduleRuleEntity.fromDomain(model, RecordOrigin.REMOTE)
            val existing = existingById[candidate.id]
            when {
                existing == null -> candidate
                RecordOrigin.fromStored(existing.dataOrigin) == RecordOrigin.LOCAL -> null
                existing != candidate -> candidate
                else -> null
            }
        }
        if (toUpsert.isNotEmpty()) {
            fixedDao.upsertAll(toUpsert)
            changed = true
        }
        return changed
    }

    private suspend fun reconcileExplicitForecasts(incoming: List<ExplicitForecast>): Boolean {
        val existingList = forecastDao.getAllOnce()
        val existingById = existingList.associateBy { it.id }
        val incomingById = incoming.associateBy { it.id }
        var changed = false

        existingList.filter {
            RecordOrigin.fromStored(it.dataOrigin) == RecordOrigin.REMOTE && it.id !in incomingById
        }.forEach { obsolete ->
            forecastDao.deleteById(obsolete.id)
            changed = true
        }

        val toUpsert = incomingById.values.mapNotNull { model ->
            val candidate = ExplicitForecastEntity.fromDomain(model, RecordOrigin.REMOTE)
            val existing = existingById[candidate.id]
            when {
                existing == null -> candidate
                RecordOrigin.fromStored(existing.dataOrigin) == RecordOrigin.LOCAL -> null
                existing != candidate -> candidate
                else -> null
            }
        }
        if (toUpsert.isNotEmpty()) {
            forecastDao.upsertAll(toUpsert)
            changed = true
        }
        return changed
    }

    private suspend fun reconcileManualExceptions(incoming: List<ManualException>): Boolean {
        val existingList = exceptionDao.getAllOnce()
        val existingById = existingList.associateBy { it.id }
        val incomingById = incoming.associateBy { it.id }
        var changed = false

        existingList.filter {
            RecordOrigin.fromStored(it.dataOrigin) == RecordOrigin.REMOTE && it.id !in incomingById
        }.forEach { obsolete ->
            exceptionDao.deleteById(obsolete.id)
            changed = true
        }

        val toUpsert = incomingById.values.mapNotNull { model ->
            val candidate = ManualExceptionEntity.fromDomain(model, RecordOrigin.REMOTE)
            val existing = existingById[candidate.id]
            when {
                existing == null -> candidate
                RecordOrigin.fromStored(existing.dataOrigin) == RecordOrigin.LOCAL -> null
                existing != candidate -> candidate
                else -> null
            }
        }
        if (toUpsert.isNotEmpty()) {
            exceptionDao.upsertAll(toUpsert)
            changed = true
        }
        return changed
    }

    private suspend fun reconcileRelations(incoming: List<CircuitRelation>): Boolean {
        val existingList = relationDao.getAllOnce()
        val existingById = existingList.associateBy { it.id }
        val incomingById = incoming.associateBy { it.id }
        var changed = false

        existingList.filter {
            RecordOrigin.fromStored(it.dataOrigin) == RecordOrigin.REMOTE && it.id !in incomingById
        }.forEach { obsolete ->
            relationDao.deleteById(obsolete.id)
            changed = true
        }

        val toUpsert = incomingById.values.mapNotNull { model ->
            val candidate = CircuitRelationEntity.fromDomain(model, RecordOrigin.REMOTE)
            val existing = existingById[candidate.id]
            when {
                existing == null -> candidate
                RecordOrigin.fromStored(existing.dataOrigin) == RecordOrigin.LOCAL -> null
                existing != candidate -> candidate
                else -> null
            }
        }
        if (toUpsert.isNotEmpty()) {
            relationDao.upsertAll(toUpsert)
            changed = true
        }
        return changed
    }

    private suspend fun enforceRelationalIntegrity(nowMillis: Long): Boolean {
        var changed = false
        val currentGroups = groupDao.getAllOnce()
        val validGroupIds = currentGroups.map { it.id.trim() }.filter { it.isNotEmpty() }.toSet()
        val currentCircuits = circuitDao.getAllOnce()
        val validCircuitCodes = currentCircuits.map { it.code.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()

        // 1. Limpiar códigos inexistentes en memberCodesCsv de schedule_groups
        val cleanedGroups = currentGroups.mapNotNull { grp ->
            val rawMembers = parseMemberCodes(grp.memberCodesCsv)
            val keptMembers = rawMembers.filter { it in validCircuitCodes }
            val updatedCsv = keptMembers.joinToString(",")
            if (keptMembers.size != rawMembers.size || updatedCsv != grp.memberCodesCsv) {
                grp.copy(memberCodesCsv = updatedCsv)
            } else {
                null
            }
        }
        if (cleanedGroups.isNotEmpty()) {
            groupDao.upsertAll(cleanedGroups)
            changed = true
        }
        val latestGroups = if (cleanedGroups.isNotEmpty()) groupDao.getAllOnce() else currentGroups

        // 2. Reparar circuitos cuyo groupId desapareció (usando memberCodesCsv como respaldo)
        val repairedCircuits = currentCircuits.mapNotNull { entity ->
            val code = entity.code.trim().uppercase()
            val gid = entity.groupId?.trim()
            val invalidGroup = gid != null && gid.isNotEmpty() && gid !in validGroupIds
            val emptyGroupRotating = entity.scheduleType == ScheduleType.ROTATING.name && (gid == null || gid.isEmpty())
            if (invalidGroup || emptyGroupRotating) {
                val memberGroupId = latestGroups.firstOrNull { grp ->
                    code in parseMemberCodes(grp.memberCodesCsv)
                }?.id
                if (memberGroupId != null) {
                    entity.copy(
                        groupId = memberGroupId,
                        updatedAt = nowMillis
                    )
                } else {
                    val nextType = if (entity.scheduleType == ScheduleType.ROTATING.name) {
                        ScheduleType.CUSTOM.name
                    } else {
                        entity.scheduleType
                    }
                    entity.copy(
                        groupId = null,
                        scheduleType = nextType,
                        updatedAt = nowMillis
                    )
                }
            } else {
                null
            }
        }
        if (repairedCircuits.isNotEmpty()) {
            circuitDao.updateAll(repairedCircuits)
            changed = true
        }

        // 3. Limpiar referencias a grupos eliminados en ciclos
        val repairedCycles = cycleDao.getAllOnce().mapNotNull { cycle ->
            val rawTokens = cycle.orderedGroupIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val keptTokens = rawTokens.filter { it in validGroupIds }
            val updatedCsv = keptTokens.joinToString(",")
            if (keptTokens.size != rawTokens.size || updatedCsv != cycle.orderedGroupIdsCsv) {
                val domain = cycle.toDomain()
                val keptPairs = domain.orderedGroupIds.withIndex()
                    .filter { it.value in validGroupIds }
                RotationCycleEntity.fromDomain(
                    domain.copy(
                        orderedGroupIds = keptPairs.map { it.value },
                        customPhaseOffsetsMinutes = keptPairs.map { domain.phaseOffsetForGroup(it.index) }
                    ).normalized(),
                    RecordOrigin.fromStored(cycle.dataOrigin)
                )
            } else {
                null
            }
        }
        if (repairedCycles.isNotEmpty()) {
            cycleDao.upsertAll(repairedCycles)
            changed = true
        }

        // 4. Limpiar reglas fijas, excepciones y relaciones huérfanas de circuitos inexistentes
        fixedDao.getAllOnce().filter {
            it.circuitCode.trim().uppercase() !in validCircuitCodes
        }.forEach {
            fixedDao.deleteById(it.id)
            changed = true
        }

        exceptionDao.getAllOnce().filter {
            it.circuitCode.trim().uppercase() !in validCircuitCodes
        }.forEach {
            exceptionDao.deleteById(it.id)
            changed = true
        }

        relationDao.getAllOnce().filter {
            it.sourceCircuitCode.trim().uppercase() !in validCircuitCodes ||
                it.targetCircuitCode.trim().uppercase() !in validCircuitCodes
        }.forEach {
            relationDao.deleteById(it.id)
            changed = true
        }

        // 5. Limpiar códigos inexistentes en explicit_forecasts
        forecastDao.getAllOnce().forEach { forecast ->
            val tokens = forecast.circuitCodesCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }
            val kept = tokens.filter { it in validCircuitCodes }
            if (kept.isEmpty()) {
                forecastDao.deleteById(forecast.id)
                changed = true
            } else {
                val updatedCsv = kept.joinToString(",")
                if (kept.size != tokens.size || updatedCsv != forecast.circuitCodesCsv) {
                    forecastDao.upsert(forecast.copy(circuitCodesCsv = updatedCsv))
                    changed = true
                }
            }
        }

        return changed
    }

    private fun parseMemberCodes(csv: String): List<String> =
        csv.split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .distinct()
}
