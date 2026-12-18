package com.example.ui.screens.circuits

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.CircuitRelation
import com.example.domain.model.FixedScheduleRule
import com.example.domain.model.ManualException
import com.example.domain.model.RelationType
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleType
import com.example.notifications.ScheduleNotificationManager
import com.example.widget.WidgetUpdateHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

enum class CircuitsPrimaryTab(val label: String) {
    CIRCUIT_EDITOR("Edición"),
    PROGRAMMING("Programación")
}

enum class ProgrammingSubTab(val label: String) {
    CYCLES("Ciclos"),
    GROUPS("Grupos"),
    FIXED("Fijos"),
    EXCEPTIONS("Excepciones"),
    RELATIONS("Relaciones")
}

enum class CircuitModalityFilter(
    val label: String,
    val testTag: String
) {
    ALL("Todos", "circuits_filter_all"),
    FAVORITES("Favoritos", "circuits_filter_favorites"),
    FIXED("Fijos", "circuits_filter_fixed"),
    ROTATING("Rotativos", "circuits_filter_rotating"),
    LINKED("Vinculados", "circuits_filter_linked"),
    EXCEPTIONS("Con excepciones", "circuits_filter_exceptions"),
    CUSTOM("Por fecha", "circuits_filter_custom"),
    NONE("Sin prog.", "circuits_filter_none"),
    INACTIVE("Inactivos", "circuits_filter_inactive")
}

enum class CircuitSortMode(
    val shortLabel: String,
    val menuLabel: String,
    val isDefault: Boolean = false
) {
    CODE("Código", "Código oficial (A–Z)", isDefault = true),
    MANUAL("Manual", "Orden manual"),
    NAME("Nombre", "Nombre (A–Z)"),
    MODALITY("Modalidad", "Modalidad");

    companion object {
        fun fromKey(rawKey: String?): CircuitSortMode =
            entries.firstOrNull { it.name.equals(rawKey?.trim(), ignoreCase = true) } ?: CODE
    }
}

data class CircuitsAdminUiState(
    val isLoading: Boolean = true,
    val primaryTab: CircuitsPrimaryTab = CircuitsPrimaryTab.CIRCUIT_EDITOR,
    val programmingSubTab: ProgrammingSubTab = ProgrammingSubTab.CYCLES,
    val searchQuery: String = "",
    val selectedGroupFilterId: String? = null,
    val selectedModalityFilter: CircuitModalityFilter = CircuitModalityFilter.ALL,
    val modalityFilterCounts: Map<CircuitModalityFilter, Int> = emptyMap(),
    val nonEmptyGroups: List<ScheduleGroup> = emptyList(),
    val fixedOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
    val showInactive: Boolean = true,
    val onlyCurrentProgramming: Boolean = false,
    val sortMode: CircuitSortMode = CircuitSortMode.CODE,
    val favoritesCount: Int = 0,
    val inactiveCount: Int = 0,
    val fixedCount: Int = 0,
    val groupMemberCounts: Map<String, Int> = emptyMap(),
    val groupMembersByGroupId: Map<String, Set<String>> = emptyMap(),
    val effectiveGroupByCircuitCode: Map<String, ScheduleGroup> = emptyMap(),
    val governingCycleIdNow: String? = null,
    val circuits: List<Circuit> = emptyList(),
    val allCircuits: List<Circuit> = emptyList(),
    val cycles: List<RotationCycle> = emptyList(),
    val displayedCycles: List<RotationCycle> = emptyList(),
    val hiddenCyclesCount: Int = 0,
    val groups: List<ScheduleGroup> = emptyList(),
    val displayedGroups: List<ScheduleGroup> = emptyList(),
    val hiddenGroupsCount: Int = 0,
    val fixedRules: List<FixedScheduleRule> = emptyList(),
    val manualExceptions: List<ManualException> = emptyList(),
    val relations: List<CircuitRelation> = emptyList(),
    val use24h: Boolean = false,
    val zoneId: ZoneId = ScheduleEngine.HAVANA_ZONE,
    val showProgrammingInfoByDefault: Boolean = false,
    val statusMessage: String? = null
)

class CircuitsViewModel(
    private val appContext: Context,
    private val repository: LuzIslaRepository,
    private val prefsRepo: UserPreferencesRepository
) : ViewModel() {

    private val primaryTab = MutableStateFlow(CircuitsPrimaryTab.CIRCUIT_EDITOR)
    private val programmingSubTab = MutableStateFlow(ProgrammingSubTab.CYCLES)
    private val searchQuery = MutableStateFlow("")
    private val selectedGroupFilterId = MutableStateFlow<String?>(null)
    private val selectedModalityFilter = MutableStateFlow(CircuitModalityFilter.ALL)
    private val pendingSortMode = MutableStateFlow<CircuitSortMode?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    private val selectionFilterFlow = combine(
        selectedGroupFilterId,
        selectedModalityFilter,
        pendingSortMode
    ) { grpId, modFilter, sortOverride ->
        SelectionFilterState(grpId, modFilter, sortOverride)
    }

    private val filterControlsFlow = combine(
        primaryTab,
        programmingSubTab,
        searchQuery,
        selectionFilterFlow
    ) { pTab, subTab, query, sel ->
        FilterControls(pTab, subTab, query, sel.groupId, sel.modalityFilter, sel.pendingSortMode)
    }

    val uiState: StateFlow<CircuitsAdminUiState> = combine(
        repository.snapshotFlow,
        prefsRepo.preferencesFlow,
        filterControlsFlow,
        statusMessage
    ) { snapshot, prefs, controls, msg ->
        val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
        val nowMillis = System.currentTimeMillis()
        val effectiveGroupByCode = snapshot.circuits.associate { circuit ->
            circuit.code.trim().uppercase() to ScheduleEngine.resolveEffectiveGroupAt(circuit, snapshot, nowMillis)
        }.mapNotNull { (code, grp) -> grp?.let { code to it } }.toMap()
        val membersByGroupId = snapshot.groups.associate { grp ->
            grp.id to snapshot.membersOfGroup(grp.id).toSet()
        }
        val activeCycles = snapshot.cycles.filter { it.isActive }
        val governingCycleIdNow = activeCycles
            .filter { it.referenceEpochMillis <= nowMillis }
            .maxWithOrNull(compareBy<RotationCycle> { it.referenceEpochMillis }.thenBy { it.id })
            ?.id

        val persistedMode = CircuitSortMode.fromKey(prefs.circuitSortModeKey)
        val activeSortMode = controls.pendingSortMode ?: persistedMode
        val comparator = when (activeSortMode) {
            CircuitSortMode.CODE ->
                compareBy<Circuit> { !it.isActive }
                    .thenComparator { a, b -> compareCodesNaturally(a.code, b.code) }
            CircuitSortMode.MANUAL ->
                compareBy<Circuit> { !it.isActive }.thenBy { it.displayOrder }.thenBy { it.code }
            CircuitSortMode.NAME ->
                compareBy<Circuit> { !it.isActive }
                    .thenBy { it.customName.ifBlank { it.code }.lowercase() }
                    .thenBy { it.code.lowercase() }
            CircuitSortMode.MODALITY ->
                compareBy<Circuit> { !it.isActive }
                    .thenBy { modalitySortRank(it.scheduleType) }
                    .thenBy {
                        val effectiveName = effectiveGroupByCode[it.code.trim().uppercase()]?.name?.lowercase()
                        effectiveName ?: "\uffff"
                    }
                    .thenBy { it.displayOrder }
                    .thenBy { it.code }
        }

        val normRelationCodes = snapshot.relations
            .flatMap { listOf(it.sourceCircuitCode.trim().uppercase(), it.targetCircuitCode.trim().uppercase()) }
            .toSet()
        val normExceptionCodes = snapshot.manualExceptions
            .map { it.circuitCode.trim().uppercase() }
            .toSet()
        val groupCountByCode = snapshot.circuits.associate { c ->
            val code = c.code.trim().uppercase()
            code to snapshot.groupsForCircuit(code).size
        }

        val allCircuitCodes = snapshot.circuits.map { it.code.trim().uppercase() }.toSet()
        val groupMemberCounts = snapshot.groups.associate { grp ->
            val groupMembers = membersByGroupId[grp.id].orEmpty()
            grp.id to groupMembers.count { it in allCircuitCodes }
        }
        val nonEmptyGroups = snapshot.groups.filter { (groupMemberCounts[it.id] ?: 0) > 0 }
        val effectiveGroupFilterId = controls.selectedGroupFilterId?.takeIf { selId ->
            nonEmptyGroups.any { it.id == selId }
        }
        if (controls.selectedGroupFilterId != null && effectiveGroupFilterId == null) {
            selectedGroupFilterId.value = null
        }

        val groupScopedCircuits = snapshot.circuits.filter { c ->
            effectiveGroupFilterId == null || snapshot.circuitBelongsToGroup(c.code, effectiveGroupFilterId)
        }

        fun matchesModality(c: Circuit, filter: CircuitModalityFilter): Boolean {
            val code = c.code.trim().uppercase()
            return when (filter) {
                CircuitModalityFilter.ALL -> true
                CircuitModalityFilter.FAVORITES -> c.isFavorite || c.isPrimaryHome
                CircuitModalityFilter.FIXED -> c.scheduleType == ScheduleType.FIXED
                CircuitModalityFilter.ROTATING -> c.scheduleType == ScheduleType.ROTATING
                CircuitModalityFilter.LINKED ->
                    code in normRelationCodes || (groupCountByCode[code] ?: 0) > 1
                CircuitModalityFilter.EXCEPTIONS -> code in normExceptionCodes
                CircuitModalityFilter.CUSTOM -> c.scheduleType == ScheduleType.CUSTOM
                CircuitModalityFilter.NONE -> c.scheduleType == ScheduleType.NONE
                CircuitModalityFilter.INACTIVE -> !c.isActive
            }
        }

        val modalityFilterCounts = CircuitModalityFilter.entries.associateWith { filter ->
            groupScopedCircuits.count { c -> matchesModality(c, filter) }
        }
        val effectiveModalityFilter = if (
            controls.selectedModalityFilter != CircuitModalityFilter.ALL &&
            (modalityFilterCounts[controls.selectedModalityFilter] ?: 0) == 0
        ) {
            selectedModalityFilter.value = CircuitModalityFilter.ALL
            CircuitModalityFilter.ALL
        } else {
            controls.selectedModalityFilter
        }

        val filteredCircuits = groupScopedCircuits
            .filter { c ->
                val matchesMod = matchesModality(c, effectiveModalityFilter)
                val matchesQuery = controls.searchQuery.isBlank() ||
                    c.code.contains(controls.searchQuery, ignoreCase = true) ||
                    c.customName.contains(controls.searchQuery, ignoreCase = true) ||
                    c.comment.contains(controls.searchQuery, ignoreCase = true)
                matchesMod && matchesQuery
            }
            .sortedWith(comparator)

        val favoritesCount = modalityFilterCounts[CircuitModalityFilter.FAVORITES] ?: 0
        val inactiveCount = modalityFilterCounts[CircuitModalityFilter.INACTIVE] ?: 0
        val fixedCount = modalityFilterCounts[CircuitModalityFilter.FIXED] ?: 0

        val sortedCycles = snapshot.cycles.sortedWith(
            compareBy<RotationCycle> { it.id != governingCycleIdNow }
                .thenBy { !it.isActive }
                .thenByDescending { it.referenceEpochMillis }
                .thenBy { it.name.lowercase() }
                .thenBy { it.id }
        )
        val onlyCurrent = prefs.onlyCurrentProgramming
        val governingCycle = governingCycleIdNow?.let { gid ->
            sortedCycles.firstOrNull { it.id == gid }
        }
        val displayedCycles = if (onlyCurrent) {
            sortedCycles.filter { it.id == governingCycleIdNow }
        } else {
            sortedCycles
        }
        val hiddenCyclesCount = (sortedCycles.size - displayedCycles.size).coerceAtLeast(0)

        val displayedGroups = if (!onlyCurrent) {
            snapshot.groups
        } else if (sortedCycles.isEmpty()) {
            snapshot.groups.filter { it.isActive }
        } else if (governingCycle == null) {
            emptyList()
        } else {
            val groupsById = snapshot.groups.associateBy { it.id }
            governingCycle.orderedGroupIds.distinct().mapNotNull { groupsById[it] }
        }
        val hiddenGroupsCount = (snapshot.groups.size - displayedGroups.size).coerceAtLeast(0)

        CircuitsAdminUiState(
            isLoading = false,
            primaryTab = controls.primaryTab,
            programmingSubTab = controls.programmingSubTab,
            searchQuery = controls.searchQuery,
            selectedGroupFilterId = effectiveGroupFilterId,
            selectedModalityFilter = effectiveModalityFilter,
            modalityFilterCounts = modalityFilterCounts,
            nonEmptyGroups = nonEmptyGroups,
            fixedOnly = effectiveModalityFilter == CircuitModalityFilter.FIXED,
            favoritesOnly = effectiveModalityFilter == CircuitModalityFilter.FAVORITES,
            showInactive = effectiveModalityFilter != CircuitModalityFilter.INACTIVE,
            onlyCurrentProgramming = onlyCurrent,
            sortMode = activeSortMode,
            favoritesCount = favoritesCount,
            inactiveCount = inactiveCount,
            fixedCount = fixedCount,
            groupMemberCounts = groupMemberCounts,
            groupMembersByGroupId = membersByGroupId,
            effectiveGroupByCircuitCode = effectiveGroupByCode,
            governingCycleIdNow = governingCycleIdNow,
            circuits = filteredCircuits,
            allCircuits = snapshot.circuits,
            cycles = sortedCycles,
            displayedCycles = displayedCycles,
            hiddenCyclesCount = hiddenCyclesCount,
            groups = snapshot.groups,
            displayedGroups = displayedGroups,
            hiddenGroupsCount = hiddenGroupsCount,
            fixedRules = snapshot.fixedRules,
            manualExceptions = snapshot.manualExceptions.sortedByDescending { it.dateEpochDay },
            relations = snapshot.relations,
            use24h = prefs.use24HourFormat,
            zoneId = zoneId,
            showProgrammingInfoByDefault = prefs.showProgrammingCategoryInfoByDefault,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CircuitsAdminUiState()
    )

    fun selectPrimaryTab(tab: CircuitsPrimaryTab) {
        primaryTab.value = tab
    }

    fun selectProgrammingSubTab(subTab: ProgrammingSubTab) {
        programmingSubTab.value = subTab
    }

    fun updateSearch(query: String) {
        searchQuery.value = query
    }

    fun selectModalityFilter(filter: CircuitModalityFilter) {
        selectedModalityFilter.value = when {
            filter == CircuitModalityFilter.ALL -> CircuitModalityFilter.ALL
            selectedModalityFilter.value == filter -> CircuitModalityFilter.ALL
            else -> filter
        }
    }

    fun filterByGroup(groupId: String?) {
        selectedGroupFilterId.value = if (groupId != null && selectedGroupFilterId.value == groupId) {
            null
        } else {
            groupId
        }
    }

    fun resetFilters() {
        searchQuery.value = ""
        selectedGroupFilterId.value = null
        selectedModalityFilter.value = CircuitModalityFilter.ALL
    }

    fun toggleFixedOnly() {
        selectModalityFilter(CircuitModalityFilter.FIXED)
    }

    fun setFavoritesOnly(enabled: Boolean) {
        selectedModalityFilter.value = if (enabled) {
            CircuitModalityFilter.FAVORITES
        } else if (selectedModalityFilter.value == CircuitModalityFilter.FAVORITES) {
            CircuitModalityFilter.ALL
        } else {
            selectedModalityFilter.value
        }
    }

    fun toggleShowInactive() {
        selectModalityFilter(CircuitModalityFilter.INACTIVE)
    }

    fun setOnlyCurrentProgramming(enabled: Boolean): Job = viewModelScope.launch {
        prefsRepo.setOnlyCurrentProgramming(enabled)
    }

    fun setSortMode(mode: CircuitSortMode): Job {
        pendingSortMode.value = mode
        return viewModelScope.launch {
            prefsRepo.setCircuitSortMode(mode.name)
            pendingSortMode.compareAndSet(mode, null)
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun saveCircuit(
        code: String,
        customName: String,
        comment: String,
        selectedGroupIds: Set<String>,
        scheduleType: ScheduleType,
        isActive: Boolean,
        isFavorite: Boolean,
        isPrimaryHome: Boolean,
        isNew: Boolean
    ) {
        val cleanCode = code.trim().uppercase()
        if (cleanCode.isEmpty()) {
            statusMessage.value = "El código del circuito es obligatorio."
            return
        }
        if (isNew && uiState.value.allCircuits.any { it.code.equals(cleanCode, ignoreCase = true) }) {
            statusMessage.value = "Ya existe un circuito con el código $cleanCode."
            return
        }
        val existing = uiState.value.allCircuits.firstOrNull { it.code.equals(cleanCode, ignoreCase = true) }
        val nextOrder = existing?.displayOrder ?: (uiState.value.allCircuits.maxOfOrNull { it.displayOrder }?.plus(1) ?: 0)
        viewModelScope.launch {
            repository.upsertCircuitWithGroups(
                circuit = Circuit(
                    code = cleanCode,
                    customName = customName.trim(),
                    comment = comment.trim(),
                    groupId = selectedGroupIds.firstOrNull(),
                    scheduleType = scheduleType,
                    isActive = isActive,
                    isFavorite = isFavorite || isPrimaryHome,
                    isPrimaryHome = isPrimaryHome,
                    displayOrder = nextOrder,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                ),
                selectedGroupIds = selectedGroupIds
            )
            refreshSystemHooks()
            statusMessage.value = "Circuito $cleanCode guardado."
        }
    }

    fun toggleActive(code: String) {
        viewModelScope.launch {
            repository.toggleCircuitActive(code)
            refreshSystemHooks()
        }
    }

    fun toggleFavorite(code: String) {
        viewModelScope.launch {
            repository.toggleFavorite(code)
            refreshSystemHooks()
        }
    }

    fun moveOrder(code: String, up: Boolean) {
        viewModelScope.launch {
            repository.moveCircuitOrder(code, up)
        }
    }

    fun deleteCircuit(code: String) {
        viewModelScope.launch {
            repository.deleteCircuit(code)
            refreshSystemHooks()
            statusMessage.value = "Circuito $code eliminado."
        }
    }

    fun saveCycle(
        id: String?,
        name: String,
        description: String,
        serviceHours: Int,
        serviceMinutes: Int,
        outageHours: Int,
        outageMinutes: Int,
        refDateStr: String,
        refTimeStr: String,
        orderedGroupIds: List<String>,
        isActive: Boolean
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            statusMessage.value = "El nombre del ciclo es obligatorio."
            return
        }
        val svcTotal = (serviceHours * 60 + serviceMinutes).coerceAtLeast(15)
        val outTotal = (outageHours * 60 + outageMinutes).coerceAtLeast(15)
        val zone = uiState.value.zoneId
        val refMillis = parseDateTimeMillis(refDateStr, refTimeStr, zone) ?: run {
            statusMessage.value = "Fecha u hora de referencia inválida (usa AAAA-MM-DD y HH:mm)."
            return
        }

        val cycle = RotationCycle(
            id = id ?: "cyc_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            description = description.trim(),
            serviceDurationMinutes = svcTotal,
            outageDurationMinutes = outTotal,
            referenceEpochMillis = refMillis,
            orderedGroupIds = orderedGroupIds,
            isActive = isActive
        )

        viewModelScope.launch {
            repository.upsertCycle(cycle)
            refreshSystemHooks()
            val extraNote = if (orderedGroupIds.size > cycle.maxGroupsSupported) {
                " (afectación ajustada a ${cycle.effectiveOutageMinutes / 60}h para rotar ${orderedGroupIds.size} grupos)"
            } else {
                ""
            }
            statusMessage.value = "Ciclo \"$cleanName\" guardado y aplicado a ${orderedGroupIds.size} grupo(s)$extraNote."
        }
    }

    fun saveDuplicatedCycle(
        name: String,
        description: String,
        serviceHours: Int,
        serviceMinutes: Int,
        outageHours: Int,
        outageMinutes: Int,
        refDateStr: String,
        refTimeStr: String,
        orderedGroupIds: List<String>,
        isActive: Boolean,
        clonedGroups: List<ScheduleGroup>
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            statusMessage.value = "El nombre del ciclo es obligatorio."
            return
        }
        val svcTotal = (serviceHours * 60 + serviceMinutes).coerceAtLeast(15)
        val outTotal = (outageHours * 60 + outageMinutes).coerceAtLeast(15)
        val zone = uiState.value.zoneId
        val refMillis = parseDateTimeMillis(refDateStr, refTimeStr, zone) ?: run {
            statusMessage.value = "Fecha u hora de referencia inválida (usa AAAA-MM-DD y HH:mm)."
            return
        }

        val cycle = RotationCycle(
            id = "cyc_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            description = description.trim(),
            serviceDurationMinutes = svcTotal,
            outageDurationMinutes = outTotal,
            referenceEpochMillis = refMillis,
            orderedGroupIds = orderedGroupIds,
            isActive = isActive
        )

        viewModelScope.launch {
            repository.saveCycleWithClonedGroups(cycle, clonedGroups)
            refreshSystemHooks()
            val extraNote = if (orderedGroupIds.size > cycle.maxGroupsSupported) {
                " (afectación ajustada a ${cycle.effectiveOutageMinutes / 60}h para rotar ${orderedGroupIds.size} grupos)"
            } else {
                ""
            }
            statusMessage.value = "Ciclo \"$cleanName\" duplicado con ${clonedGroups.size} grupo(s) clonado(s)$extraNote."
        }
    }

    fun toggleCycleActive(cycleId: String) {
        viewModelScope.launch {
            repository.toggleCycleActive(cycleId)
            refreshSystemHooks()
        }
    }

    fun deleteCycle(id: String, deleteExclusiveGroups: Boolean = false) {
        viewModelScope.launch {
            repository.deleteCycle(id, deleteExclusiveGroups = deleteExclusiveGroups)
            refreshSystemHooks()
            statusMessage.value = if (deleteExclusiveGroups) {
                "Ciclo y sus grupos exclusivos eliminados (respaldo local guardado)."
            } else {
                "Ciclo eliminado."
            }
        }
    }

    fun saveGroup(
        id: String?,
        name: String,
        description: String,
        selectedCircuitCodes: Set<String>,
        targetCycleId: String? = null,
        templateGroup: ScheduleGroup? = null
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            statusMessage.value = "El nombre del grupo es obligatorio."
            return
        }
        val existing = id?.let { gid -> uiState.value.groups.firstOrNull { it.id == gid } }
        val groupId = id ?: "grp_${UUID.randomUUID().toString().take(8)}"
        val defaultRef = LocalDate.now(uiState.value.zoneId)
            .atStartOfDay(uiState.value.zoneId)
            .toInstant()
            .toEpochMilli()

        val group = existing?.copy(
            name = cleanName,
            description = description.trim()
        ) ?: templateGroup?.copy(
            id = groupId,
            name = cleanName,
            description = description.trim()
        ) ?: ScheduleGroup(
            id = groupId,
            name = cleanName,
            description = description.trim(),
            serviceDurationMinutes = 240,
            outageDurationMinutes = 720,
            referenceEpochMillis = defaultRef,
            phaseOffsetMinutes = 0,
            isActive = true
        )

        viewModelScope.launch {
            repository.saveGroupWithCycle(group, selectedCircuitCodes, targetCycleId)
            refreshSystemHooks()
            statusMessage.value = "Grupo \"$cleanName\" guardado (${selectedCircuitCodes.size} circuito(s))."
        }
    }

    fun updateGroupMembers(groupId: String, selectedCodes: Set<String>) {
        viewModelScope.launch {
            repository.updateGroupMembers(groupId, selectedCodes)
            refreshSystemHooks()
            statusMessage.value = "Circuitos del grupo actualizados (${selectedCodes.size})."
        }
    }

    fun deleteGroup(id: String) {
        viewModelScope.launch {
            repository.deleteGroup(id)
            refreshSystemHooks()
            statusMessage.value = "Grupo eliminado."
        }
    }

    fun saveFixedRule(
        id: String?,
        circuitCode: String,
        daysMask: Int,
        startTimeStr: String,
        endTimeStr: String,
        validFromStr: String,
        validToStr: String,
        label: String
    ) {
        if (circuitCode.isBlank()) {
            statusMessage.value = "Selecciona un circuito para el horario fijo."
            return
        }
        val startMin = parseTimeMinutes(startTimeStr)
        val endMin = parseTimeMinutes(endTimeStr)
        if (startMin == null || endMin == null) {
            statusMessage.value = "Formato de hora inválido. Usa HH:mm (ej. 09:00)."
            return
        }
        if (daysMask == 0) {
            statusMessage.value = "Selecciona al menos un día de la semana."
            return
        }
        val validFrom = validFromStr.trim().takeIf { it.isNotEmpty() }?.let {
            runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() ?: run {
                statusMessage.value = "Fecha de inicio inválida (usa AAAA-MM-DD)."
                return
            }
        }
        val validTo = validToStr.trim().takeIf { it.isNotEmpty() }?.let {
            runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() ?: run {
                statusMessage.value = "Fecha de fin inválida (usa AAAA-MM-DD)."
                return
            }
        }
        viewModelScope.launch {
            repository.upsertFixedRule(
                FixedScheduleRule(
                    id = id ?: "fix_${UUID.randomUUID().toString().take(8)}",
                    circuitCode = circuitCode.trim().uppercase(),
                    daysOfWeekMask = daysMask,
                    startMinuteOfDay = startMin,
                    endMinuteOfDay = endMin,
                    validFromEpochDay = validFrom,
                    validToEpochDay = validTo,
                    label = label.trim()
                )
            )
            refreshSystemHooks()
            statusMessage.value = "Horario fijo guardado para $circuitCode."
        }
    }

    fun deleteFixedRule(id: String) {
        viewModelScope.launch {
            repository.deleteFixedRule(id)
            refreshSystemHooks()
        }
    }

    fun saveManualException(
        id: String?,
        circuitCode: String,
        dateStr: String,
        endDateStr: String,
        startTimeStr: String,
        endTimeStr: String,
        hasService: Boolean,
        reason: String
    ) {
        val date = runCatching { LocalDate.parse(dateStr.trim()) }.getOrNull() ?: run {
            statusMessage.value = "Fecha inicial inválida (usa AAAA-MM-DD)."
            return
        }
        val parsedEnd = endDateStr.trim().takeIf { it.isNotEmpty() }?.let { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull() ?: run {
                statusMessage.value = "Fecha final inválida (usa AAAA-MM-DD)."
                return
            }
        }
        if (parsedEnd != null && parsedEnd.isBefore(date)) {
            statusMessage.value = "La fecha Hasta no puede ser anterior a Desde."
            return
        }
        val startMin = parseTimeMinutes(startTimeStr)
        val endMin = parseTimeMinutes(endTimeStr)
        if (startMin == null || endMin == null) {
            statusMessage.value = "Hora inválida (usa HH:mm)."
            return
        }
        val storedEndEpoch = parsedEnd?.takeIf { it.isAfter(date) }?.toEpochDay()
        viewModelScope.launch {
            repository.upsertManualException(
                ManualException(
                    id = id ?: "ex_${UUID.randomUUID().toString().take(8)}",
                    circuitCode = circuitCode.trim().uppercase(),
                    dateEpochDay = date.toEpochDay(),
                    startMinuteOfDay = startMin,
                    endMinuteOfDay = endMin,
                    hasService = hasService,
                    reason = reason.trim(),
                    endDateEpochDay = storedEndEpoch
                )
            )
            refreshSystemHooks()
            statusMessage.value = if (storedEndEpoch != null) {
                "Excepción multi-día guardada para $circuitCode."
            } else {
                "Excepción guardada para $circuitCode."
            }
        }
    }

    fun deleteManualException(id: String) {
        viewModelScope.launch {
            repository.deleteManualException(id)
            refreshSystemHooks()
        }
    }

    fun saveRelation(
        id: String?,
        sourceCode: String,
        targetCode: String,
        type: RelationType,
        syncEnabled: Boolean,
        notes: String
    ) {
        val src = sourceCode.trim().uppercase()
        val tgt = targetCode.trim().uppercase()
        if (src.isEmpty() || tgt.isEmpty() || src == tgt) {
            statusMessage.value = "Selecciona dos circuitos distintos para la relación."
            return
        }
        val effectiveSync = syncEnabled && type != RelationType.INFORMATIVA
        val replacedTargets = if (effectiveSync) {
            uiState.value.relations
                .filter {
                    it.id != id &&
                        it.sourceCircuitCode.equals(src, ignoreCase = true) &&
                        it.syncRuleEnabled &&
                        it.relationType != RelationType.INFORMATIVA
                }
                .map { it.targetCircuitCode }
        } else {
            emptyList()
        }
        viewModelScope.launch {
            repository.upsertRelation(
                CircuitRelation(
                    id = id ?: "rel_${UUID.randomUUID().toString().take(8)}",
                    sourceCircuitCode = src,
                    targetCircuitCode = tgt,
                    relationType = type,
                    syncRuleEnabled = effectiveSync,
                    notes = notes.trim()
                )
            )
            refreshSystemHooks()
            statusMessage.value = if (replacedTargets.isNotEmpty()) {
                "Relación $src → $tgt guardada. Se desactivó la sincronización previa con ${replacedTargets.joinToString(", ")}."
            } else {
                "Relación $src → $tgt guardada."
            }
        }
    }

    fun deleteRelation(id: String) {
        viewModelScope.launch {
            repository.deleteRelation(id)
            refreshSystemHooks()
        }
    }

    private suspend fun refreshSystemHooks() {
        ScheduleNotificationManager.rescheduleUpcomingNotifications(appContext)
        WidgetUpdateHelper.refreshAllWidgets(appContext)
    }

    private fun parseTimeMinutes(raw: String): Int? {
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h == 24 && m == 0) return 1440
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun parseDateTimeMillis(dateStr: String, timeStr: String, zoneId: ZoneId): Long? {
        val date = runCatching { LocalDate.parse(dateStr.trim()) }.getOrNull() ?: return null
        val mins = parseTimeMinutes(timeStr) ?: return null
        val safeMins = mins.coerceIn(0, 1439)
        return date.atTime(LocalTime.of(safeMins / 60, safeMins % 60))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    private fun modalitySortRank(type: ScheduleType): Int = when (type) {
        ScheduleType.ROTATING -> 0
        ScheduleType.FIXED -> 1
        ScheduleType.CUSTOM -> 2
        ScheduleType.NONE -> 3
    }

    private data class SelectionFilterState(
        val groupId: String?,
        val modalityFilter: CircuitModalityFilter,
        val pendingSortMode: CircuitSortMode?
    )

    private data class FilterControls(
        val primaryTab: CircuitsPrimaryTab,
        val programmingSubTab: ProgrammingSubTab,
        val searchQuery: String,
        val selectedGroupFilterId: String?,
        val selectedModalityFilter: CircuitModalityFilter,
        val pendingSortMode: CircuitSortMode?
    )

    companion object {
        private val CODE_CHUNK_REGEX = Regex("\\d+|\\D+")

        /**
         * Natural case-insensitive alphanumeric comparison for circuit codes (e.g., A1 < A2 < A10 < A100 < B2).
         * Deterministic and overflow-safe on arbitrary digit lengths.
         */
        fun compareCodesNaturally(codeA: String, codeB: String): Int {
            val a = codeA.trim()
            val b = codeB.trim()
            val chunksA = CODE_CHUNK_REGEX.findAll(a).map { it.value }.toList()
            val chunksB = CODE_CHUNK_REGEX.findAll(b).map { it.value }.toList()
            val sharedCount = minOf(chunksA.size, chunksB.size)

            for (i in 0 until sharedCount) {
                val partA = chunksA[i]
                val partB = chunksB[i]
                val isNumA = partA[0].isDigit()
                val isNumB = partB[0].isDigit()

                val cmp = if (isNumA && isNumB) {
                    val trimmedA = partA.trimStart('0')
                    val trimmedB = partB.trimStart('0')
                    val valueCmp = trimmedA.length.compareTo(trimmedB.length)
                        .let { if (it != 0) it else trimmedA.compareTo(trimmedB) }
                    if (valueCmp != 0) {
                        valueCmp
                    } else {
                        // Deterministic tie-breaker for leading zero variants (e.g. "02" vs "2")
                        partA.length.compareTo(partB.length)
                            .let { if (it != 0) it else partA.compareTo(partB) }
                    }
                } else {
                    partA.lowercase(java.util.Locale.ROOT)
                        .compareTo(partB.lowercase(java.util.Locale.ROOT))
                }
                if (cmp != 0) return cmp
            }

            val sizeCmp = chunksA.size.compareTo(chunksB.size)
            if (sizeCmp != 0) return sizeCmp
            val ignoreCaseCmp = a.compareTo(b, ignoreCase = true)
            return if (ignoreCaseCmp != 0) ignoreCaseCmp else a.compareTo(b)
        }

        fun formatMinute24h(minuteOfDay: Int): String {
            val clamped = minuteOfDay.coerceIn(0, 1440)
            if (clamped == 1440) return "24:00"
            return String.format("%02d:%02d", clamped / 60, clamped % 60)
        }

        fun formatEpochDateStr(epochMillis: Long, zoneId: ZoneId = ScheduleEngine.HAVANA_ZONE): String =
            Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate().toString()
    }

    class Factory(
        private val context: Context,
        private val repository: LuzIslaRepository,
        private val prefsRepo: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CircuitsViewModel(context.applicationContext, repository, prefsRepo) as T
        }
    }
}
