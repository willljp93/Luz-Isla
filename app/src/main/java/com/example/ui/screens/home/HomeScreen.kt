package com.example.ui.screens.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.CircuitStatusEvaluation
import com.example.domain.model.ScheduledState
import com.example.domain.version.AppVersionConfig
import com.example.ui.components.AllFavoritesSegmentedSwitch
import com.example.ui.components.CircuitDetailBottomSheet
import com.example.ui.components.CompactSearchBar
import com.example.ui.components.DayNightAmbientScreenBrush
import com.example.ui.components.DayNightChip
import com.example.ui.components.ExpressiveMenuTokens
import com.example.ui.components.IslaEmblemBadge
import com.example.ui.components.ScreenLoadingCard
import com.example.ui.components.StateNoticeCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.rememberHeroDayNightBrush
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAtmosphericBlurSupported
import com.example.ui.theme.LocalBottomOverlayPadding
import com.example.ui.theme.LocalElectricAnimationsEnabled
import com.example.ui.theme.LocalElectricStatusColors
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.LuzIslaExpressiveShapes
import com.example.ui.theme.LuzIslaMotion
import com.example.ui.theme.asTabularNumeric
import com.example.ui.theme.expressiveAtmosphericBlur
import com.example.ui.theme.expressivePressScale
import java.time.Instant

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenInCalendar: (String) -> Unit,
    onOpenAppUpdates: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusColors = LocalElectricStatusColors.current
    val nowZdt = remember(state.nowMillis, state.zoneId) {
        Instant.ofEpochMilli(state.nowMillis).atZone(state.zoneId)
    }
    var shareMenuExpanded by remember { mutableStateOf(false) }
    var dismissedSyncErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.hasSyncError, state.syncStatusMessage) {
        if (!state.hasSyncError) {
            dismissedSyncErrorMessage = null
        }
    }

    val liteMode = LocalLiteMode.current
    val electricAnimationsEnabled = LocalElectricAnimationsEnabled.current && state.enableElectricAnimations
    val electricPulse = if (electricAnimationsEnabled) {
        val transition = rememberInfiniteTransition(label = "electric_status_pulse")
        val value by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        )
        value
    } else {
        1f
    }

    val screenBackdrop = DayNightAmbientScreenBrush(
        nowMillis = state.nowMillis,
        zoneId = state.zoneId,
        sunriseMinutes = state.sunriseMinutes,
        sunsetMinutes = state.sunsetMinutes,
        themeMode = state.themeMode
    )
    val heroBrush = rememberHeroDayNightBrush(
        nowMillis = state.nowMillis,
        zoneId = state.zoneId,
        sunriseMinutes = state.sunriseMinutes,
        sunsetMinutes = state.sunsetMinutes,
        themeMode = state.themeMode
    )

    val bottomOverlayPadding = LocalBottomOverlayPadding.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBackdrop),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("home_lazy_column"),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 12.dp,
                end = 16.dp,
                bottom = 16.dp + bottomOverlayPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero_banner") {
                val blurSupported = LocalAtmosphericBlurSupported.current
                val isPrimaryService = state.primaryHomeState == ScheduledState.SERVICE_SCHEDULED
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.fillMaxWidth(),
                    shadowElevation = if (liteMode) 0.dp else 4.dp
                ) {
                    Box(modifier = Modifier.background(heroBrush)) {
                        if (blurSupported && isPrimaryService) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .expressiveAtmosphericBlur(radius = 28.dp, enabled = true)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                statusColors.service.copy(alpha = 0.18f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IslaEmblemBadge(
                                        state = state.primaryHomeState,
                                        enableAnimation = state.enableElectricAnimations,
                                        size = 44.dp
                                    )
                                    Text(
                                        text = "Luz Isla",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = ScheduleEngine.formatTime(state.nowMillis, state.use24h, state.zoneId),
                                        style = MaterialTheme.typography.titleMedium.asTabularNumeric(),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Box {
                                        IconButton(
                                            onClick = { shareMenuExpanded = true },
                                            modifier = Modifier.testTag("home_share_menu_button")
                                        ) {
                                        Icon(
                                            Icons.Filled.Share,
                                            contentDescription = "Compartir resumen",
                                            tint = Color.White
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = shareMenuExpanded,
                                        onDismissRequest = { shareMenuExpanded = false },
                                        shape = ExpressiveMenuTokens.MenuShape,
                                        containerColor = ExpressiveMenuTokens.containerColor(),
                                        tonalElevation = ExpressiveMenuTokens.TonalElevation,
                                        shadowElevation = ExpressiveMenuTokens.ShadowElevation,
                                        border = ExpressiveMenuTokens.border()
                                    ) {
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            text = { Text("Compartir todos hoy (texto)") },
                                            onClick = {
                                                shareMenuExpanded = false
                                                viewModel.shareSummaryText("ALL")
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            text = { Text("Compartir favoritos (texto)") },
                                            onClick = {
                                                shareMenuExpanded = false
                                                viewModel.shareSummaryText("FAVORITES")
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            text = { Text("Compartir con servicio (texto)") },
                                            onClick = {
                                                shareMenuExpanded = false
                                                viewModel.shareSummaryText("WITH_SERVICE")
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            text = { Text("Compartir próximos horarios") },
                                            onClick = {
                                                shareMenuExpanded = false
                                                viewModel.shareSummaryText("UPCOMING")
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        )
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            text = { Text("Generar imagen resumen") },
                                            onClick = {
                                                shareMenuExpanded = false
                                                viewModel.shareSummaryImage()
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = ScheduleEngine.formatHeroDateEs(nowZdt.toLocalDate()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.94f),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                modifier = Modifier.testTag("home_hero_date")
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DayNightChip(
                                nowMillis = state.nowMillis,
                                zoneId = state.zoneId,
                                isDaytime = state.isDaytime,
                                sunriseMinutes = state.sunriseMinutes,
                                sunsetMinutes = state.sunsetMinutes,
                                use24h = state.use24h,
                                themeMode = state.themeMode
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = ScheduleEngine.formatGmtOffset(state.zoneId),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryCountPill(
                                label = "Con servicio",
                                count = state.totalServiceCount,
                                icon = Icons.Filled.Bolt,
                                iconTint = Color(0xFF86EFAC),
                                selected = state.selectedFilter == HomeFilter.WITH_SERVICE,
                                onClick = {
                                    val next = if (state.selectedFilter == HomeFilter.WITH_SERVICE) HomeFilter.ALL else HomeFilter.WITH_SERVICE
                                    viewModel.selectFilter(next)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            SummaryCountPill(
                                label = "Sin servicio",
                                count = state.totalOutageCount,
                                icon = Icons.Filled.PowerOff,
                                iconTint = Color(0xFFFCA5A5),
                                selected = state.selectedFilter == HomeFilter.OUTAGE,
                                onClick = {
                                    val next = if (state.selectedFilter == HomeFilter.OUTAGE) HomeFilter.ALL else HomeFilter.OUTAGE
                                    viewModel.selectFilter(next)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (state.totalUnknownCount > 0) {
                                SummaryCountPill(
                                    label = "Sin info",
                                    count = state.totalUnknownCount,
                                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                                    iconTint = Color(0xFFE2E8F0),
                                    selected = state.selectedFilter == HomeFilter.UNKNOWN,
                                    onClick = {
                                        val next = if (state.selectedFilter == HomeFilter.UNKNOWN) HomeFilter.ALL else HomeFilter.UNKNOWN
                                        viewModel.selectFilter(next)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    }
                }
            }

            item(key = "home_controls_panel") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_controls_panel")
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isUltraNarrow = maxWidth < 330.dp
                        val outerPadH = if (isUltraNarrow) 6.dp else 8.dp
                        val itemGap = if (isUltraNarrow) 6.dp else 8.dp
                        val controlRadius = 12.dp
                        val controlHeight = 48.dp

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(itemGap),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = outerPadH, vertical = 6.dp)
                        ) {
                            val viewModeInteraction = remember { MutableInteractionSource() }
                            Surface(
                                shape = RoundedCornerShape(controlRadius),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .size(controlHeight)
                                    .expressivePressScale(viewModeInteraction, pressedScale = 0.94f)
                            ) {
                                IconButton(
                                    onClick = viewModel::toggleCompactMode,
                                    interactionSource = viewModeInteraction,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("home_compact_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (state.compactMode) Icons.Filled.ViewAgenda else Icons.AutoMirrored.Filled.ViewList,
                                        contentDescription = if (state.compactMode) "Vista en tarjetas" else "Vista compacta",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            CompactSearchBar(
                                query = state.searchQuery,
                                onQueryChange = viewModel::updateSearch,
                                placeholder = "Buscar circuito o reparto…",
                                compactPlaceholder = "Buscar circuito…",
                                searchContentDescription = "Buscar circuito por código oficial, nombre personalizado o comentario de reparto",
                                shape = RoundedCornerShape(controlRadius),
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                visualHeight = controlHeight,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_search_input")
                            )

                            AllFavoritesSegmentedSwitch(
                                allSelected = state.selectedFilter == HomeFilter.ALL,
                                favoritesSelected = state.selectedFilter == HomeFilter.FAVORITES,
                                onSelectAll = { viewModel.selectFilter(HomeFilter.ALL) },
                                onSelectFavorites = { viewModel.selectFilter(HomeFilter.FAVORITES) },
                                allTestTag = "home_filter_all",
                                favoritesTestTag = "home_filter_favorites",
                                allContentDescription = "Todos (${state.totalActiveCount})",
                                favoritesContentDescription = "Mis favoritos (${state.totalFavoritesCount})",
                                segmentWidth = 46.dp,
                                visualHeight = controlHeight,
                                cornerRadius = controlRadius,
                                modifier = Modifier.testTag("home_filter_segmented_switch")
                            )
                        }
                    }
                }
            }

            val availableUpdate = state.availableAppUpdate
            if (!state.isLoading && availableUpdate != null) {
                item(key = "home_update_alert") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_update_alert_card")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, top = 2.dp, end = 2.dp, bottom = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Nueva versión ${availableUpdate.versionLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Disponible en GitHub Releases",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onOpenAppUpdates,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("home_update_alert_open")
                            ) {
                                Text(
                                    text = "Actualizar",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            IconButton(
                                onClick = viewModel::dismissAvailableAppUpdate,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_update_alert_dismiss")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Más tarde",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!state.isLoading &&
                state.hasSyncError &&
                state.syncStatusMessage.isNotBlank() &&
                dismissedSyncErrorMessage != state.syncStatusMessage
            ) {
                item(key = "home_sync_error_banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_sync_error_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, top = 2.dp, end = 2.dp, bottom = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Sin conexión · datos locales",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = state.syncStatusMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { dismissedSyncErrorMessage = state.syncStatusMessage },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_sync_error_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cerrar aviso de conexión",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (state.isLoading) {
                item(key = "home_loading") {
                    ScreenLoadingCard(
                        title = "Cargando circuitos…",
                        subtitle = "Calculando estados actuales y próximos cambios.",
                        testTag = "home_loading_card"
                    )
                }
            } else {
                if (state.totalActiveCount > 0 &&
                    state.totalUnknownCount == state.totalActiveCount &&
                    state.selectedFilter == HomeFilter.ALL &&
                    state.searchQuery.isBlank()
                ) {
                    item(key = "no_schedule_today_notice") {
                        StateNoticeCard(
                            icon = Icons.Filled.EventBusy,
                            title = "Sin programación cargada para hoy",
                            subtitle = "La aplicación no muestra horarios estimados ni ficticios. Configura reglas o sincroniza datos para ver estados.",
                            containerColor = statusColors.unknownContainer.copy(alpha = 0.72f),
                            contentColor = statusColors.onUnknownContainer,
                            iconTint = statusColors.unknown,
                            borderColor = statusColors.unknown.copy(alpha = 0.35f),
                            centered = false,
                            testTag = "home_no_schedule_notice"
                        )
                    }
                }

                if (state.evaluations.isEmpty()) {
                    item(key = "empty_state") {
                        if (state.totalActiveCount > 0) {
                            StateNoticeCard(
                                icon = Icons.AutoMirrored.Filled.HelpOutline,
                                title = "Sin coincidencias",
                                subtitle = "Ningún circuito coincide con el filtro o búsqueda actual.",
                                actionLabel = "Restablecer filtros",
                                onAction = {
                                    viewModel.updateSearch("")
                                    viewModel.selectFilter(HomeFilter.ALL)
                                },
                                testTag = "home_empty_filtered_card"
                            )
                        } else {
                            StateNoticeCard(
                                icon = Icons.AutoMirrored.Filled.HelpOutline,
                                title = "No hay circuitos activos",
                                subtitle = "Activa o crea circuitos en la pestaña Circuitos para comenzar a monitorearlos.",
                                testTag = "home_empty_catalog_card"
                            )
                        }
                    }
                } else {
                    items(state.evaluations, key = { it.circuit.code }) { eval ->
                        if (state.compactMode) {
                            CompactCircuitRow(
                                eval = eval,
                                use24h = state.use24h,
                                zoneId = state.zoneId,
                                electricPulse = electricPulse,
                                enableAnimations = state.enableElectricAnimations,
                                onClick = { viewModel.openCircuitDetail(eval.circuit.code) },
                                onToggleFavorite = { viewModel.toggleFavorite(eval.circuit.code) }
                            )
                        } else {
                            RichCircuitCard(
                                eval = eval,
                                use24h = state.use24h,
                                zoneId = state.zoneId,
                                electricPulse = electricPulse,
                                enableAnimations = state.enableElectricAnimations,
                                onClick = { viewModel.openCircuitDetail(eval.circuit.code) },
                                onToggleFavorite = { viewModel.toggleFavorite(eval.circuit.code) }
                            )
                        }
                    }
                }
            }

            item(key = "home_version_footer") {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp)
                ) {
                    Text(
                        text = "Luz Isla · v${AppVersionConfig.APP_VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    state.selectedEvaluation?.let { detailEval ->
        CircuitDetailBottomSheet(
            evaluation = detailEval,
            snapshot = state.snapshot,
            nowMillis = state.nowMillis,
            use24h = state.use24h,
            zoneId = state.zoneId,
            sunriseMinutes = state.sunriseMinutes,
            sunsetMinutes = state.sunsetMinutes,
            enableElectricAnimations = state.enableElectricAnimations,
            centerTimelineOnNow = state.centerTimelineOnNow,
            hourStepHours = state.timelineHourStepHours,
            onDismiss = viewModel::closeCircuitDetail,
            onToggleFavorite = viewModel::toggleFavorite,
            onSetPrimaryHome = viewModel::setPrimaryHome,
            onShareText = viewModel::shareSingleCircuit,
            onOpenInCalendar = { code ->
                viewModel.closeCircuitDetail()
                onOpenInCalendar(code)
            }
        )
    }
}

@Composable
private fun SummaryCountPill(
    label: String,
    count: Int,
    icon: ImageVector,
    iconTint: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.15f),
        animationSpec = LuzIslaMotion.snappySpring(motionEnabled),
        label = "summary_pill_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.14f),
        animationSpec = LuzIslaMotion.snappySpring(motionEnabled),
        label = "summary_pill_border"
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .expressivePressScale(interactionSource, pressedScale = 0.95f)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleLarge.asTabularNumeric(),
                    fontFamily = JetBrainsMonoFontFamily,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val fontScale = LocalDensity.current.fontScale
                val allowTwoLines = fontScale >= 1.25f
                val labelFontSize = if (maxWidth < 96.dp) 10.5.sp else 11.5.sp
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = labelFontSize,
                        lineHeight = (labelFontSize.value + 2.5f).sp
                    ),
                    color = Color.White.copy(alpha = 0.94f),
                    textAlign = TextAlign.Center,
                    maxLines = if (allowTwoLines) 2 else 1,
                    softWrap = allowTwoLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RichCircuitCard(
    eval: CircuitStatusEvaluation,
    use24h: Boolean,
    zoneId: java.time.ZoneId,
    electricPulse: Float,
    enableAnimations: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val statusColors = LocalElectricStatusColors.current
    val circuit = eval.circuit
    val isHighlighted = circuit.isPrimaryHome || circuit.isFavorite

    val (accent, container, onContainer, icon, stateText) = when (eval.state) {
        ScheduledState.SERVICE_SCHEDULED -> CardVisual(
            statusColors.service,
            statusColors.serviceContainer,
            statusColors.onServiceContainer,
            Icons.Filled.Bolt,
            "Con servicio"
        )
        ScheduledState.OUTAGE_SCHEDULED -> CardVisual(
            statusColors.outage,
            statusColors.outageContainer,
            statusColors.onOutageContainer,
            Icons.Filled.PowerOff,
            "Sin servicio"
        )
        ScheduledState.UNKNOWN -> CardVisual(
            statusColors.unknown,
            statusColors.unknownContainer,
            statusColors.onUnknownContainer,
            Icons.AutoMirrored.Filled.HelpOutline,
            "Sin información"
        )
    }

    val animatedBorderColor by animateColorAsState(
        targetValue = when {
            circuit.isPrimaryHome && eval.state == ScheduledState.SERVICE_SCHEDULED && enableAnimations ->
                statusColors.service.copy(alpha = 0.50f + 0.50f * electricPulse)
            circuit.isPrimaryHome -> statusColors.favorite
            circuit.isFavorite && eval.state == ScheduledState.SERVICE_SCHEDULED && enableAnimations ->
                accent.copy(alpha = 0.35f + 0.45f * electricPulse)
            circuit.isFavorite -> accent.copy(alpha = 0.48f)
            eval.state == ScheduledState.UNKNOWN -> MaterialTheme.colorScheme.outlineVariant
            else -> accent.copy(alpha = 0.28f)
        },
        animationSpec = LuzIslaMotion.effectTween(LocalExpressiveMotionEnabled.current && enableAnimations, 180),
        label = "rich_card_border"
    )

    val cardContainer = when {
        circuit.isPrimaryHome -> MaterialTheme.colorScheme.surfaceContainerLow
        eval.state == ScheduledState.UNKNOWN -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }

    val liteMode = LocalLiteMode.current
    val cardInteraction = remember { MutableInteractionSource() }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardContainer),
        border = BorderStroke(if (circuit.isPrimaryHome) 2.dp else 1.2.dp, animatedBorderColor),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (liteMode) 0.dp else if (circuit.isPrimaryHome) 3.dp else if (isHighlighted) 2.dp else 1.dp
        ),
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(cardInteraction, pressedScale = 0.985f)
            .clip(MaterialTheme.shapes.large)
            .testTag("circuit_card_${circuit.code}")
            .clickable(
                interactionSource = cardInteraction,
                indication = ripple(),
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (circuit.isPrimaryHome) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatusBadgePill(
                        label = "Mi vivienda",
                        icon = Icons.Filled.Home,
                        containerColor = statusColors.favoriteContainer,
                        contentColor = statusColors.onFavoriteContainer,
                        borderColor = statusColors.favorite.copy(alpha = 0.40f)
                    )
                    Text(
                        text = "Prioridad en alertas",
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColors.favorite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusEmblemIconBox(
                    state = eval.state,
                    accent = accent,
                    container = container,
                    icon = icon,
                    contentDescription = stateText,
                    electricPulse = electricPulse,
                    enableAnimations = enableAnimations,
                    boxSize = 46.dp,
                    iconSize = 24.dp
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = circuit.code,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (circuit.customName.isNotBlank()) {
                            Text(
                                text = "• ${circuit.customName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (circuit.comment.isNotBlank()) {
                        Text(
                            text = circuit.comment,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fav_btn_${circuit.code}")
                ) {
                    Icon(
                        imageVector = if (circuit.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (circuit.isFavorite) "Quitar favorito" else "Agregar favorito",
                        tint = if (circuit.isFavorite) statusColors.favorite else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadgePill(
                    label = stateText,
                    icon = icon,
                    containerColor = container,
                    contentColor = onContainer,
                    borderColor = accent.copy(alpha = 0.25f)
                )

                if (eval.remainingMillis != null && eval.state != ScheduledState.UNKNOWN) {
                    val remainingPrefix = if (eval.state == ScheduledState.SERVICE_SCHEDULED) "Quedan" else "Faltan"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$remainingPrefix ${ScheduleEngine.formatDurationHms(eval.remainingMillis)}",
                            style = MaterialTheme.typography.labelLarge.asTabularNumeric(),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val periodStr = if (eval.currentIntervalStartMillis != null && eval.currentIntervalEndMillis != null) {
                    "${ScheduleEngine.formatTime(eval.currentIntervalStartMillis, use24h, zoneId)}\u2060–\u2060${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
                } else {
                    "Sin datos de horario"
                }
                val nextPrefix = if (maxWidth >= 280.dp) "Próx. servicio:" else "Próx. serv.:"
                val nextStr = if (eval.nextServiceStartMillis != null) {
                    "$nextPrefix ${ScheduleEngine.formatTime(eval.nextServiceStartMillis, use24h, zoneId)}"
                } else {
                    "$nextPrefix --"
                }
                val footerFontSize = when {
                    maxWidth >= 325.dp -> 11.5.sp
                    maxWidth >= 285.dp -> 10.5.sp
                    else -> 9.8.sp
                }
                val footerIconSize = if (maxWidth >= 285.dp) 14.dp else 13.dp
                val footerLetterSpacing = if (maxWidth >= 325.dp) 0.sp else (-0.2).sp

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(footerIconSize)
                        )
                        Text(
                            text = periodStr,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = footerFontSize,
                                letterSpacing = footerLetterSpacing
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.testTag("rich_card_period_${circuit.code}")
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = nextStr,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = footerFontSize,
                            letterSpacing = footerLetterSpacing
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.testTag("rich_card_next_${circuit.code}")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactCircuitRow(
    eval: CircuitStatusEvaluation,
    use24h: Boolean,
    zoneId: java.time.ZoneId,
    electricPulse: Float,
    enableAnimations: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val statusColors = LocalElectricStatusColors.current
    val circuit = eval.circuit
    val (accent, container, _, icon, statusShort) = when (eval.state) {
        ScheduledState.SERVICE_SCHEDULED -> CardVisual(
            statusColors.service,
            statusColors.serviceContainer,
            statusColors.onServiceContainer,
            Icons.Filled.Bolt,
            "Con servicio"
        )
        ScheduledState.OUTAGE_SCHEDULED -> CardVisual(
            statusColors.outage,
            statusColors.outageContainer,
            statusColors.onOutageContainer,
            Icons.Filled.PowerOff,
            "Sin servicio"
        )
        ScheduledState.UNKNOWN -> CardVisual(
            statusColors.unknown,
            statusColors.unknownContainer,
            statusColors.onUnknownContainer,
            Icons.AutoMirrored.Filled.HelpOutline,
            "Sin info"
        )
    }

    val compactInteraction = remember { MutableInteractionSource() }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (circuit.isPrimaryHome) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (circuit.isPrimaryHome) 1.6.dp else 1.dp,
            color = if (circuit.isPrimaryHome) statusColors.favorite else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .expressivePressScale(compactInteraction, pressedScale = 0.985f)
            .clip(MaterialTheme.shapes.medium)
            .testTag("circuit_compact_${circuit.code}")
            .clickable(
                interactionSource = compactInteraction,
                indication = ripple(),
                onClick = onClick
            )
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusEmblemIconBox(
                    state = eval.state,
                    accent = accent,
                    container = container,
                    icon = icon,
                    contentDescription = statusShort,
                    electricPulse = electricPulse,
                    enableAnimations = enableAnimations,
                    boxSize = 34.dp,
                    iconSize = 18.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (circuit.isPrimaryHome) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = "Mi vivienda",
                            tint = statusColors.favorite,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = circuit.displayTitle(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        softWrap = true
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (circuit.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (circuit.isFavorite) "Quitar favorito" else "Agregar favorito",
                        tint = if (circuit.isFavorite) statusColors.favorite else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val sub = if (eval.currentIntervalStartMillis != null && eval.currentIntervalEndMillis != null) {
                "$statusShort • ${ScheduleEngine.formatTime(eval.currentIntervalStartMillis, use24h, zoneId)}\u2060–\u2060${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
            } else {
                statusShort
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val subFontSize = if (maxWidth >= 310.dp) 11.5.sp else 11.sp
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = subFontSize,
                            lineHeight = (subFontSize.value + 3f).sp
                        ),
                        color = accent,
                        softWrap = true,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("compact_card_status_${circuit.code}")
                    )
                    if (eval.remainingMillis != null && eval.state != ScheduledState.UNKNOWN) {
                        Text(
                            text = ScheduleEngine.formatDurationHms(eval.remainingMillis),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = subFontSize).asTabularNumeric(),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusEmblemIconBox(
    state: ScheduledState,
    accent: Color,
    container: Color,
    icon: ImageVector,
    contentDescription: String,
    electricPulse: Float,
    enableAnimations: Boolean,
    boxSize: Dp,
    iconSize: Dp
) {
    val liteMode = LocalLiteMode.current
    val activeElectricAnimations = LocalElectricAnimationsEnabled.current && enableAnimations
    val isService = state == ScheduledState.SERVICE_SCHEDULED
    val isOutage = state == ScheduledState.OUTAGE_SCHEDULED

    val borderColor = when {
        activeElectricAnimations && isService -> accent.copy(alpha = 0.42f + 0.58f * electricPulse)
        activeElectricAnimations && isOutage -> accent.copy(alpha = 0.16f + 0.24f * (1f - electricPulse))
        else -> accent.copy(alpha = 0.35f)
    }

    val haloBrush = when {
        !liteMode && activeElectricAnimations && isService -> Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = 0.36f * electricPulse),
                container
            )
        )
        !liteMode && activeElectricAnimations && isOutage -> Brush.radialGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.14f * electricPulse),
                container.copy(alpha = 0.78f)
            )
        )
        else -> null
    }

    val iconScale = when {
        !activeElectricAnimations -> 1f
        isService -> 0.94f + 0.14f * electricPulse
        isOutage -> 0.92f + 0.05f * (1f - electricPulse)
        else -> 1f
    }

    val iconAlpha = when {
        !activeElectricAnimations -> 1f
        isService -> 0.85f + 0.15f * electricPulse
        isOutage -> 0.65f + 0.25f * (1f - electricPulse)
        else -> 1f
    }

    Surface(
        shape = LuzIslaExpressiveShapes.SquircleShape,
        color = if (haloBrush == null) container else Color.Transparent,
        border = BorderStroke(if (activeElectricAnimations && isService) 1.6.dp else 1.dp, borderColor),
        modifier = Modifier.size(boxSize)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .then(if (haloBrush != null) Modifier.background(haloBrush) else Modifier)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = accent,
                modifier = Modifier
                    .size(iconSize)
                    .then(
                        if (activeElectricAnimations) {
                            Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                                alpha = iconAlpha
                            }
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}

private data class CardVisual(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
    val icon: ImageVector,
    val label: String
)

