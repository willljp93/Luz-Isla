package com.example

import android.content.Context
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.model.ThemeMode
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.theme.LuzIslaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class SettingsTabsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var storeScope: CoroutineScope
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var viewModel: SettingsViewModel
    private val viewModelStores = mutableListOf<androidx.lifecycle.ViewModelStore>()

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
            produceFile = { tmpFolder.newFile("settings_ui_${System.nanoTime()}.preferences_pb") }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        val repository = LuzIslaRepository(db, prefsRepo)
        val offlineFetcher = object : com.example.sync.ReleaseHttpFetcher {
            override fun get(url: String): com.example.sync.ReleaseHttpResponse {
                throw java.io.IOException("Offline in UI test")
            }
        }
        val store = androidx.lifecycle.ViewModelStore()
        viewModelStores += store
        viewModel = androidx.lifecycle.ViewModelProvider(
            store,
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(context, repository, prefsRepo, offlineFetcher) as T
                }
            }
        )[SettingsViewModel::class.java]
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
    fun `settings hub groups all destinations cleanly at 320dp dark and two columns at 840dp light`() {
        var activeWidth by mutableStateOf(320.dp)
        var activeTheme by mutableStateOf(ThemeMode.DARK)
        var capturedDensity = 1f

        composeRule.setContent {
            capturedDensity = LocalDensity.current.density
            LuzIslaTheme(themeMode = activeTheme, dynamicColor = false) {
                Box(modifier = Modifier.width(activeWidth).height(840.dp)) {
                    SettingsScreen(viewModel = viewModel)
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ajustes").assertIsDisplayed()

        val hubTags = listOf(
            "settings_hub_appearance",
            "settings_hub_timezone_format",
            "settings_hub_data_sync",
            "settings_hub_import_export",
            "settings_hub_notifications",
            "settings_hub_updates",
            "settings_hub_about"
        )

        val hubBounds = composeRule.onNodeWithTag("settings_hub_list").fetchSemanticsNode().boundsInRoot

        hubTags.forEach { tag ->
            composeRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag(tag))
            val node = composeRule.onNodeWithTag(tag)
            node.assertIsDisplayed()
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertTrue(
                "$tag overflowed horizontally (${bounds.left}..${bounds.right} vs ${hubBounds.left}..${hubBounds.right})",
                bounds.left >= hubBounds.left - 1f && bounds.right <= hubBounds.right + 1f
            )
            assertTrue(
                "$tag height (${bounds.height}) must be >= 48dp",
                bounds.height >= (48f * capturedDensity) - 1f
            )
        }

        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_about"))
        val aboutRowTexts = composeRule.onNodeWithTag("settings_hub_about")
            .fetchSemanticsNode()
            .config
            .getOrElse(SemanticsProperties.Text) { emptyList() }
            .map { it.text }
        val activeConfigVer = viewModel.uiState.value.prefs.activeConfigVersionName
        assertFalse(
            "settings_hub_about must not display version badge tag v$activeConfigVer",
            aboutRowTexts.any { it == "v$activeConfigVer" || it.contains("Compilación #") }
        )

        composeRule.runOnIdle {
            activeWidth = 840.dp
            activeTheme = ThemeMode.LIGHT
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list").performScrollToIndex(0)
        composeRule.waitForIdle()

        val appearanceBounds = composeRule.onNodeWithTag("settings_hub_appearance").fetchSemanticsNode().boundsInRoot
        val timezoneBounds = composeRule.onNodeWithTag("settings_hub_timezone_format").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Wide 840dp Hub should arrange Personalización and Hora y estado side by side",
            timezoneBounds.left >= appearanceBounds.right - 2f
        )
    }

    @Test
    fun `settings detail navigation supports back button, BackHandler, persistence, and preserves inputs`() {
        var backDispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                Box(modifier = Modifier.width(360.dp).height(840.dp)) {
                    SettingsScreen(viewModel = viewModel)
                }
            }
        }

        composeRule.waitForIdle()

        // 1. Navigate to Apariencia e interfaz
        composeRule.onNodeWithTag("settings_hub_appearance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Apariencia e interfaz").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back_button").assertIsDisplayed()

        // Change theme and toggle programming info default
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_theme_light"))
        composeRule.onNodeWithTag("settings_theme_light").performClick()
        composeRule.waitUntil(3_000) {
            viewModel.uiState.value.prefs.themeMode == ThemeMode.LIGHT
        }
        composeRule.onNodeWithTag("settings_theme_light").assertIsSelected()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_programming_info_default_switch"))
        composeRule.onNodeWithTag("settings_programming_info_default_switch").performClick()
        composeRule.waitUntil(3_000) {
            viewModel.uiState.value.prefs.showProgrammingCategoryInfoByDefault
        }
        composeRule.onNodeWithTag("settings_programming_info_default_switch").assertIsOn()

        val widgetThemeTags = listOf(
            "settings_widget_theme_system",
            "settings_widget_theme_light",
            "settings_widget_theme_dark"
        )
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag(widgetThemeTags.first()))
        val firstThemeBounds = composeRule.onNodeWithTag(widgetThemeTags.first()).fetchSemanticsNode().boundsInRoot
        widgetThemeTags.drop(1).forEach { tag ->
            val b = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Widget theme chip $tag must share vertical alignment with first chip",
                kotlin.math.abs(b.top - firstThemeBounds.top) <= 3f
            )
        }

        val widgetBackdropTags = listOf(
            "settings_widget_backdrop_solid",
            "settings_widget_backdrop_acrylic",
            "settings_widget_backdrop_transparent"
        )
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag(widgetBackdropTags.first()))
        val firstBackdropBounds = composeRule.onNodeWithTag(widgetBackdropTags.first()).fetchSemanticsNode().boundsInRoot
        widgetBackdropTags.drop(1).forEach { tag ->
            val b = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Widget backdrop chip $tag must share vertical alignment with first chip",
                kotlin.math.abs(b.top - firstBackdropBounds.top) <= 3f
            )
        }

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_replay_onboarding_button"))
        composeRule.onNodeWithTag("settings_replay_onboarding_button").assertIsDisplayed()
        // Solar controls moved out of Apariencia into Sincronización
        composeRule.onNodeWithTag("settings_solar_auto_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_solar_sync_now_button").assertDoesNotExist()

        // Back via top circular back button
        composeRule.onNodeWithTag("settings_detail_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        val appearanceNode = composeRule.onNodeWithTag("settings_hub_appearance")
        appearanceNode.assertIsDisplayed()

        // 2. Navigate to Zona horaria y formato
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_timezone_format"))
        composeRule.onNodeWithTag("settings_hub_timezone_format").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Zona horaria y formato").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_format_24h_chip"))
        composeRule.onNodeWithTag("settings_format_24h_chip").performClick()
        composeRule.waitUntil(3_000) { viewModel.uiState.value.prefs.use24HourFormat }
        composeRule.onNodeWithTag("settings_detail_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()

        // 3. Navigate to Sincronización: verify no global check, solar section moved here, and URL input preserved
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_data_sync"))
        composeRule.onNodeWithTag("settings_hub_data_sync").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sincronización por URL (HTTPS)").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_check_all_now_button").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_check_all_on_open_switch").assertDoesNotExist()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_solar_auto_switch"))
        composeRule.onNodeWithTag("settings_solar_auto_switch").assertIsDisplayed().assertIsOn()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_solar_sync_now_button"))
        composeRule.onNodeWithTag("settings_solar_sync_now_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_day_night_config_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_solar_attribution_link"))
        composeRule.onNodeWithTag("settings_solar_attribution_link").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list").performScrollToIndex(0)

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("sync_default_url_card"))
        composeRule.onNodeWithText("Dirección predeterminada").assertIsDisplayed()
        composeRule.onNodeWithText(
            com.example.sync.HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL,
            substring = true
        ).assertDoesNotExist()
        composeRule.onNodeWithTag("sync_customize_url_button").performClick()
        composeRule.waitForIdle()

        val customUrl = "https://example.com/custom-horarios.json"
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("sync_url_input"))
        composeRule.onNodeWithTag("sync_url_input").performTextReplacement(customUrl)
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            backDispatcher?.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_data_sync").assertIsDisplayed()

        // Re-enter Sincronización and verify input survived navigation
        composeRule.onNodeWithTag("settings_hub_data_sync").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("sync_url_input"))
        composeRule.onNodeWithText(customUrl).assertExists()
        composeRule.onNodeWithTag("settings_detail_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()

        // 4. Navigate to Notificaciones and verify key sections
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_notifications"))
        composeRule.onNodeWithTag("settings_hub_notifications").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Notificaciones locales").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_notify_app_updates_switch"))
        composeRule.onNodeWithTag("settings_notify_app_updates_switch")
            .assertIsDisplayed()
            .assertIsOn()
            .performClick()
        composeRule.waitUntil(3_000) { !viewModel.uiState.value.prefs.notifyAppUpdates }
        composeRule.onNodeWithTag("settings_notify_app_updates_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_notify_app_updates_switch").performClick()
        composeRule.waitUntil(3_000) { viewModel.uiState.value.prefs.notifyAppUpdates }
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_notification_scope_card"))
        composeRule.onNodeWithTag("settings_notification_scope_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_notification_battery_note"))
        composeRule.onNodeWithTag("settings_notification_battery_note").assertIsDisplayed()

        // 5. Return and verify Acerca de Luz Isla has strictly read-only Estado de las fuentes (no global buttons/switches)
        composeRule.onNodeWithTag("settings_detail_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_about"))
        composeRule.onNodeWithTag("settings_hub_about").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Acerca de Luz Isla").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_about_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_about_sources_panel").assertIsDisplayed()
        composeRule.onNodeWithText("Estado de las fuentes").assertIsDisplayed()

        // No global check controls anywhere in Acerca de
        composeRule.onNodeWithTag("settings_check_all_now_button").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_check_all_on_open_switch").assertDoesNotExist()
        composeRule.onNodeWithText("Comprobación unificada").assertDoesNotExist()

        // Datos badge lives inline with Configuración JSON, not floating under app version
        composeRule.onNodeWithTag("settings_about_source_json").assertIsDisplayed()
        val appVersionBounds = composeRule.onNodeWithTag("settings_about_app_version")
            .fetchSemanticsNode().boundsInRoot
        val dataBadgeBounds = composeRule.onNodeWithTag("settings_about_data_version_badge", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Datos badge (top=${dataBadgeBounds.top}) must be in Estado de las fuentes below app version (bottom=${appVersionBounds.bottom})",
            dataBadgeBounds.top >= appVersionBounds.bottom - 1f
        )

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_source_solar"))
        composeRule.onNodeWithTag("settings_about_source_solar").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_source_updates"))
        composeRule.onNodeWithTag("settings_about_source_updates").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasText("Aviso informativo"))
        composeRule.onNodeWithText("Aviso informativo").assertIsDisplayed()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_changelog_refresh"))
        composeRule.onNodeWithTag("settings_about_changelog_refresh").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_changelog_card"))
        composeRule.onNodeWithTag("settings_about_changelog_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_about_changelog_source_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_about_changelog_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_about_changelog_toggle").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_credits_card"))
        composeRule.onNodeWithTag("settings_about_credits_card").assertIsDisplayed()
        composeRule.onNodeWithText("Creado por William JP").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_about_github_link").assertIsDisplayed()
    }

    @Test
    fun `actualizaciones permite activar y desactivar descarga directa sin abrir la web y muestra dialogo`() {
        runBlocking<Unit> {
            prefsRepo.saveUpdateCheckSuccess(
                checkEpochMillis = System.currentTimeMillis(),
                latestTag = "v99.0.0",
                latestTitle = "Luz Isla v99.0.0",
                latestNotes = "• Mejoras de red y estabilidad",
                downloadUrl = "https://github.com/willljp93/Luz-Isla/releases/download/v99.0.0/LuzIsla-v99.0.0.apk",
                releasePageUrl = "https://github.com/willljp93/Luz-Isla/releases/tag/v99.0.0",
                apkName = "LuzIsla-v99.0.0.apk",
                versionCode = 99999999,
                publishedAt = "2026-11-29T00:00:00Z",
                statusMessage = "Nueva versión disponible: v99.0.0"
            )
        }

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                Box(modifier = Modifier.width(393.dp).height(840.dp)) {
                    SettingsScreen(viewModel = viewModel)
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_updates"))
        composeRule.onNodeWithText("v99.0.0", substring = true).assertDoesNotExist()
        val updatesDotBounds = composeRule.onNodeWithTag("settings_hub_updates_dot", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val updatesTitleBounds = composeRule.onNodeWithText("Actualizaciones y descargas", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val dotCenterY = (updatesDotBounds.top + updatesDotBounds.bottom) / 2f
        assertTrue(
            "Indicator dot centerY ($dotCenterY) must sit on the same line as title (${updatesTitleBounds.top}..${updatesTitleBounds.bottom})",
            dotCenterY >= updatesTitleBounds.top - 2f && dotCenterY <= updatesTitleBounds.bottom + 2f
        )
        assertTrue(
            "Indicator dot (left=${updatesDotBounds.left}) must appear beside title text (right=${updatesTitleBounds.right})",
            updatesDotBounds.left >= updatesTitleBounds.right - 2f
        )
        assertTrue(
            "Indicator dot must remain compact (${updatesDotBounds.width}px)",
            updatesDotBounds.width <= 36f
        )
        composeRule.onNodeWithTag("settings_hub_updates").performClick()
        composeRule.waitForIdle()

        // Deduplication check: installed version and found version must appear only ONCE, and ABI tag must be displayed
        val installedVer = com.example.domain.version.AppVersionConfig.APP_VERSION_NAME
        assertEquals(
            "Installed version v$installedVer must be displayed only once",
            1,
            composeRule.onAllNodesWithText("v$installedVer", substring = true).fetchSemanticsNodes().size
        )
        assertEquals(
            "Found version v99.0.0 must be displayed only once",
            1,
            composeRule.onAllNodesWithText("v99.0.0", substring = true).fetchSemanticsNodes().size
        )
        composeRule.onNodeWithTag("settings_device_abi_tag").assertIsDisplayed()

        // Default ON -> Descargar APK
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_download_update_button"))
        composeRule.onNodeWithTag("settings_download_update_button").assertTextContains("Descargar APK")
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_direct_update_download_switch"))
        composeRule.onNodeWithTag("settings_direct_update_download_switch").assertIsOn()

        // Toggle OFF -> switches to Abrir en GitHub
        composeRule.onNodeWithTag("settings_direct_update_download_switch").performClick()
        composeRule.waitUntil(3_000) { !viewModel.uiState.value.prefs.directUpdateDownloadEnabled }
        assertFalse(viewModel.uiState.value.prefs.directUpdateDownloadEnabled)
        composeRule.onNodeWithTag("settings_direct_update_download_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_download_update_button").assertTextContains("Abrir en GitHub")

        // Toggle back ON -> returns to Descargar APK
        composeRule.onNodeWithTag("settings_direct_update_download_switch").performClick()
        composeRule.waitUntil(3_000) { viewModel.uiState.value.prefs.directUpdateDownloadEnabled }
        composeRule.onNodeWithTag("settings_download_update_button").assertTextContains("Descargar APK")

        // Change automatic check interval via dropdown (12h -> 48h -> Solo manual 0h)
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_updates_interval_dropdown"))
        composeRule.onNodeWithTag("settings_updates_interval_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_updates_interval_48h").performClick()
        composeRule.waitUntil(3_000) { viewModel.uiState.value.prefs.updateCheckIntervalHours == 48 }
        composeRule.onNodeWithTag("settings_updates_interval_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_updates_interval_0h").performClick()
        composeRule.waitUntil(3_000) { viewModel.uiState.value.prefs.updateCheckIntervalHours == 0 }
    }

    @Test
    fun `actualizaciones oculta bloque de version y ABI cuando no hay actualizacion y muestra Sin comprobar o Sin conexion`() {
        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(modifier = Modifier.width(320.dp).height(840.dp)) {
                    SettingsScreen(viewModel = viewModel)
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_updates"))
        composeRule.onNodeWithTag("settings_hub_updates_dot", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("settings_hub_updates").performClick()
        composeRule.waitForIdle()

        // Unchecked state should say "Sin comprobar", NOT "Al día"
        composeRule.onNodeWithTag("settings_updates_status_badge").assertTextContains("Sin comprobar")
        composeRule.onNodeWithTag("settings_updates_available_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_device_abi_tag").assertDoesNotExist()

        // Offline error state should say "Sin conexión", NOT "Al día"
        runBlocking<Unit> {
            prefsRepo.recordUpdateCheckStatus(
                checkEpochMillis = 0L,
                statusMessage = "No se pudo comprobar actualizaciones (sin conexión)"
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_updates_status_badge").assertTextContains("Sin conexión")
        composeRule.onNodeWithTag("settings_updates_available_panel").assertDoesNotExist()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("update_channel_apklis"))
        composeRule.onNodeWithTag("update_channel_apklis").assertIsDisplayed()
        composeRule.onNodeWithTag("update_channel_apklis").assertTextContains("Apklis")
        composeRule.onNodeWithTag("update_channel_apklis").assertTextContains("Abrir")
    }

    @Test
    fun `update found dialog toggles direct download and switches primary action label`() {
        var directEnabled by mutableStateOf(true)
        var dismissed by mutableStateOf(false)
        val fakeUpdate = com.example.sync.UpdateCheckResult.UpdateAvailable(
            latestTag = "v99.0.0",
            versionLabel = "v99.0.0",
            remoteVersionCode = 99999999,
            releaseTitle = "Luz Isla v99.0.0",
            releaseNotes = "Correcciones y mejoras",
            publishedAt = "2026-11-29T00:00:00Z",
            releasePageUrl = "https://github.com/willljp93/Luz-Isla/releases/tag/v99.0.0",
            preferredApkUrl = "https://github.com/willljp93/Luz-Isla/releases/download/v99.0.0/LuzIsla-v99.0.0.apk",
            preferredApkName = "LuzIsla-v99.0.0.apk",
            apkSizeBytes = 12L * 1024L * 1024L
        )

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                if (!dismissed) {
                    com.example.ui.screens.settings.UpdateFoundDialog(
                        update = fakeUpdate,
                        directDownloadEnabled = directEnabled,
                        onToggleDirectDownload = { directEnabled = it },
                        onDownloadDirect = { _, _ -> },
                        onOpenWeb = {},
                        onDismiss = { dismissed = true }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("update_found_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("update_dialog_version_tag").assertIsDisplayed()
        composeRule.onNodeWithTag("update_dialog_abi_tag").assertIsDisplayed()
        assertEquals(
            "Dialog should show found version v99.0.0 only once",
            1,
            composeRule.onAllNodesWithText("v99.0.0", substring = true).fetchSemanticsNodes().size
        )
        composeRule.onNodeWithTag("update_dialog_direct_download_switch").assertIsOn()
        composeRule.onNodeWithTag("update_dialog_confirm_button").assertTextContains("Descargar APK")

        composeRule.onNodeWithTag("update_dialog_direct_download_switch").performClick()
        composeRule.waitForIdle()
        assertFalse(directEnabled)
        composeRule.onNodeWithTag("update_dialog_direct_download_switch").assertIsOff()
        composeRule.onNodeWithTag("update_dialog_confirm_button").assertTextContains("Abrir en GitHub")

        composeRule.onNodeWithTag("update_dialog_dismiss_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("update_found_dialog").assertDoesNotExist()
    }

    @Test
    fun `acerca de muestra historial Lite en vivo sin insignias de categoria ni vinetas largas`() {
        val liteRemoteMd = """
            # Historial resumido — Luz Isla

            ## [2099.12.31.1] - 2099-12-31
            Buscador unificado, orden por código oficial e historial resumido Lite en Ajustes.

            ## [2026.11.27.16] - 2026-11-30
            Flujos separados de compilación y lanzamiento e historial dinámico con caché sin conexión.
        """.trimIndent()
        val fakeFetcher = object : com.example.sync.ReleaseHttpFetcher {
            override fun get(url: String): com.example.sync.ReleaseHttpResponse {
                assertEquals(
                    com.example.domain.version.AppChangelogCatalog.GITHUB_CHANGELOG_LITE_URL,
                    url
                )
                return com.example.sync.ReleaseHttpResponse(200, liteRemoteMd)
            }
        }
        val liveVm = SettingsViewModel(context, LuzIslaRepository(db, prefsRepo), prefsRepo, fakeFetcher)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.4f)) {
                LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                    Box(modifier = Modifier.width(320.dp).height(840.dp)) {
                        SettingsScreen(viewModel = liveVm)
                    }
                }
            }
        }

        composeRule.waitUntil(3_000) {
            liveVm.uiState.value.changelogSource == com.example.sync.ChangelogHistorySource.REMOTE_LIVE
        }
        composeRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag("settings_hub_about"))
        composeRule.onNodeWithTag("settings_hub_about").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_changelog_card"))
        val cardBounds = composeRule.onNodeWithTag("settings_about_changelog_card")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val listBounds = composeRule.onNodeWithTag("settings_detail_list")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Lite changelog card overflowed at 320dp (${cardBounds.right} vs ${listBounds.right})",
            cardBounds.right <= listBounds.right + 1f
        )

        composeRule.onNodeWithTag("settings_about_changelog_source_badge")
            .assertIsDisplayed()
            .assertTextContains("GitHub • En vivo")
        composeRule.onNodeWithTag("settings_about_changelog_sync_time")
            .assertIsDisplayed()
            .assertTextContains("Sync:", substring = true)

        composeRule.onNodeWithText("v2099.12.31.1").assertIsDisplayed()
        composeRule.onNodeWithText("31/12/2099").assertIsDisplayed()
        composeRule.onNodeWithText("Buscador unificado", substring = true).assertIsDisplayed()

        // Must NOT render 4 category badges or stray bullets
        composeRule.onNodeWithText("Nuevo").assertDoesNotExist()
        composeRule.onNodeWithText("Mejorado").assertDoesNotExist()
        composeRule.onNodeWithText("Arreglado").assertDoesNotExist()
        composeRule.onNodeWithText("Eliminado").assertDoesNotExist()
        composeRule.onNodeWithText("• --", substring = true).assertDoesNotExist()

        // Expand previous versions -> renders Lite summary cleanly without category badges
        composeRule.onNodeWithTag("settings_about_changelog_toggle")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_changelog_entry_1"))
        composeRule.onNodeWithText("v2026.11.27.16").assertIsDisplayed()
        composeRule.onNodeWithText("Flujos separados de compilación", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Mejorado").assertDoesNotExist()
    }

    @Test
    fun `acerca de distingue estado cacheado offline y fallback incluido sin reclamar En vivo`() {
        runBlocking<Unit> {
            prefsRepo.saveCachedLiteChangelog(
                markdown = """
                    ## [2026.12.02.9] - 2026-12-02
                    Resumen guardado en caché local sin conexión.
                """.trimIndent(),
                timestamp = 1_764_672_000_000L
            )
        }
        val failingFetcher = object : com.example.sync.ReleaseHttpFetcher {
            override fun get(url: String): com.example.sync.ReleaseHttpResponse {
                throw java.io.IOException("Offline")
            }
        }
        val cachedVm = SettingsViewModel(context, LuzIslaRepository(db, prefsRepo), prefsRepo, failingFetcher)

        var useBundledScreen by mutableStateOf(false)
        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(modifier = Modifier.width(360.dp).height(840.dp)) {
                    if (!useBundledScreen) {
                        SettingsScreen(viewModel = cachedVm)
                    } else {
                        val bundledVm = androidx.compose.runtime.remember {
                            val emptyDataStore = PreferenceDataStoreFactory.create(
                                scope = storeScope,
                                produceFile = { tmpFolder.newFile("settings_bundled_${System.nanoTime()}.preferences_pb") }
                            )
                            val emptyPrefs = UserPreferencesRepository(emptyDataStore)
                            SettingsViewModel(context, LuzIslaRepository(db, emptyPrefs), emptyPrefs, failingFetcher)
                        }
                        SettingsScreen(viewModel = bundledVm)
                    }
                }
            }
        }

        composeRule.waitUntil(3_000) {
            cachedVm.uiState.value.changelogSource == com.example.sync.ChangelogHistorySource.LOCAL_CACHE
        }
        composeRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag("settings_hub_about"))
        composeRule.onNodeWithTag("settings_hub_about").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_changelog_card"))

        composeRule.onNodeWithTag("settings_about_changelog_source_badge")
            .assertIsDisplayed()
            .assertTextContains("GitHub • Sincronizado")
        composeRule.onNodeWithText("GitHub • En vivo").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_about_changelog_sync_time").assertIsDisplayed()
        composeRule.onNodeWithText("Resumen guardado en caché local sin conexión.").assertIsDisplayed()

        // Switch to empty cache offline -> BUNDLED ("Incluido en la app", no Sync timestamp)
        composeRule.runOnIdle { useBundledScreen = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag("settings_hub_about"))
        composeRule.onNodeWithTag("settings_hub_about").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_changelog_card"))
        composeRule.onNodeWithTag("settings_about_changelog_source_badge")
            .assertIsDisplayed()
            .assertTextContains("Incluido en la app")
        composeRule.onNodeWithTag("settings_about_changelog_sync_time").assertDoesNotExist()
    }

    @Test
    fun `sincronizacion oculta url por defecto como Direccion predeterminada y permite restablecer en un toque`() {
        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(modifier = Modifier.width(320.dp).height(840.dp)) {
                    SettingsScreen(viewModel = viewModel)
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_data_sync"))
        composeRule.onNodeWithTag("settings_hub_data_sync").performClick()
        composeRule.waitForIdle()

        // Default mode shows "Dirección predeterminada" without exposing the raw GitHub URL
        composeRule.onNodeWithTag("sync_default_url_card").assertIsDisplayed()
        composeRule.onNodeWithText("Dirección predeterminada").assertIsDisplayed()
        composeRule.onNodeWithTag("sync_url_mode_badge").assertTextContains("Predeterminada")
        composeRule.onNodeWithTag("sync_url_input").assertDoesNotExist()
        composeRule.onNodeWithTag("sync_reset_default_url_button").assertDoesNotExist()
        composeRule.onNodeWithText(
            com.example.sync.HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL,
            substring = true
        ).assertDoesNotExist()

        // Customize & save a custom URL -> reveals URL personalizada badge + 1-tap restore button
        composeRule.onNodeWithTag("sync_customize_url_button").performClick()
        composeRule.waitForIdle()
        val customUrl = "https://mi-servidor.example.com/horarios.json"
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("sync_url_input"))
        composeRule.onNodeWithTag("sync_url_input")
            .performScrollTo()
            .performTextReplacement(customUrl)
        composeRule.onNodeWithTag("sync_save_url_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitUntil(3_000) { viewModel.uiState.value.prefs.syncUrl == customUrl }

        composeRule.onNodeWithTag("settings_detail_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sync_url_mode_badge").assertTextContains("URL personalizada")
        composeRule.onNodeWithTag("sync_reset_default_url_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText(customUrl).assertExists()

        // Tap 1-tap restore -> restores default URL internally and returns UI to Dirección predeterminada
        composeRule.onNodeWithTag("sync_reset_default_url_button").performClick()
        composeRule.waitUntil(3_000) {
            viewModel.uiState.value.prefs.syncUrl == com.example.sync.HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL
        }
        composeRule.onNodeWithTag("sync_default_url_card").assertIsDisplayed()
        composeRule.onNodeWithText("Dirección predeterminada").assertIsDisplayed()
        composeRule.onNodeWithTag("sync_url_input").assertDoesNotExist()
        composeRule.onNodeWithText(
            com.example.sync.HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL,
            substring = true
        ).assertDoesNotExist()
    }

    @Test
    fun `sincronizacion por url permite activar reemplazo de nombres y descripciones y muestra dialogo resumen M3 Expressive`() {
        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                Box(modifier = Modifier.width(320.dp).height(840.dp)) {
                    SettingsScreen(viewModel = viewModel)
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_data_sync"))
        composeRule.onNodeWithTag("settings_hub_data_sync").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("sync_replace_names_descriptions_switch"))
        composeRule.onNodeWithTag("sync_replace_names_descriptions_switch")
            .assertIsDisplayed()
            .assertIsOff()
            .performClick()

        composeRule.waitUntil(3_000) {
            viewModel.uiState.value.prefs.replaceCustomNamesAndDescriptionsOnSync
        }
        composeRule.onNodeWithTag("sync_replace_names_descriptions_switch").assertIsOn()
    }

    @Test
    fun `import review dialog soporta resumen URL y JSON con opciones de reemplazar todo o solo configuracion`() {
        val sampleSnapshot = com.example.domain.model.ScheduleSnapshot(
            circuits = listOf(
                com.example.domain.model.Circuit(code = "A210", customName = "Camilo"),
                com.example.domain.model.Circuit(code = "A888")
            ),
            groups = emptyList(),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList(),
            cycles = emptyList()
        )
        val payload = com.example.transfer.ConfigCodec.snapshotToPayload(
            snapshot = sampleSnapshot,
            configVersion = 26120601,
            configVersionName = "2026.12.6.1",
            includePersonalData = true,
            sourceName = "GitHub Oficial",
            nowIso = "2026-12-06T10:00:00Z"
        )
        val decoded = com.example.transfer.ConfigCodec.decodeFromJson(
            com.example.transfer.ConfigCodec.encodeToJson(payload, pretty = false)
        )
        val review = com.example.ui.screens.settings.PendingImportReview(
            decoded = decoded,
            summary = com.example.transfer.ConfigCodec.buildSummary(decoded),
            origin = com.example.ui.screens.settings.ImportOrigin.URL_SYNC,
            remoteJsonHash = "abc123",
            initialReplaceNamesAndDescriptions = true,
            isSameAsRemote = true
        )

        var capturedMode: com.example.data.repository.ImportMergeMode? = null
        var capturedPersonal: Boolean? = null
        var capturedReplaceNames: Boolean? = null

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                com.example.ui.screens.settings.ImportReviewDialog(
                    review = review,
                    use24h = false,
                    zoneId = com.example.domain.engine.ScheduleEngine.HAVANA_ZONE,
                    onConfirm = { mode, personal, replaceNames ->
                        capturedMode = mode
                        capturedPersonal = personal
                        capturedReplaceNames = replaceNames
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_review_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Resumen de sincronización").assertIsDisplayed()
        composeRule.onNodeWithTag("import_review_same_version_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("import_review_summary_card").assertIsDisplayed()

        // Default initialized replaceNamesAndDescriptions from URL sync preference (ON)
        composeRule.onNodeWithTag("import_review_replace_names_switch").assertIsOn()
        composeRule.onNodeWithTag("import_review_include_personal_switch").assertIsOff()

        // Select "Reemplazar solo configuración" and turn OFF replaceNames so custom names are kept
        composeRule.onNodeWithTag("import_review_mode_replace_config").performClick()
        composeRule.onNodeWithTag("import_review_replace_names_switch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_review_replace_names_switch").assertIsOff()

        composeRule.onNodeWithTag("import_review_confirm_button").performClick()
        composeRule.waitForIdle()

        assertEquals(com.example.data.repository.ImportMergeMode.REPLACE_SCHEDULE_KEEP_PERSONAL, capturedMode)
        assertEquals(false, capturedPersonal)
        assertEquals(false, capturedReplaceNames)

        // Switching to "Reemplazar todo" hides per-field switches and submits full replacement
        composeRule.onNodeWithTag("import_review_mode_replace_all").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_review_replace_names_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("import_review_confirm_button")
            .assertTextContains("Reemplazar todo")
            .performClick()
        composeRule.waitForIdle()

        assertEquals(com.example.data.repository.ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL, capturedMode)
        assertEquals(true, capturedPersonal)
        assertEquals(true, capturedReplaceNames)
    }

    @Test
    fun liteModeTogglePersistsAndOverridesElectricAnimations() {
        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(modifier = Modifier.width(360.dp).height(840.dp)) {
                    SettingsScreen(viewModel = viewModel)
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_appearance").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_lite_mode_switch"))
        composeRule.onNodeWithTag("settings_lite_mode_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_electric_animations_switch")
            .assertIsEnabled()
            .assertIsOn()

        // Enable Modo Lite
        composeRule.onNodeWithTag("settings_lite_mode_switch").performClick()
        composeRule.waitUntil(3_000) { viewModel.uiState.value.prefs.liteMode }

        composeRule.onNodeWithTag("settings_lite_mode_switch").assertIsOn()
        composeRule.onNodeWithTag("settings_electric_animations_switch")
            .assertIsNotEnabled()
            .assertIsOff()
        assertTrue(viewModel.uiState.value.prefs.enableElectricAnimations)

        // Disable Modo Lite and ensure electric animations switch is re-enabled and restored
        composeRule.onNodeWithTag("settings_lite_mode_switch").performClick()
        composeRule.waitUntil(3_000) { !viewModel.uiState.value.prefs.liteMode }

        composeRule.onNodeWithTag("settings_lite_mode_switch").assertIsOff()
        composeRule.onNodeWithTag("settings_electric_animations_switch")
            .assertIsEnabled()
            .assertIsOn()
    }

    @Test
    fun `desactivar sincronizacion url y solar oculta controles dependientes y conserva modo manual`() {
        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(modifier = Modifier.width(360.dp).height(840.dp)) {
                    SettingsScreen(viewModel = viewModel)
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_data_sync"))
        composeRule.onNodeWithTag("settings_hub_data_sync").performClick()
        composeRule.waitForIdle()

        // URL Auto Sync ON -> interval dropdown visible
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("sync_interval_dropdown"))
        composeRule.onNodeWithTag("sync_interval_dropdown").assertIsDisplayed()

        // Turn URL Auto Sync OFF -> hides only interval dropdown, keeps manual sync and overwrite switch
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("sync_auto_enabled_switch"))
        composeRule.onNodeWithTag("sync_auto_enabled_switch").performClick()
        composeRule.waitUntil(3_000) { !viewModel.uiState.value.prefs.autoSyncEnabled }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sync_interval_dropdown").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("sync_replace_names_descriptions_switch"))
        composeRule.onNodeWithTag("sync_replace_names_descriptions_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("sync_now_button"))
        composeRule.onNodeWithTag("sync_now_button").assertIsDisplayed()

        // Solar Auto Sync OFF -> hides Actualizar ahora & attribution, keeps Horas manuales visible
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_solar_attribution_link"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_solar_auto_switch"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_solar_auto_switch").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(3_000) { !viewModel.uiState.value.prefs.autoSolarSyncEnabled }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_solar_sync_now_button").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_solar_attribution_link").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_day_night_config_button"))
        composeRule.onNodeWithTag("settings_day_night_config_button")
            .assertIsDisplayed()
            .assertTextContains("Horas manuales")

        // Open manual solar dialog -> no auto/sync buttons inside
        composeRule.onNodeWithTag("settings_day_night_config_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("day_night_time_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("solar_dialog_sync_now_button").assertDoesNotExist()
        composeRule.onNodeWithText("Cancelar").performClick()
        composeRule.waitForIdle()
        assertFalse(viewModel.uiState.value.prefs.autoSolarSyncEnabled)

        // Check About screen omits timezone in JSON source and omits auto cache/sync lines in Solar when OFF
        composeRule.onNodeWithTag("settings_detail_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(10_000)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_hub_list")
            .performScrollToNode(hasTestTag("settings_hub_about"))
        composeRule.onNodeWithTag("settings_hub_about").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_source_json"))
        composeRule.onNodeWithTag("settings_about_source_json").assertIsDisplayed()
        composeRule.onNodeWithText("Zona horaria:", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("settings_about_source_solar"))
        composeRule.onNodeWithTag("settings_about_source_solar").assertIsDisplayed()
        composeRule.onNodeWithText("Última sincronización solar:", substring = true).assertDoesNotExist()
    }
}
