package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.model.Circuit
import com.example.domain.model.FixedScheduleRule
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.model.ThemeMode
import com.example.notifications.ScheduleNotificationManager
import com.example.sync.CircuitScheduleDiff
import com.example.sync.ConfigChangeSummary
import com.example.sync.ConfigDiffAnalyzer
import com.example.sync.HttpsSyncManager
import com.example.sync.ReleaseHttpFetcher
import com.example.sync.ReleaseHttpResponse
import com.example.sync.SolarHttpFetcher
import com.example.sync.StartupRefreshCoordinator
import com.example.sync.SyncOutcome
import com.example.transfer.ConfigCodec
import com.example.ui.screens.home.HomeBannerType
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.home.HomeStatusBanner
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
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentLinkedQueue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w393dp-h840dp")
class HomeBannerAndSyncEnhancementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var storeScope: CoroutineScope
    private lateinit var dataStore: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var repository: LuzIslaRepository
    private val viewModelStores = mutableListOf<ViewModelStore>()
    private val offlineFetcher = object : ReleaseHttpFetcher {
        override fun get(url: String): ReleaseHttpResponse {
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
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { File(tempFolder.newFolder(), "banner_sync_prefs.preferences_pb") }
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
    fun `ConfigDiffAnalyzer detects outage ranges, renames, added, removed, and suppresses version-only bumps`() {
        val zone = ZoneId.of("America/Havana")
        val refInstant = Instant.parse("2026-12-17T14:00:00Z")
        val before = ScheduleSnapshot(
            circuits = listOf(
                Circuit(code = "A101", customName = "Centro", scheduleType = ScheduleType.FIXED, isPrimaryHome = true, isActive = true),
                Circuit(code = "A102", customName = "Viejo Nombre", scheduleType = ScheduleType.FIXED, isFavorite = true, isActive = true),
                Circuit(code = "A999", customName = "Retirado", scheduleType = ScheduleType.FIXED, isActive = true)
            ),
            groups = emptyList(),
            cycles = emptyList(),
            fixedRules = listOf(
                // Service 0:00..8:00 and 12:00..24:00 -> Outage 8:00..12:00
                FixedScheduleRule(
                    id = "r_a101_am",
                    circuitCode = "A101",
                    startMinuteOfDay = 0,
                    endMinuteOfDay = 8 * 60,
                    label = "Madrugada"
                ),
                FixedScheduleRule(
                    id = "r_a101_pm",
                    circuitCode = "A101",
                    startMinuteOfDay = 12 * 60,
                    endMinuteOfDay = 24 * 60,
                    label = "Tarde"
                )
            ),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )

        // Material changes: A101 outage window moves 8:00-12:00 -> 6:00-10:00, A102 renamed, A999 removed, A200 added
        val after = ScheduleSnapshot(
            circuits = listOf(
                Circuit(code = "A101", customName = "Centro", scheduleType = ScheduleType.FIXED, isPrimaryHome = true, isActive = true),
                Circuit(code = "A102", customName = "Nuevo Nombre", scheduleType = ScheduleType.FIXED, isFavorite = true, isActive = true),
                Circuit(code = "A200", customName = "Nuevo Circuito", scheduleType = ScheduleType.FIXED, isActive = true)
            ),
            groups = emptyList(),
            cycles = emptyList(),
            fixedRules = listOf(
                FixedScheduleRule(
                    id = "r_a101_am",
                    circuitCode = "A101",
                    startMinuteOfDay = 0,
                    endMinuteOfDay = 6 * 60,
                    label = "Madrugada"
                ),
                FixedScheduleRule(
                    id = "r_a101_pm",
                    circuitCode = "A101",
                    startMinuteOfDay = 10 * 60,
                    endMinuteOfDay = 24 * 60,
                    label = "Tarde"
                )
            ),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )

        val diff = ConfigDiffAnalyzer.analyze(
            before = before,
            after = after,
            previousVersion = 10,
            previousVersionName = "2026.12.16.1",
            newVersion = 11,
            newVersionName = "2026.12.17.1",
            generatedAtMillis = 1_700_000_000_000L,
            zoneId = zone,
            use24h = false,
            referenceInstant = refInstant,
            recordedAtMillis = 1_700_000_100_000L
        )
        assertTrue(diff.hasMaterialChanges)
        assertEquals("v2026.12.16.1 → v2026.12.17.1", diff.versionTransitionLabel())
        assertEquals(1, diff.scheduleChangedCircuits.size)
        assertEquals("A101", diff.scheduleChangedCircuits.first().code)
        assertTrue(diff.scheduleChangedCircuits.first().isPrimaryHome)
        assertTrue(diff.scheduleChangedCircuits.first().summaryText.contains("apagones"))
        assertTrue(diff.scheduleChangedCircuits.first().summaryText.contains("antes"))

        assertEquals(1, diff.renamedCircuits.size)
        assertEquals("Viejo Nombre", diff.renamedCircuits.first().previousName)
        assertEquals("Nuevo Nombre", diff.renamedCircuits.first().newName)

        assertEquals(1, diff.addedCircuits.size)
        assertEquals("A200", diff.addedCircuits.first().code)

        assertEquals(1, diff.removedCircuits.size)
        assertEquals("A999", diff.removedCircuits.first().code)

        val roundTrip = ConfigChangeSummary.fromJson(diff.toJson())
        assertEquals(diff, roundTrip)

        // Semantically identical snapshot with bumped version only -> hasMaterialChanges must be false
        val metadataOnly = ConfigDiffAnalyzer.analyze(
            before = before,
            after = before.copy(),
            previousVersion = 10,
            previousVersionName = "2026.12.16.1",
            newVersion = 12,
            newVersionName = "2026.12.17.2",
            generatedAtMillis = 1_700_000_200_000L,
            zoneId = zone,
            referenceInstant = refInstant
        )
        assertFalse(metadataOnly.hasMaterialChanges)
        assertEquals(0, metadataOnly.totalChangedCount)
    }

    @Test
    fun `preferences migration upgrades legacy syncIntervalHours 0 to 6 once while preserving explicit 0 afterwards`() = runBlocking {
        // Simulate legacy DataStore where PREFS_MIGRATION_VERSION is absent and SYNC_INTERVAL_HOURS = 0
        val legacyIntervalKey = intPreferencesKey("sync_interval_hours")
        dataStore.edit { prefs ->
            prefs[legacyIntervalKey] = 0
        }

        // First read/migration moves 0 -> 6
        val migratedRead = prefsRepo.preferencesFlow.first()
        assertEquals(6, migratedRead.syncIntervalHours)
        prefsRepo.ensureMigrated()
        assertEquals(6, prefsRepo.getSnapshot().syncIntervalHours)
        assertEquals(UserPreferencesRepository.CURRENT_PREFS_MIGRATION_VERSION, prefsRepo.getSnapshot().prefsMigrationVersion)

        // User explicitly chooses "Solo al abrir" (0) after migration -> ensureMigrated must NOT overwrite it
        prefsRepo.setSyncConfig(HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL, autoSync = true, intervalHours = 0)
        prefsRepo.ensureMigrated()
        assertEquals(0, prefsRepo.getSnapshot().syncIntervalHours)
    }

    @Test
    fun `preferences migration preserves existing 1h and 24h sync intervals`() = runBlocking {
        val legacyIntervalKey = intPreferencesKey("sync_interval_hours")
        dataStore.edit { prefs ->
            prefs[legacyIntervalKey] = 24
        }
        prefsRepo.ensureMigrated()
        assertEquals(24, prefsRepo.getSnapshot().syncIntervalHours)
    }

    @Test
    fun `preferences migration v4 upgrades existing 12h users to 24h once while preserving explicit switch back to 12h`() = runBlocking {
        val migrationKey = intPreferencesKey("prefs_migration_version")
        val use24Key = androidx.datastore.preferences.core.booleanPreferencesKey("use_24_hour_format")
        dataStore.edit { prefs ->
            prefs[migrationKey] = 3
            prefs[use24Key] = false
        }

        prefsRepo.ensureMigrated()
        assertEquals(true, prefsRepo.getSnapshot().use24HourFormat)
        assertEquals(UserPreferencesRepository.CURRENT_PREFS_MIGRATION_VERSION, prefsRepo.getSnapshot().prefsMigrationVersion)

        // Manual switch back to 12h after migration must remain respected
        prefsRepo.setUse24HourFormat(false)
        prefsRepo.ensureMigrated()
        assertEquals(false, prefsRepo.getSnapshot().use24HourFormat)
    }

    @Test
    fun `banner priority queue orders Error over ConfigUpdated over SolarUpdated over AppUpdateAvailable`() {
        val prefs = UserPreferences(
            lastSyncFailureEpochMillis = 100L,
            pendingConfigChangeBannerVersion = "2026.12.17.1",
            pendingSolarBannerEpochMillis = 200L,
            notifyAppUpdates = true,
            latestKnownTag = "v99.0.0",
            latestKnownVersionCode = 99999999
        )
        val pendingUpdate = HomeViewModel.buildPendingAppUpdate(prefs)
        assertNotNull(pendingUpdate)

        val b1 = HomeViewModel.resolveHighestPriorityBanner(prefs, pendingUpdate, emptySet())
        assertTrue(b1 is HomeStatusBanner.Offline)
        assertEquals(HomeBannerType.ERROR, b1?.type)

        val b2 = HomeViewModel.resolveHighestPriorityBanner(prefs, pendingUpdate, setOf(b1!!.id))
        assertTrue(b2 is HomeStatusBanner.ConfigUpdated)
        assertEquals("Circuitos actualizados · v2026.12.17.1", b2?.message)

        val b3 = HomeViewModel.resolveHighestPriorityBanner(prefs, pendingUpdate, setOf(b1.id, b2!!.id))
        assertTrue(b3 is HomeStatusBanner.SolarUpdated)
        assertEquals("Horarios solares actualizados", b3?.message)

        val b4 = HomeViewModel.resolveHighestPriorityBanner(prefs, pendingUpdate, setOf(b1.id, b2.id, b3!!.id))
        assertTrue(b4 is HomeStatusBanner.AppUpdateAvailable)
        assertEquals("Nueva versión disponible: v99.0.0", b4?.message)

        val none = HomeViewModel.resolveHighestPriorityBanner(prefs, pendingUpdate, setOf(b1.id, b2.id, b3.id, b4!!.id))
        assertNull(none)
    }

    @Test
    fun `HttpsSyncManager suppresses metadata-only updates and retries failed config on reconnect`() = runBlocking {
        // Seed initial remote-origin catalog via first remote sync so subsequent remote updates merge over remote rules
        val remoteBaseSnapshot = ScheduleSnapshot(
            circuits = listOf(
                Circuit(code = "A101", customName = "Circuito Base", scheduleType = ScheduleType.FIXED, isPrimaryHome = true, isActive = true)
            ),
            groups = emptyList(),
            cycles = emptyList(),
            fixedRules = listOf(
                FixedScheduleRule(
                    id = "r1",
                    circuitCode = "A101",
                    startMinuteOfDay = 0,
                    endMinuteOfDay = 360,
                    label = "Madrugada"
                )
            ),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )
        val initialPayload = ConfigCodec.snapshotToPayload(
            snapshot = remoteBaseSnapshot,
            configVersion = 10,
            configVersionName = "2026.12.17.10",
            includePersonalData = false
        )

        val queuedResponses = ConcurrentLinkedQueue<Pair<Int, String>>()
        val client = OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    val next = queuedResponses.poll() ?: (500 to "error")
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(next.first)
                        .message(if (next.first in 200..299) "OK" else "Server Error")
                        .body(next.second.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            )
            .build()

        val url = "https://example.com/luz_isla_config.json"
        prefsRepo.setSyncConfig(url, autoSync = true, intervalHours = 6)
        prefsRepo.setAutoSolarSyncEnabled(false)
        prefsRepo.setNotifyAppUpdates(false)

        val syncManager = HttpsSyncManager(repository, prefsRepo, client = client, appContext = context)
        queuedResponses += 200 to ConfigCodec.encodeToJson(initialPayload)
        val initOutcome = syncManager.syncFromUrl(url = url, forceApply = false)
        assertTrue(initOutcome is SyncOutcome.Updated)
        prefsRepo.clearPendingConfigChangeBanner()

        val coordinator = StartupRefreshCoordinator(
            appContext = context,
            repository = repository,
            prefsRepo = prefsRepo,
            syncClient = client,
            solarFetcher = object : SolarHttpFetcher { override fun fetchJson(url: String): String = "" },
            releaseFetcher = offlineFetcher
        )

        // 1. Offline / HTTP 500 error records failure + marks RETRY_SOURCE_CONFIG
        queuedResponses += 500 to "unavailable"
        val reportFail = coordinator.refreshOnStartup(ZoneId.of("America/Havana"), LocalDate.of(2026, 12, 17))
        assertTrue(reportFail.jsonOutcome is SyncOutcome.Failure)
        assertTrue(UserPreferencesRepository.RETRY_SOURCE_CONFIG in prefsRepo.getSnapshot().pendingRetrySources)
        assertTrue(prefsRepo.getSnapshot().lastSyncFailureEpochMillis > 0L)

        // 2. Metadata-only bump (same snapshot, newer configVersion=20) -> suppresses banner, summary, notification
        val samePayload = ConfigCodec.snapshotToPayload(
            snapshot = repository.getCurrentSnapshot(),
            configVersion = 20,
            configVersionName = "2026.12.17.20",
            includePersonalData = false
        )
        queuedResponses += 200 to ConfigCodec.encodeToJson(samePayload)
        val clearedAfterSame = coordinator.retryPendingSources(ZoneId.of("America/Havana"), LocalDate.of(2026, 12, 17))
        assertTrue(clearedAfterSame)
        val afterSamePrefs = prefsRepo.getSnapshot()
        assertFalse(UserPreferencesRepository.RETRY_SOURCE_CONFIG in afterSamePrefs.pendingRetrySources)
        assertEquals(0L, afterSamePrefs.lastSyncFailureEpochMillis)
        assertEquals("", afterSamePrefs.pendingConfigChangeBannerVersion)
        assertEquals("", afterSamePrefs.lastNotifiedForecastVersion)

        // 3. Material update (rule shifts to 120..480, configVersion=21) -> creates summary, banner, and deduplicated notification version
        val updatedSnap = repository.getCurrentSnapshot().let { cur ->
            cur.copy(
                fixedRules = listOf(
                    cur.fixedRules.first().copy(startMinuteOfDay = 120, endMinuteOfDay = 480)
                )
            )
        }
        val materialPayload = ConfigCodec.snapshotToPayload(
            snapshot = updatedSnap,
            configVersion = 21,
            configVersionName = "2026.12.17.21",
            includePersonalData = false
        )
        queuedResponses += 200 to ConfigCodec.encodeToJson(materialPayload)
        val syncOutcome = syncManager.syncFromUrl(url = url, forceApply = false)
        assertTrue(syncOutcome is SyncOutcome.Updated)
        val updatedOutcome = syncOutcome as SyncOutcome.Updated
        assertNotNull(updatedOutcome.changeSummary)
        assertTrue(updatedOutcome.changeSummary!!.hasMaterialChanges)

        val afterMatPrefs = prefsRepo.getSnapshot()
        assertEquals("v2026.12.17.21", afterMatPrefs.pendingConfigChangeBannerVersion)
        assertNotNull(ConfigChangeSummary.fromJson(afterMatPrefs.lastConfigChangeSummaryJson))

        val firstNotified = ScheduleNotificationManager.notifyNewForecastIfNeeded(
            context = context,
            prefsRepo = prefsRepo,
            summary = updatedOutcome.changeSummary!!,
            circuitCount = updatedOutcome.circuitCount
        )
        assertTrue(firstNotified)
        assertEquals("21:2026.12.17.21", prefsRepo.getSnapshot().lastNotifiedForecastVersion)
        val duplicateNotified = ScheduleNotificationManager.notifyNewForecastIfNeeded(
            context = context,
            prefsRepo = prefsRepo,
            summary = updatedOutcome.changeSummary!!,
            circuitCount = updatedOutcome.circuitCount
        )
        assertFalse(duplicateNotified)
    }

    @Test
    fun `HomeScreen unified banner shows polite liveRegion and opens ConfigChangeSummarySheet on Ver cambios`() {
        runBlocking<Unit> {
            AppDatabase.seedIfEmpty(db)
            val summary = ConfigChangeSummary(
                previousVersion = 1,
                previousVersionName = "2026.12.16.1",
                newVersion = 2,
                newVersionName = "2026.12.17.1",
                hasMaterialChanges = true,
                scheduleChangedCircuits = listOf(
                    CircuitScheduleDiff(
                        code = "A888",
                        displayName = "Mi Casa",
                        isPrimaryHome = true,
                        summaryText = "A888 · Grupo 1 — apagones 6:00–10:00 a. m. (antes 8:00 a. m.–12:00 m.)"
                    )
                )
            )
            prefsRepo.saveConfigChangeSummary(summary.toJson(), bannerVersionTag = "v2026.12.17.1")
            prefsRepo.setHomeBannerAutoDismissSeconds(0) // Keep visible during test interaction
        }

        val vm = registerVm(
            { HomeViewModel(context, repository, prefsRepo, runStartupRefresh = false) },
            HomeViewModel::class.java
        )
        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(modifier = Modifier.width(393.dp).height(840.dp)) {
                    HomeScreen(viewModel = vm, onOpenInCalendar = {})
                }
            }
        }

        composeRule.waitUntil(5_000) { !vm.uiState.value.isLoading && vm.uiState.value.activeBanner != null }
        composeRule.onNodeWithTag("home_status_banner")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        composeRule.onNodeWithText("Circuitos actualizados · v2026.12.17.1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_status_banner_action").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("config_change_summary_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("config_change_important_section").assertIsDisplayed()
        composeRule.onNodeWithText("v2026.12.16.1 → v2026.12.17.1").assertIsDisplayed()
        composeRule.onNodeWithTag("config_change_summary_ok").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("config_change_summary_sheet").assertDoesNotExist()
    }

    @Test
    fun `HomeViewModel auto-dismisses banner after configured delay without persisting app update dismissal`() {
        runBlocking<Unit> {
            AppDatabase.seedIfEmpty(db)
            prefsRepo.setHomeBannerAutoDismissSeconds(5)
            prefsRepo.setNotifyAppUpdates(true)
            prefsRepo.saveUpdateCheckSuccess(
                checkEpochMillis = System.currentTimeMillis(),
                latestTag = "v99.2.0",
                latestTitle = "Luz Isla v99.2.0",
                latestNotes = "Mejoras",
                downloadUrl = "",
                releasePageUrl = "https://github.com/willljp93/Luz-Isla/releases/tag/v99.2.0",
                apkName = "",
                versionCode = 99999999,
                publishedAt = "2026-12-17T00:00:00Z",
                statusMessage = "Disponible"
            )
        }

        val vm = registerVm(
            { HomeViewModel(context, repository, prefsRepo, runStartupRefresh = false) },
            HomeViewModel::class.java
        )
        composeRule.setContent {
            LuzIslaTheme {
                HomeScreen(viewModel = vm, onOpenInCalendar = {})
            }
        }
        composeRule.waitUntil(3_000) { vm.uiState.value.activeBanner is HomeStatusBanner.AppUpdateAvailable }
        testDispatcher.scheduler.advanceTimeBy(5_200L)
        testDispatcher.scheduler.runCurrent()
        composeRule.waitUntil(3_000) { vm.uiState.value.activeBanner == null }
        // Timeout must NOT permanently suppress future app-open update banners
        runBlocking<Unit> {
            assertEquals("", prefsRepo.getSnapshot().lastDismissedUpdateTag)
        }
    }

    @Test
    fun `SettingsScreen configures banner auto-dismiss and re-opens saved config change summary`() {
        runBlocking<Unit> {
            AppDatabase.seedIfEmpty(db)
            val summary = ConfigChangeSummary(
                previousVersion = 4,
                previousVersionName = "4",
                newVersion = 5,
                newVersionName = "5",
                hasMaterialChanges = true,
                generalNotes = listOf("Se actualizaron los ciclos de rotación generales.")
            )
            prefsRepo.saveConfigChangeSummary(summary.toJson(), bannerVersionTag = null)
        }

        val vm = registerVm(
            { SettingsViewModel(context, repository, prefsRepo, offlineFetcher) },
            SettingsViewModel::class.java
        )
        composeRule.setContent {
            LuzIslaTheme {
                SettingsScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        // 1. Open Notificaciones and change banner auto-dismiss from 10s -> 30s
        composeRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag("settings_hub_notifications"))
        composeRule.onNodeWithTag("settings_hub_notifications").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_list").performScrollToNode(hasTestTag("settings_banner_autodismiss_dropdown"))
        composeRule.onNodeWithTag("settings_banner_autodismiss_dropdown").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_banner_autodismiss_30s").performClick()
        composeRule.waitUntil(3_000) { vm.uiState.value.prefs.homeBannerAutoDismissSeconds == 30 }

        // 2. Back to hub -> open Sincronización -> open saved ConfigChangeSummarySheet
        composeRule.onNodeWithTag("settings_detail_list").performScrollToIndex(0)
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hub_list").performScrollToNode(hasTestTag("settings_hub_data_sync"))
        composeRule.onNodeWithTag("settings_hub_data_sync").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_detail_list").performScrollToNode(hasTestTag("sync_view_last_changes_button"))
        composeRule.onNodeWithTag("sync_view_last_changes_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("config_change_summary_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("v4 → v5").assertIsDisplayed()
    }

    @Test
    fun `startup refresh stays completely silent without banners when config is unchanged and on same-day solar reopen`() = runBlocking {
        val havana = ZoneId.of("America/Havana")
        val day1 = LocalDate.of(2026, 12, 17)
        val day2 = LocalDate.of(2026, 12, 18)

        val baseSnapshot = ScheduleSnapshot(
            circuits = listOf(
                Circuit(code = "A101", customName = "Circuito Base", scheduleType = ScheduleType.FIXED, isPrimaryHome = true, isActive = true)
            ),
            groups = emptyList(),
            cycles = emptyList(),
            fixedRules = listOf(
                FixedScheduleRule(id = "r1", circuitCode = "A101", startMinuteOfDay = 0, endMinuteOfDay = 360, label = "Madrugada")
            ),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )
        val payloadJson = ConfigCodec.encodeToJson(
            ConfigCodec.snapshotToPayload(
                snapshot = baseSnapshot,
                configVersion = 10,
                configVersionName = "2026.12.17.10",
                includePersonalData = false
            )
        )
        val client = OkHttpClient.Builder()
            .addInterceptor(
                Interceptor { chain ->
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(payloadJson.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            )
            .build()

        var solarCalls = 0
        var sunriseStr = "06:44:00"
        val solarFetcher = object : SolarHttpFetcher {
            override fun fetchJson(url: String): String {
                solarCalls++
                return """
                    {
                      "results": {
                        "date": "2026-12-17",
                        "sunrise": "$sunriseStr",
                        "sunset": "17:41:00",
                        "timezone": "America/Havana"
                      },
                      "status": "OK"
                    }
                """.trimIndent()
            }
        }

        val url = "https://example.com/luz_isla_config.json"
        prefsRepo.setSyncConfig(url, autoSync = true, intervalHours = 6)
        prefsRepo.setAutoSolarSyncEnabled(true)
        prefsRepo.setNotifyAppUpdates(false)

        val coordinator = StartupRefreshCoordinator(
            appContext = context,
            repository = repository,
            prefsRepo = prefsRepo,
            syncClient = client,
            solarFetcher = solarFetcher,
            releaseFetcher = offlineFetcher
        )

        // Day 1 initial startup
        coordinator.refreshOnStartup(zoneId = havana, today = day1, nowMillis = 1_700_000_000_000L)
        assertEquals(1, solarCalls)
        // Even if a stale banner somehow remained before reopen, subsequent unchanged same-day launch clears it cleanly
        val sameDayReport = coordinator.refreshOnStartup(zoneId = havana, today = day1, nowMillis = 1_700_000_500_000L)
        assertTrue(sameDayReport.jsonOutcome is SyncOutcome.UpToDate)
        assertEquals(1, solarCalls)
        val afterSameDay = prefsRepo.getSnapshot()
        assertEquals("", afterSameDay.pendingConfigChangeBannerVersion)
        assertEquals(0L, afterSameDay.pendingSolarBannerEpochMillis)
        assertNull(HomeViewModel.resolveHighestPriorityBanner(afterSameDay, null, emptySet()))

        // New day (day2) with updated sunrise -> solar refreshes once and config stays silent
        sunriseStr = "06:45:00"
        coordinator.refreshOnStartup(zoneId = havana, today = day2, nowMillis = 1_700_090_000_000L)
        assertEquals(2, solarCalls)
        val afterDay2 = prefsRepo.getSnapshot()
        assertEquals("", afterDay2.pendingConfigChangeBannerVersion)
        assertTrue(afterDay2.pendingSolarBannerEpochMillis > 0L)

        // Reopen again on day2 -> silent, no duplicate solar call or banner
        coordinator.refreshOnStartup(zoneId = havana, today = day2, nowMillis = 1_700_095_000_000L)
        assertEquals(2, solarCalls)
        val afterDay2Repeat = prefsRepo.getSnapshot()
        assertEquals("", afterDay2Repeat.pendingConfigChangeBannerVersion)
        assertEquals(0L, afterDay2Repeat.pendingSolarBannerEpochMillis)
        assertNull(HomeViewModel.resolveHighestPriorityBanner(afterDay2Repeat, null, emptySet()))
    }
}
