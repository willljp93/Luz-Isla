package com.example.ui.screens.settings

import android.os.Build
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.UserPreferences
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.BottomBarBehavior
import com.example.domain.model.ThemeMode
import com.example.domain.model.WidgetCardStyle
import com.example.domain.version.AppVersionConfig
import com.example.ui.components.IslaEmblemBadge
import com.example.ui.components.PreferenceGroupCard
import com.example.ui.components.PreferenceInsetDivider
import com.example.ui.components.PreferenceRadioCard
import com.example.ui.components.PreferenceSectionHeader
import com.example.ui.components.PreferenceSwitchRow
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.appearanceDetailItems(
    state: SettingsUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetEnableElectricAnimations: (Boolean) -> Unit,
    onSetBottomBarBehavior: (BottomBarBehavior) -> Unit,
    onSetCenterTimelineOnNow: (Boolean) -> Unit,
    onSetShowProgrammingInfoDefault: (Boolean) -> Unit,
    onSetWidgetCardStyle: (WidgetCardStyle) -> Unit,
    onOpenDayNightDialog: () -> Unit,
    onSyncSolarNow: () -> Unit,
    onOpenSolarAttribution: () -> Unit,
    onSetDynamicLauncherIcon: (Boolean) -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val p = state.prefs

    item(key = "appearance_theme_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Tema visual")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PreferenceRadioCard(
                    title = "Automático del sistema",
                    subtitle = "Sigue automáticamente el modo claro u oscuro de Android",
                    icon = Icons.Filled.BrightnessAuto,
                    selected = p.themeMode == ThemeMode.SYSTEM,
                    onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                    modifier = Modifier.testTag("settings_theme_system")
                )
                PreferenceRadioCard(
                    title = "Claro",
                    subtitle = "Superficies luminosas pensadas para máxima legibilidad de día",
                    icon = Icons.Filled.LightMode,
                    selected = p.themeMode == ThemeMode.LIGHT,
                    onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                    modifier = Modifier.testTag("settings_theme_light")
                )
                PreferenceRadioCard(
                    title = "Oscuro",
                    subtitle = "Menor fatiga visual en entornos nocturnos o cortes de energía",
                    icon = Icons.Filled.DarkMode,
                    selected = p.themeMode == ThemeMode.DARK,
                    onClick = { onSetThemeMode(ThemeMode.DARK) },
                    modifier = Modifier.testTag("settings_theme_dark")
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PreferenceGroupCard {
                    PreferenceSwitchRow(
                        title = "Colores dinámicos del sistema",
                        subtitle = "Adapta la paleta de acentos al fondo de pantalla (Android 12+)",
                        icon = Icons.Filled.Palette,
                        checked = p.dynamicColor,
                        onCheckedChange = onSetDynamicColor,
                        modifier = Modifier.testTag("settings_dynamic_color_switch")
                    )
                }
            }
        }
    }

    item(key = "appearance_behavior_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Comportamiento e interfaz")
            PreferenceGroupCard {
                PreferenceSwitchRow(
                    title = "Centrar línea de tiempo en la hora actual",
                    subtitle = "En Hoy muestra una ventana móvil de 12 h antes y 12 h después con Ahora fijo al centro",
                    icon = Icons.Filled.Timeline,
                    checked = p.centerTimelineOnNow,
                    onCheckedChange = onSetCenterTimelineOnNow,
                    modifier = Modifier.testTag("settings_center_timeline_switch")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Mostrar info detallada por defecto",
                    subtitle = "Despliega automáticamente la explicación de cada categoría en Circuitos > Programación",
                    icon = Icons.Outlined.Info,
                    checked = p.showProgrammingCategoryInfoByDefault,
                    onCheckedChange = onSetShowProgrammingInfoDefault,
                    modifier = Modifier.testTag("settings_programming_info_default_switch")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Animaciones sutiles de estado eléctrico",
                    subtitle = "Pulso luminoso discreto en tarjetas y emblemas con servicio activo",
                    icon = Icons.Filled.AutoAwesome,
                    checked = p.enableElectricAnimations,
                    onCheckedChange = onSetEnableElectricAnimations,
                    modifier = Modifier.testTag("settings_electric_animations_switch")
                )
            }
        }
    }

    item(key = "appearance_bottom_bar_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Barra de navegación inferior")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BottomBarBehavior.entries.forEach { behavior ->
                    val behaviorIcon = when (behavior) {
                        BottomBarBehavior.AUTO -> Icons.Filled.SwapVert
                        BottomBarBehavior.PILL_HANDLE -> Icons.Filled.DragHandle
                    }
                    PreferenceRadioCard(
                        title = behavior.label,
                        subtitle = behavior.description,
                        icon = behaviorIcon,
                        selected = p.bottomBarBehavior == behavior,
                        onClick = { onSetBottomBarBehavior(behavior) },
                        modifier = Modifier.testTag("settings_bottom_bar_${behavior.name.lowercase()}")
                    )
                }
            }
        }
    }

    item(key = "appearance_widgets_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Tarjetas de widgets en pantalla")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Estilo visual de los widgets",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Elige el fondo aplicado a los widgets del escritorio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetCardStyle.entries.forEach { style ->
                            val styleIcon = when (style) {
                                WidgetCardStyle.SYSTEM -> Icons.Filled.AutoAwesome
                                WidgetCardStyle.LIGHT -> Icons.Filled.LightMode
                                WidgetCardStyle.DARK -> Icons.Filled.DarkMode
                                WidgetCardStyle.TRANSPARENT -> Icons.Filled.Opacity
                            }
                            FilterChip(
                                selected = p.widgetCardStyle == style,
                                onClick = { onSetWidgetCardStyle(style) },
                                leadingIcon = {
                                    Icon(imageVector = styleIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(style.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_widget_style_${style.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }

    item(key = "appearance_solar_icon_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Ciclo solar, ícono y asistente")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WbTwilight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Amanecer y atardecer",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (p.autoSolarSyncEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                        ) {
                            Text(
                                text = if (p.autoSolarSyncEnabled) "Automático" else "Manual",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "Día / Noche: ${ScheduleEngine.formatMinuteOfDay(p.sunriseMinutes, p.use24HourFormat)}\u2060–\u2060${ScheduleEngine.formatMinuteOfDay(p.sunsetMinutes, p.use24HourFormat)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = buildString {
                            append(p.solarLastStatus)
                            if (p.solarCachedDate.isNotBlank()) {
                                append(" • Caché: ${p.solarCachedDate}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SettingsResponsiveButtonPair(
                        first = { btnMod ->
                            OutlinedButton(
                                onClick = onOpenDayNightDialog,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = btnMod
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_day_night_config_button")
                            ) {
                                Text("Configurar", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                Text("Sincronizar", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    )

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

                PreferenceInsetDivider()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .toggleable(
                            value = p.dynamicLauncherIconEnabled,
                            onValueChange = onSetDynamicLauncherIcon,
                            role = Role.Switch
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    IslaEmblemBadge(
                        state = if (p.dynamicLauncherIconEnabled) state.primaryHomeState else null,
                        enableAnimation = p.enableElectricAnimations,
                        size = 46.dp
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Ícono dinámico del lanzador",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.hasPrimaryHome) {
                                "Vinculado a ${state.primaryHomeLabel}: verde con servicio, rojo sin servicio, azul predeterminado."
                            } else {
                                "Marca un circuito como 'Mi vivienda' en Inicio para que el ícono cambie según su estado."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = p.dynamicLauncherIconEnabled, onCheckedChange = null)
                }

                PreferenceInsetDivider()

                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedButton(
                        onClick = onReplayOnboarding,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_replay_onboarding_button")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Repetir asistente inicial", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

fun LazyListScope.timezoneAndFormatDetailItems(
    prefs: UserPreferences,
    activeZone: ZoneId,
    currentNowMillis: Long,
    onSetTimezonePreference: (Boolean, String) -> Unit,
    onOpenTimezoneDialog: () -> Unit,
    onSetUse24HourFormat: (Boolean) -> Unit
) {
    val nowInstant = Instant.ofEpochMilli(currentNowMillis)
    val systemZone = ZoneId.systemDefault()
    val detectedLabel = ScheduleEngine.formatReadableZoneTitle(systemZone, nowInstant)
    val activeZoneSummary = ScheduleEngine.formatReadableZoneTitle(activeZone, nowInstant)

    item(key = "tz_preview_card") {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Hora actual: ${ScheduleEngine.formatTime(currentNowMillis, prefs.use24HourFormat, activeZone)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Zona activa: $activeZoneSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Detectado en dispositivo: $detectedLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    item(key = "tz_source_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Origen de zona horaria")
            PreferenceRadioCard(
                title = "Automático (${ScheduleEngine.formatGmtOffset(systemZone, nowInstant)})",
                subtitle = detectedLabel,
                icon = Icons.Filled.Language,
                selected = prefs.useSystemTimezone,
                onClick = { onSetTimezonePreference(true, prefs.manualTimezoneId) },
                modifier = Modifier.testTag("settings_tz_auto_chip")
            )
            PreferenceRadioCard(
                title = if (!prefs.useSystemTimezone) {
                    "Manual (${ScheduleEngine.formatGmtOffset(activeZone, nowInstant)})"
                } else {
                    "Manual (elegir huso horario)"
                },
                subtitle = "Configura una zona GMT o IANA fija sin depender del sistema",
                icon = Icons.Filled.Tune,
                selected = !prefs.useSystemTimezone,
                onClick = onOpenTimezoneDialog,
                modifier = Modifier.testTag("settings_tz_manual_chip")
            )
            OutlinedButton(
                onClick = onOpenTimezoneDialog,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("settings_tz_picker_button")
            ) {
                Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Seleccionar huso horario / GMT",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    item(key = "tz_format_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Formato de reloj")
            PreferenceRadioCard(
                title = "12 horas (AM / PM)",
                subtitle = "Ejemplo: ${ScheduleEngine.formatTime12h(currentNowMillis, activeZone)}",
                icon = Icons.Filled.AccessTime,
                selected = !prefs.use24HourFormat,
                onClick = { onSetUse24HourFormat(false) },
                modifier = Modifier.testTag("settings_format_12h_chip")
            )
            PreferenceRadioCard(
                title = "24 horas",
                subtitle = "Ejemplo: ${ScheduleEngine.formatTime24h(currentNowMillis, activeZone)}",
                icon = Icons.Filled.Schedule,
                selected = prefs.use24HourFormat,
                onClick = { onSetUse24HourFormat(true) },
                modifier = Modifier.testTag("settings_format_24h_chip")
            )
        }
    }
}

fun LazyListScope.appStatusDetailItems(
    prefs: UserPreferences,
    activeZone: ZoneId
) {
    item(key = "app_status_main_card") {
        PreferenceGroupCard {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp)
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
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Luz Isla v${AppVersionConfig.APP_VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Compilación #${AppVersionConfig.APP_VERSION_CODE}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Datos v${prefs.activeConfigVersionName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                val lastTimestamp = prefs.activeConfigTimestampMillis.takeIf { it > 0L }
                    ?: prefs.lastForecastUpdateEpochMillis.takeIf { it > 0L }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = "Origen de la configuración",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = prefs.activeConfigSource,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (lastTimestamp != null) {
                            Text(
                                text = "Actualizado: ${ScheduleEngine.formatDateTimeReadable(lastTimestamp, prefs.use24HourFormat, activeZone)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Zona horaria aplicada: ${ScheduleEngine.formatReadableZoneTitle(activeZone)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsResponsiveButtonPair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    val fontScale = LocalDensity.current.fontScale
    if (fontScale >= 1.25f) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    }
}
