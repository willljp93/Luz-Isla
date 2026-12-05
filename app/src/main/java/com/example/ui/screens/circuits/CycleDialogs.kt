package com.example.ui.screens.circuits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.Circuit
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.ui.components.CompactDialogTextField
import com.example.ui.components.CompactFormDialog
import com.example.ui.components.CompactSearchBar
import com.example.ui.components.DateSelectorField
import com.example.ui.components.SingleLineScrollableRow
import com.example.ui.components.TimeSelectorField
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun CycleEditorDialog(
    existing: RotationCycle?,
    groups: List<ScheduleGroup>,
    allCircuits: List<Circuit> = emptyList(),
    zoneId: ZoneId,
    use24h: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var svcH by remember { mutableStateOf(((existing?.serviceDurationMinutes ?: 240) / 60).toString()) }
    var svcM by remember { mutableStateOf(((existing?.serviceDurationMinutes ?: 240) % 60).toString()) }
    var outH by remember { mutableStateOf(((existing?.outageDurationMinutes ?: 720) / 60).toString()) }
    var outM by remember { mutableStateOf(((existing?.outageDurationMinutes ?: 720) % 60).toString()) }
    var refDate by remember {
        mutableStateOf(
            existing?.let { Instant.ofEpochMilli(it.referenceEpochMillis).atZone(zoneId).toLocalDate() }
                ?: LocalDate.now(zoneId)
        )
    }
    var refMinute by remember {
        mutableIntStateOf(
            existing?.let {
                val lt = Instant.ofEpochMilli(it.referenceEpochMillis).atZone(zoneId).toLocalTime()
                lt.hour * 60 + lt.minute
            } ?: 0
        )
    }
    var orderedGroupIds by remember { mutableStateOf(existing?.orderedGroupIds ?: emptyList()) }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }

    val svcTotal = ((svcH.toIntOrNull() ?: 0) * 60 + (svcM.toIntOrNull() ?: 0)).coerceAtLeast(15)
    val outTotal = ((outH.toIntOrNull() ?: 0) * 60 + (outM.toIntOrNull() ?: 0)).coerceAtLeast(15)
    val totalCycle = svcTotal + outTotal
    val maxGroups = (totalCycle / svcTotal).coerceAtLeast(1)
    val availableGroups = groups.filter { it.id !in orderedGroupIds }

    val duplicateCircuitsInCycle = remember(orderedGroupIds, groups, allCircuits) {
        val seenByCode = linkedMapOf<String, MutableList<String>>()
        orderedGroupIds.forEach { gid ->
            val grp = groups.firstOrNull { it.id == gid } ?: return@forEach
            val fromMemberCodes = grp.memberCodes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }
            val fromLegacy = allCircuits.filter { it.groupId == gid }.map { it.code.trim().uppercase() }
            (fromMemberCodes + fromLegacy).distinct().forEach { code ->
                seenByCode.getOrPut(code) { mutableListOf() }.add(grp.name)
            }
        }
        seenByCode.filterValues { it.size > 1 }
    }

    CompactFormDialog(
        title = if (existing == null) "Nuevo ciclo rotativo" else "Editar ciclo",
        dialogTag = "cycle_editor_dialog",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                existing?.id,
                name,
                description,
                svcH.toIntOrNull() ?: 4,
                svcM.toIntOrNull() ?: 0,
                outH.toIntOrNull() ?: 12,
                outM.toIntOrNull() ?: 0,
                refDate.toString(),
                CircuitsViewModel.formatMinute24h(refMinute),
                orderedGroupIds,
                isActive
            )
            onDismiss()
        }
    ) {
        CompactDialogTextField(
            value = name,
            onValueChange = { name = it },
            label = "Nombre del ciclo (ej. 4h / 12h)*",
            singleLine = true
        )
        CompactDialogTextField(
            value = description,
            onValueChange = { description = it },
            label = "Descripción (opcional)",
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactDialogTextField(
                value = svcH,
                onValueChange = { svcH = it },
                label = "Serv. (h)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            CompactDialogTextField(
                value = svcM,
                onValueChange = { svcM = it },
                label = "Serv. (m)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactDialogTextField(
                value = outH,
                onValueChange = { outH = it },
                label = "Sin serv. (h)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            CompactDialogTextField(
                value = outM,
                onValueChange = { outM = it },
                label = "Sin serv. (m)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        // Live mathematical calculation banner
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Capacidad calculada: admite hasta $maxGroups grupo(s) por rotación",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = if (orderedGroupIds.size > maxGroups) {
                        "Seleccionaste ${orderedGroupIds.size} grupos: la afectación se ajustará automáticamente a ${((orderedGroupIds.size - 1) * svcTotal) / 60}h para respetar el orden sin solapamientos."
                    } else {
                        "Cada grupo entra inmediatamente cuando finaliza el anterior (+${svcTotal / 60}h ${svcTotal % 60}m entre turnos)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateSelectorField(
                label = "Fecha inicio",
                date = refDate,
                onDateSelected = { refDate = it },
                modifier = Modifier.weight(1.25f)
            )
            TimeSelectorField(
                label = "Hora inicio",
                minuteOfDay = refMinute,
                use24h = use24h,
                onTimeSelected = { refMinute = it },
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = "Orden de rotación de grupos",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        if (orderedGroupIds.isEmpty()) {
            Text(
                text = "Agrega grupos abajo para definir quién inicia primero y el orden sucesivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            orderedGroupIds.forEachIndexed { idx, gid ->
                val grp = groups.firstOrNull { it.id == gid }
                val offsetMin = idx * svcTotal
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Turno ${idx + 1}: ${grp?.name ?: gid}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Desfase: +${offsetMin / 60}h ${offsetMin % 60}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                if (idx > 0) {
                                    val list = orderedGroupIds.toMutableList()
                                    val item = list.removeAt(idx)
                                    list.add(idx - 1, item)
                                    orderedGroupIds = list
                                }
                            },
                            enabled = idx > 0
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Subir turno", modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                if (idx < orderedGroupIds.lastIndex) {
                                    val list = orderedGroupIds.toMutableList()
                                    val item = list.removeAt(idx)
                                    list.add(idx + 1, item)
                                    orderedGroupIds = list
                                }
                            },
                            enabled = idx < orderedGroupIds.lastIndex
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Bajar turno", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            orderedGroupIds = orderedGroupIds.filterNot { it == gid }
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Quitar grupo", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (duplicateCircuitsInCycle.isNotEmpty()) {
            val sampleSummary = duplicateCircuitsInCycle.entries
                .take(4)
                .joinToString("; ") { (code, gNames) -> "$code (${gNames.joinToString(" y ")})" }
            val extraSuffix = if (duplicateCircuitsInCycle.size > 4) "…" else ""
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Circuitos repetidos dentro de este ciclo",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = "Un circuito solo debe estar en un grupo por ciclo: $sampleSummary$extraSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        if (availableGroups.isNotEmpty()) {
            Text(
                text = "Añadir grupo al ciclo",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            SingleLineScrollableRow(spacing = 6.dp) {
                availableGroups.forEach { grp ->
                    FilterChip(
                        selected = false,
                        onClick = { orderedGroupIds = orderedGroupIds + grp.id },
                        leadingIcon = {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(grp.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.scrollableItemKey(grp.id)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(MaterialTheme.shapes.small)
                .toggleable(
                    value = isActive,
                    onValueChange = { isActive = it },
                    role = Role.Switch
                )
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            Text("Ciclo activo", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = isActive, onCheckedChange = null)
        }
    }
}

@Composable
fun GroupMembersPickerDialog(
    groupName: String,
    allCircuits: List<Circuit>,
    initialSelectedCodes: Set<String>,
    currentGroupId: String? = null,
    targetCycleId: String? = null,
    groups: List<ScheduleGroup> = emptyList(),
    cycles: List<RotationCycle> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initialSelectedCodes) }

    val effectiveCycleId = remember(targetCycleId, currentGroupId, cycles) {
        targetCycleId?.trim()?.takeIf { it.isNotEmpty() }
            ?: currentGroupId?.let { gid -> cycles.firstOrNull { gid in it.orderedGroupIds }?.id }
    }

    val membersByGroup = remember(groups, allCircuits) {
        groups.associate { grp ->
            val fromMemberCodes = grp.memberCodes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }
            val fromLegacy = allCircuits.filter { it.groupId == grp.id }.map { it.code.trim().uppercase() }
            grp.id to (fromMemberCodes + fromLegacy).toSet()
        }
    }

    val conflictGroupIds = remember(effectiveCycleId, currentGroupId, groups, cycles) {
        if (effectiveCycleId != null) {
            cycles.firstOrNull { it.id == effectiveCycleId }
                ?.orderedGroupIds
                ?.filter { it != currentGroupId }
                ?.toSet()
                .orEmpty()
        } else {
            val assignedToAnyCycle = cycles.flatMap { it.orderedGroupIds }.toSet()
            groups.map { it.id }
                .filter { it != currentGroupId && it !in assignedToAnyCycle }
                .toSet()
        }
    }

    val normalizedInitialSelected = remember(initialSelectedCodes) {
        initialSelectedCodes.map { it.trim().uppercase() }.toSet()
    }

    val availableCircuits = remember(allCircuits, currentGroupId, normalizedInitialSelected, groups, membersByGroup, conflictGroupIds) {
        if (groups.isEmpty()) {
            allCircuits.filter { c ->
                c.groupId == null ||
                    (currentGroupId != null && c.groupId == currentGroupId) ||
                    c.code.trim().uppercase() in normalizedInitialSelected
            }
        } else {
            val blockedCodes = conflictGroupIds.flatMap { membersByGroup[it].orEmpty() }.toSet()
            allCircuits.filter { c ->
                val norm = c.code.trim().uppercase()
                norm !in blockedCodes || norm in normalizedInitialSelected
            }
        }
    }

    val otherGroupsByCode = remember(availableCircuits, groups, cycles, currentGroupId, conflictGroupIds, membersByGroup) {
        buildMap<String, List<String>> {
            availableCircuits.forEach { c ->
                val norm = c.code.trim().uppercase()
                val labels = groups
                    .filter { grp ->
                        grp.id != currentGroupId &&
                            grp.id !in conflictGroupIds &&
                            norm in membersByGroup[grp.id].orEmpty()
                    }
                    .map { grp ->
                        val parentCycle = cycles.firstOrNull { grp.id in it.orderedGroupIds }
                        if (parentCycle != null) "${grp.name} (${parentCycle.name})" else grp.name
                    }
                if (labels.isNotEmpty()) {
                    put(norm, labels)
                }
            }
        }
    }

    val excludedCount = (allCircuits.size - availableCircuits.size).coerceAtLeast(0)
    val filtered = remember(search, availableCircuits) {
        if (search.isBlank()) availableCircuits
        else availableCircuits.filter {
            it.code.contains(search.trim(), ignoreCase = true) ||
                it.customName.contains(search.trim(), ignoreCase = true) ||
                it.comment.contains(search.trim(), ignoreCase = true)
        }
    }

    val scopeCycleName = effectiveCycleId?.let { id -> cycles.firstOrNull { it.id == id }?.name }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 460.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Circuitos de $groupName",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                CompactSearchBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Buscar circuito…",
                    modifier = Modifier.fillMaxWidth()
                )
                val remainingUnpicked = availableCircuits.count { c ->
                    selected.none { it.equals(c.code, ignoreCase = true) }
                }
                val summaryPrefix = if (scopeCycleName != null) {
                    "Disponibles en $scopeCycleName: $remainingUnpicked"
                } else {
                    "Disponibles: $remainingUnpicked"
                }
                val excludedSuffix = if (excludedCount > 0) {
                    if (scopeCycleName != null) " • Ocultos ($excludedCount ya en otro grupo de este ciclo)"
                    else " • Ocultos ($excludedCount ya en otros grupos sin ciclo)"
                } else {
                    ""
                }
                Text(
                    text = summaryPrefix + excludedSuffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (availableCircuits.isEmpty()) {
                    Text(
                        text = if (scopeCycleName != null) {
                            "Todos los circuitos ya están asignados a otros grupos dentro de $scopeCycleName."
                        } else {
                            "Todos los circuitos ya están asignados a otros grupos."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        items(filtered, key = { it.code }) { circuit ->
                            val isChecked = selected.any { it.equals(circuit.code, ignoreCase = true) }
                            val otherCycleLabels = otherGroupsByCode[circuit.code.trim().uppercase()].orEmpty()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .toggleable(
                                        value = isChecked,
                                        role = Role.Checkbox,
                                        onValueChange = { next ->
                                            selected = if (next) {
                                                selected + circuit.code
                                            } else {
                                                selected.filterNot { it.equals(circuit.code, ignoreCase = true) }.toSet()
                                            }
                                        }
                                    )
                                    .background(
                                        if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        else androidx.compose.ui.graphics.Color.Transparent
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = circuit.displayTitle(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (circuit.comment.isNotBlank()) {
                                        Text(
                                            text = circuit.comment,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (otherCycleLabels.isNotEmpty()) {
                                        Text(
                                            text = "En otro ciclo: ${otherCycleLabels.joinToString(" • ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancelar") }
                    TextButton(onClick = { onConfirm(selected) }) { Text("Aplicar (${selected.size})") }
                }
            }
        }
    }
}

@Composable
fun CircuitSelectorDialog(
    title: String,
    circuits: List<Circuit>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(search, circuits) {
        if (search.isBlank()) circuits
        else circuits.filter {
            it.code.contains(search.trim(), ignoreCase = true) ||
                it.customName.contains(search.trim(), ignoreCase = true) ||
                it.comment.contains(search.trim(), ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 460.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.padding(0.dp)
                    ) {
                        Text("Cerrar")
                    }
                }
                CompactSearchBar(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Buscar código o nombre…",
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(filtered, key = { it.code }) { circuit ->
                        val isSelected = circuit.code.equals(selectedCode, ignoreCase = true)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .selectable(
                                    selected = isSelected,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(circuit.code) }
                                )
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                    else androidx.compose.ui.graphics.Color.Transparent
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = circuit.displayTitle(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (circuit.comment.isNotBlank()) {
                                    Text(
                                        text = circuit.comment,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
