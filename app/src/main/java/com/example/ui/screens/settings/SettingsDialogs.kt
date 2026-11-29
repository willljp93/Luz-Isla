package com.example.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.ImportMergeMode
import com.example.domain.engine.ScheduleEngine
import com.example.sync.AppUpdateService
import com.example.sync.SunriseSunsetService
import com.example.transfer.ConfigCodec
import com.example.transfer.Sha256Status
import com.example.ui.components.TimeSelectorField
import com.example.ui.theme.JetBrainsMonoFontFamily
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exportación generada (v${bundle.configVersionName})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Generado: ${ScheduleEngine.formatDateTimeReadable(bundle.generatedAtMillis, use24h, zoneId)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Código alfanumérico (${bundle.alphanumericCode.length} caracteres):",
                    style = MaterialTheme.typography.labelMedium
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = bundle.alphanumericCode.take(220) + if (bundle.alphanumericCode.length > 220) "…" else "",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopyCode(bundle.alphanumericCode) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copiar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { onShareCode(bundle.alphanumericCode) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Compartir", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
                Button(
                    onClick = { onSaveJson("luz_isla_config_${bundle.configVersionName}.json") },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Guardar archivo JSON", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
fun ImportReviewDialog(
    review: PendingImportReview,
    use24h: Boolean,
    zoneId: ZoneId,
    onConfirm: (ImportMergeMode, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val s = review.summary
    var includePersonal by remember { mutableStateOf(false) }
    val generatedReadable = remember(s.generatedAtIso, use24h, zoneId) {
        ConfigCodec.parseGeneratedAtMillis(s.generatedAtIso)?.let {
            ScheduleEngine.formatDateTimeReadable(it, use24h, zoneId)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resumen de importación") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Origen: ${s.sourceName} (v${s.displayVersion})", fontWeight = FontWeight.Bold)
                if (generatedReadable != null) {
                    Text(
                        text = "Fecha de exportación: $generatedReadable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("• Circuitos: ${s.circuitCount}")
                Text("• Ciclos: ${s.cycleCount} • Grupos: ${s.groupCount}")
                Text("• Horarios fijos: ${s.fixedRuleCount}")
                Text("• Horarios por fecha: ${s.forecastCount}")
                Text("• Excepciones: ${s.exceptionCount} • Relaciones: ${s.relationCount}")
                val (integrityText, integrityColor) = when (s.sha256Status) {
                    Sha256Status.VERIFIED ->
                        "Integridad SHA-256: Verificada correctamente (comprueba integridad, no autentica al autor)" to
                            MaterialTheme.colorScheme.primary
                    Sha256Status.MISSING ->
                        "Sin SHA-256: formato anterior o edición manual (integridad no verificada)" to
                            MaterialTheme.colorScheme.tertiary
                    Sha256Status.MISMATCH_IGNORED ->
                        "ALERTA: El SHA-256 no coincide con el archivo. Confirmado manualmente bajo tu responsabilidad." to
                            MaterialTheme.colorScheme.error
                }
                Text(
                    text = integrityText,
                    style = MaterialTheme.typography.bodySmall,
                    color = integrityColor,
                    fontWeight = if (s.sha256Status == Sha256Status.MISMATCH_IGNORED) FontWeight.SemiBold else FontWeight.Normal
                )
                if (s.includesPersonalData) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Importar también favoritos y nombres personales",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = includePersonal, onCheckedChange = { includePersonal = it })
                    }
                }
                Text(
                    text = "Se guardará un respaldo automático de tu configuración actual antes de aplicar los cambios.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    onClick = { onConfirm(ImportMergeMode.MERGE_KEEP_PERSONAL, includePersonal) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Combinar (conservar mis datos)")
                }
                OutlinedButton(
                    onClick = { onConfirm(ImportMergeMode.REPLACE_SCHEDULE_KEEP_PERSONAL, includePersonal) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reemplazar programación")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Cancelar")
                }
            }
        }
    )
}

@Composable
fun ModifiedJsonWarningDialog(
    warning: PendingModifiedImportWarning,
    onContinueAnyway: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = {
            Text(
                text = "Archivo modificado o dañado",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = warning.errorMessage,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Si editaste el archivo manualmente, puedes continuar bajo tu responsabilidad. Recuerda que SHA-256 solo verifica que el archivo no haya cambiado, no autentica quién lo creó.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onContinueAnyway,
                modifier = Modifier.testTag("modified_json_confirm_anyway_button")
            ) {
                Text("Revisar bajo mi responsabilidad")
            }
        },
        dismissButton = {
            Button(
                onClick = onCancel,
                modifier = Modifier.testTag("modified_json_cancel_button")
            ) {
                Text("Cancelar")
            }
        }
    )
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

    LaunchedEffect(initialSunriseMinutes, initialSunsetMinutes, isAutoMode) {
        if (isAutoMode) {
            sunrise = initialSunriseMinutes
            sunset = initialSunsetMinutes
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Horario de día y noche") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Configura cómo se determinan el amanecer y el atardecer para los degradados día/noche.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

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
                            .testTag("solar_mode_manual_chip")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                autoSelected = true
                                onSyncNow()
                            },
                            enabled = !isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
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
                            Text(if (isSyncing) "Sincronizando…" else "Sincronizar ahora (Nueva Gerona)")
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable {
                            runCatching { uriHandler.openUri(SunriseSunsetService.ATTRIBUTION_URL) }
                        }
                        .padding(vertical = 8.dp)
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
        },
        confirmButton = {
            Button(
                onClick = {
                    if (autoSelected) {
                        onSelectAuto()
                    } else {
                        onSaveManual(sunrise, sunset)
                    }
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.testTag("solar_dialog_confirm_button")
            ) {
                Text(
                    text = if (autoSelected) "Usar Automático" else "Guardar Manual",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", maxLines = 1, softWrap = false) }
        }
    )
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

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("update_found_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Actualización disponible",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (foundVersion.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.testTag("update_dialog_version_tag")
                        ) {
                            Text(
                                text = foundVersion,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.testTag("update_dialog_abi_tag")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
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
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .toggleable(
                                value = directDownloadEnabled,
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
        },
        confirmButton = {
            Button(
                onClick = {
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
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("update_dialog_confirm_button")
            ) {
                Icon(
                    imageVector = if (useDirect) Icons.Filled.Download else Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (useDirect) "Descargar APK" else "Abrir en GitHub",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("update_dialog_dismiss_button")
            ) {
                Text("Cerrar", maxLines = 1, softWrap = false)
            }
        }
    )
}
