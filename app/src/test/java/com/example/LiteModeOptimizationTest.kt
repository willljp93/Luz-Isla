package com.example

import android.content.Context
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.ThemeMode
import com.example.ui.components.DayNightAmbientScreenBrush
import com.example.ui.components.ExpressiveDialogTokens
import com.example.ui.components.ExpressiveMenuTokens
import com.example.ui.components.rememberHeroDayNightBrush
import com.example.ui.screens.circuits.CircuitsPrimaryTab
import com.example.ui.screens.circuits.CircuitsScreen
import com.example.ui.screens.circuits.CircuitsViewModel
import com.example.ui.theme.LuzIslaTheme
import com.example.ui.theme.expressiveSurfaceOverlayColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class LiteModeOptimizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var storeScope: CoroutineScope
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var repository: LuzIslaRepository
    private val viewModelStore = ViewModelStore()

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storeScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        val dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { tmpFolder.newFile("lite_mode_prefs.preferences_pb") }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        repository = LuzIslaRepository(db, prefsRepo)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        db.close()
        storeScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun luzIslaThemeDisablesOverscrollOnlyInLiteMode() {
        var liteMode by mutableStateOf(false)
        var observedFactory: OverscrollFactory? = null

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, liteMode = liteMode) {
                observedFactory = LocalOverscrollFactory.current
                Text("Overscroll check")
            }
        }

        composeRule.waitForIdle()
        assertNotNull("Normal mode must keep default overscroll factory", observedFactory)

        liteMode = true
        composeRule.waitForIdle()
        assertNull("Lite Mode must disable overscroll factory via null", observedFactory)
    }

    @Test
    fun expressiveSurfaceOverlayColorIsSolidInLiteAndTranslucentOtherwise() {
        val base = Color(0xFF10201B)
        listOf(true, false).forEach { isDark ->
            listOf(true, false).forEach { blurSupported ->
                val liteColor = expressiveSurfaceOverlayColor(
                    base = base,
                    isDark = isDark,
                    blurSupported = blurSupported,
                    liteMode = true
                )
                assertEquals(
                    "Expected opaque overlay in Lite (isDark=$isDark, blur=$blurSupported)",
                    1f,
                    liteColor.alpha,
                    0.0001f
                )

                val normalColor = expressiveSurfaceOverlayColor(
                    base = base,
                    isDark = isDark,
                    blurSupported = blurSupported,
                    liteMode = false
                )
                assertTrue(
                    "Expected translucent overlay in normal mode (isDark=$isDark, blur=$blurSupported)",
                    normalColor.alpha < 1f
                )
            }
        }
    }

    @Test
    fun menuAndDialogTokensZeroElevationAndSolidBorderInLiteMode() {
        var liteMode by mutableStateOf(false)
        var menuTonal = Dp.Unspecified
        var menuShadow = Dp.Unspecified
        var menuBorderAlpha = -1f
        var dialogTonal = Dp.Unspecified
        var dialogShadow = Dp.Unspecified

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, liteMode = liteMode) {
                menuTonal = ExpressiveMenuTokens.tonalElevation()
                menuShadow = ExpressiveMenuTokens.shadowElevation()
                val b = ExpressiveMenuTokens.border()
                menuBorderAlpha = (b.brush as SolidColor).value.alpha
                dialogTonal = ExpressiveDialogTokens.tonalElevation()
                dialogShadow = ExpressiveDialogTokens.shadowElevation()
                Text("Tokens")
            }
        }

        composeRule.waitForIdle()
        assertEquals(ExpressiveMenuTokens.TonalElevation, menuTonal)
        assertEquals(ExpressiveMenuTokens.ShadowElevation, menuShadow)
        assertTrue(menuBorderAlpha < 1f)
        assertEquals(ExpressiveDialogTokens.TonalElevation, dialogTonal)
        assertEquals(ExpressiveDialogTokens.ShadowElevation, dialogShadow)

        liteMode = true
        composeRule.waitForIdle()
        assertEquals(0.dp, menuTonal)
        assertEquals(0.dp, menuShadow)
        assertEquals(1f, menuBorderAlpha, 0.0001f)
        assertEquals(0.dp, dialogTonal)
        assertEquals(0.dp, dialogShadow)
    }

    @Test
    fun dayNightBrushesUseSolidColorInLiteAndGradientsInNormalMode() {
        var liteMode by mutableStateOf(false)
        var ambientBrush: Brush? = null
        var heroBrush: Brush? = null
        val nowMillis = 1_766_232_000_000L

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, liteMode = liteMode) {
                ambientBrush = DayNightAmbientScreenBrush(
                    nowMillis = nowMillis,
                    zoneId = ScheduleEngine.HAVANA_ZONE,
                    sunriseMinutes = 6 * 60 + 30,
                    sunsetMinutes = 18 * 60 + 30,
                    themeMode = ThemeMode.LIGHT
                )
                heroBrush = rememberHeroDayNightBrush(
                    nowMillis = nowMillis,
                    zoneId = ScheduleEngine.HAVANA_ZONE,
                    sunriseMinutes = 6 * 60 + 30,
                    sunsetMinutes = 18 * 60 + 30,
                    themeMode = ThemeMode.LIGHT
                )
                Text("Backdrop")
            }
        }

        composeRule.waitForIdle()
        assertFalse("Normal ambient brush should remain a gradient", ambientBrush is SolidColor)
        assertFalse("Normal hero brush should remain a gradient", heroBrush is SolidColor)

        liteMode = true
        composeRule.waitForIdle()
        assertTrue("Lite ambient brush must be SolidColor", ambientBrush is SolidColor)
        assertTrue("Lite hero brush must be SolidColor", heroBrush is SolidColor)
    }

    @Test
    fun circuitsPagerLocksHorizontalSwipeInLiteModeAndAllowsTabClick() {
        val viewModel = CircuitsViewModel(context, repository, prefsRepo)
        viewModelStore.put("circuits_lite", viewModel)

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, liteMode = true) {
                CircuitsScreen(viewModel = viewModel)
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_primary_tab_circuit_editor").assertIsSelected()
        composeRule.onNodeWithTag("admin_add_fab").assertIsDisplayed()

        // Swipe left must NOT change tab in Lite Mode (userScrollEnabled = false)
        composeRule.onNodeWithTag("circuits_primary_pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(CircuitsPrimaryTab.CIRCUIT_EDITOR, viewModel.uiState.value.primaryTab)
        composeRule.onNodeWithTag("circuits_primary_tab_circuit_editor").assertIsSelected()

        // Tapping the tab switches instantaneously
        composeRule.onNodeWithTag("circuits_primary_tab_programming").performClick()
        composeRule.waitForIdle()
        assertEquals(CircuitsPrimaryTab.PROGRAMMING, viewModel.uiState.value.primaryTab)
        composeRule.onNodeWithTag("circuits_primary_tab_programming").assertIsSelected()
    }

    @Test
    fun circuitsPagerAllowsHorizontalSwipeInNormalMode() {
        val viewModel = CircuitsViewModel(context, repository, prefsRepo)
        viewModelStore.put("circuits_normal", viewModel)

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, liteMode = false) {
                CircuitsScreen(viewModel = viewModel)
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_primary_tab_circuit_editor").assertIsSelected()

        composeRule.onNodeWithTag("circuits_primary_pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(CircuitsPrimaryTab.PROGRAMMING, viewModel.uiState.value.primaryTab)
    }
}
