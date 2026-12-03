package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.sync.AppUpdateService
import com.example.sync.ReleaseHttpFetcher
import com.example.sync.ReleaseHttpResponse
import com.example.sync.SolarHttpFetcher
import com.example.sync.SolarSyncOutcome
import com.example.sync.StartupRefreshCoordinator
import com.example.sync.UpdateCheckResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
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
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupRefreshCoordinatorTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var storeScope: CoroutineScope
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var repository: LuzIslaRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { tmpFolder.newFile("startup_prefs_${System.nanoTime()}.preferences_pb") }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        repository = LuzIslaRepository(db, prefsRepo)
    }

    @After
    fun tearDown() {
        storeScope.cancel()
        db.close()
    }

    @Test
    fun `startup coordinator evaluates json, solar, and github update policies independently`() = runTest {
        val havana = ZoneId.of("America/Havana")
        val day = LocalDate.of(2026, 11, 30)
        val t0 = 1_700_000_000_000L

        var solarCalls = 0
        val solarFetcher = object : SolarHttpFetcher {
            override fun fetchJson(url: String): String {
                solarCalls++
                return """
                    {
                      "results": {
                        "date": "2026-11-30",
                        "sunrise": "06:44:00",
                        "sunset": "17:41:00",
                        "timezone": "America/Havana"
                      },
                      "status": "OK"
                    }
                """.trimIndent()
            }
        }

        var releaseCalls = 0
        val releaseFetcher = object : ReleaseHttpFetcher {
            override fun get(url: String): ReleaseHttpResponse {
                if (url == com.example.domain.version.AppChangelogCatalog.GITHUB_CHANGELOG_LITE_URL) {
                    return ReleaseHttpResponse(
                        code = 200,
                        body = "## [2026.12.01.4] - 2026-12-01\nResumen de prueba.\n"
                    )
                }
                releaseCalls++
                return ReleaseHttpResponse(
                    code = 200,
                    body = """
                        {
                          "tag_name": "v1.0.0-b1",
                          "name": "Luz Isla v1.0.0",
                          "body": "Inicial",
                          "prerelease": false,
                          "draft": false,
                          "published_at": "2026-11-29T00:00:00Z",
                          "html_url": "https://github.com/willljp93/Luz-Isla/releases/tag/v1.0.0-b1",
                          "assets": []
                        }
                    """.trimIndent()
                )
            }
        }

        // Case 1: JSON interval = 24h (managed by WorkManager, skipped at startup),
        // Solar auto = true, Updates = 0 (manual only) -> only Solar hits network
        prefsRepo.setSyncConfig("https://example.com/config.json", autoSync = true, intervalHours = 24)
        prefsRepo.setAutoSolarSyncEnabled(true)
        prefsRepo.setUpdateCheckIntervalHours(0)

        val coordinator = StartupRefreshCoordinator(
            appContext = context,
            repository = repository,
            prefsRepo = prefsRepo,
            syncClient = OkHttpClient(),
            solarFetcher = solarFetcher,
            releaseFetcher = releaseFetcher
        )

        val report1 = coordinator.refreshOnStartup(zoneId = havana, today = day, nowMillis = t0)
        assertTrue(report1.jsonSkipped)
        assertNull(report1.jsonOutcome)
        assertTrue(report1.solarOutcome is SolarSyncOutcome.SyncedFromNetwork)
        assertTrue(report1.updateResult is UpdateCheckResult.SkippedManualOnly)
        assertEquals(1, solarCalls)
        assertEquals(0, releaseCalls)

        // Case 2: Second launch same day with updates switched to 12h -> Solar uses cache, Updates fetches
        prefsRepo.setUpdateCheckIntervalHours(12)
        val report2 = coordinator.refreshOnStartup(zoneId = havana, today = day, nowMillis = t0)
        assertTrue(report2.solarOutcome is SolarSyncOutcome.UsedTodayCache)
        assertEquals(1, solarCalls)
        assertEquals(1, releaseCalls)

        // Case 3: Manual solar mode skips solar network fetch; JSON autoSync=false skips JSON even with interval=0
        prefsRepo.setSyncConfig("https://example.com/config.json", autoSync = false, intervalHours = 0)
        prefsRepo.setAutoSolarSyncEnabled(false)
        val report3 = coordinator.refreshOnStartup(zoneId = havana, today = day.plusDays(1), nowMillis = t0 + 3600_000L)
        assertTrue(report3.jsonSkipped)
        assertTrue(report3.solarOutcome is SolarSyncOutcome.SkippedManualMode)
        assertEquals(1, solarCalls)
        assertEquals(1, releaseCalls) // Within 12h cooldown
    }

    @Test
    fun `startup coordinator triggers notification once per discovered release tag`() = runTest {
        val havana = ZoneId.of("America/Havana")
        val day = LocalDate.of(2026, 11, 30)
        val t0 = 1_700_000_000_000L
        prefsRepo.setSyncConfig("", autoSync = false, intervalHours = 0)
        prefsRepo.setAutoSolarSyncEnabled(false)
        prefsRepo.setUpdateCheckIntervalHours(12)

        val releaseFetcher = object : ReleaseHttpFetcher {
            override fun get(url: String): ReleaseHttpResponse = ReleaseHttpResponse(
                code = 200,
                body = """
                    {
                      "tag_name": "v99.1.0-b99999901",
                      "name": "Luz Isla v99.1.0",
                      "body": "Nueva versión",
                      "prerelease": false,
                      "draft": false,
                      "published_at": "2026-11-30T00:00:00Z",
                      "html_url": "https://github.com/willljp93/Luz-Isla/releases/tag/v99.1.0-b99999901",
                      "assets": []
                    }
                """.trimIndent()
            )
        }

        val coordinator = StartupRefreshCoordinator(
            appContext = context,
            repository = repository,
            prefsRepo = prefsRepo,
            solarFetcher = object : SolarHttpFetcher {
                override fun fetchJson(url: String): String = ""
            },
            releaseFetcher = releaseFetcher
        )

        val report = coordinator.refreshOnStartup(zoneId = havana, today = day, nowMillis = t0)
        assertTrue(report.updateResult is UpdateCheckResult.UpdateAvailable)
        assertEquals("v99.1.0-b99999901", prefsRepo.getSnapshot().lastNotifiedUpdateTag)

        // Calling notifyIfNewVersionFound again for same tag remains idempotent
        AppUpdateService.notifyIfNewVersionFound(context, prefsRepo, report.updateResult)
        assertEquals("v99.1.0-b99999901", prefsRepo.getSnapshot().lastNotifiedUpdateTag)
    }
}
