package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.model.BottomBarBehavior
import com.example.notifications.ScheduleNotificationManager
import com.example.sync.AppUpdateService
import com.example.ui.screens.calendar.CalendarScreen
import com.example.ui.screens.calendar.CalendarViewModel
import com.example.ui.screens.calendar.CalendarViewMode
import com.example.ui.screens.circuits.CircuitsScreen
import com.example.ui.screens.circuits.CircuitsViewModel
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.home.HomeViewModel
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.settings.SettingsDestination
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.theme.LocalAtmosphericBlurSupported
import com.example.ui.theme.LocalBottomOverlayPadding
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.LuzIslaMotion
import com.example.ui.theme.LuzIslaTheme
import com.example.ui.theme.expressiveAtmosphericBlur
import com.example.ui.theme.expressiveHairlineBorder
import com.example.ui.theme.expressivePressScale
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object CalendarRoute
@Serializable data object CircuitsRoute
@Serializable data object SettingsRoute

internal data class NavTabItem(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private val deepLinkCircuitCode = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val deepLinkOpenUpdates = androidx.compose.runtime.mutableStateOf(false)
    private val deepLinkOpenConfigChanges = androidx.compose.runtime.mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkCircuitCode.value = intent?.getStringExtra(ScheduleNotificationManager.EXTRA_CIRCUIT_CODE)
        deepLinkOpenUpdates.value = intent?.getBooleanExtra(ScheduleNotificationManager.EXTRA_OPEN_UPDATES, false) == true
        deepLinkOpenConfigChanges.value = intent?.getBooleanExtra(ScheduleNotificationManager.EXTRA_OPEN_CONFIG_CHANGES, false) == true

        val database = AppDatabase.getInstance(applicationContext)
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val repository = LuzIslaRepository(database, prefsRepo)
        val prefsFlow = prefsRepo.preferencesFlow.map<UserPreferences, UserPreferences?> { it }

        setContent {
            val prefsOrNull by prefsFlow.collectAsStateWithLifecycle(initialValue = null)
            val scope = rememberCoroutineScope()
            val currentPrefs = prefsOrNull

            LuzIslaTheme(
                themeMode = currentPrefs?.themeMode ?: com.example.domain.model.ThemeMode.SYSTEM,
                dynamicColor = currentPrefs?.dynamicColor ?: false,
                enableElectricAnimations = currentPrefs?.enableElectricAnimations ?: true,
                liteMode = currentPrefs?.liteMode ?: false
            ) {
                if (currentPrefs == null) {
                    val blurSupported = LocalAtmosphericBlurSupported.current
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("app_initial_loading")
                    ) {
                        val liteMode = LocalLiteMode.current
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (!liteMode) {
                                Box(
                                    modifier = Modifier
                                        .size(210.dp)
                                        .expressiveAtmosphericBlur(radius = 36.dp, enabled = blurSupported)
                                        .background(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                                                    Color.Transparent
                                                )
                                            ),
                                            shape = CircleShape
                                        )
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                com.example.ui.components.IslaEmblemBadge(
                                    state = null,
                                    enableAnimation = false,
                                    size = 68.dp
                                )
                                androidx.compose.material3.CircularProgressIndicator(
                                    strokeWidth = 3.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "Cargando Luz Isla…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    val motionEnabled = LocalExpressiveMotionEnabled.current
                    Crossfade(
                        targetState = currentPrefs.onboardingCompleted,
                        animationSpec = LuzIslaMotion.effectTween(motionEnabled, 260),
                        label = "onboarding_gate"
                    ) { completed ->
                        if (!completed) {
                            OnboardingScreen(
                                initialThemeMode = currentPrefs.themeMode,
                                initialDynamicColor = currentPrefs.dynamicColor,
                                initialUseSystemTimezone = currentPrefs.useSystemTimezone,
                                initialManualTimezoneId = currentPrefs.manualTimezoneId,
                                initialUse24h = currentPrefs.use24HourFormat,
                                onThemeChanged = { mode ->
                                    scope.launch { prefsRepo.setThemeMode(mode) }
                                },
                                onDynamicColorChanged = { enabled ->
                                    scope.launch { prefsRepo.setDynamicColor(enabled) }
                                },
                                onFinish = { useSystemTz, manualTz, use24h ->
                                    scope.launch {
                                        prefsRepo.setTimezonePreference(useSystemTz, manualTz)
                                        prefsRepo.setUse24HourFormat(use24h)
                                        prefsRepo.setOnboardingCompleted(true)
                                        ScheduleNotificationManager.rescheduleUpcomingNotifications(applicationContext)
                                        com.example.widget.WidgetUpdateHelper.refreshAllWidgets(applicationContext)
                                    }
                                }
                            )
                        } else {
                            LuzIslaApp(
                                appContext = applicationContext,
                                repository = repository,
                                prefsRepo = prefsRepo,
                                bottomBarBehavior = currentPrefs.bottomBarBehavior,
                                hasAppUpdateAvailable = AppUpdateService.isRemoteVersionNewer(
                                    remoteTag = currentPrefs.latestKnownTag,
                                    releaseTitle = currentPrefs.latestKnownTitle,
                                    releaseBody = currentPrefs.latestKnownNotes,
                                    currentVersionName = BuildConfig.VERSION_NAME,
                                    currentVersionCode = BuildConfig.VERSION_CODE,
                                    remoteVersionCodeOverride = currentPrefs.latestKnownVersionCode.takeIf { it > 0 }
                                ),
                                initialCircuitCode = deepLinkCircuitCode.value,
                                onConsumeDeepLink = { deepLinkCircuitCode.value = null },
                                openUpdatesFromDeepLink = deepLinkOpenUpdates.value,
                                onConsumeOpenUpdatesDeepLink = { deepLinkOpenUpdates.value = false },
                                openConfigChangesFromDeepLink = deepLinkOpenConfigChanges.value,
                                onConsumeOpenConfigChangesDeepLink = { deepLinkOpenConfigChanges.value = false }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                com.example.widget.WidgetUpdateHelper.refreshAllWidgets(applicationContext)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deepLinkCircuitCode.value = intent.getStringExtra(ScheduleNotificationManager.EXTRA_CIRCUIT_CODE)
        if (intent.getBooleanExtra(ScheduleNotificationManager.EXTRA_OPEN_UPDATES, false)) {
            deepLinkOpenUpdates.value = true
        }
        if (intent.getBooleanExtra(ScheduleNotificationManager.EXTRA_OPEN_CONFIG_CHANGES, false)) {
            deepLinkOpenConfigChanges.value = true
        }
    }
}

@Composable
private fun LuzIslaApp(
    appContext: android.content.Context,
    repository: LuzIslaRepository,
    prefsRepo: UserPreferencesRepository,
    bottomBarBehavior: BottomBarBehavior,
    hasAppUpdateAvailable: Boolean,
    initialCircuitCode: String?,
    onConsumeDeepLink: () -> Unit,
    openUpdatesFromDeepLink: Boolean,
    onConsumeOpenUpdatesDeepLink: () -> Unit,
    openConfigChangesFromDeepLink: Boolean = false,
    onConsumeOpenConfigChangesDeepLink: () -> Unit = {}
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val liteMode = LocalLiteMode.current
    val blurSupported = LocalAtmosphericBlurSupported.current
    val isDark = LocalIsDarkTheme.current

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(appContext, repository, prefsRepo)
    )
    val calendarViewModel: CalendarViewModel = viewModel(
        factory = CalendarViewModel.Factory(repository, prefsRepo)
    )
    val circuitsViewModel: CircuitsViewModel = viewModel(
        factory = CircuitsViewModel.Factory(appContext, repository, prefsRepo)
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(appContext, repository, prefsRepo)
    )
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()

    var pendingSettingsDestination by rememberSaveable { mutableStateOf<SettingsDestination?>(null) }

    LaunchedEffect(initialCircuitCode) {
        if (!initialCircuitCode.isNullOrBlank()) {
            homeViewModel.openCircuitDetail(initialCircuitCode)
            onConsumeDeepLink()
        }
    }

    LaunchedEffect(openUpdatesFromDeepLink) {
        if (openUpdatesFromDeepLink) {
            pendingSettingsDestination = SettingsDestination.UPDATES
            navController.navigate(SettingsRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onConsumeOpenUpdatesDeepLink()
        }
    }

    LaunchedEffect(openConfigChangesFromDeepLink) {
        if (openConfigChangesFromDeepLink) {
            homeViewModel.openConfigChangeSummary()
            onConsumeOpenConfigChangesDeepLink()
        }
    }

    val tabs = listOf(
        NavTabItem(HomeRoute, "Inicio", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        NavTabItem(CalendarRoute, "Calendario", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_calendar"),
        NavTabItem(CircuitsRoute, "Circuitos", Icons.Filled.Bolt, Icons.Outlined.Bolt, "nav_circuits"),
        NavTabItem(SettingsRoute, "Ajustes", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    val configuration = LocalConfiguration.current
    val useNavRail = configuration.screenWidthDp >= 600
    var isBottomBarVisible by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(currentDestination?.route, useNavRail, bottomBarBehavior) {
        isBottomBarVisible = true
    }

    val density = LocalDensity.current
    val hideThresholdPx = remember(density) { with(density) { 18.dp.toPx() } }
    val showThresholdPx = remember(density) { with(density) { 6.dp.toPx() } }
    var downScrollAccum by remember { mutableFloatStateOf(0f) }
    var upScrollAccum by remember { mutableFloatStateOf(0f) }

    val bottomBarNestedScroll = remember(hideThresholdPx, showThresholdPx, bottomBarBehavior, useNavRail) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (useNavRail || bottomBarBehavior != BottomBarBehavior.AUTO) return Offset.Zero
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val dy = available.y
                if (dy < -1f) {
                    upScrollAccum = 0f
                    downScrollAccum += -dy
                    if (downScrollAccum >= hideThresholdPx && isBottomBarVisible) {
                        isBottomBarVisible = false
                        downScrollAccum = 0f
                    }
                } else if (dy > 1f) {
                    downScrollAccum = 0f
                    upScrollAccum += dy
                    if (upScrollAccum >= showThresholdPx && !isBottomBarVisible) {
                        isBottomBarVisible = true
                        upScrollAccum = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    fun navigateToTab(route: Any) {
        isBottomBarVisible = true
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        contentWindowInsets = if (useNavRail) {
            WindowInsets.safeDrawing
        } else {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        }
    ) { innerPadding ->
        val gestureBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        var visibleBarHeightPx by remember { mutableIntStateOf(0) }
        val bottomOverlayPadding = when {
            useNavRail -> 0.dp
            isBottomBarVisible -> {
                val measuredBarDp = with(density) { visibleBarHeightPx.toDp() }
                val minimumBarFloor = gestureBottomDp + 84.dp
                maxOf(measuredBarDp, minimumBarFloor) + 16.dp
            }
            bottomBarBehavior == BottomBarBehavior.PILL_HANDLE -> gestureBottomDp + 64.dp
            else -> gestureBottomDp + 12.dp
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            CompositionLocalProvider(LocalBottomOverlayPadding provides bottomOverlayPadding) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(bottomBarNestedScroll)
                        .pointerInput(isBottomBarVisible, showThresholdPx, bottomBarBehavior, useNavRail) {
                            if (!useNavRail && bottomBarBehavior == BottomBarBehavior.AUTO && !isBottomBarVisible) {
                                awaitPointerEventScope {
                                    var upwardDragAccum = 0f
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull() ?: continue
                                        if (!change.pressed) {
                                            upwardDragAccum = 0f
                                            continue
                                        }
                                        val dy = change.position.y - change.previousPosition.y
                                        if (dy > 0f) {
                                            upwardDragAccum += dy
                                            if (upwardDragAccum >= showThresholdPx) {
                                                isBottomBarVisible = true
                                                upwardDragAccum = 0f
                                            }
                                        } else if (dy < -2f) {
                                            upwardDragAccum = 0f
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            header = {
                                Box(
                                    modifier = Modifier.padding(top = 10.dp, bottom = 10.dp)
                                ) {
                                    com.example.ui.components.IslaEmblemBadge(
                                        state = null,
                                        enableAnimation = false,
                                        size = 42.dp
                                    )
                                }
                            }
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentDestination?.hasRoute(tab.route::class) == true
                                val showUpdateDot = tab.route == SettingsRoute && hasAppUpdateAvailable
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (showUpdateDot) {
                                                    Badge()
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        enterTransition = {
                            if (motionEnabled) {
                                fadeIn(animationSpec = LuzIslaMotion.effectTween(true, 200)) +
                                    scaleIn(
                                        initialScale = 0.98f,
                                        animationSpec = LuzIslaMotion.spatialSpring(true)
                                    )
                            } else {
                                EnterTransition.None
                            }
                        },
                        exitTransition = {
                            if (motionEnabled) {
                                fadeOut(animationSpec = LuzIslaMotion.effectTween(true, 140))
                            } else {
                                ExitTransition.None
                            }
                        },
                        popEnterTransition = {
                            if (motionEnabled) {
                                fadeIn(animationSpec = LuzIslaMotion.effectTween(true, 200)) +
                                    scaleIn(
                                        initialScale = 0.985f,
                                        animationSpec = LuzIslaMotion.spatialSpring(true)
                                    )
                            } else {
                                EnterTransition.None
                            }
                        },
                        popExitTransition = {
                            if (motionEnabled) {
                                fadeOut(animationSpec = LuzIslaMotion.effectTween(true, 140))
                            } else {
                                ExitTransition.None
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                viewModel = homeViewModel,
                                onOpenInCalendar = { code ->
                                    calendarViewModel.selectCircuit(code)
                                    calendarViewModel.selectViewMode(CalendarViewMode.BY_CIRCUIT)
                                    navigateToTab(CalendarRoute)
                                },
                                onOpenAppUpdates = {
                                    pendingSettingsDestination = SettingsDestination.UPDATES
                                    navigateToTab(SettingsRoute)
                                },
                                onOpenConfigChangeSummary = {
                                    homeViewModel.openConfigChangeSummary()
                                }
                            )
                        }
                        composable<CalendarRoute> {
                            CalendarScreen(viewModel = calendarViewModel)
                        }
                        composable<CircuitsRoute> {
                            CircuitsScreen(viewModel = circuitsViewModel)
                        }
                        composable<SettingsRoute> {
                            SettingsScreen(
                                viewModel = settingsViewModel,
                                initialDestination = pendingSettingsDestination,
                                onConsumeInitialDestination = { pendingSettingsDestination = null },
                                onOpenConfigChangeSummary = {
                                    homeViewModel.openConfigChangeSummary()
                                }
                            )
                        }
                    }
                }
            }

            if (!useNavRail) {
                val springSpecIntOffset = LuzIslaMotion.spatialSpring<IntOffset>(
                    enabled = motionEnabled,
                    dampingRatio = 0.80f,
                    stiffness = 440f
                )
                val fadeInSpec = LuzIslaMotion.effectTween<Float>(motionEnabled, 160)
                val fadeOutSpec = LuzIslaMotion.effectTween<Float>(motionEnabled, 140)

                AnimatedVisibility(
                    visible = isBottomBarVisible,
                    enter = slideInVertically(animationSpec = springSpecIntOffset) { it } +
                        fadeIn(animationSpec = fadeInSpec),
                    exit = slideOutVertically(animationSpec = springSpecIntOffset) { it } +
                        fadeOut(animationSpec = fadeOutSpec),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { visibleBarHeightPx = it.height }
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        if (bottomBarBehavior == BottomBarBehavior.PILL_HANDLE) {
                            val collapseInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { isBottomBarVisible = false },
                                interactionSource = collapseInteraction,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                    alpha = if (liteMode || !blurSupported) 1f else 0.985f
                                ),
                                tonalElevation = if (liteMode) 0.dp else 3.dp,
                                shadowElevation = if (liteMode) 0.dp else 4.dp,
                                border = expressiveHairlineBorder(alpha = if (liteMode) 1f else 0.72f),
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                                    .expressivePressScale(collapseInteraction)
                                    .pointerInput(Unit) {
                                        var dragY = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = { dragY = 0f },
                                            onVerticalDrag = { _, dragAmount ->
                                                dragY += dragAmount
                                                if (dragY > 12.dp.toPx()) {
                                                    isBottomBarVisible = false
                                                    dragY = 0f
                                                }
                                            }
                                        )
                                    }
                                    .testTag("bottom_bar_collapse_pill")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = "Ocultar barra de navegación",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        ExpressiveFloatingBottomBar(
                            tabs = tabs,
                            isSelected = { currentDestination?.hasRoute(it.route::class) == true },
                            hasAppUpdateAvailable = hasAppUpdateAvailable,
                            isDark = isDark,
                            blurSupported = blurSupported,
                            motionEnabled = motionEnabled,
                            onSelectTab = { navigateToTab(it) }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !isBottomBarVisible && bottomBarBehavior == BottomBarBehavior.PILL_HANDLE,
                    enter = slideInVertically(animationSpec = springSpecIntOffset) { it } +
                        fadeIn(animationSpec = fadeInSpec),
                    exit = slideOutVertically(animationSpec = springSpecIntOffset) { it } +
                        fadeOut(animationSpec = fadeOutSpec),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    val restoreInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 8.dp)
                    ) {
                        Surface(
                            onClick = { isBottomBarVisible = true },
                            interactionSource = restoreInteraction,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                                alpha = when {
                                    liteMode -> 1f
                                    blurSupported -> 0.95f
                                    else -> 0.99f
                                }
                            ),
                            tonalElevation = if (liteMode) 0.dp else 4.dp,
                            shadowElevation = if (liteMode) 0.dp else 6.dp,
                            border = expressiveHairlineBorder(alpha = if (liteMode) 1f else 0.75f),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                                .expressivePressScale(restoreInteraction)
                                .pointerInput(Unit) {
                                    var dragY = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = { dragY = 0f },
                                        onVerticalDrag = { _, dragAmount ->
                                            dragY += dragAmount
                                            if (dragY < -12.dp.toPx()) {
                                                isBottomBarVisible = true
                                                dragY = 0f
                                            }
                                        }
                                    )
                                }
                                .testTag("bottom_bar_restore_pill")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Mostrar barra de navegación",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (homeUiState.isConfigChangeSummaryOpen) {
        homeUiState.latestConfigChangeSummary?.let { summary ->
            com.example.ui.components.ConfigChangeSummarySheet(
                summary = summary,
                use24h = homeUiState.use24h,
                zoneId = homeUiState.zoneId,
                onDismiss = homeViewModel::closeConfigChangeSummary
            )
        }
    }
}

@Composable
internal fun ExpressiveFloatingBottomBar(
    tabs: List<NavTabItem>,
    isSelected: (NavTabItem) -> Boolean,
    hasAppUpdateAvailable: Boolean,
    isDark: Boolean,
    blurSupported: Boolean,
    motionEnabled: Boolean,
    onSelectTab: (Any) -> Unit
) {
    val liteMode = LocalLiteMode.current
    val barColor = if (liteMode || !blurSupported) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.985f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.99f)
    }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val selectedIndex = remember(tabs, isSelected) {
        tabs.indexOfFirst { isSelected(it) }.coerceAtLeast(0)
    }
    val pillPosition = remember { Animatable(selectedIndex.toFloat()) }
    var isDraggingBar by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex, isDraggingBar, motionEnabled) {
        if (!isDraggingBar) {
            val target = selectedIndex.toFloat()
            if (motionEnabled) {
                pillPosition.animateTo(
                    targetValue = target,
                    animationSpec = LuzIslaMotion.bouncySpring(true)
                )
            } else {
                pillPosition.snapTo(target)
            }
        }
    }

    val swipeThresholdPx = with(density) { 48.dp.toPx() }
    val lastIndex = (tabs.size - 1).coerceAtLeast(0)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = barColor,
        tonalElevation = if (liteMode) 0.dp else 6.dp,
        shadowElevation = if (liteMode) 0.dp else 8.dp,
        border = expressiveHairlineBorder(
            color = MaterialTheme.colorScheme.outlineVariant,
            alpha = if (liteMode) 1f else if (isDark) 0.72f else 0.85f
        ),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("main_bottom_bar")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .pointerInput(tabs, selectedIndex, swipeThresholdPx, motionEnabled) {
                    if (tabs.size <= 1) return@pointerInput
                    val tabWidthPx = (size.width.toFloat() / tabs.size).coerceAtLeast(1f)
                    var totalDragPx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            totalDragPx = 0f
                            isDraggingBar = true
                        },
                        onDragCancel = {
                            totalDragPx = 0f
                            isDraggingBar = false
                            scope.launch {
                                if (motionEnabled) {
                                    pillPosition.animateTo(
                                        targetValue = selectedIndex.toFloat(),
                                        animationSpec = LuzIslaMotion.bouncySpring(true)
                                    )
                                } else {
                                    pillPosition.snapTo(selectedIndex.toFloat())
                                }
                            }
                        },
                        onDragEnd = {
                            val deltaPx = totalDragPx
                            totalDragPx = 0f
                            val targetIdx = when {
                                abs(deltaPx) < swipeThresholdPx -> selectedIndex
                                abs(deltaPx) >= tabWidthPx * 1.4f ->
                                    (selectedIndex + (deltaPx / tabWidthPx).roundToInt())
                                        .coerceIn(0, lastIndex)
                                deltaPx > 0f -> (selectedIndex + 1).coerceAtMost(lastIndex)
                                else -> (selectedIndex - 1).coerceAtLeast(0)
                            }
                            isDraggingBar = false
                            if (targetIdx != selectedIndex) {
                                onSelectTab(tabs[targetIdx].route)
                            } else {
                                scope.launch {
                                    if (motionEnabled) {
                                        pillPosition.animateTo(
                                            targetValue = selectedIndex.toFloat(),
                                            animationSpec = LuzIslaMotion.bouncySpring(true)
                                        )
                                    } else {
                                        pillPosition.snapTo(selectedIndex.toFloat())
                                    }
                                }
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            totalDragPx += dragAmount
                            val rawPos = selectedIndex.toFloat() + (totalDragPx / tabWidthPx)
                            val targetPos = if (liteMode) {
                                rawPos.coerceIn(0f, lastIndex.toFloat())
                            } else {
                                when {
                                    rawPos < 0f -> -((abs(rawPos) * 0.22f).coerceAtMost(0.24f))
                                    rawPos > lastIndex.toFloat() ->
                                        lastIndex.toFloat() + (((rawPos - lastIndex.toFloat()) * 0.22f).coerceAtMost(0.24f))
                                    else -> rawPos
                                }
                            }
                            scope.launch {
                                pillPosition.snapTo(targetPos)
                            }
                        }
                    )
                }
        ) {
            val tabCount = tabs.size.coerceAtLeast(1)
            val tabWidthDp = maxWidth / tabCount
            val pillWidthDp = 56.dp.coerceAtMost((tabWidthDp - 8.dp).coerceAtLeast(44.dp))
            val tabWidthPx = with(density) { tabWidthDp.toPx() }
            val pillWidthPx = with(density) { pillWidthDp.toPx() }
            val pillOffsetYPx = with(density) { 4.dp.roundToPx() }

            // Shared sliding indicator pill strictly positioned inside the bottom bar
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        val centerShift = (tabWidthPx - pillWidthPx) / 2f
                        IntOffset(
                            x = (pillPosition.value * tabWidthPx + centerShift).roundToInt(),
                            y = pillOffsetYPx
                        )
                    }
                    .width(pillWidthDp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth()
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = isSelected(tab)
                    val showUpdateDot = tab.route == SettingsRoute && hasAppUpdateAvailable
                    val interactionSource = remember { MutableInteractionSource() }
                    val proximity = (1f - abs(pillPosition.value - index.toFloat())).coerceIn(0f, 1f)
                    val iconTint = lerp(
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                        proximity
                    )
                    val labelColor = lerp(
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        MaterialTheme.colorScheme.primary,
                        proximity
                    )
                    val iconScale = if (motionEnabled) {
                        animateFloatAsState(
                            targetValue = if (selected || proximity > 0.55f) 1.08f else 1f,
                            animationSpec = LuzIslaMotion.bouncySpring(true),
                            label = "nav_icon_scale_${tab.testTag}"
                        ).value
                    } else {
                        1f
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .expressivePressScale(interactionSource, pressedScale = 0.94f)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true),
                                onClick = { onSelectTab(tab.route) }
                            )
                            .semantics {
                                this.selected = selected
                                this.role = Role.Tab
                            }
                            .padding(vertical = 4.dp)
                            .testTag(tab.testTag)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(30.dp)
                                .widthIn(min = 52.dp)
                                .padding(horizontal = 14.dp)
                        ) {
                            BadgedBox(
                                badge = {
                                    if (showUpdateDot) {
                                        Badge()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (selected || proximity > 0.55f) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    tint = iconTint,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                            }
                        }
                        val fontScale = density.fontScale
                        val largeFontScale = fontScale >= 1.25f
                        val adaptedLabelStyle = if (fontScale >= 1.4f) {
                            MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                lineHeight = 11.5.sp
                            )
                        } else {
                            MaterialTheme.typography.labelSmall.copy(
                                lineHeight = 12.5.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = adaptedLabelStyle,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            textAlign = TextAlign.Center,
                            maxLines = if (largeFontScale) 2 else 1,
                            softWrap = largeFontScale,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
