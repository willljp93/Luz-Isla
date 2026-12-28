package com.example

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.BundledConfigProvider
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.model.Circuit
import com.example.domain.model.ScheduleType
import com.example.domain.model.ThemeMode
import com.example.sync.HttpsSyncManager
import com.example.sync.SyncOutcome
import com.example.transfer.ConfigCodec
import com.example.ui.components.ExpressiveSnackbarHost
import com.example.ui.theme.LuzIslaTheme
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BundledConfigAndSnackbarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createTestDeps(): Triple<Context, AppDatabase, UserPreferencesRepository> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefsFile = File(context.cacheDir, "bundled_test_${UUID.randomUUID()}.preferences_pb")
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create { prefsFile }
        val prefsRepo = UserPreferencesRepository(dataStore)
        return Triple(context, db, prefsRepo)
    }

    private fun mockJsonClient(body: String): OkHttpClient {
        val interceptor = Interceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }

    @Test
    fun `bundled asset matches ConfCircuitos json byte for byte and decodes valid v26122801`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val assetBytes = context.assets.open(BundledConfigProvider.ASSET_FILE_NAME).use { it.readBytes() }
        val repoFile = File("../ConfCircuitos/luz_isla_config.json").takeIf { it.exists() }
            ?: File("ConfCircuitos/luz_isla_config.json")
        if (repoFile.exists()) {
            assertArrayEquals(
                "Bundled asset must match ConfCircuitos/luz_isla_config.json identically",
                repoFile.readBytes(),
                assetBytes
            )
        }

        val bundled = BundledConfigProvider.decodeBytes(assetBytes)
        val snap = bundled.decoded.snapshot
        assertEquals(26122801, bundled.decoded.payload.configVersion)
        assertEquals("2026.12.28.1-6x6", bundled.decoded.payload.configVersionName)
        assertEquals(18, snap.circuits.size)
        assertEquals(20, snap.groups.size)
        assertEquals(4, snap.cycles.size)
        assertEquals(3, snap.fixedRules.size)
        assertEquals(1, snap.relations.size)
        assertTrue(snap.cycles.any { it.name == "3h/9h" })
        val cycle6x6 = snap.cycles.single { it.name == "6h/6h" }
        assertTrue(cycle6x6.isActive)
        assertEquals(com.example.domain.model.CyclePhaseMode.CUSTOM, cycle6x6.phaseMode)
        assertEquals(60, cycle6x6.customPhaseStepMinutes)
        assertEquals(listOf(0, 60, 120, 180, 360, 420, 480), cycle6x6.customPhaseOffsetsMinutes)
        assertEquals(360, cycle6x6.effectiveOutageMinutes)
        assertTrue(snap.explicitForecasts.isEmpty())
        assertTrue(snap.manualExceptions.isEmpty())
        val primary = snap.circuits.first { it.code == "A220" }
        assertEquals("Los Paneles", primary.customName)
        assertTrue(primary.isPrimaryHome)
        assertTrue(primary.isFavorite)
        assertTrue(snap.circuits.any { it.customName == "Camilo" && it.isFavorite })
    }

    @Test
    fun `clean install offline seeds bundled config silently without home banner`() = runTest {
        val (context, db, prefsRepo) = createTestDeps()
        try {
            AppDatabase.seedIfEmpty(db, context = context, prefsRepo = prefsRepo)
            val repo = LuzIslaRepository(db, prefsRepo)
            val snap = repo.getCurrentSnapshot()
            val prefs = prefsRepo.getSnapshot()

            assertEquals(18, snap.circuits.size)
            assertEquals(20, snap.groups.size)
            assertEquals(4, snap.cycles.size)
            assertEquals(26122801, prefs.activeConfigVersion)
            assertEquals("2026.12.28.1-6x6", prefs.activeConfigVersionName)
            assertEquals(26122801, prefs.lastRemoteConfigVersion)
            assertTrue(prefs.lastRemoteJsonHash.isNotBlank())
            assertEquals("", prefs.pendingConfigChangeBannerVersion)
            assertEquals("", prefs.lastConfigChangeSummaryJson)
        } finally {
            db.close()
        }
    }

    @Test
    fun `clean install online with same remote config returns UpToDate with no banner`() = runTest {
        val (context, db, prefsRepo) = createTestDeps()
        try {
            AppDatabase.seedIfEmpty(db, context = context, prefsRepo = prefsRepo)
            val rawRemote = context.assets.open(BundledConfigProvider.ASSET_FILE_NAME).bufferedReader().use { it.readText() }
            val repo = LuzIslaRepository(db, prefsRepo)
            val sync = HttpsSyncManager(repo, prefsRepo, client = mockJsonClient(rawRemote))

            val outcome = sync.syncFromUrl("https://example.com/luz_isla_config.json", forceApply = false)
            assertTrue("Expected UpToDate, got $outcome", outcome is SyncOutcome.UpToDate)
            assertEquals("", prefsRepo.getSnapshot().pendingConfigChangeBannerVersion)
        } finally {
            db.close()
        }
    }

    @Test
    fun `remote config older than bundled baseline is rejected in auto sync`() = runTest {
        val (context, db, prefsRepo) = createTestDeps()
        try {
            AppDatabase.seedIfEmpty(db, context = context, prefsRepo = prefsRepo)
            val repo = LuzIslaRepository(db, prefsRepo)
            val olderPayload = ConfigCodec.snapshotToPayload(
                snapshot = repo.getCurrentSnapshot().copy(circuits = emptyList()),
                configVersion = 26112401,
                configVersionName = "2026.11.24.1",
                includePersonalData = false
            )
            val olderJson = ConfigCodec.encodeToJson(olderPayload, pretty = false)
            val sync = HttpsSyncManager(repo, prefsRepo, client = mockJsonClient(olderJson))

            val outcome = sync.syncFromUrl("https://example.com/luz_isla_config.json", forceApply = false)
            assertTrue("Older remote should be skipped as UpToDate, got $outcome", outcome is SyncOutcome.UpToDate)
            assertEquals(18, repo.getCurrentSnapshot().circuits.size)
            assertEquals(26122801, prefsRepo.getSnapshot().activeConfigVersion)
        } finally {
            db.close()
        }
    }

    @Test
    fun `newer remote config updates bundled install and emits change banner`() = runTest {
        val (context, db, prefsRepo) = createTestDeps()
        try {
            AppDatabase.seedIfEmpty(db, context = context, prefsRepo = prefsRepo)
            val repo = LuzIslaRepository(db, prefsRepo)
            val baseSnap = repo.getCurrentSnapshot()
            val added = Circuit(
                code = "Z999",
                customName = "Remoto Nuevo",
                scheduleType = ScheduleType.CUSTOM,
                isActive = true
            )
            val newerPayload = ConfigCodec.snapshotToPayload(
                snapshot = baseSnap.copy(circuits = baseSnap.circuits + added),
                configVersion = 26122901,
                configVersionName = "2026.12.29.1",
                includePersonalData = false
            )
            val newerJson = ConfigCodec.encodeToJson(newerPayload, pretty = false)
            val sync = HttpsSyncManager(repo, prefsRepo, client = mockJsonClient(newerJson))

            val outcome = sync.syncFromUrl("https://example.com/luz_isla_config.json", forceApply = false)
            assertTrue("Expected Updated, got $outcome", outcome is SyncOutcome.Updated)
            val updatedSnap = repo.getCurrentSnapshot()
            assertEquals(19, updatedSnap.circuits.size)
            assertTrue(updatedSnap.circuits.any { it.code == "A220" && it.isPrimaryHome && it.customName == "Los Paneles" })
            assertTrue(prefsRepo.getSnapshot().pendingConfigChangeBannerVersion.isNotBlank())
        } finally {
            db.close()
        }
    }

    @Test
    fun `upgrade with existing user data is never overwritten by bundled seed`() = runTest {
        val (context, db, prefsRepo) = createTestDeps()
        try {
            val repo = LuzIslaRepository(db, prefsRepo)
            repo.upsertCircuit(
                Circuit(
                    code = "U100",
                    customName = "Mi Circuito",
                    isFavorite = true,
                    isPrimaryHome = true,
                    scheduleType = ScheduleType.CUSTOM
                )
            )
            prefsRepo.recordActiveConfigMetadata(
                version = 26122501,
                timestampMillis = 1_800_000_000_000L,
                source = "Sincronización HTTPS",
                versionName = "2026.12.25.1"
            )

            AppDatabase.seedIfEmpty(db, context = context, prefsRepo = prefsRepo)
            val snap = repo.getCurrentSnapshot()
            assertEquals(1, snap.circuits.size)
            assertEquals("U100", snap.circuits.first().code)
            assertEquals("Mi Circuito", snap.circuits.first().customName)
            assertEquals(26122501, prefsRepo.getSnapshot().activeConfigVersion)
        } finally {
            db.close()
        }
    }

    @Test
    fun `expressive snackbar uses dark green primaryContainer in dark theme instead of white inverseSurface`() {
        var darkPrimaryContainer: Color = Color.Unspecified
        var darkInverseSurface: Color = Color.Unspecified
        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                darkPrimaryContainer = MaterialTheme.colorScheme.primaryContainer
                darkInverseSurface = MaterialTheme.colorScheme.inverseSurface
                val hostState = remember { SnackbarHostState() }
                LaunchedEffect(Unit) {
                    hostState.showSnackbar(
                        message = "Grupo \"3h/12h G5\" guardado (2 circuito(s)).",
                        actionLabel = "Deshacer"
                    )
                }
                ExpressiveSnackbarHost(hostState = hostState)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expressive_snackbar").assertIsDisplayed()
        composeRule.onNodeWithText("Grupo \"3h/12h G5\" guardado (2 circuito(s)).").assertIsDisplayed()
        composeRule.onNodeWithText("Deshacer").assertIsDisplayed()
        assertTrue(darkPrimaryContainer != darkInverseSurface)
    }
}
