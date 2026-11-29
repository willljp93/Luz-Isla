package com.example.ui.screens.circuits

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleType
import com.example.ui.components.CompactDialogSelectorButton
import com.example.ui.components.CompactDialogTextField
import com.example.ui.components.CompactFormDialog
import com.example.ui.components.DateSelectorField
import com.example.ui.components.SingleLineScrollableRow
import com.example.ui.components.TimeSelectorField
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun CircuitEditorDialog(
    existing: Circuit?,
    groups: List<ScheduleGroup>,
    onDismiss: () -> Unit,
    onRequestDelete: (() -> Unit)? = null,
    onSave: (
        code: String,
        customName: String,
        comment: String,
        groupId: String?,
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
    var groupId by remember { mutableStateOf(existing?.groupId) }
    var scheduleType by remember { mutableStateOf(existing?.scheduleType ?: ScheduleType.CUSTOM) }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }
    var isFavorite by remember { mutableStateOf(existing?.isFavorite ?: false) }
    var isPrimaryHome by remember { mutableStateOf(existing?.isPrimaryHome ?: false) }

    CompactFormDialog(
        title = if (existing == null) "Nuevo circuito" else "Editar ${existing.code}",
        dialogTag = "circuit_editor_dialog",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(code, name, comment, groupId, scheduleType, isActive, isFavorite, isPrimaryHome, existing == null)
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
            DialogSectionLabel("Grupo")
            SingleLineScrollableRow(
                spacing = 6.dp,
                selectedKey = groupId ?: "NONE"
            ) {
                FilterChip(
                    selected = groupId == null,
                    onClick = { groupId = null },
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
                        selected = groupId == grp.id,
                        onClick = {
                            groupId = grp.id
                            scheduleType = ScheduleType.ROTATING
                        },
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

        SwitchRow("Circuito activo", isActive) { isActive = it }
        SwitchRow("Favorito", isFavorite) { isFavorite = it }
        SwitchRow("Mi vivienda principal", isPrimaryHome) {
            isPrimaryHome = it
            if (it) isFavorite = true
        }
        if (existing != null && onRequestDelete != null) {
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onRequestDelete()
                },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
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
    allCircuits: List<Circuit>,
    initialMemberCodes: Set<String>,
    onDismiss: () -> Unit,
    onSave: (
        id: String?,
        name: String,
        description: String,
        selectedCircuitCodes: Set<String>
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var selectedCodes by remember { mutableStateOf(initialMemberCodes) }
    var showMemberPicker by remember { mutableStateOf(false) }

    CompactFormDialog(
        title = if (existing == null) "Nuevo grupo de circuitos" else "Editar grupo",
        dialogTag = "group_editor_dialog",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(existing?.id, name, description, selectedCodes)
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
        OutlinedButton(
            onClick = { showMemberPicker = true },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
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
    }

    if (showMemberPicker) {
        GroupMembersPickerDialog(
            groupName = name.ifBlank { "Grupo" },
            currentGroupId = existing?.id,
            allCircuits = allCircuits,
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

    CompactFormDialog(
        title = "Relación entre circuitos",
        dialogTag = "relation_editor_dialog",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                existing?.id,
                src,
                tgt,
                type,
                type != RelationType.INFORMATIVA && syncEnabled,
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
                "Dependiente: este circuito solo tiene servicio cuando el circuito referencia está con servicio."
            RelationType.PERSONALIZADA ->
                "Personalizada: sigue los cambios de estado del circuito referencia con tus propias notas descriptivas."
            RelationType.INFORMATIVA ->
                "Informativa: muestra la relación en el detalle del circuito sin cambiar su horario actual."
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = typeExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp)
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Switch
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
