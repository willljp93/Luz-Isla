package com.example.ui.screens.settings

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.ScheduleEngine
import com.example.domain.version.AppChangelogCatalog
import com.example.domain.version.AppCreditsInfo
import com.example.domain.version.AppVersionConfig
import com.example.domain.version.ChangelogCategory
import com.example.notifications.ScheduleNotificationManager
import com.example.sync.AppUpdateService
import com.example.sync.HttpsSyncManager
import com.example.sync.UpdateChannelStatus
import com.example.ui.components.IslaEmblemBadge
import com.example.ui.components.PreferenceGroupCard
import com.example.ui.components.PreferenceInsetDivider
import com.example.ui.components.PreferenceSectionHeader
import com.example.ui.components.PreferenceSwitchRow
import com.example.ui.theme.LocalElectricStatusColors
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.dataSyncDetailItems(
    state: SettingsUiState,
    activeZone: ZoneId,
    syncUrlInput: String,
    onSyncUrlChange: (String) -> Unit,
    autoSyncEnabled: Boolean,
    onAutoSyncChange: (Boolean) -> Unit,
    syncIntervalHours: Int,
    onSyncIntervalChange: (Int) -> Unit,
    onSaveSyncSettings: () -> Unit,
    onTriggerManualSync: () -> Unit
) {
    val p = state.prefs

    item(key = "sync_https_section") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Sincronización por URL (HTTPS)")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    OutlinedTextField(
                        value = syncUrlInput,
                        onValueChange = onSyncUrlChange,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        label = {
                            Text(
                                text = "URL HTTPS de la configuración JSON",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        placeholder = {
                            Text(
                                text = HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_url_input")
                    )
                    if (syncUrlInput.trim() != HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL) {
                        OutlinedButton(
                            onClick = { onSyncUrlChange(HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("sync_reset_default_url_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Usar URL GitHub predeterminada", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                PreferenceInsetDivider()

                PreferenceSwitchRow(
                    title = "Sincronización automática de URL",
                    subtitle = "Descarga actualizaciones de horarios en segundo plano según la frecuencia",
                    checked = autoSyncEnabled,
                    onCheckedChange = onAutoSyncChange
                )

                PreferenceInsetDivider()

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    val intervalOptions = listOf(
                        Triple(0, "Al abrir la app", Icons.Filled.Sync),
                        Triple(1, "Cada 1h", Icons.Filled.Schedule),
                        Triple(24, "Cada 24h", Icons.Filled.Update)
                    )
                    val selectedOption = intervalOptions.firstOrNull { it.first == syncIntervalHours } ?: intervalOptions.first()
                    var intervalExpanded by remember { mutableStateOf(false) }

                    ExposedDropdownMenuBox(
                        expanded = intervalExpanded,
                        onExpandedChange = { intervalExpanded = !intervalExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedOption.second,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text("Frecuencia de sincronización") },
                            leadingIcon = {
                                Icon(
                                    imageVector = selectedOption.third,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = intervalExpanded)
                            },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("sync_interval_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = intervalExpanded,
                            onDismissRequest = { intervalExpanded = false }
                        ) {
                            intervalOptions.forEach { (hrs, label, icon) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    leadingIcon = {
                                        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        onSyncIntervalChange(hrs)
                                        intervalExpanded = false
                                    },
                                    modifier = Modifier.testTag(
                                        if (hrs == 0) "sync_interval_app_open" else "sync_interval_${hrs}h"
                                    )
                                )
                            }
                        }
                    }

                    SettingsResponsiveButtonPair(
                        first = { btnMod ->
                            OutlinedButton(
                                onClick = onSaveSyncSettings,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = btnMod.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Guardar URL", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        },
                        second = { btnMod ->
                            Button(
                                onClick = onTriggerManualSync,
                                enabled = !state.isSyncing,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = btnMod
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("sync_now_button")
                            ) {
                                if (state.isSyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sincronizar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    )

                    val lastSyncStr = if (p.lastSyncEpochMillis > 0L) {
                        val remoteVerLabel = AppVersionConfig.formatConfigVersionDisplay(
                            numericVersion = p.lastRemoteConfigVersion,
                            versionName = p.lastRemoteConfigVersionName,
                            fallbackTimestampMillis = p.lastSyncEpochMillis
                        )
                        "Última descarga: ${ScheduleEngine.formatDateTimeReadable(p.lastSyncEpochMillis, p.use24HourFormat, activeZone)} • v$remoteVerLabel"
                    } else {
                        "Sin descargas recientes"
                    }
                    Text(
                        text = "$lastSyncStr\n${p.lastSyncStatus}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

fun LazyListScope.importExportDetailItems(
    state: SettingsUiState,
    includePersonalInExport: Boolean,
    onIncludePersonalChange: (Boolean) -> Unit,
    pasteCodeInput: String,
    onPasteCodeChange: (String) -> Unit,
    onGenerateExport: () -> Unit,
    onInspectCode: () -> Unit,
    onOpenJsonImport: () -> Unit,
    onRestoreBackup: () -> Unit
) {
    item(key = "export_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Exportar configuración")
            PreferenceGroupCard {
                PreferenceSwitchRow(
                    title = "Incluir mis favoritos, nombres y comentarios",
                    subtitle = "Añade tu personalización local al código alfanumérico o JSON exportado",
                    checked = includePersonalInExport,
                    onCheckedChange = onIncludePersonalChange
                )
                PreferenceInsetDivider()
                Column(modifier = Modifier.padding(16.dp)) {
                    Button(
                        onClick = onGenerateExport,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("export_generate_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar código o JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    item(key = "import_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Importar o restaurar")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    OutlinedTextField(
                        value = pasteCodeInput,
                        onValueChange = onPasteCodeChange,
                        label = { Text("Pegar código alfanumérico (LUZ1-...)") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_code_input")
                    )
                    SettingsResponsiveButtonPair(
                        first = { btnMod ->
                            OutlinedButton(
                                onClick = onInspectCode,
                                enabled = pasteCodeInput.isNotBlank(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = btnMod.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Validar código", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        },
                        second = { btnMod ->
                            OutlinedButton(
                                onClick = onOpenJsonImport,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = btnMod
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("import_json_file_button")
                            ) {
                                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Importar JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    )

                    if (state.hasBackup) {
                        PreferenceInsetDivider(modifier = Modifier.padding(horizontal = 0.dp))
                        OutlinedButton(
                            onClick = onRestoreBackup,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restaurar respaldo anterior", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.notificationsDetailItems(
    state: SettingsUiState,
    context: Context,
    notifPermLauncher: ManagedActivityResultLauncher<String, Boolean>,
    onUpdateNotificationPrefs: (Boolean, Boolean, Boolean, Boolean, Int, Boolean) -> Unit
) {
    val p = state.prefs

    fun ensurePermAndSave(
        start: Boolean = p.notifyServiceStart,
        end: Boolean = p.notifyServiceEnd,
        restore: Boolean = p.notifyNextRestore,
        forecast: Boolean = p.notifyNewForecast,
        lead: Int = p.notifyLeadMinutes,
        favOnly: Boolean = p.notifyFavoritesOnly
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ScheduleNotificationManager.hasNotificationPermission(context)
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onUpdateNotificationPrefs(start, end, restore, forecast, lead, favOnly)
    }

    item(key = "notifications_toggles_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Notificaciones locales")
            PreferenceGroupCard {
                PreferenceSwitchRow(
                    title = "Aviso de inicio de servicio",
                    subtitle = "Notifica cuando comienza un bloque programado con electricidad",
                    icon = Icons.Filled.Bolt,
                    checked = p.notifyServiceStart,
                    onCheckedChange = { ensurePermAndSave(start = it) }
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Aviso de finalización del servicio",
                    subtitle = "Alerta antes o al momento de concluir el servicio programado",
                    icon = Icons.Filled.PowerOff,
                    checked = p.notifyServiceEnd,
                    onCheckedChange = { ensurePermAndSave(end = it) }
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Aviso de próximo restablecimiento",
                    subtitle = "Recordatorio previo a la siguiente reposición del servicio",
                    icon = Icons.Filled.Schedule,
                    checked = p.notifyNextRestore,
                    onCheckedChange = { ensurePermAndSave(restore = it) }
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Aviso de nueva configuración",
                    subtitle = "Informa cuando se aplica o sincroniza una actualización de horarios",
                    icon = Icons.Filled.Notifications,
                    checked = p.notifyNewForecast,
                    onCheckedChange = { ensurePermAndSave(forecast = it) }
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Solo para mis circuitos favoritos",
                    subtitle = "Limita las alertas a tu vivienda principal y circuitos con estrella",
                    icon = Icons.Filled.Star,
                    checked = p.notifyFavoritesOnly,
                    onCheckedChange = { ensurePermAndSave(favOnly = it) }
                )
            }
        }
    }

    item(key = "notifications_lead_scope_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Anticipación y alcance")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    val leadOptions = listOf(
                        0 to "Sin antelación",
                        5 to "5 min",
                        10 to "10 min",
                        15 to "15 min",
                        30 to "30 min",
                        60 to "1 hora"
                    )
                    val selectedLeadLabel = leadOptions.firstOrNull { it.first == p.notifyLeadMinutes }?.second
                        ?: when (p.notifyLeadMinutes) {
                            0 -> "Sin antelación"
                            60 -> "1 hora"
                            else -> "${p.notifyLeadMinutes} min"
                        }
                    var leadExpanded by remember { mutableStateOf(false) }

                    ExposedDropdownMenuBox(
                        expanded = leadExpanded,
                        onExpandedChange = { leadExpanded = !leadExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedLeadLabel,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text("Anticipación del aviso") },
                            leadingIcon = {
                                Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = leadExpanded)
                            },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("settings_notify_lead_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = leadExpanded,
                            onDismissRequest = { leadExpanded = false }
                        ) {
                            leadOptions.forEach { (mins, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        ensurePermAndSave(lead = mins)
                                        leadExpanded = false
                                    },
                                    modifier = Modifier.testTag("settings_notify_lead_$mins")
                                )
                            }
                        }
                    }

                    val summary = state.notificationSummary
                    val isMissingFavScope = summary.anyAlertEnabled && summary.favoritesOnly && summary.monitoredCircuitCount == 0
                    val scopeBg = if (isMissingFavScope) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val scopeFg = if (isMissingFavScope) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = scopeBg,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isMissingFavScope) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_notification_scope_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            val scopeMessage = when {
                                !summary.anyAlertEnabled ->
                                    "Los avisos de horario están desactivados. Activa inicio, fin o restablecimiento para programar recordatorios."
                                summary.favoritesOnly && summary.monitoredCircuitCount == 0 ->
                                    "No tienes Mi vivienda ni circuitos favoritos activos: no recibirás avisos hasta marcar uno o desactivar \"Solo para mis circuitos favoritos\"."
                                summary.favoritesOnly ->
                                    "Monitoreando ${summary.monitoredCircuitCount} circuito(s) (Mi vivienda y Favoritos). Se omiten ${summary.excludedNonFavoriteCount} circuito(s) no favoritos."
                                else ->
                                    "Monitoreando ${summary.monitoredCircuitCount} circuito(s) activos. Límite de ${ScheduleNotificationManager.MAX_SCHEDULED_ALARMS} alarmas en cola con prioridad para Mi vivienda y Favoritos, más reposición automática."
                            }
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = scopeFg,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Text(
                                    text = scopeMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scopeFg,
                                    softWrap = true
                                )
                            }
                            Text(
                                text = "Precisión aproximada (ahorro de batería): las alertas usan alarmas optimizadas sin pedir permisos de alarma exacta, por lo que Android puede retrasarlas unos minutos en modo reposo.",
                                style = MaterialTheme.typography.labelSmall,
                                color = scopeFg.copy(alpha = 0.9f),
                                softWrap = true,
                                modifier = Modifier.testTag("settings_notification_battery_note")
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.updatesDetailItems(
    state: SettingsUiState,
    activeZone: ZoneId,
    onCheckUpdatesNow: () -> Unit,
    onSetDirectUpdateDownload: (Boolean) -> Unit,
    onDownloadApkDirect: (String, String) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val p = state.prefs

    item(key = "updates_main_group") {
        val supportedAbis = remember { Build.SUPPORTED_ABIS?.toList().orEmpty() }
        val primaryAbiTag = remember(supportedAbis) { AppUpdateService.detectDeviceAbiTag(supportedAbis) }
        val compatibleAbis = remember(supportedAbis) { AppUpdateService.compatibleAbiTagsForDevice(supportedAbis) }
        val secondaryAbis = remember(compatibleAbis, primaryAbiTag) { compatibleAbis.filterNot { it == primaryAbiTag } }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Actualizaciones de la aplicación")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Versión instalada: v${AppVersionConfig.APP_VERSION_NAME}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        softWrap = true,
                        modifier = Modifier.testTag("settings_updates_installed_version")
                    )
                    Text(
                        text = "Código interno: ${AppVersionConfig.APP_VERSION_CODE}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val normalizedFoundVersion = AppUpdateService.normalizeVersionLabel(p.latestKnownTag)
                    val displayStatus = AppUpdateService.formatUpdateStatusForDisplay(p.latestKnownStatus)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (state.updateAvailable) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            modifier = Modifier.testTag("settings_updates_status_badge")
                        ) {
                            Text(
                                text = if (state.updateAvailable) {
                                    "Disponible $normalizedFoundVersion"
                                } else {
                                    "Al día"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (state.updateAvailable) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (displayStatus.isNotBlank()) {
                            Text(
                                text = displayStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.updateAvailable) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                softWrap = true,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }

                    // Device CPU architecture recommendation tag
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.testTag("settings_device_abi_tag")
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
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Arquitectura: $primaryAbiTag",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Text(
                                    text = "APK sugerida: $primaryAbiTag",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                            Text(
                                text = if (secondaryAbis.isNotEmpty()) {
                                    "Descarga e instala la variante $primaryAbiTag (también compatible: ${secondaryAbis.joinToString(", ")})."
                                } else {
                                    "Descarga e instala la variante $primaryAbiTag para tu dispositivo."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                softWrap = true
                            )
                        }
                    }

                    if (p.lastUpdateCheckEpochMillis > 0L) {
                        Text(
                            text = "Última comprobación: ${ScheduleEngine.formatDateTimeReadable(p.lastUpdateCheckEpochMillis, p.use24HourFormat, activeZone)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val cleanReleaseTitle = AppUpdateService.formatReleaseNotesForDisplay(p.latestKnownTitle)
                    val titleJustRepeatsVersion = cleanReleaseTitle.isBlank() ||
                        (normalizedFoundVersion.isNotBlank() && cleanReleaseTitle.contains(normalizedFoundVersion, ignoreCase = true)) ||
                        (p.latestKnownTag.isNotBlank() && cleanReleaseTitle.contains(p.latestKnownTag, ignoreCase = true))
                    val cleanReleaseNotes = AppUpdateService.formatReleaseNotesForDisplay(p.latestKnownNotes)
                    if (state.updateAvailable && (cleanReleaseNotes.isNotBlank() || p.latestKnownApkName.isNotBlank())) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (titleJustRepeatsVersion) "Novedades de la actualización" else cleanReleaseTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    softWrap = true
                                )
                                if (cleanReleaseNotes.isNotBlank()) {
                                    Text(
                                        text = cleanReleaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 6,
                                        softWrap = true,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (p.latestKnownApkName.isNotBlank()) {
                                    val detectedVariant = AppUpdateService.extractApkVariantTag(p.latestKnownApkName, primaryAbiTag)
                                    Text(
                                        text = "Paquete APK compatible: $detectedVariant",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    val hasDirectApk = state.updateAvailable &&
                        p.latestKnownDownloadUrl.isNotBlank() &&
                        (p.latestKnownApkName.endsWith(".apk", ignoreCase = true) ||
                            p.latestKnownDownloadUrl.contains(".apk", ignoreCase = true))
                    val targetReleasePage = p.latestKnownReleasePageUrl.ifBlank { AppUpdateService.GITHUB_RELEASES_URL }

                    SettingsResponsiveButtonPair(
                        first = { btnMod ->
                            OutlinedButton(
                                onClick = onCheckUpdatesNow,
                                enabled = !state.isCheckingUpdates,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = btnMod
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_check_updates_button")
                            ) {
                                if (state.isCheckingUpdates) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (state.isCheckingUpdates) "Buscando…" else "Comprobar",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        second = { btnMod ->
                            val useDirectDownload = hasDirectApk && p.directUpdateDownloadEnabled
                            val targetOpenUrl = if (state.updateAvailable && p.latestKnownDownloadUrl.isNotBlank()) {
                                if (p.directUpdateDownloadEnabled) p.latestKnownDownloadUrl else targetReleasePage
                            } else {
                                targetReleasePage
                            }
                            Button(
                                onClick = {
                                    if (useDirectDownload) {
                                        onDownloadApkDirect(
                                            p.latestKnownDownloadUrl,
                                            p.latestKnownApkName.ifBlank { "LuzIsla-${p.latestKnownTag}.apk" }
                                        )
                                    } else {
                                        onOpenExternalUrl(targetOpenUrl)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = btnMod
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_download_update_button")
                            ) {
                                Icon(
                                    imageVector = if (useDirectDownload) Icons.Filled.Download else Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        useDirectDownload -> "Descargar APK"
                                        state.updateAvailable -> "Abrir en GitHub"
                                        else -> "Ver Releases"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )

                    if (hasDirectApk && p.directUpdateDownloadEnabled) {
                        TextButton(
                            onClick = { onOpenExternalUrl(targetReleasePage) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_open_release_web_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ver página de la versión en GitHub")
                        }
                    }
                }

                PreferenceInsetDivider()

                PreferenceSwitchRow(
                    title = "Descarga directa sin abrir la web",
                    subtitle = if (p.directUpdateDownloadEnabled) {
                        "Descarga el APK directamente en Descargas al encontrar una actualización en GitHub."
                    } else {
                        "Abre la página de GitHub Releases en el navegador al actualizar."
                    },
                    icon = Icons.Filled.Download,
                    checked = p.directUpdateDownloadEnabled,
                    onCheckedChange = onSetDirectUpdateDownload,
                    modifier = Modifier.testTag("settings_direct_update_download_switch")
                )
            }
        }
    }

    item(key = "updates_channels_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Canales de descarga")
            PreferenceGroupCard {
                state.distributionChannels.forEachIndexed { index, channel ->
                    if (index > 0) PreferenceInsetDivider()
                    val channelUrl = channel.url
                    val isActive = channel.status == UpdateChannelStatus.ACTIVE && !channelUrl.isNullOrBlank()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .then(
                                if (isActive) {
                                    Modifier.clickable { onOpenExternalUrl(channelUrl) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("update_channel_${channel.id}")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = channel.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        ) {
                            Text(
                                text = if (isActive) "Abrir" else "Próximamente",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.aboutDetailItems(
    state: SettingsUiState,
    activeZone: ZoneId,
    onSetCheckAllOnAppOpen: (Boolean) -> Unit,
    onRunUnifiedCheckNow: () -> Unit,
    onRefreshChangelog: () -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {}
) {
    val p = state.prefs
    val lastTimestamp = p.activeConfigTimestampMillis.takeIf { it > 0L }
        ?: p.lastForecastUpdateEpochMillis.takeIf { it > 0L }

    val jsonStatusDisplay = if (
        p.lastUnifiedJsonStatus.startsWith("Al día (") &&
        p.lastUnifiedJsonStatus.contains(p.activeConfigVersionName)
    ) {
        "Al día"
    } else {
        p.lastUnifiedJsonStatus
    }
    val updateStatusDisplay = if (
        p.lastUnifiedUpdateStatus.startsWith("Al día (") &&
        p.lastUnifiedUpdateStatus.contains(AppVersionConfig.APP_VERSION_NAME)
    ) {
        "Al día"
    } else {
        p.lastUnifiedUpdateStatus
    }

    item(key = "about_status_and_brand_card") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Estado de la aplicación")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("settings_about_status_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IslaEmblemBadge(
                            state = state.primaryHomeState,
                            enableAnimation = false,
                            size = 50.dp
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Luz Isla",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "v${AppVersionConfig.APP_VERSION_NAME}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("settings_about_app_version")
                            )
                            Text(
                                text = "Compilación #${AppVersionConfig.APP_VERSION_CODE}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("settings_about_data_version_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Datos v${p.activeConfigVersionName}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = "Origen de la configuración",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = p.activeConfigSource,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (lastTimestamp != null) {
                                Text(
                                    text = "Actualizado: ${ScheduleEngine.formatDateTimeReadable(lastTimestamp, p.use24HourFormat, activeZone)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Zona horaria aplicada: ${ScheduleEngine.formatReadableZoneTitle(activeZone)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )

                            Text(
                                text = "Comprobación unificada",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            UnifiedStatusRow("Configuración JSON", jsonStatusDisplay)
                            UnifiedStatusRow("Horarios solares", p.lastUnifiedSolarStatus)
                            UnifiedStatusRow("Actualizaciones de la app", updateStatusDisplay)
                            if (p.lastUnifiedCheckEpochMillis > 0L) {
                                Text(
                                    text = "Última comprobación: ${ScheduleEngine.formatDateTimeReadable(p.lastUnifiedCheckEpochMillis, p.use24HourFormat, activeZone)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onRunUnifiedCheckNow,
                        enabled = !state.isCheckingUnified,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_check_all_now_button")
                    ) {
                        if (state.isCheckingUnified) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isCheckingUnified) "Comprobando todo…" else "Comprobar todo ahora",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                PreferenceInsetDivider()

                PreferenceSwitchRow(
                    title = "Comprobar todo al abrir la app",
                    subtitle = "Verifica configuración JSON, horarios solares y nuevas versiones al iniciar",
                    icon = Icons.Filled.Sync,
                    checked = p.checkAllOnAppOpen,
                    onCheckedChange = onSetCheckAllOnAppOpen,
                    modifier = Modifier.testTag("settings_check_all_on_open_switch")
                )
            }
        }
    }

    item(key = "about_changelog_card") {
        val statusColors = LocalElectricStatusColors.current
        val history = state.changelogHistory.ifEmpty { AppChangelogCatalog.releaseHistory() }
        var showAllVersions by rememberSaveable { mutableStateOf(false) }
        val visibleReleases = if (showAllVersions) history else history.take(1)
        val hasRemoteCache = p.cachedChangelogMarkdown.isNotBlank() && p.lastChangelogSyncEpochMillis > 0L

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                PreferenceSectionHeader("Historial de novedades")
                IconButton(
                    onClick = onRefreshChangelog,
                    enabled = !state.isChangelogRefreshing,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("settings_about_changelog_refresh")
                ) {
                    if (state.isChangelogRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = "Actualizar historial desde GitHub",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("settings_about_changelog_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (hasRemoteCache) {
                                statusColors.serviceContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            modifier = Modifier.testTag("settings_about_changelog_source_badge")
                        ) {
                            Text(
                                text = if (hasRemoteCache) "GitHub • En vivo" else "Incluido en la app",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasRemoteCache) {
                                    statusColors.onServiceContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (hasRemoteCache) {
                            Text(
                                text = "Sync: ${ScheduleEngine.formatDateTimeReadable(p.lastChangelogSyncEpochMillis, p.use24HourFormat, activeZone)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    visibleReleases.forEachIndexed { relIdx, release ->
                        if (relIdx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = release.version,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                                ) {
                                    Text(
                                        text = release.dateLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = release.highlight,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            release.categories.forEach { catGroup ->
                                val (badgeBg, badgeFg) = when (catGroup.category) {
                                    ChangelogCategory.NUEVO -> statusColors.serviceContainer to statusColors.onServiceContainer
                                    ChangelogCategory.MEJORADO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                    ChangelogCategory.ARREGLADO -> statusColors.favoriteContainer to statusColors.onFavoriteContainer
                                    ChangelogCategory.ELIMINADO -> statusColors.outageContainer to statusColors.onOutageContainer
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = badgeBg
                                    ) {
                                        Text(
                                            text = catGroup.category.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    catGroup.items.forEach { entry ->
                                        Text(
                                            text = "• $entry",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (history.size > 1) {
                        OutlinedButton(
                            onClick = { showAllVersions = !showAllVersions },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_about_changelog_toggle")
                        ) {
                            Icon(
                                imageVector = if (showAllVersions) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showAllVersions) {
                                    "Ocultar versiones anteriores"
                                } else {
                                    "Ver versiones anteriores (${history.size - 1})"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    item(key = "about_credits_card") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Créditos y autoría")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("settings_about_credits_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Creado por ${AppCreditsInfo.AUTHOR_HANDLE}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${AppCreditsInfo.PROJECT_NAME} · ${AppCreditsInfo.TARGET_REGION}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = AppCreditsInfo.TECH_SUMMARY,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onOpenExternalUrl(AppCreditsInfo.GITHUB_URL) }
                            .padding(horizontal = 4.dp, vertical = 8.dp)
                            .testTag("settings_about_github_link")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Abrir repositorio en GitHub",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = AppCreditsInfo.GITHUB_URL,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = TextDecoration.Underline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    item(key = "about_disclaimer_card") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Aviso informativo")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Esta aplicación NO es una aplicación oficial de la Empresa Eléctrica ni realiza mediciones en tiempo real de la red. Todos los estados mostrados corresponden a horarios y reglas programadas configuradas localmente o sincronizadas mediante archivo JSON.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Text(
                                text = "Puedes exportar respaldos, validar integridad SHA-256 o restaurar copias locales desde Datos y sincronización.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedStatusRow(title: String, status: String) {
    val statusColors = LocalElectricStatusColors.current
    val lower = status.lowercase()
    val (icon, tint) = when {
        "error" in lower || "fallo" in lower || "rechaz" in lower || "no se pudo" in lower || "sin conexión" in lower ->
            Icons.Filled.ErrorOutline to MaterialTheme.colorScheme.error
        "pendiente" in lower || "sin comprobar" in lower || "desactivad" in lower || "omitid" in lower ->
            Icons.Filled.Schedule to MaterialTheme.colorScheme.onSurfaceVariant
        else ->
            Icons.Filled.CheckCircle to statusColors.onServiceContainer
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                softWrap = true
            )
        }
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            softWrap = true,
            modifier = Modifier.padding(start = 22.dp)
        )
    }
}
