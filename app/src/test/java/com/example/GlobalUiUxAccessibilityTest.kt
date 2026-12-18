package com.example

import android.content.Context
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.model.ThemeMode
import com.example.ui.screens.calendar.CalendarScreen
import com.example.ui.screens.calendar.CalendarViewModel
import com.example.ui.screens.circuits.CircuitsScreen
import com.example.ui.screens.circuits.CircuitsViewModel
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.home.HomeViewModel
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.theme.LuzIslaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w960dp-h900dp")
class GlobalUiUxAccessibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var storeScope: CoroutineScope
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var repository: LuzIslaRepository
    private val viewModelStores = mutableListOf<ViewModelStore>()
    private val offlineFetcher = object : com.example.sync.ReleaseHttpFetcher {
        override fun get(url: String): com.example.sync.ReleaseHttpResponse {
            throw java.io.IOException("Offline in UI test")
        }
    }

    private fun <T : ViewModel> registerVm(factory: () -> T, clazz: Class<T>): T {
        val store = ViewModelStore()
        viewModelStores += store
        return ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = factory() as VM
            }
        )[clazz]
    }

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { tmpFolder.newFile("global_ui_${System.nanoTime()}.preferences_pb") }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        repository = LuzIslaRepository(db, prefsRepo)
    }

    @After
    fun tearDown() {
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()
        storeScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `home screen renders primary home spotlight, sync banner, empty reset, and 48dp targets across themes and widths`() {
        runBlocking<Unit> {
            prefsRepo.setSyncConfig(prefsRepo.getSnapshot().syncUrl, autoSync = false, intervalHours = 0)
            prefsRepo.setAutoSolarSyncEnabled(false)
            prefsRepo.setUpdateCheckIntervalHours(0)
            prefsRepo.setEnableElectricAnimations(false)
            AppDatabase.seedIfEmpty(db)
            val snap = repository.getCurrentSnapshot()
            val primary = snap.circuits.first { it.code == "A888" }
            repository.upsertCircuit(primary.copy(isPrimaryHome = true, isFavorite = true))
            prefsRepo.recordSyncStatus("Error de conexión al sincronizar")
        }

        val viewModel = registerVm(
            { HomeViewModel(context, repository, prefsRepo, runStartupRefresh = false) },
            HomeViewModel::class.java
        )
        runBlocking { viewModel.uiState.first { !it.isLoading } }
        var activeWidth by mutableStateOf(320.dp)
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var activeFontScale by mutableFloatStateOf(1.5f)
        var capturedDensity = 1f

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            capturedDensity = baseDensity.density
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = activeFontScale)
            ) {
                LuzIslaTheme(themeMode = activeTheme, dynamicColor = false) {
                    Box(modifier = Modifier.width(activeWidth).height(840.dp)) {
                        HomeScreen(viewModel = viewModel, onOpenInCalendar = {})
                    }
                }
            }
        }

        val configs = listOf(
            Triple(320.dp, ThemeMode.LIGHT, 1.5f),
            Triple(360.dp, ThemeMode.DARK, 1.0f),
            Triple(393.dp, ThemeMode.SYSTEM, 1.15f),
            Triple(430.dp, ThemeMode.LIGHT, 1.3f),
            Triple(600.dp, ThemeMode.DARK, 1.3f),
            Triple(840.dp, ThemeMode.LIGHT, 1.2f)
        )

        // Verify network/sync error appears as a compact one-line inline banner instead of technical details or blocking pop-up
        composeRule.waitUntil(3_000) { !viewModel.uiState.value.isLoading }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_sync_error_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_status_banner"))
        composeRule.onNodeWithTag("home_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Sin conexión · datos locales").assertIsDisplayed()
        composeRule.onNodeWithText("Error de conexión al sincronizar").assertDoesNotExist()
        val closeBannerBounds = composeRule.onNodeWithTag("home_status_banner_close")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "home_status_banner_close height (${closeBannerBounds.height}) must be >= 48dp",
            closeBannerBounds.height >= (48f * capturedDensity) - 1f
        )
        composeRule.onNodeWithTag("home_status_banner_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_status_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("home_lazy_column").performScrollToIndex(0)

        configs.forEach { (w, theme, scale) ->
            composeRule.runOnIdle {
                activeWidth = w
                activeTheme = theme
                activeFontScale = scale
            }
            composeRule.waitUntil(3_000) { !viewModel.uiState.value.isLoading }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_lazy_column").performScrollToIndex(0)
            composeRule.onNodeWithText("Luz Isla").assertIsDisplayed()
            composeRule.onNodeWithTag("home_hero_timezone_chip").assertIsDisplayed()
            composeRule.onNodeWithText("GMT", substring = true).assertIsDisplayed()
            if (viewModel.uiState.value.governingCycleLabel != null) {
                composeRule.onNodeWithTag("home_hero_cycle_badge").assertIsDisplayed()
                val tzBounds = composeRule.onNodeWithTag("home_hero_timezone_chip").fetchSemanticsNode().boundsInRoot
                val cycleBounds = composeRule.onNodeWithTag("home_hero_cycle_badge").fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "GMT-4 chip right (${tzBounds.right}) must align with cycle badge right (${cycleBounds.right}) at $w",
                    kotlin.math.abs(tzBounds.right - cycleBounds.right) <= 2f * capturedDensity
                )
            }
            composeRule.onNodeWithTag("home_lazy_column")
                .performScrollToNode(hasTestTag("home_compact_toggle"))
            composeRule.onNodeWithTag("home_compact_toggle").assertIsDisplayed()
            composeRule.onNodeWithContentDescription("Vista actual: Tarjetas amplias. Tocar para cambiar")
                .assertIsDisplayed()
            composeRule.onNodeWithTag("home_filter_all").assertIsDisplayed()
            composeRule.onNodeWithContentDescription("Todos", substring = true).assertIsDisplayed()

            val toggleBounds = composeRule.onNodeWithTag("home_compact_toggle")
                .fetchSemanticsNode().boundsInRoot
            assertTrue(
                "home_compact_toggle (${toggleBounds.width}x${toggleBounds.height}) must be >= 48dp at $w",
                toggleBounds.height >= (48f * capturedDensity) - 1f &&
                    toggleBounds.width >= (48f * capturedDensity) - 1f
            )

            val allBounds = composeRule.onNodeWithTag("home_filter_all")
                .fetchSemanticsNode().boundsInRoot
            assertTrue(
                "home_filter_all height (${allBounds.height}) must be >= 48dp at $w",
                allBounds.height >= (48f * capturedDensity) - 1f
            )

            composeRule.onNodeWithTag("home_lazy_column")
                .performScrollToNode(hasTestTag("circuit_card_A888"))
            composeRule.onNodeWithTag("circuit_card_A888").assertIsDisplayed()
            val periodBounds = composeRule.onNodeWithTag("rich_card_period_A888", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val nextBounds = composeRule.onNodeWithTag("rich_card_next_A888", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Rich card footer wrapped at $w (period=${periodBounds.top}..${periodBounds.bottom}, next=${nextBounds.top}..${nextBounds.bottom})",
                kotlin.math.abs(periodBounds.top - nextBounds.top) <= 4f &&
                    nextBounds.left >= periodBounds.right - 2f
            )
            composeRule.onNodeWithTag("home_lazy_column")
                .performScrollToIndex(0)
        }

        // Toggle compact card view (all elements visible) -> grid square (2 columns) -> back to wide
        composeRule.onNodeWithTag("home_compact_toggle").performScrollTo().performClick()
        composeRule.waitUntil(3_000) { viewModel.uiState.value.compactMode }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Vista actual: Lista compacta. Tocar para cambiar")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("circuit_compact_A888"))
        composeRule.onNodeWithTag("circuit_compact_A888").assertIsDisplayed()
        composeRule.onNodeWithTag("compact_card_status_A888", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("compact_card_period_A888", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("compact_card_next_A888", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("home_lazy_column").performScrollToIndex(0)
        composeRule.onNodeWithTag("home_compact_toggle").performScrollTo().performClick()
        composeRule.waitUntil(3_000) {
            viewModel.uiState.value.viewMode == com.example.domain.model.HomeViewMode.GRID_SQUARE
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Vista actual: Cuadrícula. Tocar para cambiar")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("circuit_grid_A888"))
        composeRule.onNodeWithTag("circuit_grid_A888").assertIsDisplayed()
        composeRule.onNodeWithTag("grid_card_status_A888", useUnmergedTree = true).assertIsDisplayed()
        val gridCardBounds = composeRule.onNodeWithTag("circuit_grid_A888").fetchSemanticsNode().boundsInRoot
        val gridStatusBounds = composeRule.onNodeWithTag("grid_card_status_A888", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val cardCenterX = (gridCardBounds.left + gridCardBounds.right) * 0.5f
        val statusCenterX = (gridStatusBounds.left + gridStatusBounds.right) * 0.5f
        assertTrue(
            "grid_card_status_A888 must be centered horizontally ($statusCenterX vs $cardCenterX)",
            kotlin.math.abs(statusCenterX - cardCenterX) <= 3f * capturedDensity
        )

        composeRule.onNodeWithTag("home_lazy_column").performScrollToIndex(0)
        composeRule.onNodeWithTag("home_compact_toggle").performScrollTo().performClick()
        composeRule.waitUntil(3_000) {
            viewModel.uiState.value.viewMode == com.example.domain.model.HomeViewMode.WIDE
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("home_search_input")))
            .performScrollTo()
            .performTextInput("ZZZ_NO_MATCH")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_empty_filtered_card"))
        composeRule.onNodeWithTag("home_empty_filtered_card").assertIsDisplayed()
        composeRule.onNodeWithText("Restablecer filtros").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("circuit_card_A888"))
        composeRule.onNodeWithTag("circuit_card_A888").assertIsDisplayed()
    }

    @Test
    fun `home controls row keeps uniform visual height, alignment, adaptive placeholder, and full accessibility across widths and font scales`() {
        runBlocking<Unit> {
            prefsRepo.setSyncConfig(prefsRepo.getSnapshot().syncUrl, autoSync = false, intervalHours = 0)
            prefsRepo.setAutoSolarSyncEnabled(false)
            prefsRepo.setUpdateCheckIntervalHours(0)
            prefsRepo.setEnableElectricAnimations(false)
            AppDatabase.seedIfEmpty(db)
        }

        val viewModel = registerVm(
            { HomeViewModel(context, repository, prefsRepo, runStartupRefresh = false) },
            HomeViewModel::class.java
        )
        runBlocking { viewModel.uiState.first { !it.isLoading } }
        var activeWidth by mutableStateOf(320.dp)
        var activeFontScale by mutableFloatStateOf(1.0f)
        var capturedDensity = 1f

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            capturedDensity = baseDensity.density
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = activeFontScale)
            ) {
                LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                    Box(modifier = Modifier.width(activeWidth).height(840.dp)) {
                        HomeScreen(viewModel = viewModel, onOpenInCalendar = {})
                    }
                }
            }
        }

        val matrix = listOf(
            320.dp to 1.0f,
            320.dp to 1.5f,
            360.dp to 1.15f,
            393.dp to 1.0f,
            430.dp to 1.3f,
            600.dp to 1.3f
        )

        matrix.forEach { (widthDp, scale) ->
            composeRule.runOnIdle {
                activeWidth = widthDp
                activeFontScale = scale
            }
            composeRule.waitUntil(3_000) { !viewModel.uiState.value.isLoading }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("home_lazy_column")
                .performScrollToNode(hasTestTag("home_controls_panel"))
            val panelBounds = composeRule.onNodeWithTag("home_controls_panel")
                .fetchSemanticsNode().boundsInRoot
            val toggleBounds = composeRule.onNodeWithTag("home_compact_toggle")
                .assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            val searchBounds = composeRule.onNodeWithTag("home_search_input")
                .assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            val filterBounds = composeRule.onNodeWithTag("home_filter_segmented_switch")
                .assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            val allBtnBounds = composeRule.onNodeWithTag("home_filter_all")
                .fetchSemanticsNode().boundsInRoot
            val favBtnBounds = composeRule.onNodeWithTag("home_filter_favorites")
                .fetchSemanticsNode().boundsInRoot

            // No horizontal overflow or overlapping controls
            assertTrue(
                "Toggle overflowed left at $widthDp/$scale",
                toggleBounds.left >= panelBounds.left - 1f
            )
            assertTrue(
                "Toggle and search overlapped at $widthDp/$scale",
                toggleBounds.right <= searchBounds.left + 2f
            )
            assertTrue(
                "Search and segmented filter overlapped at $widthDp/$scale",
                searchBounds.right <= filterBounds.left + 2f
            )
            assertTrue(
                "Segmented filter overflowed panel right at $widthDp/$scale",
                filterBounds.right <= panelBounds.right + 1f
            )

            // Uniform visual height & centered alignment (~48dp)
            assertTrue(
                "View toggle and search height mismatch at $widthDp/$scale (${toggleBounds.height} vs ${searchBounds.height})",
                kotlin.math.abs(toggleBounds.height - searchBounds.height) <= 2f * capturedDensity
            )
            assertTrue(
                "Search and filter switch height mismatch at $widthDp/$scale (${searchBounds.height} vs ${filterBounds.height})",
                kotlin.math.abs(searchBounds.height - filterBounds.height) <= 2f * capturedDensity
            )
            assertTrue(
                "Segmented options must have matching widths (${allBtnBounds.width} vs ${favBtnBounds.width})",
                kotlin.math.abs(allBtnBounds.width - favBtnBounds.width) <= 2f * capturedDensity
            )

            // Touch targets >= 48dp
            assertTrue(toggleBounds.height >= (48f * capturedDensity) - 1f)
            assertTrue(searchBounds.height >= (48f * capturedDensity) - 1f)
            assertTrue(allBtnBounds.height >= (48f * capturedDensity) - 1f)
            assertTrue(favBtnBounds.height >= (48f * capturedDensity) - 1f)

            // Search bar keeps reasonable usable width
            assertTrue(
                "Search bar width (${searchBounds.width}px) must stay usable at $widthDp",
                searchBounds.width >= 90f * capturedDensity
            )

            // Full accessibility description on search field regardless of compact placeholder
            val searchDesc = composeRule.onNode(
                hasSetTextAction() and hasAnyAncestor(hasTestTag("home_search_input"))
            )
                .fetchSemanticsNode()
                .config
                .getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
                .joinToString(" ")
            assertTrue(
                "Accessibility description must explain full search scope: '$searchDesc'",
                searchDesc.contains("código", ignoreCase = true) &&
                    searchDesc.contains("nombre", ignoreCase = true)
            )
        }

        // Narrow screen adapts to compact placeholder, wide screen shows full placeholder
        composeRule.runOnIdle {
            activeWidth = 320.dp
            activeFontScale = 1.0f
        }
        composeRule.waitForIdle()
        val narrowPlaceholder = composeRule.onNodeWithTag("compact_search_placeholder", useUnmergedTree = true)
            .fetchSemanticsNode()
            .config
            .getOrElse(SemanticsProperties.Text) { emptyList() }
            .joinToString("") { it.text }
        assertEquals("Buscar circuito…", narrowPlaceholder)

        composeRule.runOnIdle {
            activeWidth = 430.dp
            activeFontScale = 1.0f
        }
        composeRule.waitForIdle()
        val widePlaceholder = composeRule.onNodeWithTag("compact_search_placeholder", useUnmergedTree = true)
            .fetchSemanticsNode()
            .config
            .getOrElse(SemanticsProperties.Text) { emptyList() }
            .joinToString("") { it.text }
        assertEquals("Buscar circuito o reparto…", widePlaceholder)

        // Input typing + clear button works with >=48dp touch target
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("home_search_input")))
            .performTextInput("A888")
        composeRule.waitForIdle()
        assertEquals("A888", viewModel.uiState.value.searchQuery)
        val clearBounds = composeRule.onNodeWithTag("compact_search_clear_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(clearBounds.height >= (48f * capturedDensity) - 1f)
        composeRule.onNodeWithTag("compact_search_clear_button").performClick()
        composeRule.waitForIdle()
        assertEquals("", viewModel.uiState.value.searchQuery)
    }

    @Test
    fun `home screen renders explicit empty catalog card when no active circuits exist`() {
        runBlocking<Unit> {
            prefsRepo.setSyncConfig(prefsRepo.getSnapshot().syncUrl, autoSync = false, intervalHours = 0)
            prefsRepo.setAutoSolarSyncEnabled(false)
            prefsRepo.setUpdateCheckIntervalHours(0)
            prefsRepo.setEnableElectricAnimations(false)
            AppDatabase.seedIfEmpty(db)
        }
        val viewModel = registerVm(
            { HomeViewModel(context, repository, prefsRepo, runStartupRefresh = false) },
            HomeViewModel::class.java
        )
        runBlocking { viewModel.uiState.first { !it.isLoading } }

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(modifier = Modifier.width(360.dp).height(840.dp)) {
                    HomeScreen(viewModel = viewModel, onOpenInCalendar = {})
                }
            }
        }

        composeRule.waitUntil(3_000) { !viewModel.uiState.value.isLoading }
        runBlocking<Unit> {
            repository.getCurrentSnapshot().circuits.forEach { circuit ->
                repository.upsertCircuit(circuit.copy(isActive = false))
            }
        }
        composeRule.waitUntil(3_000) { viewModel.uiState.value.totalActiveCount == 0 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_empty_catalog_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `calendar screen keeps date bar and view modes clean across widths and large font with 48dp targets`() {
        runBlocking<Unit> {
            prefsRepo.setSyncConfig(prefsRepo.getSnapshot().syncUrl, autoSync = false, intervalHours = 0)
            prefsRepo.setAutoSolarSyncEnabled(false)
            prefsRepo.setUpdateCheckIntervalHours(0)
            prefsRepo.setEnableElectricAnimations(false)
            AppDatabase.seedIfEmpty(db)
        }
        val viewModel = registerVm(
            { CalendarViewModel(repository, prefsRepo) },
            CalendarViewModel::class.java
        )
        var activeWidth by mutableStateOf(320.dp)
        var activeTheme by mutableStateOf(ThemeMode.DARK)
        var activeFontScale by mutableFloatStateOf(1.5f)
        var capturedDensity = 1f

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            capturedDensity = baseDensity.density
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = activeFontScale)
            ) {
                LuzIslaTheme(themeMode = activeTheme, dynamicColor = false) {
                    Box(modifier = Modifier.width(activeWidth).height(840.dp)) {
                        CalendarScreen(viewModel = viewModel)
                    }
                }
            }
        }

        listOf(
            Triple(320.dp, ThemeMode.DARK, 1.5f),
            Triple(360.dp, ThemeMode.LIGHT, 1.0f),
            Triple(393.dp, ThemeMode.SYSTEM, 1.2f),
            Triple(430.dp, ThemeMode.DARK, 1.3f),
            Triple(600.dp, ThemeMode.DARK, 1.3f),
            Triple(840.dp, ThemeMode.LIGHT, 1.2f)
        ).forEach { (w, theme, scale) ->
            composeRule.runOnIdle {
                activeWidth = w
                activeTheme = theme
                activeFontScale = scale
            }
            composeRule.waitUntil(3_000) { !viewModel.uiState.value.isLoading }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Calendario y Línea de Tiempo").assertIsDisplayed()
            composeRule.onNodeWithTag("calendar_today_button").assertIsDisplayed()
            composeRule.onNodeWithTag("calendar_prev_day").assertIsDisplayed()
            composeRule.onNodeWithTag("calendar_next_day").assertIsDisplayed()

            val todayBounds = composeRule.onNodeWithTag("calendar_today_button")
                .fetchSemanticsNode().boundsInRoot
            assertTrue(todayBounds.height >= (48f * capturedDensity) - 1f)
        }

        composeRule.onNodeWithTag("calendar_mode_weekly_7_days").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_filter_all").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_filter_favorites").assertIsDisplayed()

        val prevCircuitBounds = composeRule.onNodeWithTag("calendar_prev_circuit").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "calendar_prev_circuit height (${prevCircuitBounds.height}) must be >= 48dp",
            prevCircuitBounds.height >= (48f * capturedDensity) - 1f
        )

        composeRule.onNodeWithText("Rotativos").assertExists()
        composeRule.onNodeWithText("Fijos").assertExists()
        composeRule.onNodeWithText("Sin info").assertDoesNotExist()

        composeRule.onNodeWithTag("calendar_mode_groups").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rotativo_circuit_tag_A220").assertExists()

        composeRule.onNodeWithTag("calendar_mode_fixed").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fixed_circuit_tag_A030").assertIsDisplayed()
        val fixedTagBounds = composeRule.onNodeWithTag("fixed_circuit_tag_A030")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Compact circuit tag height (${fixedTagBounds.height}px) should stay compact (< 42dp at density=$capturedDensity)",
            fixedTagBounds.height < 42f * capturedDensity
        )
        composeRule.onNodeWithTag("fixed_circuit_tag_A230").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_lazy_column")
            .performScrollToNode(hasTestTag("fixed_circuit_tag_A020"))
        composeRule.onNodeWithTag("fixed_circuit_tag_A020").assertIsDisplayed()

        composeRule.onNodeWithTag("calendar_lazy_column").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_mode_by_circuit").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Línea de tiempo 3D dinámica").assertDoesNotExist()
        composeRule.onNodeWithTag("calendar_lazy_column")
            .performScrollToNode(hasTestTag("calendar_day_hours_summary"))
        composeRule.onNodeWithTag("calendar_day_hours_summary").assertIsDisplayed()
    }

    @Test
    fun `circuits screen separates primary tabs and programming subtabs cleanly with 48dp targets across widths and themes`() {
        runBlocking<Unit> {
            AppDatabase.seedIfEmpty(db)
        }
        val viewModel = registerVm(
            { CircuitsViewModel(context, repository, prefsRepo) },
            CircuitsViewModel::class.java
        )
        var activeWidth by mutableStateOf(320.dp)
        var activeTheme by mutableStateOf(ThemeMode.SYSTEM)
        var capturedDensity = 1f

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            capturedDensity = baseDensity.density
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.4f)
            ) {
                LuzIslaTheme(themeMode = activeTheme, dynamicColor = false) {
                    Box(modifier = Modifier.width(activeWidth).height(840.dp)) {
                        CircuitsScreen(viewModel = viewModel)
                    }
                }
            }
        }

        listOf(
            320.dp to ThemeMode.LIGHT,
            360.dp to ThemeMode.DARK,
            393.dp to ThemeMode.SYSTEM,
            430.dp to ThemeMode.DARK,
            600.dp to ThemeMode.LIGHT,
            840.dp to ThemeMode.SYSTEM
        ).forEach { (w, theme) ->
            composeRule.runOnIdle {
                activeWidth = w
                activeTheme = theme
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Circuitos y Programación").assertIsDisplayed()
            composeRule.onNodeWithTag("admin_add_fab").assertIsDisplayed()
        }

        composeRule.onNodeWithText("Edición").assertIsDisplayed()
        composeRule.onNodeWithText("Programación").assertIsDisplayed()
        composeRule.onNodeWithTag("circuits_filter_all").assertDoesNotExist()
        composeRule.onNodeWithTag("circuits_filter_custom").assertDoesNotExist()
        composeRule.onNodeWithTag("circuits_group_button").assertDoesNotExist()

        val favCount = viewModel.uiState.value.modalityFilterCounts[com.example.ui.screens.circuits.CircuitModalityFilter.FAVORITES] ?: 0
        if (favCount > 0) {
            composeRule.onNodeWithTag("circuits_filter_favorites").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.ui.screens.circuits.CircuitModalityFilter.FAVORITES, viewModel.uiState.value.selectedModalityFilter)
            composeRule.onNodeWithTag("circuits_filter_favorites").performClick()
            composeRule.waitForIdle()
            assertNull(viewModel.uiState.value.selectedModalityFilter)
        }

        val sortBounds = composeRule.onNodeWithTag("circuits_sort_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue("circuits_sort_button height should be >= 48dp", sortBounds.height >= 47f)

        // Default sort mode is Official Code (CODE)
        assertEquals(com.example.ui.screens.circuits.CircuitSortMode.CODE, viewModel.uiState.value.sortMode)

        // Circuits search bar filters and exposes clear button
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("circuits_search_input")))
            .performTextInput("A210")
        composeRule.waitForIdle()
        assertEquals("A210", viewModel.uiState.value.searchQuery)
        composeRule.onNodeWithTag("compact_search_clear_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("", viewModel.uiState.value.searchQuery)

        // Verify sort selector shows CODE (Predeterminado) and switches cleanly between NAME, MODALITY, MANUAL, and CODE
        composeRule.onNodeWithTag("circuits_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_sort_option_code").assertIsDisplayed()
        composeRule.onNodeWithText("Predeterminado").assertIsDisplayed()
        composeRule.onNodeWithTag("circuits_sort_option_name").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.ui.screens.circuits.CircuitSortMode.NAME, viewModel.uiState.value.sortMode)
        val byNameTitles = viewModel.uiState.value.circuits
            .filter { it.isActive }
            .map { it.customName.ifBlank { it.code }.lowercase() }
        assertEquals(byNameTitles.sorted(), byNameTitles)

        composeRule.onNodeWithTag("circuits_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_sort_option_modality").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.ui.screens.circuits.CircuitSortMode.MODALITY, viewModel.uiState.value.sortMode)

        composeRule.onNodeWithTag("circuits_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_sort_option_manual").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.ui.screens.circuits.CircuitSortMode.MANUAL, viewModel.uiState.value.sortMode)

        composeRule.onNodeWithTag("circuits_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_sort_option_code").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.ui.screens.circuits.CircuitSortMode.CODE, viewModel.uiState.value.sortMode)

        // Verify sliding options tray on Edition card (exclusivity + 48dp touch targets) and open editor
        val secondCode = viewModel.uiState.value.circuits.firstOrNull { it.code != "A210" }?.code
        composeRule.onNodeWithTag("circuits_lazy_column")
            .performScrollToNode(hasTestTag("circuits_card_options_A210"))
        composeRule.onNodeWithTag("circuits_card_actions_row_A210").assertDoesNotExist()
        composeRule.onNodeWithTag("circuits_card_options_A210").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_card_actions_row_A210").assertExists()
        composeRule.onNodeWithTag("circuits_lazy_column")
            .performScrollToNode(hasTestTag("circuits_action_edit_A210"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_card_actions_row_A210").assertIsDisplayed()
        val editActionBounds = composeRule.onNodeWithTag("circuits_action_edit_A210")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "circuits_action_edit_A210 height (${editActionBounds.height}) must be >= 48dp",
            editActionBounds.height >= (48f * capturedDensity) - 1f
        )
        if (secondCode != null) {
            composeRule.onNodeWithTag("circuits_lazy_column")
                .performScrollToNode(hasTestTag("circuits_card_options_$secondCode"))
            composeRule.onNodeWithTag("circuits_card_options_$secondCode").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("circuits_card_actions_row_$secondCode").assertIsDisplayed()
            composeRule.onNodeWithTag("circuits_card_actions_row_A210").assertDoesNotExist()
            composeRule.onNodeWithTag("circuits_lazy_column")
                .performScrollToNode(hasTestTag("circuits_card_options_A210"))
            composeRule.onNodeWithTag("circuits_card_options_A210").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("circuits_lazy_column")
            .performScrollToNode(hasTestTag("circuits_action_edit_A210"))
        composeRule.onNodeWithTag("circuits_action_edit_A210").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuit_editor_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Código oficial (ej. A210)*").assertIsDisplayed()

        val scheduleChipTags = listOf(
            "circuit_schedule_type_fixed",
            "circuit_schedule_type_rotating",
            "circuit_schedule_type_custom",
            "circuit_schedule_type_none"
        )
        val firstSchedBounds = composeRule.onNodeWithTag(scheduleChipTags.first()).fetchSemanticsNode().boundsInRoot
        scheduleChipTags.drop(1).forEach { tag ->
            val b = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Chip $tag wrapped to a different vertical row (${b.top}..${b.bottom} vs ${firstSchedBounds.top}..${firstSchedBounds.bottom})",
                kotlin.math.abs(b.top - firstSchedBounds.top) <= 3f &&
                    kotlin.math.abs(b.bottom - firstSchedBounds.bottom) <= 3f
            )
        }

        composeRule.onNodeWithTag("circuit_editor_delete_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_delete_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("circuits_delete_cancel_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_delete_confirm_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToIndex(0)

        composeRule.onNodeWithTag("circuits_primary_tab_programming").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_tab_cycles").assertIsDisplayed()
        composeRule.onNodeWithTag("programming_info_card").assertDoesNotExist()

        val toggleBounds = composeRule.onNodeWithTag("programming_info_toggle").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "programming_info_toggle height (${toggleBounds.height}) must be >= 48dp",
            toggleBounds.height >= (48f * capturedDensity) - 1f
        )

        composeRule.onNodeWithTag("programming_info_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("programming_info_card").assertIsDisplayed()

        val closeBounds = composeRule.onNodeWithTag("programming_info_close").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "programming_info_close height (${closeBounds.height}) must be >= 48dp",
            closeBounds.height >= (48f * capturedDensity) - 1f
        )

        composeRule.onNodeWithTag("programming_info_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("programming_info_card").assertDoesNotExist()

        composeRule.onNodeWithTag("admin_tab_groups").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_tab_relations").performClick()
        composeRule.waitForIdle()

        // Verify compact RelationEditorDialog keeps all 5 relation type chips on 1 single line
        composeRule.onNodeWithTag("admin_add_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("relation_editor_dialog").assertIsDisplayed()
        val relChipTags = listOf(
            "relation_type_informativa",
            "relation_type_mismo_horario",
            "relation_type_horario_inverso",
            "relation_type_dependiente",
            "relation_type_personalizada"
        )
        val firstRelBounds = composeRule.onNodeWithTag(relChipTags.first()).fetchSemanticsNode().boundsInRoot
        relChipTags.drop(1).forEach { tag ->
            val b = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Relation chip $tag wrapped to a different vertical row (${b.top}..${b.bottom} vs ${firstRelBounds.top}..${firstRelBounds.bottom})",
                kotlin.math.abs(b.top - firstRelBounds.top) <= 3f &&
                    kotlin.math.abs(b.bottom - firstRelBounds.bottom) <= 3f
            )
        }
        composeRule.onNodeWithText("Cancelar").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `settings hub and detail subscreens stay readable within bounds across widths, large fontScale and TalkBack semantics`() {
        val viewModel = registerVm(
            { SettingsViewModel(context, repository, prefsRepo, offlineFetcher) },
            SettingsViewModel::class.java
        )
        var activeWidth by mutableStateOf(320.dp)
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var activeFontScale by mutableFloatStateOf(1.5f)
        var capturedDensity = 1f
        var backDispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            val baseDensity = LocalDensity.current
            capturedDensity = baseDensity.density
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = activeFontScale)
            ) {
                LuzIslaTheme(themeMode = activeTheme, dynamicColor = false) {
                    Box(modifier = Modifier.width(activeWidth).height(840.dp)) {
                        SettingsScreen(viewModel = viewModel)
                    }
                }
            }
        }

        val cases = listOf(
            Triple(320.dp, ThemeMode.LIGHT, 1.5f),
            Triple(360.dp, ThemeMode.DARK, 1.3f),
            Triple(393.dp, ThemeMode.SYSTEM, 1.2f),
            Triple(430.dp, ThemeMode.LIGHT, 1.35f),
            Triple(600.dp, ThemeMode.DARK, 1.35f),
            Triple(840.dp, ThemeMode.LIGHT, 1.25f)
        )

        val coreHubTags = listOf(
            "settings_hub_appearance",
            "settings_hub_timezone_format",
            "settings_hub_data_sync",
            "settings_hub_import_export",
            "settings_hub_notifications",
            "settings_hub_updates",
            "settings_hub_about"
        )

        cases.forEach { (widthDp, themeMode, scale) ->
            composeRule.runOnIdle {
                activeWidth = widthDp
                activeTheme = themeMode
                activeFontScale = scale
            }
            composeRule.waitForIdle()

            val listNode = composeRule.onNodeWithTag("settings_hub_list")
            listNode.assertIsDisplayed()
            val listBounds = listNode.fetchSemanticsNode().boundsInRoot

            coreHubTags.forEach { tag ->
                composeRule.onNodeWithTag("settings_hub_list")
                    .performScrollToNode(hasTestTag(tag))
                val rowNode = composeRule.onNodeWithTag(tag)
                rowNode.assertIsDisplayed()
                val bounds = rowNode.fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "Row $tag overflowed at $widthDp with scale=$scale (${bounds.left}..${bounds.right} vs ${listBounds.left}..${listBounds.right})",
                    bounds.left >= listBounds.left - 1f && bounds.right <= listBounds.right + 1f
                )
                assertTrue(
                    "Row $tag height (${bounds.height}) must be >= 48dp at $widthDp",
                    bounds.height >= (48f * capturedDensity) - 1f
                )
            }
            composeRule.onNodeWithTag("settings_hub_list").performScrollToIndex(0)
        }

        // Navigate into Apariencia e interfaz detail screen and validate 48dp back button + TalkBack + switch persistence
        composeRule.onNodeWithTag("settings_hub_appearance").performClick()
        composeRule.waitForIdle()

        val backBtn = composeRule.onNodeWithTag("settings_back_button")
        backBtn.assertIsDisplayed()
        backBtn.assert(
            SemanticsMatcher("has TalkBack back description") { node ->
                node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
                    .contains("Volver a Ajustes")
            }
        )
        val backBounds = backBtn.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "settings_back_button (${backBounds.width}x${backBounds.height}) must be >= 48dp",
            backBounds.width >= (48f * capturedDensity) - 1f &&
                backBounds.height >= (48f * capturedDensity) - 1f
        )

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_timeline_hour_step_slider"))
        composeRule.onNodeWithTag("settings_timeline_hour_step_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_timeline_hour_step_2")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitUntil(3_000) {
            viewModel.uiState.value.prefs.timelineHourStepHours == 2
        }
        composeRule.waitForIdle()
        assertEquals(2, viewModel.uiState.value.prefs.timelineHourStepHours)

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_programming_info_default_switch"))
        composeRule.onNodeWithTag("settings_programming_info_default_switch")
            .performClick()
        composeRule.waitUntil(3_000) {
            viewModel.uiState.value.prefs.showProgrammingCategoryInfoByDefault
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_programming_info_default_switch").assertIsOn()
        assertTrue(viewModel.uiState.value.prefs.showProgrammingCategoryInfoByDefault)

        // Return via system back press
        composeRule.runOnIdle {
            backDispatcher?.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_appearance").assertIsDisplayed()
    }
}
