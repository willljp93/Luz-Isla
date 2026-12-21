package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.ScheduleEngine
import com.example.sync.CircuitIdentityDiff
import com.example.sync.CircuitRenameDiff
import com.example.sync.CircuitScheduleDiff
import com.example.sync.ConfigChangeSummary
import com.example.ui.theme.LocalElectricStatusColors
import com.example.ui.theme.LocalLiteMode
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConfigChangeSummarySheet(
    summary: ConfigChangeSummary,
    use24h: Boolean,
    zoneId: ZoneId,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val statusColors = LocalElectricStatusColors.current

    val liteMode = LocalLiteMode.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = if (liteMode) 0.dp else 1.dp,
        scrimColor = if (liteMode) Color.Black.copy(alpha = 0.72f) else androidx.compose.material3.BottomSheetDefaults.ScrimColor,
        modifier = Modifier.testTag("config_change_summary_sheet")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusColors.serviceContainer
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = statusColors.service,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Resumen de cambios",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = summary.versionTransitionLabel(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("config_change_version_transition")
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("config_change_summary_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Cerrar resumen de cambios",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (summary.recordedAtMillis > 0L) {
                Text(
                    text = "Actualizado: ${ScheduleEngine.formatDateTimeReadable(summary.recordedAtMillis, use24h, zoneId)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val importantSchedules = summary.scheduleChangedCircuits.filter { it.isImportantForUser }
            val otherSchedules = summary.scheduleChangedCircuits.filterNot { it.isImportantForUser }
            val importantRenames = summary.renamedCircuits.filter { it.isImportantForUser }
            val otherRenames = summary.renamedCircuits.filterNot { it.isImportantForUser }
            val importantAdded = summary.addedCircuits.filter { it.isImportantForUser }
            val otherAdded = summary.addedCircuits.filterNot { it.isImportantForUser }
            val importantRemoved = summary.removedCircuits.filter { it.isImportantForUser }
            val otherRemoved = summary.removedCircuits.filterNot { it.isImportantForUser }

            val hasImportantSection = importantSchedules.isNotEmpty() ||
                importantRenames.isNotEmpty() ||
                importantAdded.isNotEmpty() ||
                importantRemoved.isNotEmpty()

            if (hasImportantSection) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("config_change_important_section")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Home,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Tu vivienda y favoritos afectados",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        importantSchedules.forEach { diff ->
                            ScheduleDiffItemRow(diff = diff, highlightImportant = true)
                        }
                        importantRenames.forEach { rename ->
                            RenameDiffItemRow(diff = rename)
                        }
                        importantAdded.forEach { item ->
                            IdentityDiffItemRow(diff = item, added = true)
                        }
                        importantRemoved.forEach { item ->
                            IdentityDiffItemRow(diff = item, added = false)
                        }
                    }
                }
            }

            if (otherSchedules.isNotEmpty()) {
                val count = otherSchedules.size
                DiffSectionBlock(
                    title = if (count == 1) "1 circuito con horario nuevo" else "$count circuitos con horario nuevo",
                    icon = Icons.Filled.Schedule,
                    accent = MaterialTheme.colorScheme.primary
                ) {
                    otherSchedules.forEach { diff ->
                        ScheduleDiffItemRow(diff = diff, highlightImportant = false)
                    }
                }
            }

            if (otherRenames.isNotEmpty()) {
                val count = otherRenames.size
                DiffSectionBlock(
                    title = if (count == 1) "1 circuito renombrado" else "$count circuitos renombrados",
                    icon = Icons.Filled.Edit,
                    accent = MaterialTheme.colorScheme.secondary
                ) {
                    otherRenames.forEach { rename ->
                        RenameDiffItemRow(diff = rename)
                    }
                }
            }

            if (otherAdded.isNotEmpty()) {
                val count = otherAdded.size
                DiffSectionBlock(
                    title = if (count == 1) "1 circuito nuevo" else "$count circuitos nuevos",
                    icon = Icons.Filled.AddCircleOutline,
                    accent = statusColors.service
                ) {
                    otherAdded.forEach { item ->
                        IdentityDiffItemRow(diff = item, added = true)
                    }
                }
            }

            if (otherRemoved.isNotEmpty()) {
                val count = otherRemoved.size
                DiffSectionBlock(
                    title = if (count == 1) "1 circuito eliminado" else "$count circuitos eliminados",
                    icon = Icons.Filled.RemoveCircleOutline,
                    accent = MaterialTheme.colorScheme.error
                ) {
                    otherRemoved.forEach { item ->
                        IdentityDiffItemRow(diff = item, added = false)
                    }
                }
            }

            if (summary.generalNotes.isNotEmpty()) {
                DiffSectionBlock(
                    title = "Notas generales",
                    icon = Icons.Filled.Info,
                    accent = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    summary.generalNotes.forEach { note ->
                        Text(
                            text = "• $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Button(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("config_change_summary_ok")
            ) {
                Text("Entendido")
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DiffSectionBlock(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleDiffItemRow(
    diff: CircuitScheduleDiff,
    highlightImportant: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (highlightImportant) {
                ImportantCircuitPill(isPrimaryHome = diff.isPrimaryHome)
            }
            if (diff.displayName.isNotBlank()) {
                Text(
                    text = "${diff.code} (${diff.displayName})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = diff.summaryText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RenameDiffItemRow(diff: CircuitRenameDiff) {
    val before = diff.previousName.ifBlank { "sin nombre" }
    val after = diff.newName.ifBlank { "sin nombre" }
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (diff.isImportantForUser) {
            ImportantCircuitPill(isPrimaryHome = diff.isPrimaryHome)
        }
        Text(
            text = "${diff.code}: «$after» (antes «$before»)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun IdentityDiffItemRow(
    diff: CircuitIdentityDiff,
    added: Boolean
) {
    val namePart = diff.name.takeIf { it.isNotBlank() }?.let { " – $it" }.orEmpty()
    val groupPart = diff.groupLabel.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
    val prefix = if (added) "+" else "−"
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (diff.isImportantForUser) {
            ImportantCircuitPill(isPrimaryHome = diff.isPrimaryHome)
        }
        Text(
            text = "$prefix ${diff.code}$namePart$groupPart",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ImportantCircuitPill(isPrimaryHome: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = if (isPrimaryHome) Icons.Filled.Home else Icons.Filled.Star,
                contentDescription = if (isPrimaryHome) "Vivienda principal" else "Favorito",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (isPrimaryHome) "Vivienda" else "Favorito",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
