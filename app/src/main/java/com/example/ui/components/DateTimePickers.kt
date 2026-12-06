package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.ScheduleEngine
import com.example.ui.theme.asTabularNumeric
import com.example.ui.theme.expressiveHairlineBorder
import com.example.ui.theme.expressivePressScale
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun DateSelectorField(
    label: String,
    date: LocalDate?,
    placeholder: String = "Seleccionar fecha",
    onDateSelected: (LocalDate) -> Unit,
    onClear: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = ExpressiveDialogTokens.FieldShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = expressiveHairlineBorder(alpha = 0.72f),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(ExpressiveDialogTokens.FieldShape)
            .expressivePressScale(interactionSource, pressedScale = 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true)
            ) { showPicker = true }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = if (onClear != null && date != null) 2.dp else 12.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CalendarToday,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = date?.let { ScheduleEngine.formatShortDate(it) } ?: placeholder,
                    style = MaterialTheme.typography.bodyMedium.asTabularNumeric(),
                    fontWeight = if (date != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (date != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onClear != null && date != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Quitar fecha",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

    if (showPicker) {
        MaterialDatePickerModal(
            initialDate = date ?: LocalDate.now(),
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                onDateSelected(picked)
                showPicker = false
            }
        )
    }
}

@Composable
fun TimeSelectorField(
    label: String,
    minuteOfDay: Int,
    use24h: Boolean,
    onTimeSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    val displayText = if (minuteOfDay == 1440) {
        if (use24h) "24:00" else "12:00 a. m. (fin)"
    } else {
        ScheduleEngine.formatMinuteOfDay(minuteOfDay, use24h)
    }

    Surface(
        shape = ExpressiveDialogTokens.FieldShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = expressiveHairlineBorder(alpha = 0.72f),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(ExpressiveDialogTokens.FieldShape)
            .expressivePressScale(interactionSource, pressedScale = 0.985f)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true)
            ) { showPicker = true }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AccessTime,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodyMedium.asTabularNumeric(),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showPicker) {
        val clamped = minuteOfDay.coerceIn(0, 1439)
        MaterialTimePickerModal(
            title = label,
            initialHour = clamped / 60,
            initialMinute = clamped % 60,
            use24h = use24h,
            onDismiss = { showPicker = false },
            onConfirm = { h, m ->
                onTimeSelected(h * 60 + m)
                showPicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialDatePickerModal(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val initialUtcMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = ExpressiveDialogTokens.ContainerShape,
        colors = DatePickerDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        confirmButton = {
            val confirmInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    val pickedMillis = datePickerState.selectedDateMillis
                    if (pickedMillis != null) {
                        val pickedDate = Instant.ofEpochMilli(pickedMillis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        onConfirm(pickedDate)
                    } else {
                        onDismiss()
                    }
                },
                interactionSource = confirmInteraction,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .expressivePressScale(confirmInteraction)
            ) {
                Text("Aceptar", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            val dismissInteraction = remember { MutableInteractionSource() }
            TextButton(
                onClick = onDismiss,
                interactionSource = dismissInteraction,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .expressivePressScale(dismissInteraction)
            ) {
                Text("Cancelar", maxLines = 1, softWrap = false)
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialTimePickerModal(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    use24h: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = use24h
    )

    ExpressiveDialogShell(
        title = title,
        subtitle = if (use24h) "Formato 24 horas" else "Formato 12 horas (AM/PM)",
        icon = Icons.Filled.AccessTime,
        dialogTag = "time_picker_dialog",
        onDismiss = onDismiss,
        actions = {
            ExpressiveDialogActionsRow(
                dismissLabel = "Cancelar",
                onDismiss = onDismiss,
                confirmLabel = "Aceptar",
                onConfirm = {
                    onConfirm(timePickerState.hour, timePickerState.minute)
                }
            )
        }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            TimePicker(state = timePickerState)
        }
    }
}
