package com.example.ui.screens.circuits

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.Circuit
import com.example.domain.model.CyclePhaseMode
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.ui.components.CompactDialogTextField
import com.example.ui.components.CompactFormDialog
import com.example.ui.components.CompactSearchBar
import com.example.ui.components.DateSelectorField
import com.example.ui.components.ExpressiveDialogActionsRow
import com.example.ui.components.ExpressiveDialogShell
import com.example.ui.components.ExpressiveDialogTokens
import com.example.ui.components.SingleLineScrollableRow
import com.example.ui.components.TimeSelectorField
import com.example.ui.theme.asTabularNumeric
import com.example.ui.theme.expressiveHairlineBorder
import com.example.ui.theme.expressivePressScale
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun CycleEditorDialog(
    existing: RotationCycle?,
    duplicateTemplate: RotationCycle? = null,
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
        isActive: Boolean,
        phaseMode: CyclePhaseMode,
        customPhaseStepMinutes: Int?,
        customPhaseOffsetsMinutes: List<Int>
    ) -> Unit
) {
    val seedCycle = existing ?: duplicateTemplate
    val isDuplicating = existing == null && duplicateTemplate != null
    var name by remember {
        mutableStateOf(
            when {
                existing != null -> existing.name
                duplicateTemplate != null -> duplicateTemplate.name
                else -> ""
            }
        )
    }
    var description by remember { mutableStateOf(seedCycle?.description ?: "") }
    var svcH by remember { mutableStateOf(((seedCycle?.serviceDurationMinutes ?: 240) / 60).toString()) }
    var svcM by remember { mutableStateOf(((seedCycle?.serviceDurationMinutes ?: 240) % 60).toString()) }
    var outH by remember { mutableStateOf(((seedCycle?.outageDurationMinutes ?: 720) / 60).toString()) }
    var outM by remember { mutableStateOf(((seedCycle?.outageDurationMinutes ?: 720) % 60).toString()) }
    var refDate by remember {
        mutableStateOf(
            seedCycle?.let { Instant.ofEpochMilli(it.referenceEpochMillis).atZone(zoneId).toLocalDate() }
                ?: LocalDate.now(zoneId)
        )
    }
    var refMinute by remember {
        mutableIntStateOf(
            seedCycle?.let {
                val lt = Instant.ofEpochMilli(it.referenceEpochMillis).atZone(zoneId).toLocalTime()
                lt.hour * 60 + lt.minute
            } ?: 0
        )
    }
    var orderedGroupIds by remember { mutableStateOf(seedCycle?.orderedGroupIds ?: emptyList()) }
    var phaseMode by remember { mutableStateOf(seedCycle?.phaseMode ?: CyclePhaseMode.AUTOMATIC) }
    var customStepText by remember {
        mutableStateOf((seedCycle?.customPhaseStepMinutes ?: 60).toString())
    }
    // Desfase exacto por grupo (minutos desde el inicio del ciclo). Se siembra
    // del ciclo guardado o del phaseOffset que ya trae cada grupo, para no
    // pisar un 6x6 escalonado al abrir el editor.
    var customOffsets by remember {
        mutableStateOf(
            (seedCycle?.orderedGroupIds ?: emptyList()).mapIndexed { idx, gid ->
                gid to (seedCycle?.customPhaseOffsetsMinutes?.getOrNull(idx)
                    ?: groups.firstOrNull { it.id == gid }?.phaseOffsetMinutes
                    ?: (idx * (seedCycle?.customPhaseStepMinutes ?: 60))).toString()
            }.toMap()
        )
    }
    var isActive by remember {
        mutableStateOf(
            when {
                isDuplicating -> false
                existing != null -> existing.isActive
                else -> true
            }
        )
    }

    val svcTotal = ((svcH.toIntOrNull() ?: 0) * 60 + (svcM.toIntOrNull() ?: 0)).coerceAtLeast(15)
    val outTotal = ((outH.toIntOrNull() ?: 0) * 60 + (outM.toIntOrNull() ?: 0)).coerceAtLeast(15)
    val totalCycle = svcTotal + outTotal
    val customStep = (customStepText.toIntOrNull() ?: 60).coerceAtLeast(0)
    val isCustomPhase = phaseMode == CyclePhaseMode.CUSTOM
    val maxGroups = if (isCustomPhase) {
        if (customStep <= 0) orderedGroupIds.size.coerceAtLeast(1)
        else (totalCycle / customStep).coerceAtLeast(1)
    } else {
        (totalCycle / svcTotal).coerceAtLeast(1)
    }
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
        title = when {
            existing != null -> "Editar ciclo"
            isDuplicating -> "Duplicar ciclo"
            else -> "Nuevo ciclo rotativo"
        },
        subtitle = if (isDuplicating) "Copia independiente (arranca inactiva)" else "Rotación modular por turnos",
        icon = Icons.Filled.Autorenew,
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
                isActive,
                phaseMode,
                if (isCustomPhase) customStep else null,
                if (isCustomPhase) {
                    orderedGroupIds.mapIndexed { idx, gid ->
                        (customOffsets[gid]?.toIntOrNull() ?: (idx * customStep)).coerceAtLeast(0)
                    }
                } else {
                    emptyList()
                }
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

        Text(
            text = "Desfase entre grupos",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !isCustomPhase,
                onClick = { phaseMode = CyclePhaseMode.AUTOMATIC },
                label = { Text("Automático") }
            )
            FilterChip(
                selected = isCustomPhase,
                onClick = {
                    if (!isCustomPhase) {
                        // Al pasar a personalizado se siembra desde el desfase
                        // actual de cada grupo, no desde índice * servicio.
                        customOffsets = orderedGroupIds.mapIndexed { idx, gid ->
                            gid to (customOffsets[gid]
                                ?: groups.firstOrNull { it.id == gid }?.phaseOffsetMinutes?.toString()
                                ?: (idx * customStep).toString())
                        }.toMap()
                    }
                    phaseMode = CyclePhaseMode.CUSTOM
                },
                label = { Text("Personalizado") }
            )
        }
        if (isCustomPhase) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactDialogTextField(
                    value = customStepText,
                    onValueChange = { customStepText = it.filter { ch -> ch.isDigit() } },
                    label = "Minutos entre grupos",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        customOffsets = orderedGroupIds.mapIndexed { idx, gid ->
                            gid to (idx * customStep).toString()
                        }.toMap()
                    }
                ) {
                    Text("Aplicar paso a todos")
                }
            }
            Text(
                text = "El paso es la base; puedes ajustar el desfase exacto de cada grupo abajo (ej. un salto mayor donde lo publique la Empresa Eléctrica).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Live mathematical calculation banner
        Surface(
            shape = ExpressiveDialogTokens.SectionCardShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = expressiveHairlineBorder(color = MaterialTheme.colorScheme.primary, alpha = 0.28f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isCustomPhase) {
                        "Desfase personalizado: ${orderedGroupIds.size} grupo(s) escalonado(s), sin ajustar la afectación"
                    } else {
                        "Capacidad calculada: admite hasta $maxGroups grupo(s) por rotación"
                    },
                    style = MaterialTheme.typography.labelMedium.asTabularNumeric(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = when {
                        isCustomPhase ->
                            "Cada grupo entra según su desfase (paso base de $customStep min). La afectación se mantiene en ${outTotal / 60}h ${outTotal % 60}m aunque los servicios se solapen."
                        orderedGroupIds.size > maxGroups ->
                            "Seleccionaste ${orderedGroupIds.size} grupos: la afectación se ajustará automáticamente a ${((orderedGroupIds.size - 1) * svcTotal) / 60}h para respetar el orden sin solapamientos."
                        else ->
                            "Cada grupo entra inmediatamente cuando finaliza el anterior (+${svcTotal / 60}h ${svcTotal % 60}m entre turnos)."
                    },
                    style = MaterialTheme.typography.bodySmall.asTabularNumeric(),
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
                val offsetMin = if (isCustomPhase) {
                    customOffsets[gid]?.toIntOrNull() ?: (idx * customStep)
                } else {
                    idx * svcTotal
                }
                Surface(
                    shape = ExpressiveDialogTokens.SectionCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = expressiveHairlineBorder(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Turno ${idx + 1}: ${grp?.name ?: gid}",
                                    style = MaterialTheme.typography.bodyMedium.asTabularNumeric(),
                                    fontWeight = FontWeight.SemiBold,
                                    softWrap = true
                                )
                                Text(
                                    text = "Desfase: +${offsetMin / 60}h ${offsetMin % 60}m",
                                    style = MaterialTheme.typography.labelMedium.asTabularNumeric(),
                                    color = MaterialTheme.colorScheme.primary,
                                    softWrap = true
                                )
                            }
                            val removeInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = { orderedGroupIds = orderedGroupIds.filterNot { it == gid } },
                                interactionSource = removeInteraction,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .expressivePressScale(removeInteraction)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Quitar grupo", modifier = Modifier.size(18.dp))
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isCustomPhase) {
                                CompactDialogTextField(
                                    value = customOffsets[gid] ?: offsetMin.toString(),
                                    onValueChange = { raw ->
                                        customOffsets = customOffsets + (gid to raw.filter { it.isDigit() })
                                    },
                                    label = "Desfase (min)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.width(132.dp)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            val upInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val list = orderedGroupIds.toMutableList()
                                        val item = list.removeAt(idx)
                                        list.add(idx - 1, item)
                                        orderedGroupIds = list
                                    }
                                },
                                enabled = idx > 0,
                                interactionSource = upInteraction,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .expressivePressScale(upInteraction, enabled = idx > 0)
                            ) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Subir turno", modifier = Modifier.size(18.dp))
                            }
                            val downInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = {
                                    if (idx < orderedGroupIds.lastIndex) {
                                        val list = orderedGroupIds.toMutableList()
                                        val item = list.removeAt(idx)
                                        list.add(idx + 1, item)
                                        orderedGroupIds = list
                                    }
                                },
                                enabled = idx < orderedGroupIds.lastIndex,
                                interactionSource = downInteraction,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .expressivePressScale(downInteraction, enabled = idx < orderedGroupIds.lastIndex)
                            ) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = "Bajar turno", modifier = Modifier.size(18.dp))
                            }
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
                shape = ExpressiveDialogTokens.SectionCardShape,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                border = expressiveHairlineBorder(color = MaterialTheme.colorScheme.error, alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        onClick = {
                            if (grp.id !in customOffsets) {
                                val nextOffset = (orderedGroupIds.mapNotNull { customOffsets[it]?.toIntOrNull() }
                                    .maxOrNull() ?: -customStep) + customStep
                                customOffsets = customOffsets + (grp.id to nextOffset.coerceAtLeast(0).toString())
                            }
                            orderedGroupIds = orderedGroupIds + grp.id
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(grp.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.scrollableItemKey(grp.id)
                    )
                }
            }
        }

        val activeInteraction = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(ExpressiveDialogTokens.FieldShape)
                .expressivePressScale(activeInteraction, pressedScale = 0.99f)
                .toggleable(
                    value = isActive,
                    onValueChange = { isActive = it },
                    role = Role.Switch,
                    interactionSource = activeInteraction,
                    indication = ripple(bounded = true)
                )
                .padding(horizontal = 6.dp, vertical = 4.dp)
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

    ExpressiveDialogShell(
        title = "Circuitos de $groupName",
        subtitle = scopeCycleName?.let { "Ciclo: $it" } ?: "Grupo sin ciclo asignado",
        icon = Icons.Filled.GroupAdd,
        maxWidth = 480.dp,
        scrollableBody = false,
        onDismiss = onDismiss,
        actions = {
            ExpressiveDialogActionsRow(
                dismissLabel = "Cancelar",
                onDismiss = onDismiss,
                confirmLabel = "Aplicar (${selected.size})",
                onConfirm = { onConfirm(selected) }
            )
        }
    ) {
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
            style = MaterialTheme.typography.labelSmall.asTabularNumeric(),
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
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                items(
                    items = filtered,
                    key = { it.code },
                    contentType = { "cycle_circuit_row" }
                ) { circuit ->
                    val isChecked = selected.any { it.equals(circuit.code, ignoreCase = true) }
                    val otherCycleLabels = otherGroupsByCode[circuit.code.trim().uppercase()].orEmpty()
                    val rowInteraction = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .expressivePressScale(rowInteraction, pressedScale = 0.985f)
                            .toggleable(
                                value = isChecked,
                                role = Role.Checkbox,
                                interactionSource = rowInteraction,
                                indication = ripple(bounded = true),
                                onValueChange = { next ->
                                    selected = if (next) {
                                        selected + circuit.code
                                    } else {
                                        selected.filterNot { it.equals(circuit.code, ignoreCase = true) }.toSet()
                                    }
                                }
                            )
                            .background(
                                if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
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

    ExpressiveDialogShell(
        title = title,
        icon = Icons.Filled.Bolt,
        maxWidth = 480.dp,
        scrollableBody = false,
        onDismiss = onDismiss,
        actions = {
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                val closeInteraction = remember { MutableInteractionSource() }
                TextButton(
                    onClick = onDismiss,
                    interactionSource = closeInteraction,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .expressivePressScale(closeInteraction)
                ) {
                    Text("Cerrar")
                }
            }
        }
    ) {
        CompactSearchBar(
            query = search,
            onQueryChange = { search = it },
            placeholder = "Buscar código o nombre…",
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
        ) {
            items(
                items = filtered,
                key = { it.code },
                contentType = { "group_circuit_row" }
            ) { circuit ->
                val isSelected = circuit.code.equals(selectedCode, ignoreCase = true)
                val rowInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .expressivePressScale(rowInteraction, pressedScale = 0.985f)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            interactionSource = rowInteraction,
                            indication = ripple(bounded = true),
                            onClick = { onSelect(circuit.code) }
                        )
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.44f)
                            else Color.Transparent
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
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
