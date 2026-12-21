package com.example.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.GridView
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
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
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
import com.example.domain.model.HomeViewMode
import com.example.domain.model.ScheduledState
import com.example.domain.version.AppVersionConfig
import com.example.ui.components.AllFavoritesSegmentedSwitch
import com.example.ui.components.CircuitDetailBottomSheet
import com.example.ui.components.CompactSearchBar
import com.example.ui.components.ConfigChangeSummarySheet
import com.example.ui.components.DayNightAmbientScreenBrush
import com.example.ui.components.DayNightChip
import com.example.ui.components.ExpressiveMenuTokens
import com.example.ui.components.IslaEmblemBadge
import com.example.ui.components.LuzIslaTooltipBox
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
    onOpenConfigChangeSummary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusColors = LocalElectricStatusColors.current
    val nowZdt = remember(state.nowMillis, state.zoneId) {
        Instant.ofEpochMilli(state.nowMillis).atZone(state.zoneId)
    }
    var shareMenuExpanded by remember { mutableStateOf(false) }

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
    val gridRows = remember(state.evaluations) { state.evaluations.chunked(2) }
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
                                        LuzIslaTooltipBox(tooltip = "Compartir resumen o imagen del estado actual") {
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
                                        }
                                    DropdownMenu(
                                        expanded = shareMenuExpanded,
                                        onDismissRequest = { shareMenuExpanded = false },
                                        shape = ExpressiveMenuTokens.MenuShape,
                                        containerColor = ExpressiveMenuTokens.containerColor(),
                                        tonalElevation = ExpressiveMenuTokens.tonalElevation(),
                                        shadowElevation = ExpressiveMenuTokens.shadowElevation(),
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f, fill = false)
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
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("home_hero_date")
                                )
                            }

                            state.governingCycleLabel?.let { cycleLabel ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f)),
                                    modifier = Modifier.testTag("home_hero_cycle_badge")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "↻",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        val svc = state.governingCycleSvcDuration
                                        val out = state.governingCycleOutageDuration
                                        if (svc != null && out != null) {
                                            Text(
                                                text = svc,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "●",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF86EFAC)
                                            )
                                            Text(
                                                text = "/",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.7f)
                                            )
                                            Text(
                                                text = out,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "●",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFCA5A5)
                                            )
                                        } else {
                                            Text(
                                                text = cycleLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DayNightChip(
                                nowMillis = state.nowMillis,
                                zoneId = state.zoneId,
                                isDaytime = state.isDaytime,
                                sunriseMinutes = state.sunriseMinutes,
                                sunsetMinutes = state.sunsetMinutes,
                                use24h = state.use24h,
                                themeMode = state.themeMode,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(end = 8.dp)
                            )

                            val gmtOffset = ScheduleEngine.formatGmtOffset(
                                state.zoneId,
                                java.time.Instant.ofEpochMilli(state.nowMillis)
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier.testTag("home_hero_timezone_chip")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = gmtOffset,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White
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
                            val (modeIcon, modeDesc) = when (state.viewMode) {
                                HomeViewMode.WIDE -> Icons.Filled.ViewAgenda to "Vista actual: Tarjetas amplias. Tocar para cambiar"
                                HomeViewMode.COMPACT -> Icons.AutoMirrored.Filled.ViewList to "Vista actual: Lista compacta. Tocar para cambiar"
                                HomeViewMode.GRID_SQUARE -> Icons.Filled.GridView to "Vista actual: Cuadrícula. Tocar para cambiar"
                            }
                            val modeTooltip = when (state.viewMode) {
                                HomeViewMode.WIDE -> "Cambiar vista (actual: tarjetas amplias)"
                                HomeViewMode.COMPACT -> "Cambiar vista (actual: lista compacta)"
                                HomeViewMode.GRID_SQUARE -> "Cambiar vista (actual: cuadrícula 2 columnas)"
                            }
                            LuzIslaTooltipBox(tooltip = modeTooltip) {
                                Surface(
                                    onClick = viewModel::cycleViewMode,
                                    interactionSource = viewModeInteraction,
                                    shape = RoundedCornerShape(controlRadius),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .size(controlHeight)
                                        .expressivePressScale(viewModeInteraction, pressedScale = 0.94f)
                                        .semantics { role = Role.Button }
                                        .testTag("home_compact_toggle")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Icon(
                                            imageVector = modeIcon,
                                            contentDescription = modeDesc,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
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
                                allTooltip = "Todos los circuitos activos (${state.totalActiveCount})",
                                favoritesTooltip = "Mis favoritos (${state.totalFavoritesCount})",
                                segmentWidth = 38.dp,
                                visualHeight = controlHeight,
                                cornerRadius = controlRadius,
                                modifier = Modifier.testTag("home_filter_segmented_switch")
                            )
                        }
                    }
                }
            }

            val activeBanner = state.activeBanner
            if (!state.isLoading && activeBanner != null) {
                item(key = "home_status_banner") {
                    val motionEnabled = LocalExpressiveMotionEnabled.current
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(LuzIslaMotion.effectTween(motionEnabled, 180)) +
                            expandVertically(LuzIslaMotion.spatialSpring(motionEnabled)),
                        exit = fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140)) +
                            shrinkVertically(LuzIslaMotion.snappySpring(motionEnabled))
                    ) {
                        HomeStatusBannerCard(
                            banner = activeBanner,
                            onAction = {
                                when (activeBanner) {
                                    is HomeStatusBanner.ConfigUpdated -> {
                                        if (onOpenConfigChangeSummary != null) {
                                            viewModel.dismissActiveBannerManual()
                                            onOpenConfigChangeSummary()
                                        } else {
                                            viewModel.openConfigChangeSummary()
                                        }
                                    }
                                    is HomeStatusBanner.AppUpdateAvailable -> onOpenAppUpdates()
                                    is HomeStatusBanner.Offline,
                                    is HomeStatusBanner.SolarUpdated -> Unit
                                }
                            },
                            onDismiss = viewModel::dismissActiveBannerManual
                        )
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
                            containerColor = if (liteMode) statusColors.unknownContainer else statusColors.unknownContainer.copy(alpha = 0.72f),
                            contentColor = statusColors.onUnknownContainer,
                            iconTint = statusColors.unknown,
                            borderColor = if (liteMode) statusColors.unknown else statusColors.unknown.copy(alpha = 0.35f),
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
                } else if (state.viewMode == HomeViewMode.GRID_SQUARE) {
                    items(
                        items = gridRows,
                        key = { row ->
                            "grid_${row.first().circuit.code}_${row.getOrNull(1)?.circuit?.code.orEmpty()}"
                        },
                        contentType = { "home_grid_row" }
                    ) { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            row.forEach { eval ->
                                Box(modifier = Modifier.weight(1f)) {
                                    SquareGridCircuitCard(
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
                            if (row.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(
                        items = state.evaluations,
                        key = { it.circuit.code },
                        contentType = { state.viewMode }
                    ) { eval ->
                        if (state.viewMode == HomeViewMode.COMPACT) {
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

    if (onOpenConfigChangeSummary == null && state.isConfigChangeSummaryOpen) {
        state.latestConfigChangeSummary?.let { summary ->
            ConfigChangeSummarySheet(
                summary = summary,
                use24h = state.use24h,
                zoneId = state.zoneId,
                onDismiss = viewModel::closeConfigChangeSummary
            )
        }
    }
}

private data class HomeBannerVisualStyle(
    val bgColor: Color,
    val borderColor: Color,
    val iconTint: Color,
    val iconVector: ImageVector
)

@Composable
private fun HomeStatusBannerCard(
    banner: HomeStatusBanner,
    onAction: () -> Unit,
    onDismiss: () -> Unit
) {
    val statusColors = LocalElectricStatusColors.current
    val visual = when (banner) {
        is HomeStatusBanner.Offline -> HomeBannerVisualStyle(
            bgColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.34f),
            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.36f),
            iconTint = MaterialTheme.colorScheme.error,
            iconVector = Icons.Filled.CloudOff
        )
        is HomeStatusBanner.ConfigUpdated -> HomeBannerVisualStyle(
            bgColor = statusColors.serviceContainer.copy(alpha = 0.52f),
            borderColor = statusColors.service.copy(alpha = 0.38f),
            iconTint = statusColors.service,
            iconVector = Icons.Filled.CheckCircle
        )
        is HomeStatusBanner.SolarUpdated -> HomeBannerVisualStyle(
            bgColor = statusColors.serviceContainer.copy(alpha = 0.52f),
            borderColor = statusColors.service.copy(alpha = 0.38f),
            iconTint = statusColors.service,
            iconVector = Icons.Filled.WbTwilight
        )
        is HomeStatusBanner.AppUpdateAvailable -> HomeBannerVisualStyle(
            bgColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f),
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f),
            iconTint = MaterialTheme.colorScheme.primary,
            iconVector = Icons.Filled.SystemUpdate
        )
    }
    val actionLabel = when (banner) {
        is HomeStatusBanner.ConfigUpdated -> "Ver cambios"
        is HomeStatusBanner.AppUpdateAvailable -> "Ver"
        is HomeStatusBanner.Offline,
        is HomeStatusBanner.SolarUpdated -> null
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = visual.bgColor,
        border = BorderStroke(0.9.dp, visual.borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("home_status_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 2.dp, end = 2.dp, bottom = 2.dp)
        ) {
            Icon(
                imageVector = visual.iconVector,
                contentDescription = null,
                tint = visual.iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            val allowBannerWrap = LocalDensity.current.fontScale >= 1.25f
            Text(
                text = banner.message,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (allowBannerWrap) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_status_banner_text")
            )
            if (actionLabel != null) {
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("home_status_banner_action")
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = if (allowBannerWrap) 2 else 1,
                        softWrap = allowBannerWrap,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_status_banner_close")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cerrar aviso",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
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
                val largeFont = LocalDensity.current.fontScale >= 1.25f
                FlowRow(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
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
                        maxLines = if (largeFont) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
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
                                maxLines = if (LocalDensity.current.fontScale >= 1.25f) 2 else 1,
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
                val fontScale = LocalDensity.current.fontScale
                val wrapFooter = fontScale >= 1.25f || maxWidth < 255.dp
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
                val footerLetterSpacing = if (maxWidth >= 325.dp || wrapFooter) 0.sp else (-0.2).sp

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.align(Alignment.CenterVertically)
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
                            maxLines = if (wrapFooter) 2 else 1,
                            softWrap = wrapFooter,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("rich_card_period_${circuit.code}")
                        )
                    }
                    Text(
                        text = nextStr,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = footerFontSize,
                            letterSpacing = footerLetterSpacing
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (wrapFooter) 2 else 1,
                        softWrap = wrapFooter,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("rich_card_next_${circuit.code}")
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

    val compactInteraction = remember { MutableInteractionSource() }
    val fontScale = LocalDensity.current.fontScale
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (circuit.isPrimaryHome) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (circuit.isPrimaryHome) 1.6.dp else 1.dp,
            color = if (circuit.isPrimaryHome) statusColors.favorite else accent.copy(alpha = 0.28f)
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
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
        ) {
            if (circuit.isPrimaryHome) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColors.favoriteContainer,
                        border = BorderStroke(0.8.dp, statusColors.favorite.copy(alpha = 0.40f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Home,
                                contentDescription = null,
                                tint = statusColors.onFavoriteContainer,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Mi vivienda",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = statusColors.onFavoriteContainer,
                                maxLines = 1
                            )
                        }
                    }
                    Text(
                        text = "Prioridad en alertas",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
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
                    boxSize = 32.dp,
                    iconSize = 17.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = circuit.displayTitle(),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 16.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        maxLines = if (fontScale >= 1.25f) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (circuit.comment.isNotBlank()) {
                        Text(
                            text = circuit.comment,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("compact_card_comment_${circuit.code}")
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (circuit.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (circuit.isFavorite) "Quitar favorito" else "Agregar favorito",
                        tint = if (circuit.isFavorite) statusColors.favorite else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = container,
                    border = BorderStroke(0.8.dp, accent.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .testTag("compact_card_status_${circuit.code}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = onContainer,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = stateText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = onContainer,
                            maxLines = 1
                        )
                    }
                }

                if (eval.remainingMillis != null && eval.state != ScheduledState.UNKNOWN) {
                    val remainingPrefix = if (eval.state == ScheduledState.SERVICE_SCHEDULED) "Quedan" else "Faltan"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "$remainingPrefix ${ScheduleEngine.formatDurationHms(eval.remainingMillis)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp).asTabularNumeric(),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wrapFooter = fontScale >= 1.25f || maxWidth < 235.dp
                val periodStr = if (eval.currentIntervalStartMillis != null && eval.currentIntervalEndMillis != null) {
                    "${ScheduleEngine.formatTime(eval.currentIntervalStartMillis, use24h, zoneId)}\u2060–\u2060${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
                } else {
                    "Sin datos de horario"
                }
                val nextStr = if (eval.nextServiceStartMillis != null) {
                    "Próx. serv.: ${ScheduleEngine.formatTime(eval.nextServiceStartMillis, use24h, zoneId)}"
                } else {
                    "Próx. serv.: --"
                }
                val footerSize = if (maxWidth >= 295.dp) 10.sp else 9.3.sp

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = periodStr,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = footerSize),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (wrapFooter) 2 else 1,
                            softWrap = wrapFooter,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("compact_card_period_${circuit.code}")
                        )
                    }
                    Text(
                        text = nextStr,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = footerSize),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (wrapFooter) 2 else 1,
                        softWrap = wrapFooter,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .testTag("compact_card_next_${circuit.code}")
                    )
                }
            }
        }
    }
}

@Composable
private fun SquareGridCircuitCard(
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
    val fontScale = LocalDensity.current.fontScale
    val (accent, container, onContainer, icon, shortLabel) = when (eval.state) {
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
        label = "grid_card_border"
    )

    val cardContainer = when {
        circuit.isPrimaryHome -> MaterialTheme.colorScheme.surfaceContainerLow
        eval.state == ScheduledState.UNKNOWN -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }

    val liteMode = LocalLiteMode.current
    val cardInteraction = remember { MutableInteractionSource() }
    val squareModifier = if (fontScale < 1.2f) {
        Modifier.aspectRatio(1f)
    } else {
        Modifier.defaultMinSize(minHeight = 156.dp)
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cardContainer),
        border = BorderStroke(if (circuit.isPrimaryHome) 1.8.dp else 1.1.dp, animatedBorderColor),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (liteMode) 0.dp else if (circuit.isPrimaryHome) 2.dp else 1.dp
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(squareModifier)
            .expressivePressScale(cardInteraction, pressedScale = 0.975f)
            .clip(MaterialTheme.shapes.large)
            .testTag("circuit_grid_${circuit.code}")
            .clickable(
                interactionSource = cardInteraction,
                indication = ripple(),
                onClick = onClick
            )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(11.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 36.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StatusEmblemIconBox(
                                state = eval.state,
                                accent = accent,
                                container = container,
                                icon = icon,
                                contentDescription = shortLabel,
                                electricPulse = electricPulse,
                                enableAnimations = enableAnimations,
                                boxSize = 24.dp,
                                iconSize = 14.dp
                            )
                            Text(
                                text = circuit.code,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (circuit.isPrimaryHome) {
                                Icon(
                                    imageVector = Icons.Filled.Home,
                                    contentDescription = "Mi vivienda",
                                    tint = statusColors.favorite,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        val secondaryName = circuit.customName.ifBlank { circuit.comment }
                        if (secondaryName.isNotBlank()) {
                            Text(
                                text = secondaryName,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (fontScale >= 1.2f) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = container,
                        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.28f)),
                        modifier = Modifier.testTag("grid_card_status_${circuit.code}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = onContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = onContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (eval.remainingMillis != null && eval.state != ScheduledState.UNKNOWN) {
                        val prefix = if (eval.state == ScheduledState.SERVICE_SCHEDULED) "Quedan" else "Faltan"
                        Text(
                            text = "$prefix ${ScheduleEngine.formatDurationHms(eval.remainingMillis)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp).asTabularNumeric(),
                            fontFamily = JetBrainsMonoFontFamily,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "Sin horario",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = accent,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }

                    val timeLine = when {
                        eval.state == ScheduledState.SERVICE_SCHEDULED && eval.currentIntervalEndMillis != null ->
                            "Corte: ${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
                        eval.nextServiceStartMillis != null ->
                            "Próx.: ${ScheduleEngine.formatTime(eval.nextServiceStartMillis, use24h, zoneId)}"
                        eval.currentIntervalStartMillis != null && eval.currentIntervalEndMillis != null ->
                            "${ScheduleEngine.formatTime(eval.currentIntervalStartMillis, use24h, zoneId)}–${ScheduleEngine.formatTime(eval.currentIntervalEndMillis, use24h, zoneId)}"
                        else -> "Próx.: --"
                    }
                    Text(
                        text = timeLine,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                LuzIslaTooltipBox(
                    tooltip = if (circuit.isFavorite) "Quitar ${circuit.code} de favoritos" else "Marcar ${circuit.code} como favorito"
                ) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (circuit.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = if (circuit.isFavorite) "Quitar ${circuit.code} de favoritos" else "Marcar ${circuit.code} como favorito",
                            tint = if (circuit.isFavorite) statusColors.favorite else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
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

