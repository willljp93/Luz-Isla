package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.ThemeMode
import com.example.domain.version.AppVersionConfig
import com.example.sync.AppUpdateService
import com.example.ui.components.AdaptiveScreenHeader
import com.example.ui.components.IslaEmblemBadge
import com.example.ui.components.PreferenceGroupCard
import com.example.ui.components.PreferenceInsetDivider
import com.example.ui.components.PreferenceNavigationRow
import com.example.ui.components.PreferenceSectionHeader
import java.time.Instant
import java.time.ZoneId

enum class SettingsDestination(
    val title: String,
    val subtitle: String
) {
    APPEARANCE(
        title = "Apariencia e interfaz",
        subtitle = "Tema visual, animaciones, widgets y ciclo solar"
    ),
    TIMEZONE_FORMAT(
        title = "Zona horaria y formato",
        subtitle = "Huso horario GMT/IANA y reloj de 12 h o 24 h"
    ),
    APP_STATUS(
        title = "Estado de la aplicación",
        subtitle = "Versión instalada, datos activos y origen de horarios"
    ),
    DATA_SYNC(
        title = "Sincronización",
        subtitle = "Comprobación al iniciar y fuente JSON por HTTPS"
    ),
    IMPORT_EXPORT(
        title = "Importar, exportar y respaldos",
        subtitle = "Códigos compartibles LUZ1, JSON y copias locales"
    ),
    NOTIFICATIONS(
        title = "Notificaciones",
        subtitle = "Avisos locales, antelación y circuitos monitoreados"
    ),
    UPDATES(
        title = "Actualizaciones y descargas",
        subtitle = "Control de versión, GitHub Releases y canales"
    ),
    ABOUT(
        title = "Acerca de Luz Isla",
        subtitle = "Información general, aviso y origen de la programación"
    )
}

@Composable
fun SettingsHubContent(
    state: SettingsUiState,
    activeZone: ZoneId,
    currentNowMillis: Long,
    listState: LazyListState,
    bottomOverlayPadding: Dp,
    onNavigate: (SettingsDestination) -> Unit
) {
    val p = state.prefs
    val nowInstant = Instant.ofEpochMilli(currentNowMillis)

    val themeLabel = when (p.themeMode) {
        ThemeMode.SYSTEM -> "Sistema"
        ThemeMode.LIGHT -> "Claro"
        ThemeMode.DARK -> "Oscuro"
    }
    val tzLabel = if (p.useSystemTimezone) {
        "Automática (${ScheduleEngine.formatGmtOffset(activeZone, nowInstant)})"
    } else {
        "Manual (${ScheduleEngine.formatGmtOffset(activeZone, nowInstant)})"
    }
    val formatLabel = if (p.use24HourFormat) "24 horas" else "12 horas"

    val notificationSubtitle = when {
        !state.notificationSummary.anyAlertEnabled ->
            "Alertas desactivadas • Toca para configurar avisos"
        state.notificationSummary.favoritesOnly && state.notificationSummary.monitoredCircuitCount == 0 ->
            "Sin favoritos activos • Revisa el alcance de avisos"
        state.notificationSummary.favoritesOnly ->
            "Solo favoritos (${state.notificationSummary.monitoredCircuitCount} circuitos)"
        else ->
            "${state.notificationSummary.monitoredCircuitCount} circuito(s) activos • ${if (p.notifyLeadMinutes == 0) "En la hora" else "${p.notifyLeadMinutes} min antes"}"
    }

    val syncSubtitle = if (p.checkAllOnAppOpen) {
        "Comprobación automática al abrir • URL HTTPS configurada"
    } else {
        "Comprobación manual • Fuente JSON por HTTPS"
    }

    val updateBadge = if (state.updateAvailable) {
        AppUpdateService.normalizeVersionLabel(p.latestKnownTag)
    } else {
        "Al día"
    }

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize()
    ) {
        val useTwoColumns = maxWidth >= 680.dp

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (useTwoColumns) 960.dp else 760.dp)
                .testTag("settings_hub_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 12.dp,
                end = 16.dp,
                bottom = 20.dp + bottomOverlayPadding
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "settings_hub_header") {
                AdaptiveScreenHeader(
                    title = "Ajustes",
                    subtitle = "Preferencias visuales, reloj, datos y notificaciones",
                    trailingContent = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                IslaEmblemBadge(
                                    state = state.primaryHomeState,
                                    enableAnimation = false,
                                    size = 22.dp
                                )
                                Text(
                                    text = "v${AppVersionConfig.APP_VERSION_NAME}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                )
            }

            if (useTwoColumns) {
                item(key = "settings_hub_two_col_row_1") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            PersonalizationGroup(
                                themeLabel = themeLabel,
                                widgetStyleLabel = p.widgetCardStyle.label,
                                onNavigate = onNavigate
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            SyncAndDataGroup(
                                syncSubtitle = syncSubtitle,
                                hasBackup = state.hasBackup,
                                onNavigate = onNavigate
                            )
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            TimeAndStatusGroup(
                                tzLabel = tzLabel,
                                formatLabel = formatLabel,
                                configVersionName = p.activeConfigVersionName,
                                onNavigate = onNavigate
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            NotificationsAndAppGroup(
                                notificationSubtitle = notificationSubtitle,
                                updateAvailable = state.updateAvailable,
                                updateBadge = updateBadge,
                                latestKnownTag = p.latestKnownTag,
                                onNavigate = onNavigate
                            )
                        }
                    }
                }
            } else {
                item(key = "settings_hub_group_personalization") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PersonalizationGroup(
                            themeLabel = themeLabel,
                            widgetStyleLabel = p.widgetCardStyle.label,
                            onNavigate = onNavigate
                        )
                    }
                }
                item(key = "settings_hub_group_time_status") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeAndStatusGroup(
                            tzLabel = tzLabel,
                            formatLabel = formatLabel,
                            configVersionName = p.activeConfigVersionName,
                            onNavigate = onNavigate
                        )
                    }
                }
                item(key = "settings_hub_group_sync_data") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SyncAndDataGroup(
                            syncSubtitle = syncSubtitle,
                            hasBackup = state.hasBackup,
                            onNavigate = onNavigate
                        )
                    }
                }
                item(key = "settings_hub_group_notifications_app") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NotificationsAndAppGroup(
                            notificationSubtitle = notificationSubtitle,
                            updateAvailable = state.updateAvailable,
                            updateBadge = updateBadge,
                            latestKnownTag = p.latestKnownTag,
                            onNavigate = onNavigate
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalizationGroup(
    themeLabel: String,
    widgetStyleLabel: String,
    onNavigate: (SettingsDestination) -> Unit
) {
    PreferenceSectionHeader("Personalización")
    PreferenceGroupCard {
        PreferenceNavigationRow(
            icon = Icons.Filled.Palette,
            title = "Apariencia e interfaz",
            subtitle = "Tema $themeLabel • Widgets: $widgetStyleLabel • Ciclo solar y barra",
            badgeText = themeLabel,
            onClick = { onNavigate(SettingsDestination.APPEARANCE) },
            modifier = Modifier.testTag("settings_hub_appearance")
        )
    }
}

@Composable
private fun TimeAndStatusGroup(
    tzLabel: String,
    formatLabel: String,
    configVersionName: String,
    onNavigate: (SettingsDestination) -> Unit
) {
    PreferenceSectionHeader("Hora y estado")
    PreferenceGroupCard {
        PreferenceNavigationRow(
            icon = Icons.Filled.Schedule,
            title = "Zona horaria y formato",
            subtitle = "$tzLabel • $formatLabel",
            badgeText = formatLabel,
            onClick = { onNavigate(SettingsDestination.TIMEZONE_FORMAT) },
            modifier = Modifier.testTag("settings_hub_timezone_format")
        )
        PreferenceInsetDivider()
        PreferenceNavigationRow(
            icon = Icons.Filled.Verified,
            title = "Estado de la aplicación",
            subtitle = "Luz Isla v${AppVersionConfig.APP_VERSION_NAME} • Configuración v$configVersionName",
            badgeText = "v$configVersionName",
            onClick = { onNavigate(SettingsDestination.APP_STATUS) },
            modifier = Modifier.testTag("settings_hub_app_status")
        )
    }
}

@Composable
private fun SyncAndDataGroup(
    syncSubtitle: String,
    hasBackup: Boolean,
    onNavigate: (SettingsDestination) -> Unit
) {
    PreferenceSectionHeader("Datos y sincronización")
    PreferenceGroupCard {
        PreferenceNavigationRow(
            icon = Icons.Filled.CloudSync,
            title = "Sincronización",
            subtitle = syncSubtitle,
            onClick = { onNavigate(SettingsDestination.DATA_SYNC) },
            modifier = Modifier.testTag("settings_hub_data_sync")
        )
        PreferenceInsetDivider()
        PreferenceNavigationRow(
            icon = Icons.Filled.ImportExport,
            title = "Importar, exportar y respaldos",
            subtitle = "Compartir código LUZ1, archivo JSON o restaurar copia",
            badgeText = if (hasBackup) "Respaldo" else null,
            onClick = { onNavigate(SettingsDestination.IMPORT_EXPORT) },
            modifier = Modifier.testTag("settings_hub_import_export")
        )
    }
}

@Composable
private fun NotificationsAndAppGroup(
    notificationSubtitle: String,
    updateAvailable: Boolean,
    updateBadge: String,
    latestKnownTag: String,
    onNavigate: (SettingsDestination) -> Unit
) {
    PreferenceSectionHeader("Avisos y aplicación")
    PreferenceGroupCard {
        PreferenceNavigationRow(
            icon = Icons.Filled.Notifications,
            title = "Notificaciones",
            subtitle = notificationSubtitle,
            onClick = { onNavigate(SettingsDestination.NOTIFICATIONS) },
            modifier = Modifier.testTag("settings_hub_notifications")
        )
        PreferenceInsetDivider()
        PreferenceNavigationRow(
            icon = Icons.Filled.SystemUpdate,
            title = "Actualizaciones y descargas",
            subtitle = if (updateAvailable) {
                "Nueva versión disponible: ${AppUpdateService.normalizeVersionLabel(latestKnownTag)}"
            } else {
                "Comprobar nuevas versiones y canales oficiales"
            },
            badgeText = updateBadge,
            badgeHighlighted = updateAvailable,
            onClick = { onNavigate(SettingsDestination.UPDATES) },
            modifier = Modifier.testTag("settings_hub_updates")
        )
        PreferenceInsetDivider()
        PreferenceNavigationRow(
            icon = Icons.Filled.Info,
            title = "Acerca de Luz Isla",
            subtitle = "Compilación #${AppVersionConfig.APP_VERSION_CODE} • Aviso sobre horarios programados",
            onClick = { onNavigate(SettingsDestination.ABOUT) },
            modifier = Modifier.testTag("settings_hub_about")
        )
    }
}
