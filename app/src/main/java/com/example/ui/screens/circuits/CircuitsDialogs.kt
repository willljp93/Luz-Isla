package com.example.ui.screens.circuits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.Circuit
import com.example.domain.model.CircuitRelation
import com.example.domain.model.FixedScheduleRule
import com.example.domain.model.ManualException
import com.example.domain.model.RelationType
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleType
import com.example.ui.components.CompactDialogSelectorButton
import com.example.ui.components.CompactDialogTextField
import com.example.ui.components.CompactFormDialog
import com.example.ui.components.DateSelectorField
import com.example.ui.components.ExpressiveDialogTokens
import com.example.ui.components.SingleLineScrollableRow
import com.example.ui.components.TimeSelectorField
import com.example.ui.theme.expressiveHairlineBorder
import com.example.ui.theme.expressivePressScale
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun CircuitEditorDialog(
    existing: Circuit?,
    groups: List<ScheduleGroup>,
    cycles: List<RotationCycle> = emptyList(),
    initialGroupIds: Set<String> = setOfNotNull(existing?.groupId),
    onDismiss: () -> Unit,
    onRequestDelete: (() -> Unit)? = null,
    onSave: (
        code: String,
        customName: String,
        comment: String,
        selectedGroupIds: Set<String>,
        scheduleType: ScheduleType,
        isActive: Boolean,
        isFavorite: Boolean,
        isPrimaryHome: Boolean,
        isNew: Boolean
    ) -> Unit
) {
    var code by remember { mutableStateOf(existing?.code ?: "") }
    var name by remember { mutableStateOf(existing?.customName ?: "") }
    var comment by remember { mutableStateOf(existing?.comment ?: "") }
    var selectedGroupIds by remember { mutableStateOf(initialGroupIds) }
    var scheduleType by remember { mutableStateOf(existing?.scheduleType ?: ScheduleType.CUSTOM) }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }
    var isFavorite by remember { mutableStateOf(existing?.isFavorite ?: false) }
    var isPrimaryHome by remember { mutableStateOf(existing?.isPrimaryHome ?: false) }

    val cycleByGroupId = remember(groups, cycles) {
        groups.associate { grp ->
            grp.id to cycles.firstOrNull { grp.id in it.orderedGroupIds }
        }
    }

    fun toggleGroupSelection(targetGroupId: String) {
        if (targetGroupId in selectedGroupIds) {
            selectedGroupIds = selectedGroupIds - targetGroupId
        } else {
            val targetCycleId = cycleByGroupId[targetGroupId]?.id
            val clearedSameBucket = selectedGroupIds.filterNot { gid ->
                cycleByGroupId[gid]?.id == targetCycleId
            }.toSet()
            selectedGroupIds = clearedSameBucket + targetGroupId
            scheduleType = ScheduleType.ROTATING
        }
    }

    CompactFormDialog(
        title = if (existing == null) "Nuevo circuito" else "Editar ${existing.code}",
        subtitle = if (existing == null) "Alta en catálogo local" else "Propiedades y agrupación",
        icon = Icons.Filled.Bolt,
        dialogTag = "circuit_editor_dialog",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(code, name, comment, selectedGroupIds, scheduleType, isActive, isFavorite, isPrimaryHome, existing == null)
            onDismiss()
        }
    ) {
        CompactDialogTextField(
            value = code,
            onValueChange = { code = it.uppercase() },
            label = "Código oficial (ej. A210)*",
            enabled = existing == null,
            singleLine = true
        )
        CompactDialogTextField(
            value = name,
            onValueChange = { name = it },
            label = "Nombre personalizado (opcional)",
            singleLine = true
        )
        CompactDialogTextField(
            value = comment,
            onValueChange = { comment = it },
            label = "Comentario / Reparto / Localidad",
            singleLine = false,
            maxLines = 2
        )

        DialogSectionLabel("Modalidad de programación")
        SingleLineScrollableRow(
            spacing = 6.dp,
            selectedKey = scheduleType
        ) {
            ScheduleType.entries.forEach { st ->
                val (label, icon) = when (st) {
                    ScheduleType.FIXED -> "Fijo" to Icons.Filled.LockClock
                    ScheduleType.ROTATING -> "Rotativo" to Icons.Filled.Autorenew
                    ScheduleType.CUSTOM -> "Por fecha" to Icons.Filled.DateRange
                    ScheduleType.NONE -> "Sin prog." to Icons.AutoMirrored.Filled.HelpOutline
                }
                FilterChip(
                    selected = scheduleType == st,
                    onClick = { scheduleType = st },
                    leadingIcon = {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(label, maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .scrollableItemKey(st)
                        .testTag("circuit_schedule_type_${st.name.lowercase()}")
                )
            }
        }

        if (groups.isNotEmpty()) {
            val groupedBuckets = remember(groups, cycles) {
                val buckets = mutableListOf<Pair<RotationCycle?, List<ScheduleGroup>>>()
                cycles.forEach { cyc ->
                    val cycGroups = cyc.orderedGroupIds.mapNotNull { gid -> groups.firstOrNull { it.id == gid } }
                    if (cycGroups.isNotEmpty()) {
                        buckets += cyc to cycGroups
                    }
                }
                val assignedIds = cycles.flatMap { it.orderedGroupIds }.toSet()
                val unlinked = groups.filter { it.id !in assignedIds }
                if (unlinked.isNotEmpty()) {
                    buckets += null to unlinked
                }
                buckets
            }

            DialogSectionLabel(if (groupedBuckets.size > 1) "Grupos rotativos (máx. 1 por ciclo)" else "Grupo")
            if (groupedBuckets.size <= 1) {
                SingleLineScrollableRow(
                    spacing = 6.dp,
                    selectedKey = selectedGroupIds.firstOrNull() ?: "NONE"
                ) {
                    FilterChip(
                        selected = selectedGroupIds.isEmpty(),
                        onClick = { selectedGroupIds = emptySet() },
                        leadingIcon = {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Ninguno", maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .scrollableItemKey("NONE")
                            .testTag("circuit_group_chip_none")
                    )
                    groups.forEach { grp ->
                        FilterChip(
                            selected = grp.id in selectedGroupIds,
                            onClick = { toggleGroupSelection(grp.id) },
                            leadingIcon = {
                                Icon(Icons.Filled.GroupWork, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(grp.name, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .scrollableItemKey(grp.id)
                                .testTag("circuit_group_chip_${grp.id}")
                        )
                    }
                }
            } else {
                FilterChip(
                    selected = selectedGroupIds.isEmpty(),
                    onClick = { selectedGroupIds = emptySet() },
                    leadingIcon = {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Ninguno (sin grupos)", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("circuit_group_chip_none")
                )
                groupedBuckets.forEach { (cycle, bucketGroups) ->
                    Text(
                        text = cycle?.let { "${it.name}${if (!it.isActive) " (Inactivo)" else ""}" } ?: "Grupos sin ciclo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleLineScrollableRow(
                        spacing = 6.dp,
                        selectedKey = bucketGroups.firstOrNull { it.id in selectedGroupIds }?.id
                    ) {
                        bucketGroups.forEach { grp ->
                            FilterChip(
                                selected = grp.id in selectedGroupIds,
                                onClick = { toggleGroupSelection(grp.id) },
                                leadingIcon = {
                                    Icon(Icons.Filled.GroupWork, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(grp.name, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .scrollableItemKey(grp.id)
                                    .testTag("circuit_group_chip_${grp.id}")
                            )
                        }
                    }
                }
            }
        }

        SwitchRow("Circuito activo", isActive) { isActive = it }
        SwitchRow("Favorito", isFavorite) { isFavorite = it }
        SwitchRow("Mi vivienda principal", isPrimaryHome) {
            isPrimaryHome = it
            if (it) isFavorite = true
        }
        if (existing != null && onRequestDelete != null) {
            val deleteInteraction = remember { MutableInteractionSource() }
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onRequestDelete()
                },
                interactionSource = deleteInteraction,
                shape = ExpressiveDialogTokens.FieldShape,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .expressivePressScale(deleteInteraction)
                    .testTag("circuit_editor_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Eliminar circuito", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun GroupEditorDialog(
    existing: ScheduleGroup?,
    duplicateTemplate: ScheduleGroup? = null,
    allCircuits: List<Circuit>,
    initialMemberCodes: Set<String>,
    groups: List<ScheduleGroup> = emptyList(),
    cycles: List<RotationCycle> = emptyList(),
    initialCycleId: String? = null,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        description: String,
        selectedCircuitCodes: Set<String>,
        targetCycleId: String?
    ) -> Unit
) {
    val isDuplicating = existing == null && duplicateTemplate != null
    var name by remember {
        mutableStateOf(
            when {
                existing != null -> existing.name
                duplicateTemplate != null -> "${duplicateTemplate.name} (copia)"
                else -> ""
            }
        )
    }
    var description by remember { mutableStateOf((existing ?: duplicateTemplate)?.description ?: "") }
    var selectedCodes by remember { mutableStateOf(initialMemberCodes) }
    var selectedCycleId by remember { mutableStateOf(if (isDuplicating) null else initialCycleId) }
    var showMemberPicker by remember { mutableStateOf(false) }

    val conflictingInTargetCycle = remember(selectedCycleId, selectedCodes, groups, cycles, allCircuits, existing) {
        val cycle = selectedCycleId?.let { cid -> cycles.firstOrNull { it.id == cid } } ?: return@remember emptySet()
        val siblingIds = cycle.orderedGroupIds.filter { it != existing?.id }.toSet()
        val siblingCodes = siblingIds.flatMap { gid ->
            val grp = groups.firstOrNull { it.id == gid }
            val fromMemberCodes = grp?.memberCodes.orEmpty().map { it.trim().uppercase() }
            val fromLegacy = allCircuits.filter { it.groupId == gid }.map { it.code.trim().uppercase() }
            fromMemberCodes + fromLegacy
        }.toSet()
        selectedCodes.filter { it.trim().uppercase() in siblingCodes }.toSet()
    }

    CompactFormDialog(
        title = when {
            existing != null -> "Editar grupo"
            isDuplicating -> "Duplicar grupo"
            else -> "Nuevo grupo de circuitos"
        },
        subtitle = if (isDuplicating && duplicateTemplate != null) {
            "Copia con parámetros (${duplicateTemplate.serviceDurationMinutes / 60}h / ${duplicateTemplate.outageDurationMinutes / 60}h)"
        } else {
            "Agrupación rotativa por ciclo"
        },
        icon = Icons.Filled.GroupWork,
        dialogTag = "group_editor_dialog",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(existing?.id, name, description, selectedCodes, selectedCycleId)
            onDismiss()
        }
    ) {
        CompactDialogTextField(
            value = name,
            onValueChange = { name = it },
            label = "Nombre del grupo (ej. Grupo 1)*",
            singleLine = true
        )
        CompactDialogTextField(
            value = description,
            onValueChange = { description = it },
            label = "Descripción (opcional)",
            singleLine = true
        )
        if (isDuplicating && selectedCycleId == null) {
            Surface(
                shape = ExpressiveDialogTokens.SectionCardShape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                border = expressiveHairlineBorder(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Comienza en \"Sin ciclo\" para conservar intactos los circuitos y el orden del grupo original.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
        if (cycles.isNotEmpty()) {
            DialogSectionLabel("Ciclo rotativo")
            SingleLineScrollableRow(
                spacing = 6.dp,
                selectedKey = selectedCycleId ?: "NONE"
            ) {
                FilterChip(
                    selected = selectedCycleId == null,
                    onClick = { selectedCycleId = null },
                    leadingIcon = {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Sin ciclo", maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .scrollableItemKey("NONE")
                        .testTag("group_cycle_chip_none")
                )
                cycles.forEach { cyc ->
                    val label = if (cyc.isActive) cyc.name else "${cyc.name} (Inactivo)"
                    FilterChip(
                        selected = selectedCycleId == cyc.id,
                        onClick = { selectedCycleId = cyc.id },
                        leadingIcon = {
                            Icon(Icons.Filled.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(label, maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .scrollableItemKey(cyc.id)
                            .testTag("group_cycle_chip_${cyc.id}")
                    )
                }
            }
        }
        val pickMembersInteraction = remember { MutableInteractionSource() }
        OutlinedButton(
            onClick = { showMemberPicker = true },
            interactionSource = pickMembersInteraction,
            shape = ExpressiveDialogTokens.FieldShape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .expressivePressScale(pickMembersInteraction)
                .testTag("group_pick_members_button")
        ) {
            Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Elegir circuitos (${selectedCodes.size})",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selectedCodes.isNotEmpty()) {
            Text(
                text = "Seleccionados: ${selectedCodes.sorted().joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (conflictingInTargetCycle.isNotEmpty()) {
            Text(
                text = "Al guardar, ${conflictingInTargetCycle.sorted().joinToString(", ")} se moverá(n) desde otro grupo de este mismo ciclo hacia este grupo.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }

    if (showMemberPicker) {
        GroupMembersPickerDialog(
            groupName = name.ifBlank { "Grupo" },
            currentGroupId = existing?.id,
            targetCycleId = selectedCycleId,
            allCircuits = allCircuits,
            groups = groups,
            cycles = cycles,
            initialSelectedCodes = selectedCodes,
            onDismiss = { showMemberPicker = false },
            onConfirm = { picked ->
                selectedCodes = picked
                showMemberPicker = false
            }
        )
    }
}

@Composable
fun FixedRuleEditorDialog(
    circuits: List<Circuit>,
    existing: FixedScheduleRule?,
    use24h: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String?, String, Int, String, String, String, String, String) -> Unit
) {
    var selectedCode by remember { mutableStateOf(existing?.circuitCode ?: circuits.firstOrNull()?.code.orEmpty()) }
    var daysMask by remember { mutableIntStateOf(existing?.daysOfWeekMask ?: 0b1111111) }
    var startMinute by remember { mutableIntStateOf(existing?.startMinuteOfDay ?: 9 * 60) }
    var endMinute by remember { mutableIntStateOf(existing?.endMinuteOfDay ?: 17 * 60) }
    var validFromDate by remember { mutableStateOf(existing?.validFromEpochDay?.let { LocalDate.ofEpochDay(it) }) }
    var validToDate by remember { mutableStateOf(existing?.validToEpochDay?.let { LocalDate.ofEpochDay(it) }) }
    var label by remember { mutableStateOf(existing?.label ?: "") }
    var showCircuitPicker by remember { mutableStateOf(false) }

    val dayLabels = listOf("L", "M", "X", "J", "V", "S", "D")
    val selectedCircuitObj = circuits.firstOrNull { it.code.equals(selectedCode, ignoreCase = true) }

    CompactFormDialog(
        title = "Horario fijo",
        subtitle = "Franja recurrente por días",
        icon = Icons.Filled.LockClock,
        dialogTag = "fixed_rule_editor_dialog",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                existing?.id,
                selectedCode,
                daysMask,
                CircuitsViewModel.formatMinute24h(startMinute),
                CircuitsViewModel.formatMinute24h(endMinute),
                validFromDate?.toString().orEmpty(),
                validToDate?.toString().orEmpty(),
                label
            )
            onDismiss()
        }
    ) {
        CompactDialogSelectorButton(
            label = "Circuito",
            value = selectedCircuitObj?.displayTitle() ?: selectedCode.ifBlank { "Seleccionar circuito…" },
            leadingIcon = Icons.Filled.Bolt,
            onClick = { showCircuitPicker = true }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeSelectorField(
                label = "Inicio",
                minuteOfDay = startMinute,
                use24h = use24h,
                onTimeSelected = { startMinute = it },
                modifier = Modifier.weight(1f)
            )
            TimeSelectorField(
                label = "Fin",
                minuteOfDay = endMinute,
                use24h = use24h,
                onTimeSelected = { endMinute = it },
                modifier = Modifier.weight(1f)
            )
        }
        DialogSectionLabel("Días de la semana")
        SingleLineScrollableRow(spacing = 4.dp) {
            dayLabels.forEachIndexed { idx, dLabel ->
                val checked = (daysMask and (1 shl idx)) != 0
                FilterChip(
                    selected = checked,
                    onClick = { daysMask = daysMask xor (1 shl idx) },
                    label = { Text(dLabel, maxLines = 1, softWrap = false) },
                    modifier = Modifier.scrollableItemKey(idx)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateSelectorField(
                label = "Desde (opc.)",
                date = validFromDate,
                placeholder = "Sin inicio",
                onDateSelected = { validFromDate = it },
                onClear = { validFromDate = null },
                modifier = Modifier.weight(1f)
            )
            DateSelectorField(
                label = "Hasta (opc.)",
                date = validToDate,
                placeholder = "Sin fin",
                onDateSelected = { validToDate = it },
                onClear = { validToDate = null },
                modifier = Modifier.weight(1f)
            )
        }
        CompactDialogTextField(
            value = label,
            onValueChange = { label = it },
            label = "Descripción / etiqueta",
            singleLine = true
        )
    }

    if (showCircuitPicker) {
        CircuitSelectorDialog(
            title = "Elegir circuito",
            circuits = circuits,
            selectedCode = selectedCode,
            onSelect = {
                selectedCode = it
                showCircuitPicker = false
            },
            onDismiss = { showCircuitPicker = false }
        )
    }
}

@Composable
fun ExceptionEditorDialog(
    circuits: List<Circuit>,
    existing: ManualException?,
    zoneId: ZoneId,
    use24h: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, String, String, String, Boolean, String) -> Unit
) {
    var code by remember { mutableStateOf(existing?.circuitCode ?: circuits.firstOrNull()?.code.orEmpty()) }
    var selectedDate by remember {
        mutableStateOf(
            existing?.let { LocalDate.ofEpochDay(it.dateEpochDay) }
                ?: LocalDate.now(zoneId)
        )
    }
    var endDate by remember {
        mutableStateOf(
            existing?.endDateEpochDay
                ?.takeIf { it > existing.dateEpochDay }
                ?.let { LocalDate.ofEpochDay(it) }
        )
    }
    var startMinute by remember { mutableIntStateOf(existing?.startMinuteOfDay ?: 0) }
    var endMinute by remember { mutableIntStateOf(existing?.endMinuteOfDay ?: 1440) }
    var hasService by remember { mutableStateOf(existing?.hasService ?: false) }
    var reason by remember { mutableStateOf(existing?.reason ?: "") }
    var showCircuitPicker by remember { mutableStateOf(false) }

    CompactFormDialog(
        title = "Excepción manual",
        subtitle = "Anulación puntual por fecha",
        icon = Icons.Filled.DateRange,
        dialogTag = "exception_editor_dialog",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                existing?.id,
                code,
                selectedDate.toString(),
                endDate?.toString().orEmpty(),
                CircuitsViewModel.formatMinute24h(startMinute),
                CircuitsViewModel.formatMinute24h(endMinute),
                hasService,
                reason
            )
            onDismiss()
        }
    ) {
        CompactDialogSelectorButton(
            label = "Circuito",
            value = circuits.firstOrNull { it.code == code }?.displayTitle() ?: code,
            leadingIcon = Icons.Filled.Bolt,
            onClick = { showCircuitPicker = true }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateSelectorField(
                label = "Desde",
                date = selectedDate,
                onDateSelected = { newStart ->
                    selectedDate = newStart
                    val currentEnd = endDate
                    if (currentEnd != null && currentEnd.isBefore(newStart)) {
                        endDate = newStart
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("exception_start_date_field")
            )
            DateSelectorField(
                label = "Hasta (opc.)",
                date = endDate,
                placeholder = "Solo un día",
                onDateSelected = { newEnd ->
                    endDate = if (newEnd.isBefore(selectedDate)) selectedDate else newEnd
                },
                onClear = { endDate = null },
                modifier = Modifier
                    .weight(1f)
                    .testTag("exception_end_date_field")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeSelectorField(
                label = "Inicio",
                minuteOfDay = startMinute,
                use24h = use24h,
                onTimeSelected = { startMinute = it },
                modifier = Modifier.weight(1f)
            )
            TimeSelectorField(
                label = "Fin",
                minuteOfDay = endMinute,
                use24h = use24h,
                onTimeSelected = { endMinute = it },
                modifier = Modifier.weight(1f)
            )
        }
        SwitchRow("Tiene servicio en esta excepción", hasService) { hasService = it }
        CompactDialogTextField(
            value = reason,
            onValueChange = { reason = it },
            label = "Motivo (avería, mantenimiento, etc.)",
            singleLine = true
        )
    }

    if (showCircuitPicker) {
        CircuitSelectorDialog(
            title = "Circuito de excepción",
            circuits = circuits,
            selectedCode = code,
            onSelect = {
                code = it
                showCircuitPicker = false
            },
            onDismiss = { showCircuitPicker = false }
        )
    }
}

@Composable
fun RelationEditorDialog(
    circuits: List<Circuit>,
    existing: CircuitRelation?,
    existingRelations: List<CircuitRelation> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (String?, String, String, RelationType, Boolean, String) -> Unit
) {
    var src by remember { mutableStateOf(existing?.sourceCircuitCode ?: circuits.firstOrNull()?.code.orEmpty()) }
    var tgt by remember { mutableStateOf(existing?.targetCircuitCode ?: circuits.getOrNull(1)?.code.orEmpty()) }
    var type by remember { mutableStateOf(existing?.relationType ?: RelationType.MISMO_HORARIO) }
    var syncEnabled by remember {
        mutableStateOf(
            existing?.syncRuleEnabled ?: true
        )
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var pickTarget by remember { mutableStateOf<String?>(null) } // "SRC" or "TGT"

    val effectiveSync = type != RelationType.INFORMATIVA && syncEnabled
    val conflictingActiveRelations = remember(src, effectiveSync, existingRelations, existing) {
        if (!effectiveSync) {
            emptyList()
        } else {
            existingRelations.filter { rel ->
                rel.id != existing?.id &&
                    rel.sourceCircuitCode.equals(src, ignoreCase = true) &&
                    rel.syncRuleEnabled &&
                    rel.relationType != RelationType.INFORMATIVA
            }
        }
    }

    CompactFormDialog(
        title = "Relación entre circuitos",
        subtitle = "Vínculo entre circuitos",
        icon = Icons.Filled.Link,
        dialogTag = "relation_editor_dialog",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                existing?.id,
                src,
                tgt,
                type,
                effectiveSync,
                notes
            )
            onDismiss()
        }
    ) {
        CompactDialogSelectorButton(
            label = "Circuito dependiente (recibe horario)",
            value = circuits.firstOrNull { it.code == src }?.displayTitle() ?: src,
            leadingIcon = Icons.Filled.Link,
            onClick = { pickTarget = "SRC" },
            modifier = Modifier.testTag("relation_source_selector")
        )
        CompactDialogSelectorButton(
            label = "Circuito referencia (aporta horario)",
            value = circuits.firstOrNull { it.code == tgt }?.displayTitle() ?: tgt,
            leadingIcon = Icons.Filled.Bolt,
            onClick = { pickTarget = "TGT" },
            modifier = Modifier.testTag("relation_target_selector")
        )
        DialogSectionLabel("Tipo de relación")
        SingleLineScrollableRow(
            spacing = 6.dp,
            selectedKey = type
        ) {
            RelationType.entries.forEach { rt ->
                val (rtLabel, rtIcon) = when (rt) {
                    RelationType.INFORMATIVA -> "Informativa" to Icons.Filled.Info
                    RelationType.MISMO_HORARIO -> "Mismo horario" to Icons.Filled.Sync
                    RelationType.HORARIO_INVERSO -> "Horario inverso" to Icons.Filled.SwapHoriz
                    RelationType.DEPENDIENTE -> "Dependiente" to Icons.Filled.Link
                    RelationType.PERSONALIZADA -> "Personalizada" to Icons.Filled.Tune
                }
                FilterChip(
                    selected = type == rt,
                    onClick = {
                        type = rt
                        syncEnabled = rt != RelationType.INFORMATIVA
                    },
                    leadingIcon = {
                        Icon(rtIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(rtLabel, maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .scrollableItemKey(rt)
                        .testTag("relation_type_${rt.name.lowercase()}")
                )
            }
        }
        val typeExplanation = when (type) {
            RelationType.MISMO_HORARIO ->
                "Mismo horario: copia exactamente los bloques con y sin servicio del circuito referencia."
            RelationType.HORARIO_INVERSO ->
                "Horario inverso: cuando el circuito referencia tiene servicio, el dependiente está sin servicio, y viceversa."
            RelationType.DEPENDIENTE ->
                "Dependiente: este circuito solo tiene servicio cuando el circuito referencia tiene servicio confirmado; de lo contrario permanece sin servicio."
            RelationType.PERSONALIZADA ->
                "Personalizada: sigue los cambios de estado del circuito referencia con tus propias notas descriptivas."
            RelationType.INFORMATIVA ->
                "Informativa: muestra la relación en el detalle del circuito sin cambiar su horario actual."
        }
        Surface(
            shape = ExpressiveDialogTokens.SectionCardShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = expressiveHairlineBorder(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = typeExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
        if (type != RelationType.INFORMATIVA) {
            SwitchRow("Aplicar sincronización automática", syncEnabled) { syncEnabled = it }
            Text(
                text = "Si está activa, anula el grupo rotativo o regla fija del circuito dependiente (debajo de excepciones manuales y horarios por fecha).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (conflictingActiveRelations.isNotEmpty()) {
            val prevTargets = conflictingActiveRelations.joinToString(", ") { it.targetCircuitCode }
            Surface(
                shape = ExpressiveDialogTokens.SectionCardShape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                border = expressiveHairlineBorder(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("relation_sync_conflict_warning")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$src ya tiene sincronización activa con $prevTargets. Al guardar, solo permanecerá activa esta relación.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
        CompactDialogTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Descripción",
            singleLine = true
        )
    }

    pickTarget?.let { which ->
        CircuitSelectorDialog(
            title = if (which == "SRC") "Circuito dependiente" else "Circuito referencia",
            circuits = circuits,
            selectedCode = if (which == "SRC") src else tgt,
            onSelect = {
                if (which == "SRC") src = it else tgt = it
                pickTarget = null
            },
            onDismiss = { pickTarget = null }
        )
    }
}

@Composable
private fun DialogSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(ExpressiveDialogTokens.FieldShape)
            .expressivePressScale(interactionSource, pressedScale = 0.99f)
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = ripple(bounded = true)
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
