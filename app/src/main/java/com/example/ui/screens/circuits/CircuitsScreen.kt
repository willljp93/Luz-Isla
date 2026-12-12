package com.example.ui.screens.circuits

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.AllFavoritesSegmentedSwitch
import com.example.ui.components.CompactSearchBar
import com.example.ui.components.ExpressiveDialogActionsRow
import com.example.ui.components.ExpressiveDialogShell
import com.example.ui.components.ExpressiveMenuTokens
import com.example.ui.components.ExpressiveSnackbarHost
import com.example.ui.components.ScreenLoadingCard
import com.example.ui.components.SingleLineScrollableRow
import com.example.ui.components.StateNoticeCard
import com.example.ui.components.UnifiedCompactPill
import com.example.ui.theme.LocalBottomOverlayPadding
import com.example.ui.theme.LocalElectricStatusColors
import com.example.ui.theme.LocalExpressiveMotionEnabled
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
    val snackbarHostState = remember { SnackbarHostState() }

    var editingCircuit by remember { mutableStateOf<Pair<Boolean, Circuit?>?>(null) }
    var editingCycle by remember { mutableStateOf<Pair<Boolean, RotationCycle?>?>(null) }
    var editingGroup by remember { mutableStateOf<Pair<Boolean, ScheduleGroup?>?>(null) }
    var pickingMembersForGroup by remember { mutableStateOf<ScheduleGroup?>(null) }
    var editingFixed by remember { mutableStateOf<Pair<Boolean, FixedScheduleRule?>?>(null) }
    var editingException by remember { mutableStateOf<Pair<Boolean, ManualException?>?>(null) }
    var editingRelation by remember { mutableStateOf<Pair<Boolean, CircuitRelation?>?>(null) }
    var pendingDeleteTarget by remember { mutableStateOf<PendingDeleteTarget?>(null) }
    var infoVisibilityOverrides by remember(state.showProgrammingInfoByDefault) {
        mutableStateOf<Map<ProgrammingSubTab, Boolean>>(emptyMap())
    }
    var lastTappedFilterScrollKey by remember { mutableStateOf<String?>(null) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val bottomOverlayPadding = LocalBottomOverlayPadding.current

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
            FloatingActionButton(
                onClick = {
                    when (state.primaryTab) {
                        CircuitsPrimaryTab.CIRCUIT_EDITOR -> editingCircuit = true to null
                        CircuitsPrimaryTab.PROGRAMMING -> when (state.programmingSubTab) {
                            ProgrammingSubTab.CYCLES -> editingCycle = true to null
                            ProgrammingSubTab.GROUPS -> editingGroup = true to null
                            ProgrammingSubTab.FIXED -> editingFixed = true to null
                            ProgrammingSubTab.EXCEPTIONS -> editingException = true to null
                            ProgrammingSubTab.RELATIONS -> editingRelation = true to null
                        }
                    }
                },
                shape = LuzIslaExpressiveShapes.SquircleShape,
                interactionSource = fabInteraction,
                modifier = Modifier
                    .padding(bottom = bottomOverlayPadding)
                    .expressivePressScale(fabInteraction, pressedScale = 0.93f)
                    .testTag("admin_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = fabLabel)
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .testTag("circuits_lazy_column"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 88.dp + bottomOverlayPadding
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "admin_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                selectedTabIndex = state.primaryTab.ordinal,
                                containerColor = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.primary,
                                divider = {},
                                indicator = {
                                    TabRowDefaults.PrimaryIndicator(
                                        modifier = Modifier
                                            .tabIndicatorOffset(state.primaryTab.ordinal, matchContentSize = false)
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
                                    val isSelected = state.primaryTab == tab
                                    val tabIcon = when (tab) {
                                        CircuitsPrimaryTab.CIRCUIT_EDITOR -> Icons.Filled.Tune
                                        CircuitsPrimaryTab.PROGRAMMING -> Icons.Filled.CalendarMonth
                                    }
                                    Tab(
                                        selected = isSelected,
                                        onClick = { viewModel.selectPrimaryTab(tab) },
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

                        if (state.primaryTab == CircuitsPrimaryTab.PROGRAMMING) {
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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Categoría de programación",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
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
                                                 UnifiedCompactPill(
                                                     selected = isSelected,
                                                     icon = subIcon,
                                                     label = subTab.label,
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
                }

                if (state.isLoading) {
                    item(key = "circuits_loading") {
                        ScreenLoadingCard(
                            title = "Cargando circuitos y reglas…",
                            subtitle = "Preparando programación y relaciones locales.",
                            modifier = Modifier.testTag("circuits_loading_card")
                        )
                    }
                } else when (state.primaryTab) {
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
                                    val activeFilterScrollKey = if (lastTappedFilterScrollKey == "INACTIVE") {
                                        "INACTIVE"
                                    } else {
                                        when {
                                            state.fixedOnly -> "FIXED"
                                            state.selectedGroupFilterId != null -> "GROUP_${state.selectedGroupFilterId}"
                                            state.favoritesOnly -> "FAV"
                                            else -> "ALL"
                                        }
                                    }
                                    SingleLineScrollableRow(
                                        spacing = 6.dp,
                                        selectedKey = activeFilterScrollKey
                                    ) {
                                        AllFavoritesSegmentedSwitch(
                                            allSelected = !state.favoritesOnly,
                                            favoritesSelected = state.favoritesOnly,
                                            onSelectAll = {
                                                lastTappedFilterScrollKey = null
                                                viewModel.setFavoritesOnly(false)
                                            },
                                            onSelectFavorites = {
                                                lastTappedFilterScrollKey = null
                                                viewModel.setFavoritesOnly(true)
                                            },
                                            allTestTag = "circuits_filter_all",
                                            favoritesTestTag = "circuits_filter_favorites",
                                            allContentDescription = "Todos",
                                            favoritesContentDescription = "Favoritos",
                                            segmentWidth = 32.dp,
                                            visualHeight = 32.dp,
                                            allModifier = Modifier.scrollableItemKey("ALL"),
                                            favoritesModifier = Modifier.scrollableItemKey("FAV")
                                        )
                                        if (state.fixedOnly || state.fixedCount > 0) {
                                            UnifiedCompactPill(
                                                selected = state.fixedOnly,
                                                icon = Icons.Filled.LockClock,
                                                label = "Fijos",
                                                onClick = {
                                                    lastTappedFilterScrollKey = null
                                                    viewModel.toggleFixedOnly()
                                                },
                                                modifier = Modifier
                                                    .scrollableItemKey("FIXED")
                                                    .testTag("circuits_filter_fixed")
                                            )
                                        }
                                        state.groups.forEach { grp ->
                                            val memberCount = state.groupMemberCounts[grp.id] ?: 0
                                            val isSelected = !state.fixedOnly && state.selectedGroupFilterId == grp.id
                                            if (isSelected || memberCount > 0) {
                                                UnifiedCompactPill(
                                                    selected = isSelected,
                                                    icon = Icons.Filled.GroupWork,
                                                    label = grp.name,
                                                    onClick = {
                                                        lastTappedFilterScrollKey = null
                                                        viewModel.filterByGroup(grp.id)
                                                    },
                                                    modifier = Modifier
                                                        .scrollableItemKey("GROUP_${grp.id}")
                                                        .testTag("circuits_filter_group_${grp.id}")
                                                )
                                            }
                                        }
                                        if (state.inactiveCount > 0) {
                                            UnifiedCompactPill(
                                                selected = state.showInactive,
                                                icon = if (state.showInactive) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                                label = "Inactivos",
                                                onClick = {
                                                    lastTappedFilterScrollKey = "INACTIVE"
                                                    viewModel.toggleShowInactive()
                                                },
                                                modifier = Modifier
                                                    .scrollableItemKey("INACTIVE")
                                                    .testTag("circuits_filter_inactive")
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${state.circuits.size} circuito(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(start = 4.dp)
                                        )
                                        val sortInteraction = remember { MutableInteractionSource() }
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
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .padding(horizontal = 10.dp)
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
                                                        maxLines = 1,
                                                        softWrap = false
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
                                                tonalElevation = ExpressiveMenuTokens.TonalElevation,
                                                shadowElevation = ExpressiveMenuTokens.ShadowElevation,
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
                                        onAction = {
                                            viewModel.updateSearch("")
                                            viewModel.filterByGroup(null)
                                            viewModel.setFavoritesOnly(false)
                                            if (!state.showInactive) viewModel.toggleShowInactive()
                                        },
                                        modifier = Modifier.testTag("circuits_empty_filtered_card")
                                    )
                                }
                            }
                        } else {
                            items(state.circuits, key = { it.code }) { circuit ->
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
                                    onMoveUp = { viewModel.moveOrder(circuit.code, true) },
                                    onMoveDown = { viewModel.moveOrder(circuit.code, false) },
                                    onToggleFavorite = { viewModel.toggleFavorite(circuit.code) },
                                    onToggleActive = { viewModel.toggleActive(circuit.code) },
                                    onEdit = { editingCircuit = false to circuit },
                                    onDelete = { pendingDeleteTarget = PendingDeleteTarget.CircuitTarget(circuit) }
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
                                            onAction = { editingCycle = true to null },
                                            modifier = Modifier.testTag("circuits_empty_cycles_card")
                                        )
                                    }
                                } else {
                                    items(state.cycles, key = { it.id }) { cycle ->
                                        val orderedNames = cycle.orderedGroupIds.mapIndexed { idx, gid ->
                                            val gName = state.groups.firstOrNull { it.id == gid }?.name ?: gid
                                            val offsetH = (idx * cycle.serviceDurationMinutes) / 60f
                                            val offsetStr = if (offsetH % 1f == 0f) "+${offsetH.toInt()}h" else "+${idx * cycle.serviceDurationMinutes}m"
                                            "${idx + 1}. $gName ($offsetStr)"
                                        }
                                        val svcStr = formatMinutesLabel(cycle.serviceDurationMinutes)
                                        val outStr = formatMinutesLabel(cycle.outageDurationMinutes)
                                        val totalStr = formatMinutesLabel(cycle.totalCycleMinutes)
                                        val capText = "Capacidad teórica: ${cycle.maxGroupsSupported} grupo(s) por ciclo ($totalStr total)" +
                                            if (cycle.remainderMinutes > 0) " • Sobra ${cycle.remainderMinutes}m" else ""
                                        val refDateFormatted = CircuitsViewModel.formatEpochDateStr(cycle.referenceEpochMillis, state.zoneId)
                                        val refTimeFormatted = ScheduleEngine.formatTime(cycle.referenceEpochMillis, state.use24h, state.zoneId)
                                        val statusBadgeText = when {
                                            !cycle.isActive -> "Inactivo"
                                            cycle.id == state.governingCycleIdNow -> "Vigente ahora"
                                            cycle.referenceEpochMillis > System.currentTimeMillis() -> "Programado"
                                            else -> "Histórico por fecha"
                                        }
                                        val isCurrentlyGoverning = cycle.isActive && cycle.id == state.governingCycleIdNow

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
                                            onToggleActive = { viewModel.toggleCycleActive(cycle.id) },
                                            onEdit = { editingCycle = false to cycle },
                                            onDelete = { pendingDeleteTarget = PendingDeleteTarget.CycleTarget(cycle) }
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
                                            onAction = { editingGroup = true to null },
                                            modifier = Modifier.testTag("circuits_empty_groups_card")
                                        )
                                    }
                                } else {
                                    items(state.groups, key = { it.id }) { grp ->
                                        val memberCodes = state.groupMembersByGroupId[grp.id].orEmpty()
                                        val assigned = state.allCircuits.filter { it.code.trim().uppercase() in memberCodes }
                                        val parentCycles = state.cycles.filter { grp.id in it.orderedGroupIds }
                                        Surface(
                                            shape = MaterialTheme.shapes.large,
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = grp.name,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        if (grp.description.isNotBlank()) {
                                                            Text(
                                                                text = grp.description,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = { editingGroup = false to grp },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Icon(Icons.Filled.Edit, contentDescription = "Editar grupo ${grp.name}")
                                                    }
                                                    IconButton(
                                                        onClick = { pendingDeleteTarget = PendingDeleteTarget.GroupTarget(grp) },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Delete,
                                                            contentDescription = "Eliminar grupo ${grp.name}",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }

                                                if (parentCycles.isNotEmpty()) {
                                                    val cycleLabel = parentCycles.joinToString { cyc ->
                                                        if (cyc.isActive) cyc.name else "${cyc.name} (inactivo)"
                                                    }
                                                    Text(
                                                        text = "En ciclo: $cycleLabel (fase +${grp.phaseOffsetMinutes / 60}h)",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }

                                                if (assigned.isEmpty()) {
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
                                                        assigned.forEach { c ->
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

                                                OutlinedButton(
                                                    onClick = { pickingMembersForGroup = grp },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .defaultMinSize(minHeight = 48.dp)
                                                ) {
                                                    Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Circuitos del grupo (${assigned.size})",
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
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
                                    items(state.fixedRules, key = { it.id }) { rule ->
                                        FixedRuleCard(
                                            rule = rule,
                                            use24h = state.use24h,
                                            onEdit = { editingFixed = false to rule },
                                            onDelete = { pendingDeleteTarget = PendingDeleteTarget.FixedRuleTarget(rule) }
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
                                    items(state.manualExceptions, key = { it.id }) { ex ->
                                        val d = LocalDate.ofEpochDay(ex.dateEpochDay)
                                        val dateRangeLabel = if (ex.isMultiDay()) {
                                            val endD = LocalDate.ofEpochDay(ex.effectiveEndEpochDay())
                                            "${ScheduleEngine.formatShortDate(d)} – ${ScheduleEngine.formatShortDate(endD)}"
                                        } else {
                                            ScheduleEngine.formatShortDate(d)
                                        }
                                        AdminItemCard(
                                            title = "${ex.circuitCode} • $dateRangeLabel",
                                            subtitle = "${ScheduleEngine.formatMinuteOfDay(ex.startMinuteOfDay, state.use24h)}\u2060–\u2060${ScheduleEngine.formatMinuteOfDay(ex.endMinuteOfDay, state.use24h)} • ${if (ex.hasService) "Con servicio" else "Sin servicio"}",
                                            detail = ex.reason,
                                            onEdit = { editingException = false to ex },
                                            onDelete = { pendingDeleteTarget = PendingDeleteTarget.ExceptionTarget(ex) }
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
                                    items(state.relations, key = { it.id }) { rel ->
                                        val isSyncActive = rel.syncRuleEnabled &&
                                            rel.relationType != com.example.domain.model.RelationType.INFORMATIVA
                                        val typeLabel = when (rel.relationType) {
                                            com.example.domain.model.RelationType.INFORMATIVA -> "Informativa"
                                            com.example.domain.model.RelationType.MISMO_HORARIO -> "Mismo horario"
                                            com.example.domain.model.RelationType.HORARIO_INVERSO -> "Horario inverso"
                                            com.example.domain.model.RelationType.DEPENDIENTE -> "Dependiente"
                                            com.example.domain.model.RelationType.PERSONALIZADA -> "Personalizada"
                                        }
                                        AdminItemCard(
                                            title = "${rel.sourceCircuitCode} sigue a ${rel.targetCircuitCode}",
                                            subtitle = "$typeLabel • ${if (isSyncActive) "Activa (anula grupo/fijo)" else "Solo informativa"}",
                                            detail = rel.notes,
                                            onEdit = { editingRelation = false to rel },
                                            onDelete = { pendingDeleteTarget = PendingDeleteTarget.RelationTarget(rel) }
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

    editingCycle?.let { (_, existing) ->
        CycleEditorDialog(
            existing = existing,
            groups = state.groups,
            allCircuits = state.allCircuits,
            zoneId = state.zoneId,
            use24h = state.use24h,
            onDismiss = { editingCycle = null },
            onSave = viewModel::saveCycle
        )
    }

    editingGroup?.let { (_, existing) ->
        val currentMembers = if (existing == null) {
            emptySet()
        } else {
            state.groupMembersByGroupId[existing.id].orEmpty().ifEmpty {
                state.allCircuits.filter { it.groupId == existing.id }.map { it.code }.toSet()
            }
        }
        val initialCycleId = existing?.let { grp ->
            state.cycles.firstOrNull { grp.id in it.orderedGroupIds }?.id
        }
        GroupEditorDialog(
            existing = existing,
            allCircuits = state.allCircuits,
            initialMemberCodes = currentMembers,
            groups = state.groups,
            cycles = state.cycles,
            initialCycleId = initialCycleId,
            onDismiss = { editingGroup = null },
            onSave = viewModel::saveGroup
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
        val (title, message) = when (target) {
            is PendingDeleteTarget.CircuitTarget ->
                "Eliminar ${target.circuit.code}" to "¿Deseas eliminar permanentemente este circuito? También puedes desactivarlo temporalmente para conservar sus datos."
            is PendingDeleteTarget.CycleTarget ->
                "Eliminar ciclo \"${target.cycle.name}\"" to "¿Deseas eliminar este ciclo rotativo? Los grupos vinculados dejarán de rotar automáticamente."
            is PendingDeleteTarget.GroupTarget ->
                "Eliminar grupo \"${target.group.name}\"" to "¿Deseas eliminar este grupo? Sus circuitos quedarán sin grupo asignado."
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
                            is PendingDeleteTarget.CycleTarget -> viewModel.deleteCycle(target.cycle.id)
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
        }
    }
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
private fun ResponsiveCircuitAdminCard(
    circuit: Circuit,
    groupName: String?,
    favoriteColor: Color,
    onFavoriteColor: Color,
    allowManualReorder: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val typeLabel = when (circuit.scheduleType) {
        ScheduleType.FIXED -> "Fijo"
        ScheduleType.ROTATING -> "Rotativo"
        ScheduleType.CUSTOM -> "Por fecha"
        ScheduleType.NONE -> "Sin prog."
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (circuit.isActive) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (circuit.isPrimaryHome) 1.5.dp else 1.dp,
            color = if (circuit.isPrimaryHome) {
                favoriteColor.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (circuit.isPrimaryHome) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = favoriteColor.copy(alpha = 0.16f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Home,
                                    contentDescription = null,
                                    tint = onFavoriteColor,
                                    modifier = Modifier.size(14.dp)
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = circuit.displayTitle(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!circuit.isActive) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                Text(
                                    text = "Inactivo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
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
                    Text(
                        text = "Modalidad: $typeLabel" + (groupName?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        if (circuit.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (circuit.isFavorite) "Quitar ${circuit.code} de favoritos" else "Marcar ${circuit.code} como favorito",
                        tint = if (circuit.isFavorite) favoriteColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = allowManualReorder,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Subir orden de ${circuit.code}", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = allowManualReorder,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Bajar orden de ${circuit.code}", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onToggleActive, modifier = Modifier.size(48.dp)) {
                    Icon(
                        if (circuit.isActive) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = if (circuit.isActive) "Desactivar ${circuit.code}" else "Reactivar ${circuit.code}",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar ${circuit.code}", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Eliminar ${circuit.code}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FixedRuleCard(
    rule: FixedScheduleRule,
    use24h: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dayInitials = listOf("L", "M", "X", "J", "V", "S", "D")
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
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
            IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = "Editar regla de ${rule.circuitCode}")
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = "Eliminar regla de ${rule.circuitCode}", tint = MaterialTheme.colorScheme.error)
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
    onToggleActive: () -> Unit,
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
            width = if (isCurrentlyGoverning) 1.5.dp else 1.dp,
            color = if (isCurrentlyGoverning) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = cycle.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = when {
                                !cycle.isActive -> MaterialTheme.colorScheme.surfaceContainerHighest
                                isCurrentlyGoverning -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            }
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
                }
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
            }
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar ${cycle.name}")
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Eliminar ${cycle.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminItemCard(
    title: String,
    subtitle: String,
    detail: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                if (detail.isNotBlank()) {
                    Text(text = detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = "Editar $title")
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = "Eliminar $title", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun formatMinutesLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) "${h}h" else "${h}h ${m}m"
}
