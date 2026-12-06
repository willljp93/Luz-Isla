package com.example.ui.screens.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.repository.ImportMergeMode
import com.example.domain.engine.ScheduleEngine
import com.example.sync.AppUpdateService
import com.example.sync.SunriseSunsetService
import com.example.transfer.ConfigCodec
import com.example.transfer.Sha256Status
import com.example.ui.components.ExpressiveDialogActionsRow
import com.example.ui.components.ExpressiveDialogShell
import com.example.ui.components.ExpressiveDialogTokens
import com.example.ui.components.ExpressiveOutlinedActionButton
import com.example.ui.components.ExpressivePrimaryButton
import com.example.ui.components.PreferenceRadioCard
import com.example.ui.components.TimeSelectorField
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalElectricStatusColors
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LuzIslaExpressiveShapes
import com.example.ui.theme.LuzIslaMotion
import com.example.ui.theme.asTabularNumeric
import com.example.ui.theme.expressiveHairlineBorder
import com.example.ui.theme.expressivePressScale
import java.time.ZoneId

@Composable
fun ExportConfigDialog(
    bundle: ExportBundle,
    use24h: Boolean,
    zoneId: ZoneId,
    onCopyCode: (String) -> Unit,
    onShareCode: (String) -> Unit,
    onSaveJson: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ExpressiveDialogShell(
        title = "Exportación generada",
        subtitle = "Versión ${bundle.configVersionName} · Generado: ${ScheduleEngine.formatDateTimeReadable(bundle.generatedAtMillis, use24h, zoneId)}",
        icon = Icons.Filled.Share,
        dialogTag = "export_config_dialog",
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
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .expressivePressScale(closeInteraction)
                ) {
                    Text("Cerrar", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = ExpressiveDialogTokens.SectionCardShape,
            border = expressiveHairlineBorder(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Text(
                    text = "Código alfanumérico (${bundle.alphanumericCode.length} caracteres)",
                    style = MaterialTheme.typography.labelMedium.asTabularNumeric(),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = bundle.alphanumericCode.take(220) + if (bundle.alphanumericCode.length > 220) "…" else "",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpressiveOutlinedActionButton(
                label = "Copiar",
                icon = Icons.Filled.ContentCopy,
                onClick = { onCopyCode(bundle.alphanumericCode) },
                modifier = Modifier.weight(1f)
            )
            ExpressiveOutlinedActionButton(
                label = "Compartir",
                icon = Icons.Filled.Share,
                onClick = { onShareCode(bundle.alphanumericCode) },
                modifier = Modifier.weight(1f)
            )
        }
        ExpressivePrimaryButton(
            label = "Guardar archivo JSON",
            icon = Icons.Filled.FileDownload,
            onClick = { onSaveJson("luz_isla_config_${bundle.configVersionName}.json") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportReviewDialog(
    review: PendingImportReview,
    use24h: Boolean,
    zoneId: ZoneId,
    onConfirm: (ImportMergeMode, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val s = review.summary
    val isUrlSync = review.origin == ImportOrigin.URL_SYNC
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val statusColors = LocalElectricStatusColors.current

    var selectedMode by remember(review) { mutableStateOf(ImportMergeMode.MERGE_KEEP_PERSONAL) }
    var replaceNamesAndDescriptions by remember(review) {
        mutableStateOf(review.initialReplaceNamesAndDescriptions)
    }
    var includePersonal by remember(review) { mutableStateOf(false) }

    val generatedReadable = remember(s.generatedAtIso, use24h, zoneId) {
        ConfigCodec.parseGeneratedAtMillis(s.generatedAtIso)?.let {
            ScheduleEngine.formatDateTimeReadable(it, use24h, zoneId)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            border = expressiveHairlineBorder(alpha = 0.85f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .widthIn(max = 520.dp)
                .testTag("import_review_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = LuzIslaExpressiveShapes.SquircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isUrlSync) Icons.Filled.CloudSync else Icons.Filled.FileDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isUrlSync) "Resumen de sincronización" else "Resumen de importación",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "${s.sourceName} · v${s.displayVersion}",
                            style = MaterialTheme.typography.labelLarge.asTabularNumeric(),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (generatedReadable != null) {
                            Text(
                                text = "Generado: $generatedReadable",
                                style = MaterialTheme.typography.labelSmall.asTabularNumeric(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ReviewSemanticBadge(
                            label = if (isUrlSync) "Fuente URL (HTTPS)" else "Archivo JSON / Código",
                            icon = if (isUrlSync) Icons.Filled.CloudSync else Icons.Filled.FileDownload,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (review.isSameAsRemote) {
                            ReviewSemanticBadge(
                                label = "Misma versión instalada",
                                icon = Icons.Filled.Info,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.testTag("import_review_same_version_badge")
                            )
                        }
                    }

                    // Tarjeta resumen tonal con conteos numéricos tabulares
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = expressiveHairlineBorder(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_review_summary_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ReviewCountPill("Circuitos", s.circuitCount)
                                ReviewCountPill("Ciclos", s.cycleCount)
                                ReviewCountPill("Grupos", s.groupCount)
                                ReviewCountPill("Fijos", s.fixedRuleCount)
                                ReviewCountPill("Por fecha", s.forecastCount)
                                ReviewCountPill("Excepciones", s.exceptionCount)
                                ReviewCountPill("Relaciones", s.relationCount)
                            }

                            val integritySpec = when (s.sha256Status) {
                                Sha256Status.VERIFIED -> ReviewIntegritySpec(
                                    text = "Integridad SHA-256 verificada (valida contenido, no autoría)",
                                    bg = statusColors.serviceContainer.copy(alpha = 0.65f),
                                    fg = statusColors.onServiceContainer,
                                    icon = Icons.Filled.Verified
                                )
                                Sha256Status.MISSING -> ReviewIntegritySpec(
                                    text = "Sin SHA-256: formato anterior o edición manual (integridad no verificada)",
                                    bg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                                    fg = MaterialTheme.colorScheme.onTertiaryContainer,
                                    icon = Icons.Filled.Info
                                )
                                Sha256Status.MISMATCH_IGNORED -> ReviewIntegritySpec(
                                    text = "ALERTA: El SHA-256 no coincide. Confirmado manualmente bajo tu responsabilidad.",
                                    bg = MaterialTheme.colorScheme.errorContainer,
                                    fg = MaterialTheme.colorScheme.onErrorContainer,
                                    icon = Icons.Filled.Warning
                                )
                            }
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = integritySpec.bg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = integritySpec.icon,
                                        contentDescription = null,
                                        tint = integritySpec.fg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = integritySpec.text,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = integritySpec.fg,
                                        fontWeight = if (s.sha256Status == Sha256Status.MISMATCH_IGNORED) {
                                            FontWeight.SemiBold
                                        } else {
                                            FontWeight.Medium
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "¿Cómo deseas aplicar esta configuración?",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PreferenceRadioCard(
                            title = "Combinar (conservar mis datos)",
                            subtitle = "Actualiza horarios remotos y añade nuevos circuitos conservando tus ediciones locales",
                            icon = Icons.AutoMirrored.Filled.MergeType,
                            selected = selectedMode == ImportMergeMode.MERGE_KEEP_PERSONAL,
                            onClick = { selectedMode = ImportMergeMode.MERGE_KEEP_PERSONAL },
                            modifier = Modifier.testTag("import_review_mode_merge")
                        )
                        PreferenceRadioCard(
                            title = "Reemplazar solo configuración",
                            subtitle = "Sustituye programación, grupos y ciclos; conserva tus favoritos y vivienda principal",
                            icon = Icons.Filled.Sync,
                            selected = selectedMode == ImportMergeMode.REPLACE_SCHEDULE_KEEP_PERSONAL,
                            onClick = { selectedMode = ImportMergeMode.REPLACE_SCHEDULE_KEEP_PERSONAL },
                            modifier = Modifier.testTag("import_review_mode_replace_config")
                        )
                        PreferenceRadioCard(
                            title = "Reemplazar todo",
                            subtitle = "Sobrescribe programación, favoritos, vivienda principal, nombres y descripciones",
                            icon = Icons.Filled.RestartAlt,
                            selected = selectedMode == ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL,
                            onClick = { selectedMode = ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL },
                            modifier = Modifier.testTag("import_review_mode_replace_all")
                        )
                    }

                    AnimatedVisibility(
                        visible = selectedMode != ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL,
                        enter = expandVertically(LuzIslaMotion.spatialSpring(motionEnabled)) +
                            fadeIn(LuzIslaMotion.effectTween(motionEnabled, 180)),
                        exit = shrinkVertically(LuzIslaMotion.snappySpring(motionEnabled)) +
                            fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140))
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = expressiveHairlineBorder(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                        .toggleable(
                                            value = replaceNamesAndDescriptions,
                                            onValueChange = { replaceNamesAndDescriptions = it },
                                            role = Role.Switch
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("import_review_replace_names_switch")
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "Reemplazar nombres y descripciones personalizadas",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (replaceNamesAndDescriptions) {
                                                "Usa los nombres y descripciones predeterminadas de esta configuración (mantiene favoritos)"
                                            } else {
                                                "Conserva tus nombres y descripciones personalizadas locales"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(checked = replaceNamesAndDescriptions, onCheckedChange = null)
                                }

                                if (s.includesPersonalData) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 52.dp)
                                            .clip(MaterialTheme.shapes.medium)
                                            .toggleable(
                                                value = includePersonal,
                                                onValueChange = { includePersonal = it },
                                                role = Role.Switch
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp)
                                            .testTag("import_review_include_personal_switch")
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = "Importar también favoritos y vivienda principal",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Aplica también los circuitos marcados como favoritos en el archivo",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Switch(checked = includePersonal, onCheckedChange = null)
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Se guardará un respaldo automático de tu configuración actual antes de aplicar los cambios.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val cancelInteraction = remember { MutableInteractionSource() }
                    TextButton(
                        onClick = onDismiss,
                        interactionSource = cancelInteraction,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .expressivePressScale(cancelInteraction)
                            .testTag("import_review_cancel_button")
                    ) {
                        Text("Cancelar", maxLines = 1, softWrap = false)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val confirmInteraction = remember { MutableInteractionSource() }
                    val isReplaceAll = selectedMode == ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL
                    Button(
                        onClick = {
                            if (isReplaceAll) {
                                onConfirm(ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL, true, true)
                            } else {
                                onConfirm(selectedMode, includePersonal, replaceNamesAndDescriptions)
                            }
                        },
                        interactionSource = confirmInteraction,
                        colors = if (isReplaceAll) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .expressivePressScale(confirmInteraction)
                            .testTag("import_review_confirm_button")
                    ) {
                        Text(
                            text = if (isReplaceAll) "Reemplazar todo" else "Aplicar cambios",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewCountPill(label: String, count: Int) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium.asTabularNumeric(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReviewSemanticBadge(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private data class ReviewIntegritySpec(
    val text: String,
    val bg: androidx.compose.ui.graphics.Color,
    val fg: androidx.compose.ui.graphics.Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModifiedJsonWarningDialog(
    warning: PendingModifiedImportWarning,
    onContinueAnyway: () -> Unit,
    onCancel: () -> Unit
) {
    ExpressiveDialogShell(
        title = "Archivo modificado o dañado",
        subtitle = "Verificación de integridad SHA-256",
        icon = Icons.Filled.Warning,
        isDestructive = true,
        dialogTag = "modified_json_warning_dialog",
        onDismiss = onCancel,
        actions = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ExpressiveOutlinedActionButton(
                    label = "Revisar bajo mi responsabilidad",
                    isDestructive = true,
                    onClick = onContinueAnyway,
                    modifier = Modifier.testTag("modified_json_confirm_anyway_button")
                )
                ExpressivePrimaryButton(
                    label = "Cancelar",
                    onClick = onCancel,
                    modifier = Modifier.testTag("modified_json_cancel_button")
                )
            }
        }
    ) {
        Surface(
            shape = ExpressiveDialogTokens.SectionCardShape,
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
            border = expressiveHairlineBorder(color = MaterialTheme.colorScheme.error, alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = warning.errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
        Text(
            text = "Si editaste el archivo manualmente, puedes continuar bajo tu responsabilidad. Recuerda que SHA-256 solo verifica que el archivo no haya cambiado, no autentica quién lo creó.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun DayNightTimeDialog(
    isAutoMode: Boolean,
    isSyncing: Boolean,
    statusMessage: String,
    cachedDate: String,
    initialSunriseMinutes: Int,
    initialSunsetMinutes: Int,
    use24h: Boolean,
    onSyncNow: () -> Unit,
    onSelectAuto: () -> Unit,
    onSaveManual: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var autoSelected by remember(isAutoMode) { mutableStateOf(isAutoMode) }
    var sunrise by remember(initialSunriseMinutes) { mutableIntStateOf(initialSunriseMinutes) }
    var sunset by remember(initialSunsetMinutes) { mutableIntStateOf(initialSunsetMinutes) }

    LaunchedEffect(initialSunriseMinutes, initialSunsetMinutes) {
        sunrise = initialSunriseMinutes
        sunset = initialSunsetMinutes
    }

    ExpressiveDialogShell(
        title = "Horario de día y noche",
        subtitle = "Amanecer y atardecer para degradados solares",
        icon = Icons.Filled.WbSunny,
        dialogTag = "day_night_time_dialog",
        onDismiss = onDismiss,
        actions = {
            ExpressiveDialogActionsRow(
                dismissLabel = "Cancelar",
                onDismiss = onDismiss,
                confirmLabel = if (autoSelected) "Usar Automático" else "Guardar Manual",
                confirmTag = "solar_dialog_confirm_button",
                onConfirm = {
                    if (autoSelected) {
                        onSelectAuto()
                    } else {
                        onSaveManual(sunrise, sunset)
                    }
                }
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = autoSelected,
                onClick = { autoSelected = true },
                leadingIcon = {
                    Icon(Icons.Filled.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Automático", maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 42.dp)
                    .testTag("solar_mode_auto_chip")
            )
            FilterChip(
                selected = !autoSelected,
                onClick = { autoSelected = false },
                leadingIcon = {
                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Manual", maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 42.dp)
                    .testTag("solar_mode_manual_chip")
            )
        }

        Surface(
            shape = ExpressiveDialogTokens.SectionCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = expressiveHairlineBorder(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (autoSelected) {
                        "Sincronización automática · ${SunriseSunsetService.DEFAULT_LOCATION_LABEL}"
                    } else {
                        "Modo manual activo: la sincronización automática no sobrescribirá tus horas."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = buildString {
                        append(statusMessage)
                        if (cachedDate.isNotBlank()) {
                            append(" • Caché: $cachedDate")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall.asTabularNumeric(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val syncInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    interactionSource = syncInteraction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .expressivePressScale(syncInteraction, enabled = !isSyncing)
                        .testTag("solar_dialog_sync_now_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSyncing) "Sincronizando…" else "Sincronizar ahora (Nueva Gerona)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        TimeSelectorField(
            label = "Amanecer (Inicio de día)",
            minuteOfDay = sunrise,
            use24h = use24h,
            onTimeSelected = { picked ->
                sunrise = picked.coerceIn(0, 1439)
                autoSelected = false
            },
            modifier = Modifier.fillMaxWidth()
        )

        TimeSelectorField(
            label = "Atardecer (Inicio de noche)",
            minuteOfDay = sunset,
            use24h = use24h,
            onTimeSelected = { picked ->
                sunset = picked.coerceIn(0, 1439)
                autoSelected = false
            },
            modifier = Modifier.fillMaxWidth()
        )

        val attrInteraction = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .expressivePressScale(attrInteraction, pressedScale = 0.985f)
                .clickable(
                    interactionSource = attrInteraction,
                    indication = ripple(bounded = true)
                ) {
                    runCatching { uriHandler.openUri(SunriseSunsetService.ATTRIBUTION_URL) }
                }
                .padding(horizontal = 6.dp, vertical = 8.dp)
                .testTag("solar_attribution_dialog_link")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Abrir sunrisesunset.io",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Datos astronómicos cortesía de sunrisesunset.io",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateFoundDialog(
    update: com.example.sync.UpdateCheckResult.UpdateAvailable,
    directDownloadEnabled: Boolean,
    onToggleDirectDownload: (Boolean) -> Unit,
    onDownloadDirect: (url: String, apkName: String) -> Unit,
    onOpenWeb: (url: String) -> Unit,
    onDismiss: () -> Unit
) {
    val hasDirectApk = update.preferredApkUrl.isNotBlank() &&
        (update.preferredApkName.endsWith(".apk", ignoreCase = true) ||
            update.preferredApkUrl.contains(".apk", ignoreCase = true))
    val useDirect = directDownloadEnabled && hasDirectApk
    val foundVersion = update.versionLabel.ifBlank { AppUpdateService.normalizeVersionLabel(update.latestTag) }
    val primaryAbiTag = remember { AppUpdateService.detectDeviceAbiTag(Build.SUPPORTED_ABIS?.toList().orEmpty()) }
    val titleJustRepeatsVersion = update.releaseTitle.isBlank() ||
        (foundVersion.isNotBlank() && update.releaseTitle.contains(foundVersion, ignoreCase = true)) ||
        (update.latestTag.isNotBlank() && update.releaseTitle.contains(update.latestTag, ignoreCase = true))

    ExpressiveDialogShell(
        title = "Actualización disponible",
        icon = Icons.Filled.SystemUpdate,
        dialogTag = "update_found_dialog",
        onDismiss = onDismiss,
        actions = {
            ExpressiveDialogActionsRow(
                dismissLabel = "Cerrar",
                onDismiss = onDismiss,
                dismissTag = "update_dialog_dismiss_button",
                confirmLabel = if (useDirect) "Descargar APK" else "Abrir en GitHub",
                confirmIcon = if (useDirect) Icons.Filled.Download else Icons.AutoMirrored.Filled.OpenInNew,
                confirmTag = "update_dialog_confirm_button",
                onConfirm = {
                    if (useDirect) {
                        onDownloadDirect(
                            update.preferredApkUrl,
                            update.preferredApkName.ifBlank { "LuzIsla-${update.latestTag}.apk" }
                        )
                    } else {
                        val url = if (directDownloadEnabled && update.preferredApkUrl.isNotBlank()) {
                            update.preferredApkUrl
                        } else {
                            update.releasePageUrl
                        }
                        onOpenWeb(url)
                    }
                    onDismiss()
                }
            )
        }
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (foundVersion.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("update_dialog_version_tag")
                ) {
                    Text(
                        text = foundVersion,
                        style = MaterialTheme.typography.labelSmall.asTabularNumeric(),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.testTag("update_dialog_abi_tag")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Sugerido: $primaryAbiTag",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        if (!titleJustRepeatsVersion) {
            Text(
                text = update.releaseTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (update.releaseNotes.isNotBlank()) {
            Surface(
                shape = ExpressiveDialogTokens.SectionCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = expressiveHairlineBorder(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = update.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        if (update.preferredApkName.isNotBlank()) {
            val apkVariant = AppUpdateService.extractApkVariantTag(update.preferredApkName, primaryAbiTag)
            val sizeLabel = if (update.apkSizeBytes > 0L) {
                val mb = update.apkSizeBytes / (1024f * 1024f)
                " (${String.format("%.1f", mb)} MB)"
            } else {
                ""
            }
            Text(
                text = "Paquete APK compatible: $apkVariant$sizeLabel",
                style = MaterialTheme.typography.labelSmall.asTabularNumeric(),
                color = MaterialTheme.colorScheme.primary
            )
        }

        val switchInteraction = remember { MutableInteractionSource() }
        Surface(
            shape = ExpressiveDialogTokens.SectionCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = expressiveHairlineBorder(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .expressivePressScale(switchInteraction, pressedScale = 0.988f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(ExpressiveDialogTokens.SectionCardShape)
                    .toggleable(
                        value = directDownloadEnabled,
                        interactionSource = switchInteraction,
                        indication = ripple(bounded = true),
                        onValueChange = onToggleDirectDownload,
                        role = Role.Switch
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("update_dialog_direct_download_switch")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Descargar sin abrir la web",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (directDownloadEnabled) {
                            "Descarga directa del APK en Descargas"
                        } else {
                            "Abrir página de GitHub en el navegador"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(checked = directDownloadEnabled, onCheckedChange = null)
            }
        }
    }
}
