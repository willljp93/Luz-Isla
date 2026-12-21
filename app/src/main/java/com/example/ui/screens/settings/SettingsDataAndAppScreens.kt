package com.example.ui.screens.settings

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.ScheduleEngine
import com.example.domain.version.AppChangelogCatalog
import com.example.domain.version.AppCreditsInfo
import com.example.domain.version.AppVersionConfig
import com.example.notifications.ScheduleNotificationManager
import com.example.sync.AppUpdateService
import com.example.sync.ChangelogHistorySource
import com.example.sync.HttpsSyncManager
import com.example.ui.components.ExpressiveMenuTokens
import com.example.sync.UpdateChannelStatus
import com.example.ui.components.IslaEmblemBadge
import com.example.ui.components.PreferenceGroupCard
import com.example.ui.components.PreferenceInsetDivider
import com.example.ui.components.PreferenceSectionHeader
import com.example.ui.components.PreferenceSwitchRow
import com.example.ui.theme.LocalElectricStatusColors
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LuzIslaExpressiveShapes
import com.example.ui.theme.LuzIslaMotion
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
fun LazyListScope.dataSyncDetailItems(
    state: SettingsUiState,
    activeZone: ZoneId,
    syncUrlInput: String,
    isEditingCustomUrl: Boolean,
    onSyncUrlChange: (String) -> Unit,
    onOpenCustomUrlEditor: () -> Unit,
    onResetDefaultSyncUrl: () -> Unit,
    autoSyncEnabled: Boolean,
    onAutoSyncChange: (Boolean) -> Unit,
    syncIntervalHours: Int,
    onSyncIntervalChange: (Int) -> Unit,
    onReplaceNamesAndDescriptionsChange: (Boolean) -> Unit,
    onSaveSyncSettings: () -> Unit,
    onTriggerManualSync: () -> Unit,
    onSetAutoSolarSync: (Boolean) -> Unit,
    onOpenDayNightDialog: () -> Unit,
    onSyncSolarNow: () -> Unit,
    onOpenSolarAttribution: () -> Unit,
    onOpenLastConfigChanges: () -> Unit = {}
) {
    val p = state.prefs
    val isDefaultPersisted = HttpsSyncManager.normalizeSyncUrl(p.syncUrl)
        .ifBlank { HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL } == HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL
    val showCustomEditor = isEditingCustomUrl || !isDefaultPersisted

    item(key = "sync_https_section") {
        val statusColors = LocalElectricStatusColors.current
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Sincronización por URL (HTTPS)")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    val motionEnabled = LocalExpressiveMotionEnabled.current
                    AnimatedContent(
                        targetState = showCustomEditor,
                        transitionSpec = {
                            fadeIn(LuzIslaMotion.effectTween(motionEnabled, 200)) togetherWith
                                fadeOut(LuzIslaMotion.effectTween(motionEnabled, 150))
                        },
                        label = "sync_url_mode_transition"
                    ) { customMode ->
                        if (!customMode) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable(onClick = onOpenCustomUrlEditor)
                                    .testTag("sync_default_url_card")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            shape = LuzIslaExpressiveShapes.SquircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .aspectRatio(1f)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CloudDone,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = "Dirección predeterminada",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Fuente oficial • HTTPS verificada",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        SourceSemanticBadge(
                                            label = "Predeterminada",
                                            icon = Icons.Filled.CheckCircle,
                                            containerColor = statusColors.serviceContainer,
                                            contentColor = statusColors.onServiceContainer,
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .testTag("sync_url_mode_badge")
                                        )
                                        OutlinedButton(
                                            onClick = onOpenCustomUrlEditor,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("sync_customize_url_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Personalizar URL",
                                                maxLines = if (largeFontScale) 2 else 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    SourceSemanticBadge(
                                        label = "URL personalizada",
                                        icon = Icons.Filled.Link,
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier
                                            .align(Alignment.CenterVertically)
                                            .testTag("sync_url_mode_badge")
                                    )
                                    FilledTonalButton(
                                        onClick = onResetDefaultSyncUrl,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("sync_reset_default_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.RestartAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Usar dirección predeterminada",
                                            maxLines = if (largeFontScale) 2 else 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = syncUrlInput,
                                    onValueChange = onSyncUrlChange,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    label = {
                                        Text(
                                            text = "URL HTTPS personalizada",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            text = "https://servidor.com/luz_isla_config.json",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    supportingText = {
                                        Text(
                                            text = "Toca «Usar dirección predeterminada» para volver a la fuente oficial sin escribir enlaces.",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    trailingIcon = if (syncUrlInput.isNotEmpty()) {
                                        {
                                            IconButton(
                                                onClick = { onSyncUrlChange("") },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("sync_clear_custom_url_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Clear,
                                                    contentDescription = "Limpiar URL personalizada"
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sync_url_input")
                                )
                            }
                        }
                    }
                }

                PreferenceInsetDivider()

                PreferenceSwitchRow(
                    title = "Sincronización automática",
                    subtitle = if (autoSyncEnabled) {
                        "Descarga horarios según la frecuencia elegida"
                    } else {
                        "Desactivada · usa «Sincronizar ahora» cuando quieras"
                    },
                    icon = Icons.Filled.CloudSync,
                    checked = autoSyncEnabled,
                    onCheckedChange = onAutoSyncChange,
                    modifier = Modifier.testTag("sync_auto_enabled_switch")
                )

                PreferenceInsetDivider()

                PreferenceSwitchRow(
                    title = "Sobrescribir nombres propios",
                    subtitle = if (p.replaceCustomNamesAndDescriptionsOnSync) {
                        "Usa nombres y descripciones de la URL (conserva favoritos)"
                    } else {
                        "Conserva tus nombres, notas y favoritos locales"
                    },
                    icon = Icons.Outlined.Edit,
                    checked = p.replaceCustomNamesAndDescriptionsOnSync,
                    onCheckedChange = onReplaceNamesAndDescriptionsChange,
                    modifier = Modifier.testTag("sync_replace_names_descriptions_switch")
                )

                PreferenceInsetDivider()

                val motionEnabled = LocalExpressiveMotionEnabled.current
                val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    AnimatedVisibility(
                        visible = autoSyncEnabled,
                        enter = fadeIn(LuzIslaMotion.effectTween(motionEnabled, 180)) +
                            expandVertically(LuzIslaMotion.spatialSpring(motionEnabled)),
                        exit = fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140)) +
                            shrinkVertically(LuzIslaMotion.snappySpring(motionEnabled))
                    ) {
                        val intervalOptions = listOf(
                            Triple(0, "Solo al abrir", Icons.Filled.Sync),
                            Triple(1, "Cada 1 h", Icons.Filled.Schedule),
                            Triple(3, "Cada 3 h", Icons.Filled.Schedule),
                            Triple(6, "Cada 6 h", Icons.Filled.Schedule),
                            Triple(12, "Cada 12 h", Icons.Filled.Schedule),
                            Triple(24, "Cada 24 h", Icons.Filled.Update)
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
                                shape = ExpressiveMenuTokens.AnchorShape,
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
                                onDismissRequest = { intervalExpanded = false },
                                shape = ExpressiveMenuTokens.MenuShape,
                                containerColor = ExpressiveMenuTokens.containerColor(),
                                tonalElevation = ExpressiveMenuTokens.tonalElevation(),
                                shadowElevation = ExpressiveMenuTokens.shadowElevation(),
                                border = ExpressiveMenuTokens.border()
                            ) {
                                intervalOptions.forEach { (hrs, label, icon) ->
                                    val isSelected = hrs == syncIntervalHours
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = label,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = if (isSelected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            onSyncIntervalChange(hrs)
                                            intervalExpanded = false
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag(if (hrs == 0) "sync_interval_app_open" else "sync_interval_${hrs}h")
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        val lastSyncRel = formatRelativeSyncTime(
                            epochMillis = p.lastSyncEpochMillis,
                            use24h = p.use24HourFormat,
                            zoneId = activeZone,
                            neverLabel = "nunca sincronizado"
                        )
                        Text(
                            text = "Última sincronización: $lastSyncRel · Versión ${p.activeConfigVersionName}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (p.lastSyncEpochMillis > 0L && p.lastRemoteConfigVersion > 0) {
                            val remoteVerLabel = AppVersionConfig.formatConfigVersionDisplay(
                                numericVersion = p.lastRemoteConfigVersion,
                                versionName = p.lastRemoteConfigVersionName,
                                fallbackTimestampMillis = p.lastSyncEpochMillis
                            )
                            Text(
                                text = "Última descarga HTTPS: ${ScheduleEngine.formatDateTimeReadable(p.lastSyncEpochMillis, p.use24HourFormat, activeZone)} · v$remoteVerLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (isDefaultPersisted) {
                                "Fuente activa: Dirección predeterminada"
                            } else {
                                "Fuente activa: URL personalizada"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = p.lastSyncStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (state.latestConfigChangeSummary != null) {
                        OutlinedButton(
                            onClick = onOpenLastConfigChanges,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("sync_view_last_changes_button")
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ver últimos cambios",
                                maxLines = if (largeFontScale) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (showCustomEditor) {
                        SettingsResponsiveButtonPair(
                            first = { btnMod ->
                                OutlinedButton(
                                    onClick = onSaveSyncSettings,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = btnMod
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("sync_save_url_button")
                                ) {
                                    Text(
                                        text = "Guardar URL",
                                        maxLines = if (largeFontScale) 2 else 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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
                                    Text(
                                        text = "Sincronizar",
                                        maxLines = if (largeFontScale) 2 else 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        )
                    } else {
                        Button(
                            onClick = onTriggerManualSync,
                            enabled = !state.isSyncing,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("sync_now_button")
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sincronizar ahora",
                                maxLines = if (largeFontScale) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    item(key = "sync_solar_section") {
        val statusColors = LocalElectricStatusColors.current
        val motionEnabled = LocalExpressiveMotionEnabled.current
        val largeFontScale = LocalDensity.current.fontScale >= 1.25f
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Horarios solares")
            PreferenceGroupCard {
                PreferenceSwitchRow(
                    title = "Actualizar horarios solares",
                    subtitle = if (p.autoSolarSyncEnabled) {
                        "Al abrir si falta hoy y cada 24 h"
                    } else {
                        "Modo manual con tus horas guardadas"
                    },
                    icon = Icons.Filled.WbTwilight,
                    checked = p.autoSolarSyncEnabled,
                    onCheckedChange = onSetAutoSolarSync,
                    modifier = Modifier.testTag("settings_solar_auto_switch")
                )

                PreferenceInsetDivider()

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("settings_solar_sync_card")
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Amanecer y atardecer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        val solarOffline = p.autoSolarSyncEnabled &&
                            p.solarLastStatus.contains("sin conexión", ignoreCase = true)
                        val (solarBadgeLabel, solarBadgeBg, solarBadgeFg, solarBadgeIcon) = when {
                            solarOffline -> Quad(
                                "Sin conexión",
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                                Icons.Filled.CloudOff
                            )
                            p.autoSolarSyncEnabled -> Quad(
                                "Automático",
                                statusColors.serviceContainer,
                                statusColors.onServiceContainer,
                                Icons.Filled.CheckCircle
                            )
                            else -> Quad(
                                "Manual",
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                                Icons.Filled.Tune
                            )
                        }
                        SourceSemanticBadge(
                            label = solarBadgeLabel,
                            icon = solarBadgeIcon,
                            containerColor = solarBadgeBg,
                            contentColor = solarBadgeFg,
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .testTag("settings_solar_mode_badge")
                        )
                    }

                    val sunriseStr = ScheduleEngine.formatMinuteOfDay(p.sunriseMinutes, p.use24HourFormat)
                    val sunsetStr = ScheduleEngine.formatMinuteOfDay(p.sunsetMinutes, p.use24HourFormat)
                    Text(
                        text = "Alba $sunriseStr · Ocaso $sunsetStr",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("settings_solar_times_summary")
                    )

                    AnimatedVisibility(
                        visible = p.autoSolarSyncEnabled,
                        enter = fadeIn(LuzIslaMotion.effectTween(motionEnabled, 180)) +
                            expandVertically(LuzIslaMotion.spatialSpring(motionEnabled)),
                        exit = fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140)) +
                            shrinkVertically(LuzIslaMotion.snappySpring(motionEnabled))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            val solarRel = formatRelativeSyncTime(
                                epochMillis = p.solarLastSyncEpochMillis,
                                use24h = p.use24HourFormat,
                                zoneId = activeZone,
                                neverLabel = "nunca sincronizado"
                            )
                            val solarDayInfo = if (p.solarCachedDate.isNotBlank()) {
                                "Caché ${p.solarCachedDate}"
                            } else {
                                "Valores locales"
                            }
                            Text(
                                text = "Última sincronización: $solarRel · $solarDayInfo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = p.solarLastStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!p.autoSolarSyncEnabled) {
                        Text(
                            text = "Modo manual: conserva tus horas configuradas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (p.autoSolarSyncEnabled) {
                        SettingsResponsiveButtonPair(
                            first = { btnMod ->
                                OutlinedButton(
                                    onClick = onOpenDayNightDialog,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = btnMod
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("settings_day_night_config_button")
                                ) {
                                    Text(
                                        text = "Horas manuales",
                                        maxLines = if (largeFontScale) 2 else 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            second = { btnMod ->
                                Button(
                                    onClick = onSyncSolarNow,
                                    enabled = !state.isSolarSyncing,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = btnMod
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("settings_solar_sync_now_button")
                                ) {
                                    if (state.isSolarSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (state.isSolarSyncing) "Actualizando…" else "Actualizar ahora",
                                        maxLines = if (largeFontScale) 2 else 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        )
                    } else {
                        OutlinedButton(
                            onClick = onOpenDayNightDialog,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_day_night_config_button")
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Horas manuales",
                                maxLines = if (largeFontScale) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = p.autoSolarSyncEnabled,
                        enter = fadeIn(LuzIslaMotion.effectTween(motionEnabled, 180)) +
                            expandVertically(LuzIslaMotion.spatialSpring(motionEnabled)),
                        exit = fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140)) +
                            shrinkVertically(LuzIslaMotion.snappySpring(motionEnabled))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClick = onOpenSolarAttribution)
                                .padding(horizontal = 4.dp, vertical = 8.dp)
                                .testTag("settings_solar_attribution_link")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Abrir sunrisesunset.io",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Horarios solares de Nueva Gerona por sunrisesunset.io",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textDecoration = TextDecoration.Underline
                            )
                        }
                    }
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
        val largeFontScale = LocalDensity.current.fontScale >= 1.25f
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Exportar configuración")
            PreferenceGroupCard {
                PreferenceSwitchRow(
                    title = "Incluir datos personales",
                    subtitle = "Añade favoritos, nombres y notas al exportar",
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
                        Text(
                            text = "Exportar código o JSON",
                            maxLines = if (largeFontScale) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    item(key = "import_group") {
        val largeFontScale = LocalDensity.current.fontScale >= 1.25f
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
                        label = { Text("Código alfanumérico (LUZ1-...)") },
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
                                Text(
                                    text = "Validar código",
                                    maxLines = if (largeFontScale) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                                Text(
                                    text = "Importar JSON",
                                    maxLines = if (largeFontScale) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                            Text(
                                text = "Restaurar respaldo",
                                maxLines = if (largeFontScale) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
    onUpdateNotificationPrefs: (Boolean, Boolean, Boolean, Boolean, Int, Boolean) -> Unit,
    onSetNotifyAppUpdates: (Boolean) -> Unit,
    onSetBannerAutoDismissSeconds: (Int) -> Unit = {}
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
                    title = "Inicio de servicio",
                    subtitle = "Avisa cuando comienza el bloque con electricidad",
                    icon = Icons.Filled.Bolt,
                    checked = p.notifyServiceStart,
                    onCheckedChange = { ensurePermAndSave(start = it) }
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Fin de servicio",
                    subtitle = "Avisa antes o al terminar el servicio",
                    icon = Icons.Filled.PowerOff,
                    checked = p.notifyServiceEnd,
                    onCheckedChange = { ensurePermAndSave(end = it) }
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Próxima reposición",
                    subtitle = "Recuerda antes de que regrese la electricidad",
                    icon = Icons.Filled.Schedule,
                    checked = p.notifyNextRestore,
                    onCheckedChange = { ensurePermAndSave(restore = it) }
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Cambios de horario",
                    subtitle = "Avisa al recibir o aplicar nueva configuración",
                    icon = Icons.Filled.Notifications,
                    checked = p.notifyNewForecast,
                    onCheckedChange = { ensurePermAndSave(forecast = it) }
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Solo favoritos",
                    subtitle = "Limita avisos a Mi vivienda y favoritos",
                    icon = Icons.Filled.Star,
                    checked = p.notifyFavoritesOnly,
                    onCheckedChange = { ensurePermAndSave(favOnly = it) }
                )
            }
        }
    }

    item(key = "notifications_app_updates_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Actualizaciones de la app")
            PreferenceGroupCard {
                PreferenceSwitchRow(
                    title = "Nuevas versiones",
                    subtitle = if (p.notifyAppUpdates) {
                        "Avisa al publicar una actualización en GitHub"
                    } else {
                        "Sin avisos automáticos de nuevas versiones"
                    },
                    icon = Icons.Filled.SystemUpdate,
                    checked = p.notifyAppUpdates,
                    onCheckedChange = { enabled ->
                        if (enabled &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !ScheduleNotificationManager.hasNotificationPermission(context)
                        ) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onSetNotifyAppUpdates(enabled)
                    },
                    modifier = Modifier.testTag("settings_notify_app_updates_switch")
                )
            }
        }
    }

    item(key = "notifications_home_banner_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Avisos en Inicio")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    val autoDismissOptions = listOf(
                        0 to "Nunca (solo cierre manual)",
                        5 to "5 segundos",
                        10 to "10 segundos",
                        30 to "30 segundos",
                        60 to "1 minuto"
                    )
                    val selectedDismissLabel = autoDismissOptions
                        .firstOrNull { it.first == p.homeBannerAutoDismissSeconds }?.second
                        ?: "${p.homeBannerAutoDismissSeconds} segundos"
                    var dismissExpanded by remember { mutableStateOf(false) }

                    ExposedDropdownMenuBox(
                        expanded = dismissExpanded,
                        onExpandedChange = { dismissExpanded = !dismissExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedDismissLabel,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            shape = ExpressiveMenuTokens.AnchorShape,
                            label = { Text("Cierre automático") },
                            leadingIcon = {
                                Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = dismissExpanded)
                            },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("settings_banner_autodismiss_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = dismissExpanded,
                            onDismissRequest = { dismissExpanded = false },
                            shape = ExpressiveMenuTokens.MenuShape,
                            containerColor = ExpressiveMenuTokens.containerColor(),
                            tonalElevation = ExpressiveMenuTokens.tonalElevation(),
                            shadowElevation = ExpressiveMenuTokens.shadowElevation(),
                            border = ExpressiveMenuTokens.border()
                        ) {
                            autoDismissOptions.forEach { (secs, label) ->
                                val isSelected = secs == p.homeBannerAutoDismissSeconds
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Timer,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        onSetBannerAutoDismissSeconds(secs)
                                        dismissExpanded = false
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("settings_banner_autodismiss_${secs}s")
                                )
                            }
                        }
                    }

                    Text(
                        text = "Oculta el banner de Inicio tras este tiempo.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                            shape = ExpressiveMenuTokens.AnchorShape,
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
                            onDismissRequest = { leadExpanded = false },
                            shape = ExpressiveMenuTokens.MenuShape,
                            containerColor = ExpressiveMenuTokens.containerColor(),
                            tonalElevation = ExpressiveMenuTokens.tonalElevation(),
                            shadowElevation = ExpressiveMenuTokens.shadowElevation(),
                            border = ExpressiveMenuTokens.border()
                        ) {
                            leadOptions.forEach { (mins, label) ->
                                val isSelected = mins == p.notifyLeadMinutes
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Timer,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        ensurePermAndSave(lead = mins)
                                        leadExpanded = false
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("settings_notify_lead_$mins")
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
fun LazyListScope.updatesDetailItems(
    state: SettingsUiState,
    activeZone: ZoneId,
    onSetUpdateCheckInterval: (Int) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onSetDirectUpdateDownload: (Boolean) -> Unit,
    onDownloadApkDirect: (String, String) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val p = state.prefs

    item(key = "updates_main_group") {
        val statusColors = LocalElectricStatusColors.current
        val supportedAbis = remember { Build.SUPPORTED_ABIS?.toList().orEmpty() }
        val primaryAbiTag = remember(supportedAbis) { AppUpdateService.detectDeviceAbiTag(supportedAbis) }
        val compatibleAbis = remember(supportedAbis) { AppUpdateService.compatibleAbiTagsForDevice(supportedAbis) }
        val secondaryAbis = remember(compatibleAbis, primaryAbiTag) { compatibleAbis.filterNot { it == primaryAbiTag } }

        val normalizedFoundVersion = AppUpdateService.normalizeVersionLabel(p.latestKnownTag)
        val isOfflineUpdate = p.latestKnownStatus.contains("Sin conexión", ignoreCase = true) ||
            p.latestKnownStatus.contains("No se pudo", ignoreCase = true)
        val isUnchecked = !state.updateAvailable && !isOfflineUpdate &&
            p.lastUpdateCheckEpochMillis == 0L && p.latestKnownTag.isBlank()

        val (statusLabel, badgeBg, badgeFg, statusIcon) = when {
            state.updateAvailable -> Quad(
                "Disponible $normalizedFoundVersion",
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                Icons.Filled.SystemUpdate
            )
            isOfflineUpdate -> Quad(
                "Sin conexión",
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
                Icons.Filled.CloudOff
            )
            isUnchecked -> Quad(
                "Sin comprobar",
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.onSurfaceVariant,
                Icons.Filled.Schedule
            )
            else -> Quad(
                "Al día",
                statusColors.serviceContainer,
                statusColors.onServiceContainer,
                Icons.Filled.CheckCircle
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Versión y actualizaciones")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    // Block A: Installed version (shown once)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                    }

                    // Block B: Single status badge + last check timestamp + frequency selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SourceSemanticBadge(
                            label = statusLabel,
                            icon = statusIcon,
                            containerColor = badgeBg,
                            contentColor = badgeFg,
                            modifier = Modifier.testTag("settings_updates_status_badge")
                        )

                        val lastUpdateCheckRel = formatRelativeSyncTime(
                            epochMillis = p.lastUpdateCheckEpochMillis,
                            use24h = p.use24HourFormat,
                            zoneId = activeZone,
                            neverLabel = "nunca comprobado"
                        )
                        Text(
                            text = when {
                                p.lastUpdateCheckEpochMillis > 0L ->
                                    "Última comprobación: $lastUpdateCheckRel"
                                isOfflineUpdate ->
                                    "Última comprobación: sin conexión con GitHub Releases"
                                else ->
                                    "Última comprobación: nunca comprobado"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val updateIntervalOptions = listOf(
                            Triple(0, "Solo al abrir", Icons.Filled.Tune),
                            Triple(6, "Cada 6 h", Icons.Filled.Schedule),
                            Triple(12, "Cada 12 h", Icons.Filled.Schedule),
                            Triple(24, "Cada 24 h", Icons.Filled.Update),
                            Triple(48, "Cada 48 h", Icons.Filled.History)
                        )
                        val selectedUpdateInterval = updateIntervalOptions.firstOrNull {
                            it.first == p.updateCheckIntervalHours
                        } ?: updateIntervalOptions.first()
                        var updateIntervalExpanded by remember { mutableStateOf(false) }

                        ExposedDropdownMenuBox(
                            expanded = updateIntervalExpanded,
                            onExpandedChange = { updateIntervalExpanded = !updateIntervalExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedUpdateInterval.second,
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                shape = ExpressiveMenuTokens.AnchorShape,
                                label = { Text("Comprobar automáticamente") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = selectedUpdateInterval.third,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = updateIntervalExpanded)
                                },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("settings_updates_interval_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = updateIntervalExpanded,
                                onDismissRequest = { updateIntervalExpanded = false },
                                shape = ExpressiveMenuTokens.MenuShape,
                                containerColor = ExpressiveMenuTokens.containerColor(),
                                tonalElevation = ExpressiveMenuTokens.tonalElevation(),
                                shadowElevation = ExpressiveMenuTokens.shadowElevation(),
                                border = ExpressiveMenuTokens.border()
                            ) {
                                updateIntervalOptions.forEach { (hrs, label, icon) ->
                                    val isSelected = hrs == p.updateCheckIntervalHours
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = label,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = if (isSelected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            onSetUpdateCheckInterval(hrs)
                                            updateIntervalExpanded = false
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("settings_updates_interval_${hrs}h")
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (p.updateCheckIntervalHours == 0) {
                                "Comprueba al abrir la app si las notificaciones de versión están activas, o al pulsar Comprobar ahora."
                            } else {
                                "Comprueba al abrir la app y cada ${p.updateCheckIntervalHours} h en segundo plano si las notificaciones de versión están activas."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Block C: Update available details + concise single ABI recommendation (ONLY when updateAvailable)
                    if (state.updateAvailable) {
                        val cleanReleaseTitle = AppUpdateService.formatReleaseNotesForDisplay(p.latestKnownTitle)
                        val titleJustRepeatsVersion = cleanReleaseTitle.isBlank() ||
                            (normalizedFoundVersion.isNotBlank() && cleanReleaseTitle.contains(normalizedFoundVersion, ignoreCase = true)) ||
                            (p.latestKnownTag.isNotBlank() && cleanReleaseTitle.contains(p.latestKnownTag, ignoreCase = true))
                        val cleanReleaseNotes = AppUpdateService.formatReleaseNotesForDisplay(p.latestKnownNotes)
                        val detectedVariant = if (p.latestKnownApkName.isNotBlank()) {
                            AppUpdateService.extractApkVariantTag(p.latestKnownApkName, primaryAbiTag)
                        } else {
                            primaryAbiTag
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_updates_available_panel")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (titleJustRepeatsVersion) "Novedades de la versión" else cleanReleaseTitle,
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
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    SourceSemanticBadge(
                                        label = "APK sugerida: $detectedVariant",
                                        icon = Icons.Filled.Memory,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier
                                            .align(Alignment.CenterVertically)
                                            .testTag("settings_device_abi_tag")
                                    )
                                    if (secondaryAbis.isNotEmpty()) {
                                        Text(
                                            text = "Compatible: ${secondaryAbis.joinToString(", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Block D: Controls
                    val hasDirectApk = state.updateAvailable &&
                        p.latestKnownDownloadUrl.isNotBlank() &&
                        (p.latestKnownApkName.endsWith(".apk", ignoreCase = true) ||
                            p.latestKnownDownloadUrl.contains(".apk", ignoreCase = true))
                    val targetReleasePage = p.latestKnownReleasePageUrl.ifBlank { AppUpdateService.GITHUB_RELEASES_URL }

                    val largeFontScale = LocalDensity.current.fontScale >= 1.25f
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
                                    text = if (state.isCheckingUpdates) "Buscando…" else "Comprobar ahora",
                                    maxLines = if (largeFontScale) 2 else 1,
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
                                    maxLines = if (largeFontScale) 2 else 1,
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
                            Text("Ver en GitHub")
                        }
                    }
                }

                PreferenceInsetDivider()

                PreferenceSwitchRow(
                    title = "Descarga directa",
                    subtitle = if (p.directUpdateDownloadEnabled) {
                        "Descarga el APK directo al teléfono"
                    } else {
                        "Abre GitHub en el navegador"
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
    onRefreshChangelog: () -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {}
) {
    val p = state.prefs
    val lastConfigTimestamp = p.lastSyncEpochMillis.takeIf { it > 0L }
        ?: p.activeConfigTimestampMillis.takeIf { it > 0L }
        ?: p.lastForecastUpdateEpochMillis.takeIf { it > 0L }

    item(key = "about_status_and_brand_card") {
        val statusColors = LocalElectricStatusColors.current
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Estado de la aplicación")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("settings_about_status_card")
                ) {
                    // App identity block (without floating Datos badge underneath)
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

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    // Strictly read-only informational summary of the 3 external sources
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_about_sources_panel")
                    ) {
                        Text(
                            text = "Estado de las fuentes",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )

                        // 1. Configuración JSON comunitaria
                        val jsonLower = p.lastSyncStatus.lowercase()
                        val jsonOffline = "error de red" in jsonLower || "sin conexión" in jsonLower || "error http" in jsonLower
                        val jsonError = !jsonOffline && ("error" in jsonLower || "rechaz" in jsonLower || "inválid" in jsonLower || "incompat" in jsonLower || "excede" in jsonLower || "supera" in jsonLower)
                        val jsonConciseStatus = when {
                            jsonOffline -> "Sin conexión (se conservan datos locales)"
                            jsonError -> p.lastSyncStatus
                            "ya tienes la versión más reciente" in jsonLower || "al día" in jsonLower -> "Al día"
                            "actualizado" in jsonLower -> "Actualizado desde HTTPS"
                            p.lastSyncEpochMillis > 0L -> "Sincronizado"
                            else -> "Sin descargas HTTPS recientes"
                        }
                        SourceSummaryItem(
                            title = "Configuración JSON",
                            badges = {
                                SourceSemanticBadge(
                                    label = "Datos v${p.activeConfigVersionName}",
                                    icon = Icons.Filled.Verified,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.testTag("settings_about_data_version_badge")
                                )
                                if (jsonOffline || jsonError) {
                                    SourceSemanticBadge(
                                        label = if (jsonOffline) "Sin conexión" else "Error",
                                        icon = if (jsonOffline) Icons.Filled.CloudOff else Icons.Filled.ErrorOutline,
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            },
                            details = listOfNotNull(
                                "Origen: ${p.activeConfigSource}",
                                lastConfigTimestamp?.let {
                                    "Última descarga: ${ScheduleEngine.formatDateTimeReadable(it, p.use24HourFormat, activeZone)}"
                                },
                                "Estado: $jsonConciseStatus"
                            ),
                            modifier = Modifier.testTag("settings_about_source_json")
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        // 2. Horarios solares de Nueva Gerona
                        val todayIso = LocalDate.now(activeZone).toString()
                        val solarOffline = p.autoSolarSyncEnabled && "sin conexión" in p.solarLastStatus.lowercase()
                        val hasTodaySolarCache = p.solarCachedDate == todayIso && p.solarCachedRawJson.isNotBlank()
                        val (solarLabel, solarBg, solarFg, solarIcon) = when {
                            solarOffline -> Quad(
                                "Sin conexión",
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                                Icons.Filled.CloudOff
                            )
                            !p.autoSolarSyncEnabled -> Quad(
                                "Manual",
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                                Icons.Filled.Tune
                            )
                            hasTodaySolarCache -> Quad(
                                "Caché de hoy",
                                statusColors.serviceContainer,
                                statusColors.onServiceContainer,
                                Icons.Filled.CheckCircle
                            )
                            p.solarLastSyncEpochMillis > 0L -> Quad(
                                "Automático",
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                Icons.Filled.WbTwilight
                            )
                            else -> Quad(
                                "Sin comprobar",
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                Icons.Filled.Schedule
                            )
                        }
                        val srStr = ScheduleEngine.formatMinuteOfDay(p.sunriseMinutes, p.use24HourFormat)
                        val ssStr = ScheduleEngine.formatMinuteOfDay(p.sunsetMinutes, p.use24HourFormat)
                        SourceSummaryItem(
                            title = "Horarios solares",
                            badges = {
                                SourceSemanticBadge(
                                    label = solarLabel,
                                    icon = solarIcon,
                                    containerColor = solarBg,
                                    contentColor = solarFg
                                )
                            },
                            details = if (p.autoSolarSyncEnabled) {
                                listOfNotNull(
                                    "Alba $srStr · Ocaso $ssStr",
                                    if (p.solarCachedDate.isNotBlank()) {
                                        "Caché: ${p.solarCachedDate}"
                                    } else {
                                        "Caché: Valores locales predeterminados"
                                    },
                                    p.solarLastSyncEpochMillis.takeIf { it > 0L }?.let {
                                        "Última sincronización: ${ScheduleEngine.formatDateTimeReadable(it, p.use24HourFormat, activeZone)}"
                                    }
                                )
                            } else {
                                listOf(
                                    "Alba $srStr · Ocaso $ssStr",
                                    "Origen: Configuración manual local"
                                )
                            },
                            modifier = Modifier.testTag("settings_about_source_solar")
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        // 3. Actualizaciones de la app
                        val normalizedRemoteVer = AppUpdateService.normalizeVersionLabel(p.latestKnownTag)
                        val isUpdateOffline = p.latestKnownStatus.contains("Sin conexión", ignoreCase = true) ||
                            p.latestKnownStatus.contains("No se pudo", ignoreCase = true)
                        val isUpdateUnchecked = !state.updateAvailable && !isUpdateOffline &&
                            p.lastUpdateCheckEpochMillis == 0L && p.latestKnownTag.isBlank()
                        val (updLabel, updBg, updFg, updIcon) = when {
                            state.updateAvailable -> Quad(
                                "Disponible $normalizedRemoteVer",
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                Icons.Filled.SystemUpdate
                            )
                            isUpdateOffline -> Quad(
                                "Sin conexión",
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                                Icons.Filled.CloudOff
                            )
                            isUpdateUnchecked -> Quad(
                                "Sin comprobar",
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                Icons.Filled.Schedule
                            )
                            else -> Quad(
                                "Al día",
                                statusColors.serviceContainer,
                                statusColors.onServiceContainer,
                                Icons.Filled.CheckCircle
                            )
                        }
                        val freqLabel = when (p.updateCheckIntervalHours) {
                            0 -> "Solo al abrir"
                            else -> "Cada ${p.updateCheckIntervalHours} h"
                        }
                        SourceSummaryItem(
                            title = "Actualizaciones de la app",
                            badges = {
                                SourceSemanticBadge(
                                    label = updLabel,
                                    icon = updIcon,
                                    containerColor = updBg,
                                    contentColor = updFg
                                )
                            },
                            details = listOfNotNull(
                                if (p.lastUpdateCheckEpochMillis > 0L) {
                                    "Última comprobación: ${ScheduleEngine.formatDateTimeReadable(p.lastUpdateCheckEpochMillis, p.use24HourFormat, activeZone)}"
                                } else {
                                    "Sin comprobación reciente"
                                },
                                "Frecuencia automática: $freqLabel"
                            ),
                            modifier = Modifier.testTag("settings_about_source_updates")
                        )
                    }
                }
            }
        }
    }

    item(key = "about_changelog_card") {
        val statusColors = LocalElectricStatusColors.current
        val history = state.changelogHistory.ifEmpty { AppChangelogCatalog.liteHistory() }
        var showAllVersions by rememberSaveable { mutableStateOf(false) }
        val visibleReleases = if (showAllVersions) history else history.take(1)
        val (sourceLabel, sourceBg, sourceFg) = when (state.changelogSource) {
            ChangelogHistorySource.REMOTE_LIVE -> Triple(
                "GitHub • En vivo",
                statusColors.serviceContainer,
                statusColors.onServiceContainer
            )
            ChangelogHistorySource.LOCAL_CACHE -> Triple(
                "GitHub • Sincronizado",
                MaterialTheme.colorScheme.secondaryContainer,
                MaterialTheme.colorScheme.onSecondaryContainer
            )
            ChangelogHistorySource.BUNDLED -> Triple(
                "Incluido en la app",
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val showSyncTimestamp = state.changelogSyncEpochMillis > 0L &&
            state.changelogSource != ChangelogHistorySource.BUNDLED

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
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = sourceBg,
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {}
                                .testTag("settings_about_changelog_source_badge")
                        ) {
                            Text(
                                text = sourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sourceFg,
                                maxLines = if (largeFontScale) 2 else 1,
                                softWrap = largeFontScale,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (showSyncTimestamp) {
                            Text(
                                text = "Sync: ${ScheduleEngine.formatDateTimeReadable(state.changelogSyncEpochMillis, p.use24HourFormat, activeZone)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (largeFontScale) 2 else 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .testTag("settings_about_changelog_sync_time")
                            )
                        }
                    }

                    visibleReleases.forEachIndexed { relIdx, release ->
                        if (relIdx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                        val entryLargeFont = LocalDensity.current.fontScale >= 1.25f
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_about_changelog_entry_$relIdx")
                        ) {
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = release.version,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = if (entryLargeFont) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                                ) {
                                    Text(
                                        text = release.dateLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (entryLargeFont) 2 else 1,
                                        softWrap = entryLargeFont,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (release.sections.isNotEmpty()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    release.sections.forEach { section ->
                                        val (pillBg, pillFg, symbol) = when (section.title.lowercase()) {
                                            "agregado" -> Triple(
                                                statusColors.serviceContainer,
                                                statusColors.onServiceContainer,
                                                "+"
                                            )
                                            "cambiado" -> Triple(
                                                MaterialTheme.colorScheme.secondaryContainer,
                                                MaterialTheme.colorScheme.onSecondaryContainer,
                                                "↻"
                                            )
                                            "corregido" -> Triple(
                                                MaterialTheme.colorScheme.tertiaryContainer,
                                                MaterialTheme.colorScheme.onTertiaryContainer,
                                                "✓"
                                            )
                                            "eliminado" -> Triple(
                                                statusColors.outageContainer,
                                                statusColors.onOutageContainer,
                                                "−"
                                            )
                                            else -> Triple(
                                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                                MaterialTheme.colorScheme.onSurfaceVariant,
                                                "•"
                                            )
                                        }
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = pillBg
                                            ) {
                                                Text(
                                                    text = "$symbol ${section.title}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = pillFg,
                                                    maxLines = if (entryLargeFont) 2 else 1,
                                                    softWrap = entryLargeFont,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            section.items.forEach { bulletText ->
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.Top,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 4.dp)
                                                ) {
                                                    Text(
                                                        text = "•",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = pillFg
                                                    )
                                                    Text(
                                                        text = bulletText,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        softWrap = true,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = release.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = if (entryLargeFont) 4 else 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (history.size > 1) {
                        val toggleLargeFont = LocalDensity.current.fontScale >= 1.25f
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
                                maxLines = if (toggleLargeFont) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    item(key = "about_credits_card") {
        val creditsLargeFont = LocalDensity.current.fontScale >= 1.25f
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
                            shape = LuzIslaExpressiveShapes.SquircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(38.dp)
                                .aspectRatio(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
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
                            maxLines = if (creditsLargeFont) 2 else 1,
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Puedes exportar respaldos, validar integridad SHA-256 o restaurar copias locales desde Importar, exportar y respaldos.",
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

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

@Composable
private fun SourceSemanticBadge(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        modifier = modifier.semantics(mergeDescendants = true) {}
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                softWrap = true
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceSummaryItem(
    title: String,
    badges: @Composable () -> Unit,
    details: List<String>,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                softWrap = true,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            badges()
        }
        details.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = true
            )
        }
    }
}

internal fun formatRelativeSyncTime(
    epochMillis: Long,
    use24h: Boolean,
    zoneId: ZoneId,
    neverLabel: String,
    nowMillis: Long = System.currentTimeMillis()
): String {
    if (epochMillis <= 0L) return neverLabel
    val diffMinutes = ((nowMillis - epochMillis).coerceAtLeast(0L)) / 60_000L
    return when {
        diffMinutes < 1L -> "hace un momento"
        diffMinutes < 60L -> "hace $diffMinutes min"
        diffMinutes < 24L * 60L -> "hace ${diffMinutes / 60L} h"
        else -> ScheduleEngine.formatDateTimeReadable(epochMillis, use24h, zoneId)
    }
}

