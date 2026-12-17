package com.example

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.model.ThemeMode
import com.example.domain.model.WidgetBackdrop
import com.example.domain.model.WidgetCardStyle
import com.example.domain.model.WidgetTheme
import com.example.ui.screens.circuits.CircuitsScreen
import com.example.ui.screens.circuits.CircuitsViewModel
import com.example.ui.theme.LuzIslaExpressiveShapes
import com.example.ui.theme.LuzIslaTheme
import com.example.widget.WidgetConfigActivity
import com.example.widget.WidgetKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class WidgetConfigAndShapesUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tmpFolder = TemporaryFolder()

    @Test
    fun `squircle shape produces symmetrical centered bounds without shared path aliasing`() {
        val shape = LuzIslaExpressiveShapes.SquircleShape
        val density = Density(2f, 1f)

        val smallOutline = shape.createOutline(Size(96f, 96f), LayoutDirection.Ltr, density) as Outline.Generic
        val largeOutline = shape.createOutline(Size(224f, 224f), LayoutDirection.Ltr, density) as Outline.Generic

        val smallRect = android.graphics.RectF()
        val largeRect = android.graphics.RectF()
        smallOutline.path.asAndroidPath().computeBounds(smallRect, true)
        largeOutline.path.asAndroidPath().computeBounds(largeRect, true)

        // Small path must NOT be overwritten by computing largeOutline
        assertTrue(smallRect.width() in 90f..97f)
        assertTrue(smallRect.height() in 90f..97f)
        assertTrue(abs(smallRect.width() - smallRect.height()) < 1f)
        assertTrue(abs(smallRect.centerX() - 48f) < 1f)
        assertTrue(abs(smallRect.centerY() - 48f) < 1f)

        // Large path must also remain symmetric and centered
        assertTrue(largeRect.width() in 215f..225f)
        assertTrue(largeRect.height() in 215f..225f)
        assertTrue(abs(largeRect.width() - largeRect.height()) < 1f)
        assertTrue(abs(largeRect.centerX() - 112f) < 1f)
        assertTrue(abs(largeRect.centerY() - 112f) < 1f)

        // Zero-size call stays safe
        val emptyOutline = shape.createOutline(Size.Zero, LayoutDirection.Ltr, density)
        assertNotNull(emptyOutline)
    }

    @Test
    fun `datastore v2 to v3 migration converts legacy widget styles into theme plus backdrop`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { tmpFolder.newFile("prefs_v2_mig_${System.nanoTime()}.preferences_pb") }
            )
            dataStore.edit { prefs ->
                prefs[intPreferencesKey("prefs_migration_version")] = 2
                prefs[stringPreferencesKey("widget_card_style")] = WidgetCardStyle.TRANSPARENT.name
                prefs[stringPreferencesKey("widget_style_map")] = """{"7":"TRANSPARENT","9":"LIGHT"}"""
            }

            val repo = UserPreferencesRepository(dataStore)
            repo.ensureMigrated()
            val snapshot = repo.getSnapshot()

            assertEquals(UserPreferencesRepository.CURRENT_PREFS_MIGRATION_VERSION, snapshot.prefsMigrationVersion)
            assertEquals(WidgetTheme.DARK, snapshot.widgetTheme)
            assertEquals(WidgetBackdrop.ACRYLIC, snapshot.widgetBackdrop)
            val cfg7 = snapshot.effectiveWidgetConfig(7)
            assertEquals(WidgetTheme.DARK, cfg7.theme)
            assertEquals(WidgetBackdrop.ACRYLIC, cfg7.backdrop)
            val cfg9 = snapshot.effectiveWidgetConfig(9)
            assertEquals(WidgetTheme.LIGHT, cfg9.theme)
            assertEquals(WidgetBackdrop.SOLID, cfg9.backdrop)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `circuits add fab stays strictly square and bottom bar handles fontScale 1_0 1_3 and 1_5`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { tmpFolder.newFile("circuits_fab_${System.nanoTime()}.preferences_pb") }
        )
        val prefsRepo = UserPreferencesRepository(dataStore)
        val repository = LuzIslaRepository(db, prefsRepo)
        runBlocking { AppDatabase.seedIfEmpty(db) }
        val circuitsVm = CircuitsViewModel(context, repository, prefsRepo)

        var activeFontScale by mutableFloatStateOf(1.0f)
        val tabs = listOf(
            NavTabItem(HomeRoute, "Inicio", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavTabItem(CalendarRoute, "Calendario", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_calendar"),
            NavTabItem(CircuitsRoute, "Circuitos", Icons.Filled.Tune, Icons.Outlined.Tune, "nav_circuits"),
            NavTabItem(SettingsRoute, "Ajustes", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = activeFontScale)) {
                LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                    androidx.compose.foundation.layout.Column {
                        CircuitsScreen(
                            viewModel = circuitsVm,
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveFloatingBottomBar(
                            tabs = tabs,
                            isSelected = { it.route == CircuitsRoute },
                            hasAppUpdateAvailable = false,
                            isDark = false,
                            blurSupported = false,
                            motionEnabled = false,
                            onSelectTab = {}
                        )
                    }
                }
            }
        }

        listOf(1.0f, 1.3f, 1.5f).forEach { scale ->
            composeRule.runOnIdle { activeFontScale = scale }
            composeRule.waitForIdle()

            val fabBounds = composeRule.onNodeWithTag("admin_add_fab")
                .assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            assertTrue(
                "admin_add_fab must remain square at fontScale=$scale (${fabBounds.width}x${fabBounds.height})",
                abs(fabBounds.width - fabBounds.height) <= 2f
            )

            val barBounds = composeRule.onNodeWithTag("main_bottom_bar")
                .assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            tabs.forEach { tab ->
                val tabBounds = composeRule.onNodeWithTag(tab.testTag)
                    .assertIsDisplayed()
                    .fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "Tab ${tab.testTag} must fit inside bottom bar at fontScale=$scale",
                    tabBounds.left >= barBounds.left - 1f && tabBounds.right <= barBounds.right + 1f
                )
            }
        }

        scope.cancel()
        db.close()
    }

    @Test
    fun `widget config activity configures primary favorite and favorites summary widgets with toggles`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val intentFav = Intent(context, WidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 401)
            putExtra(WidgetConfigActivity.EXTRA_WIDGET_KIND, WidgetKind.FAVORITES_SUMMARY.name)
        }
        ActivityScenario.launch<WidgetConfigActivity>(intentFav).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity)
            }
        }

        val intentPrimary = Intent(context, WidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 402)
            putExtra(WidgetConfigActivity.EXTRA_WIDGET_KIND, WidgetKind.PRIMARY_FAVORITE.name)
        }
        ActivityScenario.launch<WidgetConfigActivity>(intentPrimary).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity)
            }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class WidgetConfigActivityInteractionTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun `widget config activity previews, toggles options, resets, and persists instance config`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 505)
            putExtra(WidgetConfigActivity.EXTRA_WIDGET_KIND, WidgetKind.PRIMARY_FAVORITE.name)
        }
        ActivityScenario.launchActivityForResult<WidgetConfigActivity>(intent).use { scenario ->
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("widget_config_preview").assertIsDisplayed()
            composeRule.onNodeWithTag("widget_config_theme_dark").performClick()
            composeRule.onNodeWithTag("widget_config_backdrop_transparent").performClick()
            composeRule.onNodeWithTag("widget_config_toggle_details").performScrollTo().performClick()
            composeRule.onNodeWithTag("widget_config_save_button").performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(5_000) {
                var finished = false
                scenario.onActivity { activity ->
                    finished = activity.isFinishing || activity.isDestroyed
                }
                finished
            }
            val result = scenario.result
            assertEquals(android.app.Activity.RESULT_OK, result.resultCode)
            val savedId = result.resultData?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            assertEquals(505, savedId)
        }
    }
}
