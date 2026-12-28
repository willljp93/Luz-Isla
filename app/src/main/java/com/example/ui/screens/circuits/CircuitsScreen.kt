package com.example.ui.screens.circuits

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.UUID
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.CircuitRelation
import com.example.domain.model.FixedScheduleRule
import com.example.domain.model.ManualException
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleType
import com.example.ui.components.AdaptiveScreenHeader
import com.example.ui.components.CompactSearchBar
import com.example.ui.components.ExpressiveDialogActionsRow
import com.example.ui.components.ExpressiveDialogShell
import com.example.ui.components.ExpressiveMenuTokens
import com.example.ui.components.ExpressiveSnackbarHost
import com.example.ui.components.LuzIslaTooltipBox
import com.example.ui.components.ScreenLoadingCard
import com.example.ui.components.SingleLineScrollableRow
import com.example.ui.components.StateNoticeCard
import com.example.ui.components.UnifiedCompactPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAtmosphericBlurSupported
import com.example.ui.theme.LocalBottomOverlayPadding
import com.example.ui.theme.LocalElectricStatusColors
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.LuzIslaExpressiveShapes
import com.example.ui.theme.LuzIslaMotion
import com.example.ui.theme.expressivePressScale
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CircuitsScreen(
    viewModel: CircuitsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusColors = LocalElectricStatusColors.current
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val liteMode = LocalLiteMode.current
    val blurSupported = LocalAtmosphericBlurSupported.current
    val snackbarHostState = remember { SnackbarHostState() }

    var editingCircuit by remember { mutableStateOf<Pair<Boolean, Circuit?>?>(null) }
    var editingCycle by remember { mutableStateOf<CycleEditorTarget?>(null) }
    var editingGroup by remember { mutableStateOf<GroupEditorTarget?>(null) }
    var pickingMembersForGroup by remember { mutableStateOf<ScheduleGroup?>(null) }
    var editingFixed by remember { mutableStateOf<Pair<Boolean, FixedScheduleRule?>?>(null) }
    var editingException by remember { mutableStateOf<Pair<Boolean, ManualException?>?>(null) }
    var editingRelation by remember { mutableStateOf<Pair<Boolean, CircuitRelation?>?>(null) }
    var pendingDeleteTarget by remember { mutableStateOf<PendingDeleteTarget?>(null) }
    var infoVisibilityOverrides by remember(state.showProgrammingInfoByDefault) {
        mutableStateOf<Map<ProgrammingSubTab, Boolean>>(emptyMap())
    }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var expandedActionCardCode by remember { mutableStateOf<String?>(null) }
    var expandedProgrammingCardKey by remember { mutableStateOf<String?>(null) }

    val pagerState = rememberPagerState(
        initialPage = state.primaryTab.ordinal,
        pageCount = { CircuitsPrimaryTab.entries.size }
    )
    val coroutineScope = rememberCoroutineScope()

    val bottomOverlayPadding = LocalBottomOverlayPadding.current

    LaunchedEffect(state.primaryTab) {
        val targetPage = state.primaryTab.ordinal
        if (pagerState.currentPage != targetPage) {
            if (motionEnabled) {
                pagerState.animateScrollToPage(targetPage)
            } else {
                pagerState.scrollToPage(targetPage)
            }
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val targetTab = CircuitsPrimaryTab.entries[pagerState.settledPage]
        if (state.primaryTab != targetTab) {
            viewModel.selectPrimaryTab(targetTab)
        }
    }

    LaunchedEffect(state.programmingSubTab) {
        expandedProgrammingCardKey = null
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            ExpressiveSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomOverlayPadding)
            )
        },
        floatingActionButton = {
            val fabLabel = when (state.primaryTab) {
                CircuitsPrimaryTab.CIRCUIT_EDITOR -> "Agregar circuito"
                CircuitsPrimaryTab.PROGRAMMING -> when (state.programmingSubTab) {
                    ProgrammingSubTab.CYCLES -> "Agregar ciclo rotativo"
                    ProgrammingSubTab.GROUPS -> "Agregar grupo"
                    ProgrammingSubTab.FIXED -> "Agregar horario fijo"
                    ProgrammingSubTab.EXCEPTIONS -> "Agregar excepción"
                    ProgrammingSubTab.RELATIONS -> "Agregar relación"
                }
            }
            val fabInteraction = remember { MutableInteractionSource() }
            val fabBgColor = MaterialTheme.colorScheme.primaryContainer.copy(
                alpha = when {
                    liteMode -> 1f
                    blurSupported -> 0.72f
                    else -> 0.80f
                }
            )
            LuzIslaTooltipBox(
                tooltip = fabLabel,
                modifier = Modifier.padding(bottom = bottomOverlayPadding)
            ) {
                Surface(
                    onClick = {
                        when (state.primaryTab) {
                            CircuitsPrimaryTab.CIRCUIT_EDITOR -> editingCircuit = true to null
                            CircuitsPrimaryTab.PROGRAMMING -> when (state.programmingSubTab) {
                                ProgrammingSubTab.CYCLES -> editingCycle = CycleEditorTarget.New
                                ProgrammingSubTab.GROUPS -> editingGroup = GroupEditorTarget.New
                                ProgrammingSubTab.FIXED -> editingFixed = true to null
                                ProgrammingSubTab.EXCEPTIONS -> editingException = true to null
                                ProgrammingSubTab.RELATIONS -> editingRelation = true to null
                            }
                        }
                    },
                    shape = LuzIslaExpressiveShapes.SquircleShape,
                    color = fabBgColor,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    border = BorderStroke(
                        1.dp,
                        if (liteMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                    ),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    interactionSource = fabInteraction,
                    modifier = Modifier
                        .size(56.dp)
                        .expressivePressScale(fabInteraction, pressedScale = 0.93f)
                        .semantics {
                            role = Role.Button
                            contentDescription = fabLabel
                        }
                        .testTag("admin_add_fab")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp)
                ) {
                    AdaptiveScreenHeader(
                        title = "Circuitos y Programación",
                        subtitle = "Administra circuitos, ciclos rotativos, reglas fijas y excepciones."
                    )

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PrimaryTabRow(
                            selectedTabIndex = pagerState.currentPage,
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.primary,
                            divider = {},
                            indicator = {
                                TabRowDefaults.PrimaryIndicator(
                                    modifier = Modifier
                                        .tabIndicatorOffset(pagerState.currentPage, matchContentSize = false)
                                        .padding(horizontal = 12.dp),
                                    width = Dp.Unspecified,
                                    height = 3.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircuitsPrimaryTab.entries.forEach { tab ->
                                val isSelected = pagerState.currentPage == tab.ordinal
                                val tabIcon = when (tab) {
                                    CircuitsPrimaryTab.CIRCUIT_EDITOR -> Icons.Filled.Tune
                                    CircuitsPrimaryTab.PROGRAMMING -> Icons.Filled.CalendarMonth
                                }
                                Tab(
                                    selected = isSelected,
                                    onClick = {
                                        viewModel.selectPrimaryTab(tab)
                                        coroutineScope.launch {
                                            if (motionEnabled) {
                                                pagerState.animateScrollToPage(tab.ordinal)
                                            } else {
                                                pagerState.scrollToPage(tab.ordinal)
                                            }
                                        }
                                    },
                                    selectedContentColor = MaterialTheme.colorScheme.primary,
                                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .semantics { selected = isSelected }
                                        .testTag("circuits_primary_tab_${tab.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                                    ) {
                                        Icon(
                                            imageVector = tabIcon,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !liteMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("circuits_primary_pager")
                ) { pageIndex ->
                    val pageTab = CircuitsPrimaryTab.entries[pageIndex]
                    val isActivePage = state.primaryTab == pageTab
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (isActivePage) Modifier.testTag("circuits_lazy_column") else Modifier
                            ),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 2.dp,
                            bottom = 88.dp + bottomOverlayPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (pageTab == CircuitsPrimaryTab.PROGRAMMING) {
                            item(key = "programming_subtabs_header") {
                            val infoVisible = infoVisibilityOverrides[state.programmingSubTab]
                                ?: state.showProgrammingInfoByDefault
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Categoría de programación",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = if (largeFontScale) 2 else 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f, fill = true)
                                                    .align(Alignment.CenterVertically)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.align(Alignment.CenterVertically)
                                            ) {
                                                if (
                                                    state.programmingSubTab == ProgrammingSubTab.CYCLES ||
                                                    state.programmingSubTab == ProgrammingSubTab.GROUPS
                                                ) {
                                                    OnlyCurrentProgrammingToggle(
                                                        checked = state.onlyCurrentProgramming,
                                                        onToggle = {
                                                            viewModel.setOnlyCurrentProgramming(!state.onlyCurrentProgramming)
                                                        },
                                                        modifier = Modifier.testTag("programming_only_current_toggle")
                                                    )
                                                }
                                                LuzIslaTooltipBox(tooltip = "Mostrar u ocultar ayuda de ${state.programmingSubTab.label}") {
                                                    CategoryInfoToggleIndicator(
                                                        isExpanded = infoVisible,
                                                        categoryLabel = state.programmingSubTab.label,
                                                        onClick = {
                                                            infoVisibilityOverrides = infoVisibilityOverrides +
                                                                (state.programmingSubTab to !infoVisible)
                                                        },
                                                        modifier = Modifier.testTag("programming_info_toggle")
                                                    )
                                                }
                                            }
                                        }
                                         SingleLineScrollableRow(
                                             spacing = 6.dp,
                                             selectedKey = state.programmingSubTab
                                         ) {
                                             ProgrammingSubTab.entries.forEach { subTab ->
                                                 val isSelected = state.programmingSubTab == subTab
                                                 val subIcon = when (subTab) {
                                                     ProgrammingSubTab.CYCLES -> Icons.Filled.Autorenew
                                                     ProgrammingSubTab.GROUPS -> Icons.Filled.Groups
                                                     ProgrammingSubTab.FIXED -> Icons.Filled.LockClock
                                                     ProgrammingSubTab.EXCEPTIONS -> Icons.AutoMirrored.Filled.EventNote
                                                     ProgrammingSubTab.RELATIONS -> Icons.Filled.Link
                                                 }
                                                 val subTooltip = when (subTab) {
                                                     ProgrammingSubTab.CYCLES -> "Gestionar ciclos rotativos de servicio"
                                                     ProgrammingSubTab.GROUPS -> "Gestionar grupos y sus circuitos miembros"
                                                     ProgrammingSubTab.FIXED -> "Gestionar horarios fijos recurrentes"
                                                     ProgrammingSubTab.EXCEPTIONS -> "Gestionar excepciones manuales puntuales"
                                                     ProgrammingSubTab.RELATIONS -> "Gestionar relaciones entre circuitos"
                                                 }
                                                 UnifiedCompactPill(
                                                     selected = isSelected,
                                                     icon = subIcon,
                                                     label = subTab.label,
                                                     tooltip = subTooltip,
                                                     onClick = { viewModel.selectProgrammingSubTab(subTab) },
                                                     modifier = Modifier
                                                         .scrollableItemKey(subTab)
                                                         .testTag("admin_tab_${subTab.name.lowercase()}")
                                                 )
                                             }
                                         }
                                    }
                                }
                                AnimatedVisibility(
                                    visible = infoVisible,
                                    enter = fadeIn(LuzIslaMotion.effectTween(motionEnabled)) +
                                        expandVertically(LuzIslaMotion.spatialSpring(motionEnabled)),
                                    exit = fadeOut(LuzIslaMotion.effectTween(motionEnabled, 160)) +
                                        shrinkVertically(LuzIslaMotion.snappySpring(motionEnabled))
                                ) {
                                    Box(modifier = Modifier.padding(top = 8.dp)) {
                                        ProgrammingCategoryInfoCard(
                                            subTab = state.programmingSubTab,
                                            onDismiss = {
                                                infoVisibilityOverrides = infoVisibilityOverrides +
                                                    (state.programmingSubTab to false)
                                            }
                                        )
                                    }
                                }
                            }
                            }
                        }

                        if (state.isLoading) {
                            item(key = "circuits_loading_${pageTab.name}") {
                                ScreenLoadingCard(
                                    title = "Cargando circuitos y reglas…",
                                    subtitle = "Preparando programación y relaciones locales.",
                                    modifier = Modifier.testTag("circuits_loading_card")
                                )
                            }
                        } else when (pageTab) {
                            CircuitsPrimaryTab.CIRCUIT_EDITOR -> {
                        item(key = "circuit_filters") {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CompactSearchBar(
                                        query = state.searchQuery,
                                        onQueryChange = viewModel::updateSearch,
                                        placeholder = "Buscar circuito…",
                                        compactPlaceholder = "Buscar circuito…",
                                        searchContentDescription = "Buscar circuito por código oficial, nombre personalizado o comentario de reparto",
                                        shape = RoundedCornerShape(12.dp),
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        visualHeight = 48.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("circuits_search_input")
                                    )
                                    SingleLineScrollableRow(
                                        spacing = 6.dp,
                                        selectedKey = state.selectedModalityFilter?.name ?: ""
                                    ) {
                                        CircuitModalityFilter.entries.forEach { filter ->
                                            val count = state.modalityFilterCounts[filter] ?: 0
                                            val isSelected = state.selectedModalityFilter == filter
                                            if (count > 0) {
                                                val pillIcon = when (filter) {
                                                    CircuitModalityFilter.FAVORITES -> Icons.Filled.Star
                                                    CircuitModalityFilter.FIXED -> Icons.Filled.LockClock
                                                    CircuitModalityFilter.ROTATING -> Icons.Filled.Autorenew
                                                    CircuitModalityFilter.CUSTOMIZED -> Icons.Filled.Tune
                                                }
                                                val pillAccent = when (filter) {
                                                    CircuitModalityFilter.FAVORITES -> statusColors.favoriteStar
                                                    CircuitModalityFilter.FIXED -> MaterialTheme.colorScheme.tertiary
                                                    CircuitModalityFilter.ROTATING -> MaterialTheme.colorScheme.primary
                                                    CircuitModalityFilter.CUSTOMIZED -> MaterialTheme.colorScheme.secondary
                                                }
                                                val pillTooltip = when (filter) {
                                                    CircuitModalityFilter.FAVORITES -> "Filtrar circuitos favoritos y mi vivienda"
                                                    CircuitModalityFilter.FIXED -> "Filtrar circuitos con horario fijo"
                                                    CircuitModalityFilter.ROTATING -> "Filtrar circuitos en grupos rotativos"
                                                    CircuitModalityFilter.CUSTOMIZED -> "Circuitos origen en relaciones o con excepciones manuales"
                                                }
                                                UnifiedCompactPill(
                                                    selected = isSelected,
                                                    icon = pillIcon,
                                                    label = "${filter.label} ($count)",
                                                    selectedAccentColor = pillAccent,
                                                    tooltip = pillTooltip,
                                                    onClick = { viewModel.selectModalityFilter(filter) },
                                                    modifier = Modifier
                                                        .scrollableItemKey(filter.name)
                                                        .testTag(filter.testTag)
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        itemVerticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${state.circuits.size} circuito(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = 4.dp, end = 6.dp)
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            val sortInteraction = remember { MutableInteractionSource() }
                                            LuzIslaTooltipBox(tooltip = "Cambiar orden de la lista de circuitos") {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .expressivePressScale(sortInteraction, pressedScale = 0.95f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable(
                                                            interactionSource = sortInteraction,
                                                            indication = ripple()
                                                        ) { sortMenuExpanded = true }
                                                        .testTag("circuits_sort_button")
                                                ) {
                                                val isDefaultSort = state.sortMode == CircuitSortMode.CODE
                                                val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (isDefaultSort) {
                                                        MaterialTheme.colorScheme.surfaceContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    },
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isDefaultSort) {
                                                            MaterialTheme.colorScheme.outlineVariant
                                                        } else {
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                                        }
                                                    ),
                                                    modifier = Modifier.defaultMinSize(minHeight = 32.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        modifier = Modifier
                                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Sort,
                                                            contentDescription = null,
                                                            tint = if (isDefaultSort) {
                                                                MaterialTheme.colorScheme.primary
                                                            } else {
                                                                MaterialTheme.colorScheme.onPrimaryContainer
                                                            },
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = "Orden: ${state.sortMode.shortLabel}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (isDefaultSort) {
                                                                MaterialTheme.colorScheme.onSurface
                                                            } else {
                                                                MaterialTheme.colorScheme.onPrimaryContainer
                                                            },
                                                            maxLines = if (largeFontScale) 2 else 1,
                                                            softWrap = largeFontScale,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Filled.ArrowDropDown,
                                                            contentDescription = "Cambiar orden",
                                                            tint = if (isDefaultSort) {
                                                                MaterialTheme.colorScheme.onSurfaceVariant
                                                            } else {
                                                                MaterialTheme.colorScheme.onPrimaryContainer
                                                            },
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                DropdownMenu(
                                                    expanded = sortMenuExpanded,
                                                    onDismissRequest = { sortMenuExpanded = false },
                                                    shape = ExpressiveMenuTokens.MenuShape,
                                                    containerColor = ExpressiveMenuTokens.containerColor(),
                                                    tonalElevation = ExpressiveMenuTokens.tonalElevation(),
                                                    shadowElevation = ExpressiveMenuTokens.shadowElevation(),
                                                    border = ExpressiveMenuTokens.border()
                                                ) {
                                                    CircuitSortMode.entries.forEach { mode ->
                                                        val isSelected = state.sortMode == mode
                                                        val modeIcon = when (mode) {
                                                            CircuitSortMode.CODE -> Icons.Filled.Bolt
                                                            CircuitSortMode.MANUAL -> Icons.Filled.Tune
                                                            CircuitSortMode.NAME -> Icons.Filled.SortByAlpha
                                                            CircuitSortMode.MODALITY -> Icons.Filled.Autorenew
                                                        }
                                                        DropdownMenuItem(
                                                            leadingIcon = {
                                                                Icon(
                                                                    imageVector = modeIcon,
                                                                    contentDescription = null,
                                                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            },
                                                            text = {
                                                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                                    Text(
                                                                        text = mode.menuLabel,
                                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                                    )
                                                                    if (mode.isDefault) {
                                                                        Text(
                                                                            text = "Predeterminado",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = MaterialTheme.colorScheme.primary
                                                                        )
                                                                    }
                                                                }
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
                                                                viewModel.setSortMode(mode)
                                                                sortMenuExpanded = false
                                                            },
                                                            modifier = Modifier
                                                                .defaultMinSize(minHeight = 48.dp)
                                                                .testTag("circuits_sort_option_${mode.name.lowercase()}")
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

                        if (state.circuits.isEmpty()) {
                            item(key = "circuits_empty") {
                                if (state.allCircuits.isEmpty()) {
                                    StateNoticeCard(
                                        icon = Icons.Filled.Bolt,
                                        title = "No hay circuitos registrados",
                                        subtitle = "Agrega tu primer circuito eléctrico o sincroniza una configuración desde Ajustes.",
                                        actionLabel = "Agregar circuito",
                                        onAction = { editingCircuit = true to null },
                                        modifier = Modifier.testTag("circuits_empty_catalog_card")
                                    )
                                } else {
                                    StateNoticeCard(
                                        icon = Icons.Filled.SearchOff,
                                        title = "Sin circuitos para mostrar",
                                        subtitle = "Ningún circuito coincide con la búsqueda o los filtros actuales.",
                                        actionLabel = "Restablecer filtros",
                                        onAction = { viewModel.resetFilters() },
                                        modifier = Modifier.testTag("circuits_empty_filtered_card")
                                    )
                                }
                            }
                        } else {
                            items(
                                items = state.circuits,
                                key = { it.code },
                                contentType = { "circuit_card" }
                            ) { circuit ->
                                val normCode = circuit.code.trim().uppercase()
                                val memberGroupIds = state.groupMembersByGroupId.filterValues { normCode in it }.keys
                                val effectiveGrp = state.effectiveGroupByCircuitCode[normCode]
                                    ?: state.groups.firstOrNull { it.id in memberGroupIds }
                                val grpName = effectiveGrp?.let { grp ->
                                    val extraCount = (memberGroupIds - grp.id).size
                                    if (extraCount > 0) "${grp.name} (+$extraCount)" else grp.name
                                }
                                ResponsiveCircuitAdminCard(
                                    circuit = circuit,
                                    groupName = grpName,
                                    favoriteColor = statusColors.favorite,
                                    onFavoriteColor = statusColors.onFavoriteContainer,
                                    allowManualReorder = state.sortMode == CircuitSortMode.MANUAL,
                                    isActionsExpanded = expandedActionCardCode == circuit.code,
                                    motionEnabled = motionEnabled,
                                    onToggleActions = {
                                        expandedActionCardCode =
                                            if (expandedActionCardCode == circuit.code) null else circuit.code
                                    },
                                    onMoveUp = { viewModel.moveOrder(circuit.code, true) },
                                    onMoveDown = { viewModel.moveOrder(circuit.code, false) },
                                    onToggleFavorite = { viewModel.toggleFavorite(circuit.code) },
                                    onToggleActive = {
                                        viewModel.toggleActive(circuit.code)
                                        expandedActionCardCode = null
                                    },
                                    onEdit = {
                                        expandedActionCardCode = null
                                        editingCircuit = false to circuit
                                    },
                                    onDelete = {
                                        expandedActionCardCode = null
                                        pendingDeleteTarget = PendingDeleteTarget.CircuitTarget(circuit)
                                    }
                                )
                            }
                        }
                    }

                    CircuitsPrimaryTab.PROGRAMMING -> {
                        when (state.programmingSubTab) {
                            ProgrammingSubTab.CYCLES -> {
                                if (state.cycles.isEmpty()) {
                                    item(key = "cycles_empty") {
                                        StateNoticeCard(
                                            icon = Icons.Filled.Autorenew,
                                            title = "Sin ciclos rotativos",
                                            subtitle = "Crea un ciclo para definir la duración del servicio y el orden de rotación.",
                                            actionLabel = "Agregar ciclo",
                                            onAction = { editingCycle = CycleEditorTarget.New },
                                            modifier = Modifier.testTag("circuits_empty_cycles_card")
                                        )
                                    }
                                } else if (state.onlyCurrentProgramming && state.displayedCycles.isEmpty()) {
                                    item(key = "cycles_no_current") {
                                        StateNoticeCard(
                                            icon = Icons.Filled.VisibilityOff,
                                            title = "No hay ciclo vigente ahora",
                                            subtitle = "Tienes ${state.cycles.size} ciclo(s) guardado(s) (históricos, programados o inactivos). Ninguno se ha borrado.",
                                            actionLabel = "Mostrar todos",
                                            onAction = { viewModel.setOnlyCurrentProgramming(false) },
                                            modifier = Modifier.testTag("circuits_no_current_cycle_card")
                                        )
                                    }
                                } else {
                                    if (state.onlyCurrentProgramming && state.hiddenCyclesCount > 0) {
                                        item(key = "cycles_only_current_banner") {
                                            OnlyCurrentFilterBanner(
                                                hiddenCount = state.hiddenCyclesCount,
                                                bannerTag = "cycles_hidden_banner",
                                                buttonTag = "cycles_show_all_button",
                                                onShowAll = { viewModel.setOnlyCurrentProgramming(false) }
                                            )
                                        }
                                    }
                                    items(
                                        items = state.displayedCycles,
                                        key = { it.id },
                                        contentType = { "cycle_card" }
                                    ) { cycle ->
                                        val orderedNames = cycle.orderedGroupIds.mapIndexed { idx, gid ->
                                            val gName = state.groups.firstOrNull { it.id == gid }?.name ?: gid
                                            val offsetMin = cycle.phaseOffsetForGroup(idx)
                                            val offsetH = offsetMin / 60f
                                            val offsetStr = if (offsetH % 1f == 0f) "+${offsetH.toInt()}h" else "+${offsetMin}m"
                                            "${idx + 1}. $gName ($offsetStr)"
                                        }
                                        val svcStr = formatMinutesLabel(cycle.serviceDurationMinutes)
                                        val outStr = formatMinutesLabel(cycle.outageDurationMinutes)
                                        val totalStr = formatMinutesLabel(cycle.totalCycleMinutes)
                                        val capText = if (cycle.isCustomPhase) {
                                            "Desfase personalizado (paso ${cycle.phaseStepMinutes} min), sin ajustar la afectación"
                                        } else {
                                            "Capacidad teórica: ${cycle.maxGroupsSupported} grupo(s) por ciclo ($totalStr total)" +
                                                if (cycle.remainderMinutes > 0) " • Sobra ${cycle.remainderMinutes}m" else ""
                                        }
                                        val refDateFormatted = CircuitsViewModel.formatEpochDateStr(cycle.referenceEpochMillis, state.zoneId)
                                        val refTimeFormatted = ScheduleEngine.formatTime(cycle.referenceEpochMillis, state.use24h, state.zoneId)
                                        val statusBadgeText = when {
                                            !cycle.isActive -> "Inactivo"
                                            cycle.id == state.governingCycleIdNow -> "Vigente ahora"
                                            cycle.referenceEpochMillis > System.currentTimeMillis() -> "Programado"
                                            else -> "Histórico por fecha"
                                        }
                                        val isCurrentlyGoverning = cycle.isActive && cycle.id == state.governingCycleIdNow

                                        val cycleCardKey = "cycle:${cycle.id}"
                                        CycleAdminCard(
                                            cycle = cycle,
                                            statusBadgeText = statusBadgeText,
                                            isCurrentlyGoverning = isCurrentlyGoverning,
                                            subtitle = "Servicio: $svcStr • Sin servicio: $outStr • $capText",
                                            detail = buildString {
                                                append("Inicio ref.: $refDateFormatted $refTimeFormatted")
                                                if (orderedNames.isNotEmpty()) {
                                                    append("\nOrden de rotación: ${orderedNames.joinToString(" → ")}")
                                                } else {
                                                    append("\nSin grupos asignados en este ciclo")
                                                }
                                            },
                                            isActionsExpanded = expandedProgrammingCardKey == cycleCardKey,
                                            motionEnabled = motionEnabled,
                                            onToggleActions = {
                                                expandedProgrammingCardKey =
                                                    if (expandedProgrammingCardKey == cycleCardKey) null else cycleCardKey
                                            },
                                            onToggleActive = { viewModel.toggleCycleActive(cycle.id) },
                                            onDuplicate = {
                                                expandedProgrammingCardKey = null
                                                editingCycle = CycleEditorTarget.Duplicate(cycle)
                                            },
                                            onEdit = {
                                                expandedProgrammingCardKey = null
                                                editingCycle = CycleEditorTarget.Edit(cycle)
                                            },
                                            onDelete = {
                                                expandedProgrammingCardKey = null
                                                pendingDeleteTarget = PendingDeleteTarget.CycleTarget(cycle)
                                            }
                                        )
                                    }
                                }
                            }

                            ProgrammingSubTab.GROUPS -> {
                                if (state.groups.isEmpty()) {
                                    item(key = "groups_empty") {
                                        StateNoticeCard(
                                            icon = Icons.Filled.Groups,
                                            title = "Sin grupos definidos",
                                            subtitle = "Agrupa circuitos que comparten el mismo bloque horario para vincularlos a un ciclo.",
                                            actionLabel = "Agregar grupo",
                                            onAction = { editingGroup = GroupEditorTarget.New },
                                            modifier = Modifier.testTag("circuits_empty_groups_card")
                                        )
                                    }
                                } else if (state.onlyCurrentProgramming && state.displayedGroups.isEmpty()) {
                                    item(key = "groups_no_current") {
                                        StateNoticeCard(
                                            icon = Icons.Filled.VisibilityOff,
                                            title = "No hay grupos vigentes ahora",
                                            subtitle = if (state.cycles.isNotEmpty()) {
                                                "Tienes ${state.groups.size} grupo(s) guardado(s), pero no hay ciclo vigente ahora o no pertenecen a él. Ninguno se ha borrado."
                                            } else {
                                                "Tienes ${state.groups.size} grupo(s) guardado(s) marcados como inactivos. Ninguno se ha borrado."
                                            },
                                            actionLabel = "Mostrar todos",
                                            onAction = { viewModel.setOnlyCurrentProgramming(false) },
                                            modifier = Modifier.testTag("circuits_no_current_groups_card")
                                        )
                                    }
                                } else {
                                    if (state.onlyCurrentProgramming && state.hiddenGroupsCount > 0) {
                                        item(key = "groups_only_current_banner") {
                                            OnlyCurrentFilterBanner(
                                                hiddenCount = state.hiddenGroupsCount,
                                                bannerTag = "groups_hidden_banner",
                                                buttonTag = "groups_show_all_button",
                                                onShowAll = { viewModel.setOnlyCurrentProgramming(false) }
                                            )
                                        }
                                    }
                                    items(
                                        items = state.displayedGroups,
                                        key = { it.id },
                                        contentType = { "group_card" }
                                    ) { grp ->
                                        val memberCodes = state.groupMembersByGroupId[grp.id].orEmpty()
                                        val assigned = state.allCircuits.filter { it.code.trim().uppercase() in memberCodes }
                                        val parentCycles = state.cycles.filter { grp.id in it.orderedGroupIds }
                                        val groupCardKey = "group:${grp.id}"
                                        GroupAdminCard(
                                            group = grp,
                                            assignedCircuits = assigned,
                                            parentCycles = parentCycles,
                                            isActionsExpanded = expandedProgrammingCardKey == groupCardKey,
                                            motionEnabled = motionEnabled,
                                            onToggleActions = {
                                                expandedProgrammingCardKey =
                                                    if (expandedProgrammingCardKey == groupCardKey) null else groupCardKey
                                            },
                                            onEditMembers = {
                                                expandedProgrammingCardKey = null
                                                pickingMembersForGroup = grp
                                            },
                                            onDuplicate = {
                                                expandedProgrammingCardKey = null
                                                editingGroup = GroupEditorTarget.Duplicate(grp)
                                            },
                                            onEdit = {
                                                expandedProgrammingCardKey = null
                                                editingGroup = GroupEditorTarget.Edit(grp)
                                            },
                                            onDelete = {
                                                expandedProgrammingCardKey = null
                                                pendingDeleteTarget = PendingDeleteTarget.GroupTarget(grp)
                                            }
                                        )
                                    }
                                }
                            }

                            ProgrammingSubTab.FIXED -> {
                                if (state.fixedRules.isEmpty()) {
                                    item(key = "fixed_empty") {
                                        StateNoticeCard(
                                            icon = Icons.Filled.LockClock,
                                            title = "Sin reglas fijas",
                                            subtitle = "Agrega reglas recurrentes por día de la semana para circuitos con horario fijo.",
                                            actionLabel = "Agregar horario fijo",
                                            onAction = { editingFixed = true to null },
                                            modifier = Modifier.testTag("circuits_empty_fixed_card")
                                        )
                                    }
                                } else {
                                    items(
                                        items = state.fixedRules,
                                        key = { it.id },
                                        contentType = { "fixed_card" }
                                    ) { rule ->
                                        val fixedKey = "fixed:${rule.id}"
                                        FixedRuleCard(
                                            rule = rule,
                                            use24h = state.use24h,
                                            isActionsExpanded = expandedProgrammingCardKey == fixedKey,
                                            motionEnabled = motionEnabled,
                                            onToggleActions = {
                                                expandedProgrammingCardKey =
                                                    if (expandedProgrammingCardKey == fixedKey) null else fixedKey
                                            },
                                            onEdit = {
                                                expandedProgrammingCardKey = null
                                                editingFixed = false to rule
                                            },
                                            onDelete = {
                                                expandedProgrammingCardKey = null
                                                pendingDeleteTarget = PendingDeleteTarget.FixedRuleTarget(rule)
                                            }
                                        )
                                    }
                                }
                            }

                            ProgrammingSubTab.EXCEPTIONS -> {
                                if (state.manualExceptions.isEmpty()) {
                                    item(key = "exceptions_empty") {
                                        StateNoticeCard(
                                            icon = Icons.AutoMirrored.Filled.EventNote,
                                            title = "Sin excepciones manuales",
                                            subtitle = "Registra cambios puntuales por fecha que tengan prioridad sobre el ciclo habitual.",
                                            actionLabel = "Agregar excepción",
                                            onAction = { editingException = true to null },
                                            modifier = Modifier.testTag("circuits_empty_exceptions_card")
                                        )
                                    }
                                } else {
                                    items(
                                        items = state.manualExceptions,
                                        key = { it.id },
                                        contentType = { "exception_card" }
                                    ) { ex ->
                                        val d = LocalDate.ofEpochDay(ex.dateEpochDay)
                                        val dateRangeLabel = if (ex.isMultiDay()) {
                                            val endD = LocalDate.ofEpochDay(ex.effectiveEndEpochDay())
                                            "${ScheduleEngine.formatShortDate(d)} – ${ScheduleEngine.formatShortDate(endD)}"
                                        } else {
                                            ScheduleEngine.formatShortDate(d)
                                        }
                                        val exKey = "ex:${ex.id}"
                                        AdminItemCard(
                                            itemIdPrefix = "exception",
                                            itemId = ex.id,
                                            title = "${ex.circuitCode} • $dateRangeLabel",
                                            subtitle = "${ScheduleEngine.formatMinuteOfDay(ex.startMinuteOfDay, state.use24h)}\u2060–\u2060${ScheduleEngine.formatMinuteOfDay(ex.endMinuteOfDay, state.use24h)} • ${if (ex.hasService) "Con servicio" else "Sin servicio"}",
                                            detail = ex.reason,
                                            isActionsExpanded = expandedProgrammingCardKey == exKey,
                                            motionEnabled = motionEnabled,
                                            onToggleActions = {
                                                expandedProgrammingCardKey =
                                                    if (expandedProgrammingCardKey == exKey) null else exKey
                                            },
                                            onEdit = {
                                                expandedProgrammingCardKey = null
                                                editingException = false to ex
                                            },
                                            onDelete = {
                                                expandedProgrammingCardKey = null
                                                pendingDeleteTarget = PendingDeleteTarget.ExceptionTarget(ex)
                                            }
                                        )
                                    }
                                }
                            }

                            ProgrammingSubTab.RELATIONS -> {
                                if (state.relations.isEmpty()) {
                                    item(key = "relations_empty") {
                                        StateNoticeCard(
                                            icon = Icons.Filled.Link,
                                            title = "Sin relaciones configuradas",
                                            subtitle = "Vincula un circuito con otro para seguir su horario, invertirlo o documentar su dependencia.",
                                            actionLabel = "Agregar relación",
                                            onAction = { editingRelation = true to null },
                                            modifier = Modifier.testTag("circuits_empty_relations_card")
                                        )
                                    }
                                } else {
                                    items(
                                        items = state.relations,
                                        key = { it.id },
                                        contentType = { "relation_card" }
                                    ) { rel ->
                                        val isSyncActive = rel.syncRuleEnabled &&
                                            rel.relationType != com.example.domain.model.RelationType.INFORMATIVA
                                        val typeLabel = when (rel.relationType) {
                                            com.example.domain.model.RelationType.INFORMATIVA -> "Informativa"
                                            com.example.domain.model.RelationType.MISMO_HORARIO -> "Mismo horario"
                                            com.example.domain.model.RelationType.HORARIO_INVERSO -> "Horario inverso"
                                            com.example.domain.model.RelationType.DEPENDIENTE -> "Dependiente"
                                            com.example.domain.model.RelationType.PERSONALIZADA -> "Personalizada"
                                        }
                                        val relKey = "rel:${rel.id}"
                                        AdminItemCard(
                                            itemIdPrefix = "relation",
                                            itemId = rel.id,
                                            title = "${rel.sourceCircuitCode} sigue a ${rel.targetCircuitCode}",
                                            subtitle = "$typeLabel • ${if (isSyncActive) "Activa (anula grupo/fijo)" else "Solo informativa"}",
                                            detail = rel.notes,
                                            isActionsExpanded = expandedProgrammingCardKey == relKey,
                                            motionEnabled = motionEnabled,
                                            onToggleActions = {
                                                expandedProgrammingCardKey =
                                                    if (expandedProgrammingCardKey == relKey) null else relKey
                                            },
                                            onEdit = {
                                                expandedProgrammingCardKey = null
                                                editingRelation = false to rel
                                            },
                                            onDelete = {
                                                expandedProgrammingCardKey = null
                                                pendingDeleteTarget = PendingDeleteTarget.RelationTarget(rel)
                                            }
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
    }

    editingCircuit?.let { (_, existing) ->
        val initialGroupIds = existing?.let { c ->
            val norm = c.code.trim().uppercase()
            val fromMembers = state.groupMembersByGroupId.filterValues { norm in it }.keys
            if (fromMembers.isNotEmpty()) fromMembers else setOfNotNull(c.groupId)
        }.orEmpty()
        CircuitEditorDialog(
            existing = existing,
            groups = state.groups,
            cycles = state.cycles,
            initialGroupIds = initialGroupIds,
            onDismiss = { editingCircuit = null },
            onRequestDelete = existing?.let { target ->
                { pendingDeleteTarget = PendingDeleteTarget.CircuitTarget(target) }
            },
            onSave = viewModel::saveCircuit
        )
    }

    editingCycle?.let { target ->
        val duplicationDraft = remember(target) {
            if (target !is CycleEditorTarget.Duplicate) {
                null
            } else {
                val template = target.template
                val clonedByOrigId = linkedMapOf<String, ScheduleGroup>()
                template.orderedGroupIds.distinct().forEach { origGid ->
                    val origGroup = state.groups.firstOrNull { it.id == origGid } ?: return@forEach
                    val members = state.groupMembersByGroupId[origGid].orEmpty().ifEmpty {
                        state.allCircuits.filter { it.groupId == origGid }
                            .map { it.code.trim().uppercase() }
                            .toSet()
                    }.sorted()
                    clonedByOrigId[origGid] = origGroup.copy(
                        id = "grp_${UUID.randomUUID().toString().take(8)}",
                        name = "${origGroup.name} (copia)",
                        memberCodes = members,
                        isActive = false
                    )
                }
                val prefilledCycle = template.copy(
                    name = "${template.name} (copia)",
                    orderedGroupIds = template.orderedGroupIds.mapNotNull { clonedByOrigId[it]?.id },
                    isActive = false
                )
                prefilledCycle to clonedByOrigId.values.toList()
            }
        }
        val existingCycle = (target as? CycleEditorTarget.Edit)?.cycle
        val clonedDraftGroups = duplicationDraft?.second.orEmpty()
        CycleEditorDialog(
            existing = existingCycle,
            duplicateTemplate = duplicationDraft?.first,
            groups = state.groups + clonedDraftGroups,
            allCircuits = state.allCircuits,
            zoneId = state.zoneId,
            use24h = state.use24h,
            onDismiss = { editingCycle = null },
            onSave = { id, name, description, sH, sM, oH, oM, refDateStr, refTimeStr, orderedIds, isActive, phaseMode, customStep, customOffsets ->
                if (target is CycleEditorTarget.Duplicate) {
                    val selectedCloned = clonedDraftGroups.filter { it.id in orderedIds }
                    viewModel.saveDuplicatedCycle(
                        name = name,
                        description = description,
                        serviceHours = sH,
                        serviceMinutes = sM,
                        outageHours = oH,
                        outageMinutes = oM,
                        refDateStr = refDateStr,
                        refTimeStr = refTimeStr,
                        orderedGroupIds = orderedIds,
                        isActive = isActive,
                        clonedGroups = selectedCloned,
                        phaseMode = phaseMode,
                        customPhaseStepMinutes = customStep,
                        customPhaseOffsetsMinutes = customOffsets
                    )
                } else {
                    viewModel.saveCycle(
                        id = id,
                        name = name,
                        description = description,
                        serviceHours = sH,
                        serviceMinutes = sM,
                        outageHours = oH,
                        outageMinutes = oM,
                        refDateStr = refDateStr,
                        refTimeStr = refTimeStr,
                        orderedGroupIds = orderedIds,
                        isActive = isActive,
                        phaseMode = phaseMode,
                        customPhaseStepMinutes = customStep,
                        customPhaseOffsetsMinutes = customOffsets
                    )
                }
            }
        )
    }

    editingGroup?.let { target ->
        val existingGroup = (target as? GroupEditorTarget.Edit)?.group
        val templateGroup = (target as? GroupEditorTarget.Duplicate)?.template
        val sourceGroup = existingGroup ?: templateGroup
        val currentMembers = if (sourceGroup == null) {
            emptySet()
        } else {
            state.groupMembersByGroupId[sourceGroup.id].orEmpty().ifEmpty {
                state.allCircuits.filter { it.groupId == sourceGroup.id }.map { it.code }.toSet()
            }
        }
        val initialCycleId = existingGroup?.let { grp ->
            state.cycles.firstOrNull { grp.id in it.orderedGroupIds }?.id
        }
        GroupEditorDialog(
            existing = existingGroup,
            duplicateTemplate = templateGroup,
            allCircuits = state.allCircuits,
            initialMemberCodes = currentMembers,
            groups = state.groups,
            cycles = state.cycles,
            initialCycleId = initialCycleId,
            onDismiss = { editingGroup = null },
            onSave = { id, name, description, selectedCodes, targetCycleId ->
                viewModel.saveGroup(
                    id = id,
                    name = name,
                    description = description,
                    selectedCircuitCodes = selectedCodes,
                    targetCycleId = targetCycleId,
                    templateGroup = templateGroup
                )
            }
        )
    }

    pickingMembersForGroup?.let { grp ->
        val currentMembers = state.groupMembersByGroupId[grp.id].orEmpty().ifEmpty {
            state.allCircuits.filter { it.groupId == grp.id }.map { it.code }.toSet()
        }
        val parentCycleId = state.cycles.firstOrNull { grp.id in it.orderedGroupIds }?.id
        GroupMembersPickerDialog(
            groupName = grp.name,
            currentGroupId = grp.id,
            targetCycleId = parentCycleId,
            allCircuits = state.allCircuits,
            groups = state.groups,
            cycles = state.cycles,
            initialSelectedCodes = currentMembers,
            onDismiss = { pickingMembersForGroup = null },
            onConfirm = { selected ->
                viewModel.updateGroupMembers(grp.id, selected)
                pickingMembersForGroup = null
            }
        )
    }

    editingFixed?.let { (_, existing) ->
        FixedRuleEditorDialog(
            circuits = state.allCircuits,
            existing = existing,
            use24h = state.use24h,
            onDismiss = { editingFixed = null },
            onSave = viewModel::saveFixedRule
        )
    }

    editingException?.let { (_, existing) ->
        ExceptionEditorDialog(
            circuits = state.allCircuits,
            existing = existing,
            zoneId = state.zoneId,
            use24h = state.use24h,
            onDismiss = { editingException = null },
            onSave = viewModel::saveManualException
        )
    }

    editingRelation?.let { (_, existing) ->
        RelationEditorDialog(
            circuits = state.allCircuits,
            existing = existing,
            existingRelations = state.relations,
            onDismiss = { editingRelation = null },
            onSave = viewModel::saveRelation
        )
    }

    pendingDeleteTarget?.let { target ->
        var deleteExclusiveGroups by remember(target) { mutableStateOf(false) }
        val cycleDeletionInfo = remember(target, state.cycles, state.groups, state.governingCycleIdNow) {
            if (target !is PendingDeleteTarget.CycleTarget) {
                null
            } else {
                val otherCycleGroupIds = state.cycles
                    .filter { it.id != target.cycle.id }
                    .flatMap { it.orderedGroupIds }
                    .toSet()
                val linkedGroups = target.cycle.orderedGroupIds
                    .distinct()
                    .mapNotNull { gid -> state.groups.firstOrNull { it.id == gid } }
                val exclusiveGroups = linkedGroups.filter { it.id !in otherCycleGroupIds }
                val sharedGroups = linkedGroups.filter { it.id in otherCycleGroupIds }
                CycleDeletionDialogInfo(
                    isGoverningNow = target.cycle.id == state.governingCycleIdNow,
                    exclusiveGroups = exclusiveGroups,
                    sharedGroups = sharedGroups
                )
            }
        }
        val (title, message) = when (target) {
            is PendingDeleteTarget.CircuitTarget ->
                "Eliminar ${target.circuit.code}" to "¿Deseas eliminar permanentemente este circuito? También puedes desactivarlo temporalmente para conservar sus datos."
            is PendingDeleteTarget.CycleTarget -> {
                val baseMsg = "¿Deseas eliminar este ciclo rotativo? Los grupos que conserves mantendrán su propia programación acumulada y sus circuitos."
                val sharedSuffix = cycleDeletionInfo?.sharedGroups
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { shared ->
                        "\n\nLos grupos compartidos con otros ciclos (${shared.joinToString(", ") { it.name }}) nunca se eliminan."
                    }
                    .orEmpty()
                "Eliminar ciclo \"${target.cycle.name}\"" to (baseMsg + sharedSuffix)
            }
            is PendingDeleteTarget.GroupTarget ->
                "Eliminar grupo \"${target.group.name}\"" to "¿Deseas eliminar este grupo? Sus circuitos se reasignarán o quedarán sin grupo."
            is PendingDeleteTarget.FixedRuleTarget ->
                "Eliminar horario fijo" to "¿Deseas eliminar la regla fija del circuito ${target.rule.circuitCode}?"
            is PendingDeleteTarget.ExceptionTarget ->
                "Eliminar excepción" to "¿Deseas eliminar esta excepción manual del circuito ${target.exception.circuitCode}?"
            is PendingDeleteTarget.RelationTarget ->
                "Eliminar relación" to "¿Deseas eliminar el vínculo ${target.relation.sourceCircuitCode} → ${target.relation.targetCircuitCode}?"
        }
        ExpressiveDialogShell(
            title = title,
            subtitle = "Confirmar eliminación",
            icon = Icons.Filled.DeleteForever,
            isDestructive = true,
            dialogTag = "circuits_delete_confirm_dialog",
            maxWidth = 440.dp,
            onDismiss = { pendingDeleteTarget = null },
            actions = {
                ExpressiveDialogActionsRow(
                    dismissLabel = "Cancelar",
                    onDismiss = { pendingDeleteTarget = null },
                    dismissTag = "circuits_delete_cancel_button",
                    confirmLabel = "Eliminar",
                    confirmTag = "circuits_delete_confirm_button",
                    isDestructive = true,
                    onConfirm = {
                        when (target) {
                            is PendingDeleteTarget.CircuitTarget -> viewModel.deleteCircuit(target.circuit.code)
                            is PendingDeleteTarget.CycleTarget -> viewModel.deleteCycle(
                                id = target.cycle.id,
                                deleteExclusiveGroups = deleteExclusiveGroups
                            )
                            is PendingDeleteTarget.GroupTarget -> viewModel.deleteGroup(target.group.id)
                            is PendingDeleteTarget.FixedRuleTarget -> viewModel.deleteFixedRule(target.rule.id)
                            is PendingDeleteTarget.ExceptionTarget -> viewModel.deleteManualException(target.exception.id)
                            is PendingDeleteTarget.RelationTarget -> viewModel.deleteRelation(target.relation.id)
                        }
                        pendingDeleteTarget = null
                    }
                )
            }
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (cycleDeletionInfo != null && cycleDeletionInfo.exclusiveGroups.isNotEmpty()) {
                if (!cycleDeletionInfo.isGoverningNow) {
                    val exclusiveNames = cycleDeletionInfo.exclusiveGroups.joinToString(", ") { it.name }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val checkInteraction = remember { MutableInteractionSource() }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .toggleable(
                                        value = deleteExclusiveGroups,
                                        role = Role.Checkbox,
                                        interactionSource = checkInteraction,
                                        indication = ripple(bounded = true),
                                        onValueChange = { deleteExclusiveGroups = it }
                                    )
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                    .testTag("circuits_delete_cycle_exclusive_checkbox")
                            ) {
                                Checkbox(
                                    checked = deleteExclusiveGroups,
                                    onCheckedChange = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Eliminar también sus grupos exclusivos (${cycleDeletionInfo.exclusiveGroups.size})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Exclusivos de este ciclo: $exclusiveNames. Sus circuitos rotativos pasarán a otro grupo disponible o a Por fecha (sin grupo), con respaldo local previo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Este es el ciclo vigente ahora; sus grupos no se ofrecen para borrado en cascada desde aquí.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private data class CycleDeletionDialogInfo(
    val isGoverningNow: Boolean,
    val exclusiveGroups: List<ScheduleGroup>,
    val sharedGroups: List<ScheduleGroup>
)

private sealed interface CycleEditorTarget {
    data object New : CycleEditorTarget
    data class Edit(val cycle: RotationCycle) : CycleEditorTarget
    data class Duplicate(val template: RotationCycle) : CycleEditorTarget
}

private sealed interface GroupEditorTarget {
    data object New : GroupEditorTarget
    data class Edit(val group: ScheduleGroup) : GroupEditorTarget
    data class Duplicate(val template: ScheduleGroup) : GroupEditorTarget
}

private sealed interface PendingDeleteTarget {
    data class CircuitTarget(val circuit: Circuit) : PendingDeleteTarget
    data class CycleTarget(val cycle: RotationCycle) : PendingDeleteTarget
    data class GroupTarget(val group: ScheduleGroup) : PendingDeleteTarget
    data class FixedRuleTarget(val rule: FixedScheduleRule) : PendingDeleteTarget
    data class ExceptionTarget(val exception: ManualException) : PendingDeleteTarget
    data class RelationTarget(val relation: CircuitRelation) : PendingDeleteTarget
}

@Composable
private fun OnlyCurrentProgrammingToggle(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val description = if (checked) {
        "Solo vigentes activado. Tocar para mostrar todos"
    } else {
        "Solo vigentes desactivado. Tocar para ocultar históricos e inactivos"
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .semantics {
                contentDescription = description
                stateDescription = if (checked) "Activado" else "Desactivado"
            }
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { onToggle() }
            )
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (checked) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            border = BorderStroke(
                1.dp,
                if (checked) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier.defaultMinSize(minHeight = 26.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (checked) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = null,
                    tint = if (checked) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(14.dp)
                )
                val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                Text(
                    text = "Solo vigentes",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                    color = if (checked) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = if (largeFontScale) 2 else 1,
                    softWrap = largeFontScale,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OnlyCurrentFilterBanner(
    hiddenCount: Int,
    bannerTag: String,
    buttonTag: String,
    onShowAll: () -> Unit
) {
    val hiddenLabel = if (hiddenCount == 1) "1 oculto" else "$hiddenCount ocultos"
    val largeFontScale = LocalDensity.current.fontScale >= 1.25f
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(bannerTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Visibility,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Mostrando solo vigentes ($hiddenLabel)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = if (largeFontScale) 3 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onShowAll,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(buttonTag)
            ) {
                Text(
                    text = "Mostrar todos",
                    maxLines = if (largeFontScale) 2 else 1,
                    softWrap = largeFontScale,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CategoryInfoToggleIndicator(
    isExpanded: Boolean,
    categoryLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.CenterEnd,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            border = BorderStroke(
                1.dp,
                if (isExpanded) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier.defaultMinSize(minWidth = 28.dp, minHeight = 26.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.Close else Icons.Outlined.Info,
                    contentDescription = if (isExpanded) {
                        "Ocultar información de $categoryLabel"
                    } else {
                        "Mostrar información de $categoryLabel"
                    },
                    tint = if (isExpanded) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun ProgrammingCategoryInfoCard(
    subTab: ProgrammingSubTab,
    onDismiss: () -> Unit
) {
    val title = when (subTab) {
        ProgrammingSubTab.CYCLES -> "Cómo funcionan los ciclos"
        ProgrammingSubTab.GROUPS -> "Grupos rotativos"
        ProgrammingSubTab.FIXED -> "Horarios fijos"
        ProgrammingSubTab.EXCEPTIONS -> "Excepciones manuales"
        ProgrammingSubTab.RELATIONS -> "Tipos de relación y cómo afectan el horario"
    }
    val body = when (subTab) {
        ProgrammingSubTab.CYCLES ->
            "Define los tiempos de servicio y afectación de cada ciclo, y ordena los grupos que rotan secuencialmente. Puedes mantener ciclos históricos o futuros: solo cuentan los activos y la app aplica automáticamente el más reciente según su fecha de inicio."
        ProgrammingSubTab.GROUPS ->
            "Agrupa aquí los circuitos que comparten bloque eléctrico dentro de un ciclo. Un mismo circuito puede pertenecer a distintos ciclos (por ejemplo, uno anterior y uno nuevo), pero nunca repetirse en dos grupos del mismo ciclo."
        ProgrammingSubTab.FIXED ->
            "Configura horarios fijos recurrentes por días de la semana para circuitos que mantienen una programación estable sin rotación."
        ProgrammingSubTab.EXCEPTIONS ->
            "Registra cambios puntuales por fecha (averías, mantenimientos o ajustes temporales). Tienen prioridad máxima sobre el ciclo o regla fija."
        ProgrammingSubTab.RELATIONS ->
            "• Mismo horario: copia exactamente el estado y las horas del circuito referencia.\n" +
                "• Horario inverso: invierte el estado (con servicio ↔ sin servicio) respecto al circuito referencia.\n" +
                "• Dependiente: el circuito dependiente sigue la disponibilidad eléctrica del referencia.\n" +
                "• Personalizada: replica el horario del circuito referencia permitiendo añadir notas o condiciones propias.\n" +
                "• Informativa: solo muestra el vínculo en el detalle sin alterar el horario propio del circuito."
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("programming_info_card")
    ) {
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("programming_info_close")
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Cerrar información",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp)
            )
            if (subTab == ProgrammingSubTab.RELATIONS) {
                Text(
                    text = "Prioridad: Excepciones manuales > Horarios por fecha > Relación sincronizada > Grupo rotativo / Horario fijo.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun AdminTrayActionButton(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    tooltip: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val effectiveTint = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
    val interactionSource = remember { MutableInteractionSource() }
    Box(modifier = modifier) {
        LuzIslaTooltipBox(
            tooltip = tooltip,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .expressivePressScale(interactionSource, pressedScale = 0.94f)
                    .clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true),
                        onClick = onClick
                    )
                    .semantics {
                        role = Role.Button
                        this.contentDescription = contentDescription
                    }
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    .padding(horizontal = 2.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = effectiveTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp
                    ),
                    fontWeight = FontWeight.Medium,
                    color = effectiveTint,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResponsiveCircuitAdminCard(
    circuit: Circuit,
    groupName: String?,
    favoriteColor: Color,
    onFavoriteColor: Color,
    allowManualReorder: Boolean,
    isActionsExpanded: Boolean,
    motionEnabled: Boolean,
    onToggleActions: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (typeLabel, typeIcon, modalityAccent) = when (circuit.scheduleType) {
        ScheduleType.FIXED -> Triple("Fijo", Icons.Filled.LockClock, MaterialTheme.colorScheme.tertiary)
        ScheduleType.ROTATING -> Triple("Rotativo", Icons.Filled.Autorenew, MaterialTheme.colorScheme.primary)
        ScheduleType.CUSTOM -> Triple("Por fecha", Icons.Filled.CalendarMonth, MaterialTheme.colorScheme.secondary)
        ScheduleType.NONE -> Triple("Sin prog.", Icons.Filled.EventBusy, MaterialTheme.colorScheme.outline)
    }
    val effectiveAccent = if (circuit.isActive) modalityAccent else MaterialTheme.colorScheme.outline
    val gearRotation by animateFloatAsState(
        targetValue = if (isActionsExpanded) 90f else 0f,
        animationSpec = LuzIslaMotion.snappySpring(motionEnabled),
        label = "circuit_card_options_rotation"
    )
    val liteMode = LocalLiteMode.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (circuit.isActive) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else if (liteMode) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            width = if (circuit.isPrimaryHome) 1.6.dp else if (isActionsExpanded) 1.3.dp else 1.dp,
            color = when {
                circuit.isPrimaryHome -> favoriteColor.copy(alpha = 0.72f)
                isActionsExpanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                !circuit.isActive -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                else -> effectiveAccent.copy(alpha = 0.28f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("circuits_admin_card_${circuit.code}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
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
                            tint = if (circuit.isFavorite) favoriteColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (circuit.isPrimaryHome || !circuit.isActive) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (circuit.isPrimaryHome) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = favoriteColor.copy(alpha = 0.16f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Home,
                                            contentDescription = null,
                                            tint = onFavoriteColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Mi vivienda",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = onFavoriteColor
                                        )
                                    }
                                }
                            }
                            if (!circuit.isActive) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                                ) {
                                    Text(
                                        text = "Inactivo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = effectiveAccent.copy(alpha = 0.12f),
                            border = BorderStroke(0.8.dp, effectiveAccent.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = circuit.code,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    letterSpacing = 0.2.sp
                                ),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (circuit.isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (circuit.customName.isNotBlank()) {
                            Text(
                                text = circuit.customName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (circuit.isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                softWrap = true
                            )
                        }
                    }

                    if (circuit.comment.isNotBlank()) {
                        Text(
                            text = circuit.comment,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            softWrap = true
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = effectiveAccent.copy(alpha = 0.10f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = typeIcon,
                                    contentDescription = null,
                                    tint = effectiveAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = typeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = effectiveAccent,
                                    softWrap = true
                                )
                            }
                        }
                        if (groupName != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GroupWork,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = groupName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        softWrap = true
                                    )
                                }
                            }
                        }
                    }
                }

                LuzIslaTooltipBox(
                    tooltip = if (isActionsExpanded) "Ocultar acciones de ${circuit.code}" else "Mostrar acciones de ${circuit.code}"
                ) {
                    IconButton(
                        onClick = onToggleActions,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("circuits_card_options_${circuit.code}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isActionsExpanded) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = if (isActionsExpanded) "Ocultar opciones de ${circuit.code}" else "Mostrar opciones de ${circuit.code}",
                                    tint = if (isActionsExpanded) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(gearRotation)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isActionsExpanded,
                enter = fadeIn(LuzIslaMotion.effectTween(motionEnabled, 160)) +
                    expandVertically(LuzIslaMotion.spatialSpring(motionEnabled)),
                exit = fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140)) +
                    shrinkVertically(LuzIslaMotion.snappySpring(motionEnabled))
            ) {
                val trayLiteMode = LocalLiteMode.current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (trayLiteMode) {
                                MaterialTheme.colorScheme.surfaceContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f)
                            }
                        )
                ) {
                    HorizontalDivider(
                        color = if (trayLiteMode) {
                            MaterialTheme.colorScheme.outlineVariant
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("circuits_card_actions_row_${circuit.code}")
                    ) {
                        AdminTrayActionButton(
                            icon = Icons.Filled.ArrowUpward,
                            label = "Subir",
                            contentDescription = "Subir orden de ${circuit.code}",
                            tooltip = if (allowManualReorder) "Subir posición en orden manual" else "Activa «Orden: Manual» para reordenar",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onMoveUp,
                            enabled = allowManualReorder,
                            modifier = Modifier.weight(1f),
                            testTag = "circuits_action_up_${circuit.code}"
                        )
                        AdminTrayActionButton(
                            icon = Icons.Filled.ArrowDownward,
                            label = "Bajar",
                            contentDescription = "Bajar orden de ${circuit.code}",
                            tooltip = if (allowManualReorder) "Bajar posición en orden manual" else "Activa «Orden: Manual» para reordenar",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onMoveDown,
                            enabled = allowManualReorder,
                            modifier = Modifier.weight(1f),
                            testTag = "circuits_action_down_${circuit.code}"
                        )
                        AdminTrayActionButton(
                            icon = if (circuit.isActive) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            label = if (circuit.isActive) "Ocultar" else "Ver",
                            contentDescription = if (circuit.isActive) "Ocultar o desactivar ${circuit.code}" else "Mostrar o reactivar ${circuit.code}",
                            tooltip = if (circuit.isActive) "Desactivar circuito en Inicio" else "Reactivar circuito en Inicio",
                            tint = if (circuit.isActive) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = onToggleActive,
                            modifier = Modifier.weight(1f),
                            testTag = "circuits_action_toggle_${circuit.code}"
                        )
                        AdminTrayActionButton(
                            icon = Icons.Filled.Edit,
                            label = "Editar",
                            contentDescription = "Editar ${circuit.code}",
                            tooltip = "Editar datos del circuito",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onEdit,
                            modifier = Modifier.weight(1f),
                            testTag = "circuits_action_edit_${circuit.code}"
                        )
                        AdminTrayActionButton(
                            icon = Icons.Filled.Delete,
                            label = "Eliminar",
                            contentDescription = "Eliminar ${circuit.code}",
                            tooltip = "Eliminar circuito de la lista",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = onDelete,
                            modifier = Modifier.weight(1f),
                            testTag = "circuits_action_delete_${circuit.code}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminOptionsGearButton(
    expanded: Boolean,
    targetLabel: String,
    motionEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val gearRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = LuzIslaMotion.snappySpring(motionEnabled),
        label = "gear_rotation_$targetLabel"
    )
    val tooltipText = if (expanded) "Ocultar acciones de $targetLabel" else "Mostrar acciones de $targetLabel"
    LuzIslaTooltipBox(
        tooltip = tooltipText,
        modifier = modifier
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        ) {
            Surface(
                shape = CircleShape,
                color = if (expanded) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = if (expanded) "Ocultar opciones de $targetLabel" else "Mostrar opciones de $targetLabel",
                        tint = if (expanded) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(gearRotation)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminActionsTray(
    visible: Boolean,
    motionEnabled: Boolean,
    testTag: String? = null,
    content: @Composable RowScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(LuzIslaMotion.effectTween(motionEnabled, 160)) +
            expandVertically(LuzIslaMotion.spatialSpring(motionEnabled)),
        exit = fadeOut(LuzIslaMotion.effectTween(motionEnabled, 140)) +
            shrinkVertically(LuzIslaMotion.snappySpring(motionEnabled))
    ) {
        val trayLiteMode = LocalLiteMode.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (trayLiteMode) {
                        MaterialTheme.colorScheme.surfaceContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f)
                    }
                )
        ) {
            HorizontalDivider(
                color = if (trayLiteMode) {
                    MaterialTheme.colorScheme.outlineVariant
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                }
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                content = content
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupAdminCard(
    group: ScheduleGroup,
    assignedCircuits: List<Circuit>,
    parentCycles: List<RotationCycle>,
    isActionsExpanded: Boolean,
    motionEnabled: Boolean,
    onToggleActions: () -> Unit,
    onEditMembers: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isActionsExpanded) 1.5.dp else 1.dp,
            color = if (isActionsExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("group_card_${group.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (group.description.isNotBlank()) {
                            Text(
                                text = group.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    AdminOptionsGearButton(
                        expanded = isActionsExpanded,
                        targetLabel = group.name,
                        motionEnabled = motionEnabled,
                        onClick = onToggleActions,
                        testTag = "group_options_button_${group.id}"
                    )
                }

                Column(
                    modifier = Modifier.padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (parentCycles.isNotEmpty()) {
                        val cycleLabel = parentCycles.joinToString { cyc ->
                            if (cyc.isActive) cyc.name else "${cyc.name} (inactivo)"
                        }
                        Text(
                            text = "En ciclo: $cycleLabel (fase +${group.phaseOffsetMinutes / 60}h)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (assignedCircuits.isEmpty()) {
                        Text(
                            text = "Sin circuitos agrupados todavía",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            assignedCircuits.forEach { c ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = c.displayTitle(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AdminActionsTray(
                visible = isActionsExpanded,
                motionEnabled = motionEnabled,
                testTag = "group_actions_row_${group.id}"
            ) {
                AdminTrayActionButton(
                    icon = Icons.Filled.GroupAdd,
                    label = "Circuitos",
                    contentDescription = "Circuitos del grupo ${group.name} (${assignedCircuits.size})",
                    tooltip = "Gestionar circuitos del grupo (${assignedCircuits.size})",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onEditMembers,
                    modifier = Modifier.weight(1f),
                    testTag = "group_members_button_${group.id}"
                )
                AdminTrayActionButton(
                    icon = Icons.Filled.ContentCopy,
                    label = "Duplicar",
                    contentDescription = "Duplicar grupo ${group.name}",
                    tooltip = "Duplicar grupo con sus circuitos",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onDuplicate,
                    modifier = Modifier.weight(1f),
                    testTag = "group_duplicate_button_${group.id}"
                )
                AdminTrayActionButton(
                    icon = Icons.Filled.Edit,
                    label = "Editar",
                    contentDescription = "Editar grupo ${group.name}",
                    tooltip = "Editar nombre, descripción y fase del grupo",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    testTag = "group_edit_button_${group.id}"
                )
                AdminTrayActionButton(
                    icon = Icons.Filled.Delete,
                    label = "Eliminar",
                    contentDescription = "Eliminar grupo ${group.name}",
                    tooltip = "Eliminar grupo",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    testTag = "group_delete_button_${group.id}"
                )
            }
        }
    }
}

@Composable
private fun FixedRuleCard(
    rule: FixedScheduleRule,
    use24h: Boolean,
    isActionsExpanded: Boolean,
    motionEnabled: Boolean,
    onToggleActions: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dayInitials = listOf("L", "M", "X", "J", "V", "S", "D")
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isActionsExpanded) 1.5.dp else 1.dp,
            color = if (isActionsExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fixed_card_${rule.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${rule.circuitCode} • ${ScheduleEngine.formatMinuteOfDay(rule.startMinuteOfDay, use24h)}\u2060–\u2060${ScheduleEngine.formatMinuteOfDay(rule.endMinuteOfDay, use24h)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = rule.label.ifBlank { "Horario fijo recurrente" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        dayInitials.forEachIndexed { idx, letter ->
                            val active = (rule.daysOfWeekMask and (1 shl idx)) != 0
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                            ) {
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
                AdminOptionsGearButton(
                    expanded = isActionsExpanded,
                    targetLabel = "regla de ${rule.circuitCode}",
                    motionEnabled = motionEnabled,
                    onClick = onToggleActions,
                    testTag = "fixed_options_button_${rule.id}"
                )
            }

            AdminActionsTray(
                visible = isActionsExpanded,
                motionEnabled = motionEnabled,
                testTag = "fixed_actions_row_${rule.id}"
            ) {
                AdminTrayActionButton(
                    icon = Icons.Filled.Edit,
                    label = "Editar",
                    contentDescription = "Editar regla de ${rule.circuitCode}",
                    tooltip = "Editar horario fijo",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    testTag = "fixed_edit_button_${rule.id}"
                )
                AdminTrayActionButton(
                    icon = Icons.Filled.Delete,
                    label = "Eliminar",
                    contentDescription = "Eliminar regla de ${rule.circuitCode}",
                    tooltip = "Eliminar horario fijo",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    testTag = "fixed_delete_button_${rule.id}"
                )
            }
        }
    }
}

@Composable
private fun CycleAdminCard(
    cycle: RotationCycle,
    statusBadgeText: String,
    isCurrentlyGoverning: Boolean,
    subtitle: String,
    detail: String,
    isActionsExpanded: Boolean,
    motionEnabled: Boolean,
    onToggleActions: () -> Unit,
    onToggleActive: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (cycle.isActive) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (isCurrentlyGoverning || isActionsExpanded) 1.5.dp else 1.dp,
            color = when {
                isCurrentlyGoverning -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                isActionsExpanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cycle_card_${cycle.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val largeFontScale = LocalDensity.current.fontScale >= 1.25f
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = cycle.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = if (largeFontScale) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = when {
                                !cycle.isActive -> MaterialTheme.colorScheme.surfaceContainerHighest
                                isCurrentlyGoverning -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            },
                            modifier = Modifier.align(Alignment.CenterVertically)
                        ) {
                            Text(
                                text = statusBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    !cycle.isActive -> MaterialTheme.colorScheme.onSurfaceVariant
                                    isCurrentlyGoverning -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (detail.isNotBlank()) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Switch(
                        checked = cycle.isActive,
                        onCheckedChange = { onToggleActive() },
                        modifier = Modifier
                            .semantics {
                                contentDescription = if (cycle.isActive) {
                                    "Desactivar ciclo ${cycle.name}"
                                } else {
                                    "Activar ciclo ${cycle.name}"
                                }
                            }
                            .testTag("cycle_active_switch_${cycle.id}")
                    )
                    AdminOptionsGearButton(
                        expanded = isActionsExpanded,
                        targetLabel = cycle.name,
                        motionEnabled = motionEnabled,
                        onClick = onToggleActions,
                        testTag = "cycle_options_button_${cycle.id}"
                    )
                }
            }

            AdminActionsTray(
                visible = isActionsExpanded,
                motionEnabled = motionEnabled,
                testTag = "cycle_actions_row_${cycle.id}"
            ) {
                AdminTrayActionButton(
                    icon = Icons.Filled.ContentCopy,
                    label = "Duplicar",
                    contentDescription = "Duplicar ${cycle.name}",
                    tooltip = "Duplicar ciclo con copia de sus grupos",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onDuplicate,
                    modifier = Modifier.weight(1f),
                    testTag = "cycle_duplicate_button_${cycle.id}"
                )
                AdminTrayActionButton(
                    icon = Icons.Filled.Edit,
                    label = "Editar",
                    contentDescription = "Editar ${cycle.name}",
                    tooltip = "Editar ciclo rotativo",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    testTag = "cycle_edit_button_${cycle.id}"
                )
                AdminTrayActionButton(
                    icon = Icons.Filled.Delete,
                    label = "Eliminar",
                    contentDescription = "Eliminar ${cycle.name}",
                    tooltip = "Eliminar ciclo rotativo",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    testTag = "cycle_delete_button_${cycle.id}"
                )
            }
        }
    }
}

@Composable
private fun AdminItemCard(
    itemIdPrefix: String,
    itemId: String,
    title: String,
    subtitle: String,
    detail: String,
    isActionsExpanded: Boolean,
    motionEnabled: Boolean,
    onToggleActions: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isActionsExpanded) 1.5.dp else 1.dp,
            color = if (isActionsExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${itemIdPrefix}_card_${itemId}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    if (detail.isNotBlank()) {
                        Text(text = detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                AdminOptionsGearButton(
                    expanded = isActionsExpanded,
                    targetLabel = title,
                    motionEnabled = motionEnabled,
                    onClick = onToggleActions,
                    testTag = "${itemIdPrefix}_options_button_${itemId}"
                )
            }

            AdminActionsTray(
                visible = isActionsExpanded,
                motionEnabled = motionEnabled,
                testTag = "${itemIdPrefix}_actions_row_${itemId}"
            ) {
                AdminTrayActionButton(
                    icon = Icons.Filled.Edit,
                    label = "Editar",
                    contentDescription = "Editar $title",
                    tooltip = "Editar elemento",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    testTag = "${itemIdPrefix}_edit_button_${itemId}"
                )
                AdminTrayActionButton(
                    icon = Icons.Filled.Delete,
                    label = "Eliminar",
                    contentDescription = "Eliminar $title",
                    tooltip = "Eliminar elemento",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    testTag = "${itemIdPrefix}_delete_button_${itemId}"
                )
            }
        }
    }
}

private fun formatMinutesLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}
