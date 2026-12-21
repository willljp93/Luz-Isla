package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduledState
import com.example.domain.model.ThemeMode
import com.example.domain.model.WidgetBackdrop
import com.example.domain.model.WidgetContentOptions
import com.example.domain.model.WidgetInstanceConfig
import com.example.domain.model.WidgetTheme
import androidx.compose.ui.graphics.SolidColor
import com.example.ui.components.SingleLineScrollableRow
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.LuzIslaTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

enum class WidgetKind {
    PRIMARY_FAVORITE,
    CONFIGURABLE_CIRCUIT,
    FAVORITES_SUMMARY
}

class WidgetConfigActivity : ComponentActivity() {

    companion object {
        const val EXTRA_WIDGET_KIND = "com.example.widget.EXTRA_WIDGET_KIND"
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val widgetKind = resolveWidgetKind(appWidgetId)

        val db = AppDatabase.getInstance(applicationContext)
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val repo = LuzIslaRepository(db, prefsRepo)

        setContent {
            val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val snapshot by repo.snapshotFlow.collectAsStateWithLifecycle(
                initialValue = ScheduleSnapshot(
                    emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()
                )
            )

            val defaultConfig = remember { WidgetInstanceConfig() }
            var hasEdited by remember { mutableStateOf(false) }
            var selectedTheme by remember { mutableStateOf(defaultConfig.theme) }
            var selectedBackdrop by remember { mutableStateOf(defaultConfig.backdrop) }
            var contentOptions by remember { mutableStateOf(defaultConfig.content) }
            var selectedCircuitCode by remember { mutableStateOf("") }
            var query by remember { mutableStateOf("") }
            val scope = rememberCoroutineScope()

            LaunchedEffect(appWidgetId) {
                val stored = prefsRepo.getSnapshot()
                if (!hasEdited) {
                    val effective = stored.effectiveWidgetConfig(appWidgetId)
                    selectedTheme = effective.theme
                    selectedBackdrop = effective.backdrop
                    contentOptions = effective.content
                    stored.widgetCircuitMap[appWidgetId]?.let { savedCode ->
                        selectedCircuitCode = savedCode
                    }
                }
            }

            val activeCircuits = remember(snapshot.circuits) {
                snapshot.circuits.filter { it.isActive }
            }
            val filteredCircuits = remember(activeCircuits, query) {
                if (query.isBlank()) {
                    activeCircuits
                } else {
                    activeCircuits.filter {
                        it.code.contains(query, ignoreCase = true) ||
                            it.customName.contains(query, ignoreCase = true) ||
                            it.comment.contains(query, ignoreCase = true)
                    }
                }
            }

            val effectiveCircuit = remember(widgetKind, selectedCircuitCode, activeCircuits) {
                when (widgetKind) {
                    WidgetKind.CONFIGURABLE_CIRCUIT -> {
                        activeCircuits.firstOrNull { it.code.equals(selectedCircuitCode, ignoreCase = true) }
                            ?: activeCircuits.firstOrNull { it.isPrimaryHome }
                            ?: activeCircuits.firstOrNull { it.isFavorite }
                            ?: activeCircuits.firstOrNull()
                    }
                    WidgetKind.PRIMARY_FAVORITE -> {
                        activeCircuits.firstOrNull { it.isPrimaryHome }
                            ?: activeCircuits.firstOrNull { it.isFavorite }
                            ?: activeCircuits.firstOrNull()
                    }
                    WidgetKind.FAVORITES_SUMMARY -> null
                }
            }

            LaunchedEffect(widgetKind, activeCircuits) {
                if (widgetKind == WidgetKind.CONFIGURABLE_CIRCUIT && selectedCircuitCode.isBlank()) {
                    val fallback = activeCircuits.firstOrNull { it.isPrimaryHome }
                        ?: activeCircuits.firstOrNull { it.isFavorite }
                        ?: activeCircuits.firstOrNull()
                    if (fallback != null) {
                        selectedCircuitCode = fallback.code
                    }
                }
            }

            val screenTitle = when (widgetKind) {
                WidgetKind.PRIMARY_FAVORITE -> "Widget favorito principal"
                WidgetKind.CONFIGURABLE_CIRCUIT -> "Widget de circuito"
                WidgetKind.FAVORITES_SUMMARY -> "Widget de favoritos"
            }

            LuzIslaTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColor,
                enableElectricAnimations = prefs.enableElectricAnimations,
                liteMode = prefs.liteMode
            ) {
                val systemNight = isSystemInDarkTheme()
                val largeFontScale = LocalDensity.current.fontScale >= 1.25f

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = screenTitle,
                                    maxLines = if (largeFontScale) 2 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = { finish() },
                                    modifier = Modifier.testTag("widget_config_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Cancelar configuración"
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        Surface(
                            tonalElevation = if (prefs.liteMode) 0.dp else 3.dp,
                            shadowElevation = if (prefs.liteMode) 0.dp else 6.dp
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        hasEdited = true
                                        selectedTheme = defaultConfig.theme
                                        selectedBackdrop = defaultConfig.backdrop
                                        contentOptions = defaultConfig.content
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("widget_config_reset_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RestartAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Restablecer",
                                        maxLines = if (largeFontScale) 2 else 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val instanceCfg = WidgetInstanceConfig(
                                                theme = selectedTheme,
                                                backdrop = selectedBackdrop,
                                                content = contentOptions
                                            )
                                            prefsRepo.setWidgetInstanceConfig(appWidgetId, instanceCfg)
                                            if (widgetKind == WidgetKind.CONFIGURABLE_CIRCUIT) {
                                                val codeToSave = selectedCircuitCode.ifBlank {
                                                    effectiveCircuit?.code.orEmpty()
                                                }
                                                if (codeToSave.isNotBlank()) {
                                                    prefsRepo.setWidgetCircuit(appWidgetId, codeToSave)
                                                }
                                            }
                                            WidgetUpdateHelper.refreshAllWidgets(applicationContext)
                                            val resultValue = Intent().putExtra(
                                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                appWidgetId
                                            )
                                            setResult(RESULT_OK, resultValue)
                                            finish()
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("widget_config_save_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Guardar widget",
                                        maxLines = if (largeFontScale) 2 else 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 12.dp,
                            end = 16.dp,
                            bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .testTag("widget_config_list")
                    ) {
                        item(key = "widget_preview") {
                            WidgetPreviewSection(
                                kind = widgetKind,
                                theme = selectedTheme,
                                backdrop = selectedBackdrop,
                                content = contentOptions,
                                circuit = effectiveCircuit,
                                snapshot = snapshot,
                                appThemeMode = prefs.themeMode,
                                isSystemNight = systemNight,
                                use24h = prefs.use24HourFormat,
                                zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
                            )
                        }

                        item(key = "widget_appearance_section") {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Text(
                                        text = "Apariencia del widget",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Tema",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                    SingleLineScrollableRow(
                                        spacing = 6.dp,
                                        selectedKey = selectedTheme
                                    ) {
                                        WidgetTheme.entries.forEach { theme ->
                                            val icon = when (theme) {
                                                WidgetTheme.SYSTEM -> Icons.Filled.BrightnessAuto
                                                WidgetTheme.LIGHT -> Icons.Filled.LightMode
                                                WidgetTheme.DARK -> Icons.Filled.DarkMode
                                            }
                                            FilterChip(
                                                selected = selectedTheme == theme,
                                                onClick = {
                                                    hasEdited = true
                                                    selectedTheme = theme
                                                },
                                                leadingIcon = {
                                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                                },
                                                label = { Text(theme.label, maxLines = 1, softWrap = false) },
                                                modifier = Modifier
                                                    .scrollableItemKey(theme)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("widget_config_theme_${theme.name.lowercase()}")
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
                                        selectedKey = selectedBackdrop
                                    ) {
                                        WidgetBackdrop.entries.forEach { backdrop ->
                                            val icon = when (backdrop) {
                                                WidgetBackdrop.SOLID -> Icons.Filled.Layers
                                                WidgetBackdrop.ACRYLIC -> Icons.Filled.Opacity
                                                WidgetBackdrop.TRANSPARENT -> Icons.Filled.AutoAwesome
                                            }
                                            FilterChip(
                                                selected = selectedBackdrop == backdrop,
                                                onClick = {
                                                    hasEdited = true
                                                    selectedBackdrop = backdrop
                                                },
                                                leadingIcon = {
                                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                                },
                                                label = { Text(backdrop.label, maxLines = 1, softWrap = false) },
                                                modifier = Modifier
                                                    .scrollableItemKey(backdrop)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("widget_config_backdrop_${backdrop.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "widget_content_section") {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "Información visible",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 6.dp)
                                    )
                                    if (widgetKind == WidgetKind.FAVORITES_SUMMARY) {
                                        WidgetConfigToggleRow(
                                            icon = Icons.Filled.Tune,
                                            title = "Mostrar nombres propios",
                                            subtitle = "Incluye el nombre además del código",
                                            checked = contentOptions.showFavoriteNames,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showFavoriteNames = it)
                                            },
                                            testTag = "widget_config_toggle_fav_names"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        WidgetConfigToggleRow(
                                            icon = Icons.Filled.Schedule,
                                            title = "Mostrar tiempo restante",
                                            subtitle = "Cuenta regresiva en cada fila",
                                            checked = contentOptions.showFavoriteRemaining,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showFavoriteRemaining = it)
                                            },
                                            testTag = "widget_config_toggle_fav_remaining"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        WidgetConfigToggleRow(
                                            icon = Icons.Filled.Refresh,
                                            title = "Mostrar hora y botón recargar",
                                            subtitle = "Encabezado horario y refresco rápido",
                                            checked = contentOptions.showFavoritesHeaderTime,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showFavoritesHeaderTime = it)
                                            },
                                            testTag = "widget_config_toggle_fav_header_time"
                                        )
                                    } else {
                                        WidgetConfigToggleRow(
                                            icon = Icons.Filled.Tune,
                                            title = "Nombre del circuito",
                                            subtitle = "Desactívalo para mostrar solo el código",
                                            checked = contentOptions.showCircuitName,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showCircuitName = it)
                                            },
                                            testTag = "widget_config_toggle_name"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        WidgetConfigToggleRow(
                                            icon = Icons.Outlined.Info,
                                            title = "Detalles / reparto",
                                            subtitle = "Nota o descripción asignada al circuito",
                                            checked = contentOptions.showDetails,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showDetails = it)
                                            },
                                            testTag = "widget_config_toggle_details"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        WidgetConfigToggleRow(
                                            icon = Icons.Filled.AutoAwesome,
                                            title = "Insignia de estado",
                                            subtitle = "Píldora CON SERVICIO / SIN SERVICIO",
                                            checked = contentOptions.showStatusBadge,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showStatusBadge = it)
                                            },
                                            testTag = "widget_config_toggle_badge"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        WidgetConfigToggleRow(
                                            icon = Icons.Filled.Schedule,
                                            title = "Tiempo restante",
                                            subtitle = "Contador regresivo principal",
                                            checked = contentOptions.showRemainingTime,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showRemainingTime = it)
                                            },
                                            testTag = "widget_config_toggle_remaining"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        WidgetConfigToggleRow(
                                            icon = Icons.Filled.AccessTime,
                                            title = "Próximo cambio",
                                            subtitle = "Hora del siguiente corte o servicio",
                                            checked = contentOptions.showNextChange,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showNextChange = it)
                                            },
                                            testTag = "widget_config_toggle_next"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        WidgetConfigToggleRow(
                                            icon = Icons.Filled.Timeline,
                                            title = "Período actual",
                                            subtitle = "Bloque completo (en widget grande)",
                                            checked = contentOptions.showCurrentPeriod,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showCurrentPeriod = it)
                                            },
                                            testTag = "widget_config_toggle_period"
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        WidgetConfigToggleRow(
                                            icon = Icons.Filled.Refresh,
                                            title = "Hora de actualización y recarga",
                                            subtitle = "Pie horario y botón de refresco",
                                            checked = contentOptions.showUpdateTimeAndRefresh,
                                            onCheckedChange = {
                                                hasEdited = true
                                                contentOptions = contentOptions.copy(showUpdateTimeAndRefresh = it)
                                            },
                                            testTag = "widget_config_toggle_refresh"
                                        )
                                    }
                                }
                            }
                        }

                        if (widgetKind == WidgetKind.CONFIGURABLE_CIRCUIT) {
                            item(key = "widget_circuit_picker_header") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Circuito mostrado",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        label = { Text("Buscar código, nombre o reparto") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("widget_config_search")
                                    )
                                }
                            }

                            items(
                                items = filteredCircuits,
                                key = { it.code },
                                contentType = { "widget_circuit_row" }
                            ) { circuit ->
                                val isSelected = effectiveCircuit?.code.equals(circuit.code, ignoreCase = true)
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        }
                                    ),
                                    border = if (isSelected) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("widget_config_circuit_${circuit.code}")
                                        .clickable {
                                            hasEdited = true
                                            selectedCircuitCode = circuit.code
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.Bolt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 12.dp)
                                        ) {
                                            Text(
                                                text = circuit.displayTitle(),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (circuit.comment.isNotBlank()) {
                                                Text(
                                                    text = circuit.comment,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (circuit.isFavorite) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = "Favorito",
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun resolveWidgetKind(appWidgetId: Int): WidgetKind {
        val explicitKind = intent?.getStringExtra(EXTRA_WIDGET_KIND)?.let { raw ->
            runCatching { WidgetKind.valueOf(raw) }.getOrNull()
        }
        if (explicitKind != null) return explicitKind

        val providerClass = runCatching {
            AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
        }.getOrNull()

        return when (providerClass) {
            PrimaryFavoriteWidgetProvider::class.java.name -> WidgetKind.PRIMARY_FAVORITE
            FavoritesSummaryWidgetProvider::class.java.name -> WidgetKind.FAVORITES_SUMMARY
            else -> WidgetKind.CONFIGURABLE_CIRCUIT
        }
    }
}

@Composable
private fun WidgetConfigToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Switch
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

private data class PreviewColors(
    val cardBackground: Color,
    val cardBorder: Color,
    val titleColor: Color,
    val secondaryColor: Color,
    val mutedColor: Color,
    val serviceAccent: Color,
    val outageAccent: Color,
    val unknownAccent: Color,
    val servicePillBg: Color,
    val outagePillBg: Color,
    val unknownPillBg: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetPreviewSection(
    kind: WidgetKind,
    theme: WidgetTheme,
    backdrop: WidgetBackdrop,
    content: WidgetContentOptions,
    circuit: Circuit?,
    snapshot: ScheduleSnapshot,
    appThemeMode: ThemeMode,
    isSystemNight: Boolean,
    use24h: Boolean,
    zoneId: ZoneId
) {
    val resolvedSurface = WidgetUpdateHelper.resolveSurface(
        widgetTheme = theme,
        backdrop = backdrop,
        appThemeMode = appThemeMode,
        isSystemNightMode = isSystemNight
    )
    val paletteColors = when (resolvedSurface) {
        ResolvedWidgetSurface.LIGHT -> PreviewColors(
            cardBackground = Color(0xFFFFFFFF),
            cardBorder = Color(0xFFD6E2DD),
            titleColor = Color(0xFF0F1F1A),
            secondaryColor = Color(0xFF31443D),
            mutedColor = Color(0xFF60726B),
            serviceAccent = Color(0xFF0B6E4F),
            outageAccent = Color(0xFFC63D2F),
            unknownAccent = Color(0xFF606D76),
            servicePillBg = Color(0xFF0B6E4F),
            outagePillBg = Color(0xFFC63D2F),
            unknownPillBg = Color(0xFF475569)
        )
        ResolvedWidgetSurface.DARK -> PreviewColors(
            cardBackground = Color(0xFF111C18),
            cardBorder = Color(0xFF2C413A),
            titleColor = Color(0xFFF0F7F4),
            secondaryColor = Color(0xFFC6D8D1),
            mutedColor = Color(0xFF93ACA2),
            serviceAccent = Color(0xFF5AE0A8),
            outageAccent = Color(0xFFFF8F83),
            unknownAccent = Color(0xFFB0C1BA),
            servicePillBg = Color(0xFF0B6E4F),
            outagePillBg = Color(0xFFC63D2F),
            unknownPillBg = Color(0xFF475569)
        )
        ResolvedWidgetSurface.LIGHT_ACRYLIC -> PreviewColors(
            cardBackground = Color(0xD9F6F7FB),
            cardBorder = Color(0x99FFFFFF),
            titleColor = Color(0xFF0F1F1A),
            secondaryColor = Color(0xFF22332D),
            mutedColor = Color(0xFF4A5D56),
            serviceAccent = Color(0xFF0B6E4F),
            outageAccent = Color(0xFFC63D2F),
            unknownAccent = Color(0xFF475569),
            servicePillBg = Color(0xDE0B6E4F),
            outagePillBg = Color(0xDEC63D2F),
            unknownPillBg = Color(0xDE475569)
        )
        ResolvedWidgetSurface.DARK_ACRYLIC -> PreviewColors(
            cardBackground = Color(0xCC121722),
            cardBorder = Color(0x3DFFFFFF),
            titleColor = Color(0xFFFFFFFF),
            secondaryColor = Color(0xFFE2E8F0),
            mutedColor = Color(0xFFCBD5E1),
            serviceAccent = Color(0xFF6EE7B7),
            outageAccent = Color(0xFFFCA5A5),
            unknownAccent = Color(0xFFE2E8F0),
            servicePillBg = Color(0xCC0B6E4F),
            outagePillBg = Color(0xCCC63D2F),
            unknownPillBg = Color(0xCC475569)
        )
        ResolvedWidgetSurface.LIGHT_TRANSPARENT -> PreviewColors(
            cardBackground = Color.Transparent,
            cardBorder = Color(0x4DFFFFFF),
            titleColor = Color(0xFF0B1411),
            secondaryColor = Color(0xFF1E2D28),
            mutedColor = Color(0xFF334740),
            serviceAccent = Color(0xFF085C42),
            outageAccent = Color(0xFFA92E22),
            unknownAccent = Color(0xFF334155),
            servicePillBg = Color(0xC80B6E4F),
            outagePillBg = Color(0xC8C63D2F),
            unknownPillBg = Color(0xB8475569)
        )
        ResolvedWidgetSurface.TRANSPARENT -> PreviewColors(
            cardBackground = Color.Transparent,
            cardBorder = Color(0x4DFFFFFF),
            titleColor = Color(0xFFFFFFFF),
            secondaryColor = Color(0xFFF1F5F9),
            mutedColor = Color(0xFFE2E8F0),
            serviceAccent = Color(0xFF6EE7B7),
            outageAccent = Color(0xFFFCA5A5),
            unknownAccent = Color(0xFFE2E8F0),
            servicePillBg = Color(0xC80B6E4F),
            outagePillBg = Color(0xC8C63D2F),
            unknownPillBg = Color(0xB8475569)
        )
    }

    val liteMode = LocalLiteMode.current
    val wallpaperBrush = if (liteMode) {
        SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest)
    } else {
        Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
            )
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Vista previa",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(wallpaperBrush)
                .padding(14.dp)
                .testTag("widget_config_preview")
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = paletteColors.cardBackground,
                border = if (backdrop == WidgetBackdrop.TRANSPARENT) {
                    BorderStroke(1.dp, if (liteMode) paletteColors.cardBorder else paletteColors.cardBorder.copy(alpha = 0.35f))
                } else {
                    BorderStroke(1.dp, paletteColors.cardBorder)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                val now = Instant.now()
                if (kind == WidgetKind.FAVORITES_SUMMARY) {
                    val favorites = FavoritesWidgetRenderer.collectFavoriteCircuits(snapshot).take(3)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (favorites.isNotEmpty()) "★ Favoritos (${favorites.size})" else "★ Favoritos",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = paletteColors.titleColor,
                                modifier = Modifier.weight(1f)
                            )
                            if (content.showFavoritesHeaderTime) {
                                Text(
                                    text = ScheduleEngine.formatTime(now.toEpochMilli(), use24h, zoneId),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = paletteColors.mutedColor
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    tint = paletteColors.serviceAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (favorites.isEmpty()) {
                            Text(
                                text = "Sin favoritos. Marca ★ en un circuito para verlo aquí.",
                                style = MaterialTheme.typography.bodySmall,
                                color = paletteColors.mutedColor
                            )
                        } else {
                            favorites.forEach { fav ->
                                val eval = ScheduleEngine.evaluateCircuit(fav, snapshot, now, zoneId)
                                val dotColor = when (eval.state) {
                                    ScheduledState.SERVICE_SCHEDULED -> paletteColors.serviceAccent
                                    ScheduledState.OUTAGE_SCHEDULED -> paletteColors.outageAccent
                                    ScheduledState.UNKNOWN -> paletteColors.unknownAccent
                                }
                                val statusLabel = when (eval.state) {
                                    ScheduledState.SERVICE_SCHEDULED -> eval.remainingMillis?.let {
                                        "Quedan ${FavoritesWidgetRenderer.formatCompactDuration(it)}"
                                    } ?: "Con luz"
                                    ScheduledState.OUTAGE_SCHEDULED -> eval.remainingMillis?.let {
                                        "Faltan ${FavoritesWidgetRenderer.formatCompactDuration(it)}"
                                    } ?: "Sin luz"
                                    ScheduledState.UNKNOWN -> "Sin info"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (content.showFavoriteNames) fav.displayTitle() else fav.code,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = paletteColors.titleColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (content.showFavoriteRemaining) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = dotColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val sampleCircuit = circuit ?: Circuit(
                        code = "A210",
                        customName = "Circuito de ejemplo",
                        comment = "Reparto / zona"
                    )
                    val eval = ScheduleEngine.evaluateCircuit(sampleCircuit, snapshot, now, zoneId)
                    val (badgeText, pillBg, accentColor, remainingText) = when (eval.state) {
                        ScheduledState.SERVICE_SCHEDULED -> PreviewEvalTuple(
                            "CON SERVICIO",
                            paletteColors.servicePillBg,
                            paletteColors.serviceAccent,
                            eval.remainingMillis?.let { "Quedan ${ScheduleEngine.formatDurationHms(it)}" } ?: "En servicio"
                        )
                        ScheduledState.OUTAGE_SCHEDULED -> PreviewEvalTuple(
                            "SIN SERVICIO",
                            paletteColors.outagePillBg,
                            paletteColors.outageAccent,
                            eval.remainingMillis?.let { "Faltan ${ScheduleEngine.formatDurationHms(it)}" } ?: "Afectado"
                        )
                        ScheduledState.UNKNOWN -> PreviewEvalTuple(
                            "SIN INFO",
                            paletteColors.unknownPillBg,
                            paletteColors.unknownAccent,
                            "Sin horario"
                        )
                    }
                    val nextLine = when {
                        eval.state == ScheduledState.SERVICE_SCHEDULED && eval.currentIntervalEndMillis != null ->
                            "Próxima interrupción: ${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
                        eval.nextServiceStartMillis != null ->
                            "Próximo servicio: ${ScheduleEngine.formatTime(eval.nextServiceStartMillis, use24h, zoneId)}"
                        else -> "Próximo cambio: Sin datos"
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(13.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val headerTitle = if (content.showCircuitName) {
                                    sampleCircuit.displayTitle()
                                } else {
                                    sampleCircuit.code
                                }
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = paletteColors.titleColor
                                )
                                if (content.showDetails && sampleCircuit.comment.isNotBlank()) {
                                    Text(
                                        text = sampleCircuit.comment,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = paletteColors.mutedColor
                                    )
                                }
                            }
                            if (content.showUpdateTimeAndRefresh) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (content.showStatusBadge || content.showRemainingTime) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (content.showStatusBadge) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = pillBg
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (content.showRemainingTime) {
                                    Text(
                                        text = remainingText,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                }
                            }
                        }

                        if (content.showCurrentPeriod && eval.currentIntervalStartMillis != null && eval.currentIntervalEndMillis != null) {
                            Text(
                                text = "Período: ${ScheduleEngine.formatTime(eval.currentIntervalStartMillis, use24h, zoneId)} – ${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = paletteColors.secondaryColor
                            )
                        }

                        if (content.showNextChange) {
                            Text(
                                text = nextLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = paletteColors.secondaryColor
                            )
                        }

                        if (content.showUpdateTimeAndRefresh) {
                            Text(
                                text = "Programado • Act. ${ScheduleEngine.formatTime(now.toEpochMilli(), use24h, zoneId)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = paletteColors.mutedColor
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class PreviewEvalTuple(
    val badgeText: String,
    val pillBg: Color,
    val accentColor: Color,
    val remainingText: String
)
