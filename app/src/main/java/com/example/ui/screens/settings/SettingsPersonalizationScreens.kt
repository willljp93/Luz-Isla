package com.example.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.example.data.preferences.UserPreferences
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.BottomBarBehavior
import com.example.domain.model.ThemeMode
import com.example.domain.model.WidgetBackdrop
import com.example.domain.model.WidgetContentOptions
import com.example.domain.model.WidgetTheme
import com.example.ui.components.IslaEmblemBadge
import com.example.ui.components.PreferenceGroupCard
import com.example.ui.components.PreferenceInsetDivider
import com.example.ui.components.PreferenceRadioCard
import com.example.ui.components.PreferenceSectionHeader
import com.example.ui.components.PreferenceSwitchRow
import com.example.ui.components.SingleLineScrollableRow
import java.time.Instant
import java.time.ZoneId

fun LazyListScope.appearanceDetailItems(
    state: SettingsUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetLiteMode: (Boolean) -> Unit,
    onSetEnableElectricAnimations: (Boolean) -> Unit,
    onSetBottomBarBehavior: (BottomBarBehavior) -> Unit,
    onSetCenterTimelineOnNow: (Boolean) -> Unit,
    onSetTimelineHourStepHours: (Int) -> Unit,
    onSetShowProgrammingInfoDefault: (Boolean) -> Unit,
    onSetWidgetTheme: (WidgetTheme) -> Unit,
    onSetWidgetBackdrop: (WidgetBackdrop) -> Unit,
    onSetWidgetDefaultContent: (WidgetContentOptions) -> Unit,
    onSetDynamicLauncherIcon: (Boolean) -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val p = state.prefs

    item(key = "appearance_theme_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Tema visual")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PreferenceRadioCard(
                    title = "Sistema",
                    subtitle = "Sigue el tema claro u oscuro de Android",
                    icon = Icons.Filled.BrightnessAuto,
                    selected = p.themeMode == ThemeMode.SYSTEM,
                    onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                    modifier = Modifier.testTag("settings_theme_system")
                )
                PreferenceRadioCard(
                    title = "Claro",
                    subtitle = "Superficies claras",
                    icon = Icons.Filled.LightMode,
                    selected = p.themeMode == ThemeMode.LIGHT,
                    onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                    modifier = Modifier.testTag("settings_theme_light")
                )
                PreferenceRadioCard(
                    title = "Oscuro",
                    subtitle = "Superficies oscuras para poca luz",
                    icon = Icons.Filled.DarkMode,
                    selected = p.themeMode == ThemeMode.DARK,
                    onClick = { onSetThemeMode(ThemeMode.DARK) },
                    modifier = Modifier.testTag("settings_theme_dark")
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PreferenceGroupCard {
                    PreferenceSwitchRow(
                        title = "Colores dinámicos",
                        subtitle = "Usa la paleta del fondo de pantalla (Android 12+)",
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
                    title = "Centrar vista en hora actual",
                    subtitle = "En Hoy muestra 12 h antes y 12 h después",
                    icon = Icons.Filled.Timeline,
                    checked = p.centerTimelineOnNow,
                    onCheckedChange = onSetCenterTimelineOnNow,
                    modifier = Modifier.testTag("settings_center_timeline_switch")
                )
                PreferenceInsetDivider()
                TimelineHourStepSliderRow(
                    hourStepHours = p.timelineHourStepHours,
                    onSelectHourStep = onSetTimelineHourStepHours
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Ayuda en Programación",
                    subtitle = "Muestra guías al abrir Ciclos, Grupos y Fijos",
                    icon = Icons.Outlined.Info,
                    checked = p.showProgrammingCategoryInfoByDefault,
                    onCheckedChange = onSetShowProgrammingInfoDefault,
                    modifier = Modifier.testTag("settings_programming_info_default_switch")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Modo Lite",
                    subtitle = "Desactiva animaciones y desenfoques para mayor fluidez",
                    icon = Icons.Filled.Speed,
                    checked = p.liteMode,
                    onCheckedChange = onSetLiteMode,
                    modifier = Modifier.testTag("settings_lite_mode_switch")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Pulso eléctrico",
                    subtitle = if (p.liteMode) {
                        "Inactivo mientras el Modo Lite esté encendido"
                    } else {
                        "Pulso suave en tarjetas y emblema cuando hay servicio"
                    },
                    icon = Icons.Filled.AutoAwesome,
                    checked = p.enableElectricAnimations && !p.liteMode,
                    onCheckedChange = onSetEnableElectricAnimations,
                    enabled = !p.liteMode,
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
            PreferenceSectionHeader("Widgets en pantalla")
            PreferenceGroupCard {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Estilo predeterminado",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Base para nuevos widgets. Cada widget puede personalizarse aparte al agregarlo o mantenerlo pulsado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Tema",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                    SingleLineScrollableRow(
                        spacing = 6.dp,
                        selectedKey = p.widgetTheme
                    ) {
                        WidgetTheme.entries.forEach { theme ->
                            val themeIcon = when (theme) {
                                WidgetTheme.SYSTEM -> Icons.Filled.BrightnessAuto
                                WidgetTheme.LIGHT -> Icons.Filled.LightMode
                                WidgetTheme.DARK -> Icons.Filled.DarkMode
                            }
                            FilterChip(
                                selected = p.widgetTheme == theme,
                                onClick = { onSetWidgetTheme(theme) },
                                leadingIcon = {
                                    Icon(imageVector = themeIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(theme.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .scrollableItemKey(theme)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_widget_theme_${theme.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "Tipo de transparencia",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                    SingleLineScrollableRow(
                        spacing = 6.dp,
                        selectedKey = p.widgetBackdrop
                    ) {
                        WidgetBackdrop.entries.forEach { backdrop ->
                            val backdropIcon = when (backdrop) {
                                WidgetBackdrop.SOLID -> Icons.Filled.Layers
                                WidgetBackdrop.ACRYLIC -> Icons.Filled.Opacity
                                WidgetBackdrop.TRANSPARENT -> Icons.Filled.AutoAwesome
                            }
                            FilterChip(
                                selected = p.widgetBackdrop == backdrop,
                                onClick = { onSetWidgetBackdrop(backdrop) },
                                leadingIcon = {
                                    Icon(imageVector = backdropIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(backdrop.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .scrollableItemKey(backdrop)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_widget_backdrop_${backdrop.name.lowercase()}")
                            )
                        }
                    }
                }
                PreferenceInsetDivider()
                val content = p.widgetDefaultContent
                PreferenceSwitchRow(
                    title = "Nombre del circuito",
                    subtitle = "Muestra el nombre propio junto al código",
                    icon = Icons.Filled.Tune,
                    checked = content.showCircuitName,
                    onCheckedChange = { onSetWidgetDefaultContent(content.copy(showCircuitName = it)) },
                    modifier = Modifier.testTag("settings_widget_default_show_name")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Detalles del circuito",
                    subtitle = "Muestra el reparto o nota descriptiva",
                    icon = Icons.Outlined.Info,
                    checked = content.showDetails,
                    onCheckedChange = { onSetWidgetDefaultContent(content.copy(showDetails = it)) },
                    modifier = Modifier.testTag("settings_widget_default_show_details")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Insignia de estado",
                    subtitle = "Etiqueta CON SERVICIO / SIN SERVICIO",
                    icon = Icons.Filled.AutoAwesome,
                    checked = content.showStatusBadge,
                    onCheckedChange = { onSetWidgetDefaultContent(content.copy(showStatusBadge = it)) },
                    modifier = Modifier.testTag("settings_widget_default_show_badge")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Tiempo restante",
                    subtitle = "Cuenta regresiva del período actual",
                    icon = Icons.Filled.Schedule,
                    checked = content.showRemainingTime,
                    onCheckedChange = { onSetWidgetDefaultContent(content.copy(showRemainingTime = it)) },
                    modifier = Modifier.testTag("settings_widget_default_show_remaining")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Próximo cambio",
                    subtitle = "Hora estimada del siguiente servicio o corte",
                    icon = Icons.Filled.AccessTime,
                    checked = content.showNextChange,
                    onCheckedChange = { onSetWidgetDefaultContent(content.copy(showNextChange = it)) },
                    modifier = Modifier.testTag("settings_widget_default_show_next")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Período actual",
                    subtitle = "Horario completo del bloque en widgets grandes",
                    icon = Icons.Filled.Timeline,
                    checked = content.showCurrentPeriod,
                    onCheckedChange = { onSetWidgetDefaultContent(content.copy(showCurrentPeriod = it)) },
                    modifier = Modifier.testTag("settings_widget_default_show_period")
                )
                PreferenceInsetDivider()
                PreferenceSwitchRow(
                    title = "Hora de actualización y recarga",
                    subtitle = "Pie horario y botón de refresco en widgets",
                    icon = Icons.Filled.RestartAlt,
                    checked = content.showUpdateTimeAndRefresh,
                    onCheckedChange = {
                        onSetWidgetDefaultContent(
                            content.copy(
                                showUpdateTimeAndRefresh = it,
                                showFavoritesHeaderTime = it
                            )
                        )
                    },
                    modifier = Modifier.testTag("settings_widget_default_show_refresh")
                )
            }
        }
    }

    item(key = "appearance_icon_assistant_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Ícono y asistente")
            PreferenceGroupCard {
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
                        enableAnimation = p.enableElectricAnimations && !p.liteMode,
                        size = 46.dp
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Ícono dinámico",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.hasPrimaryHome) {
                                "Según ${state.primaryHomeLabel}: verde con servicio y rojo sin servicio al salir"
                            } else {
                                "Elige 'Mi vivienda' en Inicio para activar el cambio al salir"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = p.dynamicLauncherIconEnabled, onCheckedChange = null)
                }

                PreferenceInsetDivider()

                Column(modifier = Modifier.padding(16.dp)) {
                    val largeFontScale = LocalDensity.current.fontScale >= 1.25f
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
                        Text(
                            text = "Asistente inicial",
                            maxLines = if (largeFontScale) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
    onSetUse24HourFormat: (Boolean) -> Unit,
    onSetCalendarWeekStart: (com.example.domain.engine.CalendarWeekStart) -> Unit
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
            PreferenceSectionHeader("Zona horaria")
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
                subtitle = "Usa una zona horaria fija, independientemente de la configuración del teléfono",
                icon = Icons.Filled.Tune,
                selected = !prefs.useSystemTimezone,
                onClick = onOpenTimezoneDialog,
                modifier = Modifier.testTag("settings_tz_manual_chip")
            )
            val largeFontScale = LocalDensity.current.fontScale >= 1.25f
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
                    text = "Elegir zona horaria",
                    maxLines = if (largeFontScale) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    item(key = "tz_format_group") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreferenceSectionHeader("Formato de hora")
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

    item(key = "tz_calendar_week_group") {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag("calendar_week_start_preference")
        ) {
            PreferenceSectionHeader("Calendario • Inicio de semana")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val effectiveWeekDef = com.example.domain.engine.CalendarWeekUtils.resolveWeekDefinition(prefs.calendarWeekStart)
                val effectiveDayName = effectiveWeekDef.firstDayOfWeek.getDisplayName(
                    java.time.format.TextStyle.FULL,
                    java.util.Locale.forLanguageTag("es-ES")
                ).replaceFirstChar { it.uppercase() }

                PreferenceRadioCard(
                    title = "Automático (Android)",
                    subtitle = "Sigue la configuración regional de tu dispositivo. (Actualmente: $effectiveDayName)",
                    icon = Icons.Filled.CalendarToday,
                    selected = prefs.calendarWeekStart == com.example.domain.engine.CalendarWeekStart.AUTOMATIC,
                    onClick = { onSetCalendarWeekStart(com.example.domain.engine.CalendarWeekStart.AUTOMATIC) },
                    modifier = Modifier.testTag("calendar_week_start_automatic")
                )
                PreferenceRadioCard(
                    title = "Domingo",
                    subtitle = "Organiza la semana de domingo a sábado.",
                    icon = Icons.Filled.DateRange,
                    selected = prefs.calendarWeekStart == com.example.domain.engine.CalendarWeekStart.SUNDAY,
                    onClick = { onSetCalendarWeekStart(com.example.domain.engine.CalendarWeekStart.SUNDAY) },
                    modifier = Modifier.testTag("calendar_week_start_sunday")
                )
                PreferenceRadioCard(
                    title = "Lunes (ISO 8601)",
                    subtitle = "Organiza la semana de lunes a domingo y utiliza la numeración ISO.",
                    icon = Icons.Filled.Schedule,
                    selected = prefs.calendarWeekStart == com.example.domain.engine.CalendarWeekStart.MONDAY_ISO,
                    onClick = { onSetCalendarWeekStart(com.example.domain.engine.CalendarWeekStart.MONDAY_ISO) },
                    modifier = Modifier.testTag("calendar_week_start_monday_iso")
                )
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

@Composable
private fun TimelineHourStepSliderRow(
    hourStepHours: Int,
    onSelectHourStep: (Int) -> Unit
) {
    val steps = listOf(2, 3, 4)
    val selectedIdx = steps.indexOf(hourStepHours).let { if (it >= 0) it else 2 }

    val largeFontScale = LocalDensity.current.fontScale >= 1.25f

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Marcas horarias",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Cada $hourStepHours h",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("settings_timeline_hour_step_value")
                        )
                    }
                }
                Text(
                    text = "Etiquetas cada 2, 3 o 4 h en la línea de tiempo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Slider(
            value = selectedIdx.toFloat(),
            onValueChange = { raw ->
                val snapped = steps[raw.roundToInt().coerceIn(0, steps.lastIndex)]
                if (snapped != hourStepHours) {
                    onSelectHourStep(snapped)
                }
            },
            valueRange = 0f..2f,
            steps = 1,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Intervalo de horas en línea de tiempo: cada $hourStepHours horas"
                }
                .testTag("settings_timeline_hour_step_slider")
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            steps.forEach { step ->
                val isSelected = hourStepHours == step
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectHourStep(step) }
                        .testTag("settings_timeline_hour_step_$step")
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                    ) {
                        Text(
                            text = "Cada ${step}h",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = if (largeFontScale) 2 else 1,
                            softWrap = largeFontScale,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

