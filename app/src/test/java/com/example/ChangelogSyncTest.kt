package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.version.AppChangelogCatalog
import com.example.sync.ChangelogHistorySource
import com.example.sync.ChangelogSyncService
import com.example.sync.ReleaseHttpFetcher
import com.example.sync.ReleaseHttpResponse
import com.example.sync.SolarHttpFetcher
import com.example.sync.StartupRefreshCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.ZoneId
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
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChangelogSyncTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var storeScope: CoroutineScope
    private lateinit var prefsRepo: UserPreferencesRepository

    @Before
    fun setup() {
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { tmpFolder.newFile("changelog_sync_${System.nanoTime()}.preferences_pb") }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
    }

    @After
    fun tearDown() {
        storeScope.cancel()
    }

    @Test
    fun `parseChangelogLiteMarkdown parses Lite format, ignores unreleased and stray markers, and formats dates`() {
        val sampleLite = """
            # Historial resumido — Luz Isla

            <!-- Archivo generado automáticamente desde CHANGELOG.md. No editar manualmente. -->

            ## [Unreleased]
            No debe aparecer aquí.

            ## [2026.12.01.4] - 2026-12-01
            Alineación del identificador Android para publicar la aplicación en Google Play.

            ## [2026.12.01.3] - 2026-12-01
            Canales oficiales de Telegram y WhatsApp y mejoras en la publicación y verificación de firmas.
            --

            ## [1.0.0] - Lanzamiento inicial
            Catálogo inicial de circuitos, grupos rotativos, horarios fijos, excepciones, alertas y widgets.
        """.trimIndent()

        val parsed = AppChangelogCatalog.parseChangelogLiteMarkdown(sampleLite)
        assertEquals(3, parsed.size)
        assertEquals("v2026.12.01.4", parsed[0].version)
        assertEquals("01/12/2026", parsed[0].dateLabel)
        assertEquals(
            "Alineación del identificador Android para publicar la aplicación en Google Play.",
            parsed[0].summary
        )
        assertEquals("v2026.12.01.3", parsed[1].version)
        assertFalse(parsed[1].summary.contains("--"))
        assertEquals("v1.0.0", parsed[2].version)
        assertEquals("Inicial", parsed[2].dateLabel)
    }

    @Test
    fun `bundledLiteHistory matches repository CHANGELOG_LITE_md entries and stays concise`() {
        val repoCandidates = listOf(
            File("CHANGELOG_LITE.md"),
            File("../CHANGELOG_LITE.md")
        )
        val repoFile = repoCandidates.firstOrNull { it.exists() }
        val bundled = AppChangelogCatalog.bundledLiteHistory()
        assertTrue(bundled.isNotEmpty())
        bundled.forEach { entry ->
            assertTrue("Summary too long for ${entry.version}: ${entry.summary.length}", entry.summary.length <= 120)
            assertFalse(entry.summary.contains("•"))
        }
        if (repoFile != null) {
            val parsedFromRepo = AppChangelogCatalog.parseChangelogLiteMarkdown(repoFile.readText())
            assertEquals(parsedFromRepo.map { it.version }, bundled.map { it.version })
            assertEquals(parsedFromRepo.map { it.summary }, bundled.map { it.summary })
        }
    }

    @Test
    fun `ChangelogSyncService lite fetches CHANGELOG_LITE_md, isolates cache, and distinguishes live vs cache vs bundled`() = runBlocking {
        val liteMd = """
            # Historial resumido — Luz Isla

            ## [2026.12.02.1] - 2026-12-02
            Buscador unificado, orden por código oficial e historial Lite en Ajustes.
        """.trimIndent()

        var failNetwork = false
        val requestedUrls = mutableListOf<String>()
        val fetcher = object : ReleaseHttpFetcher {
            override fun get(url: String): ReleaseHttpResponse {
                requestedUrls.add(url)
                if (failNetwork) throw IOException("Sin red")
                return ReleaseHttpResponse(code = 200, body = liteMd)
            }
        }

        val service = ChangelogSyncService(prefsRepo, fetcher)

        // 1. Offline + empty Lite cache -> BUNDLED
        failNetwork = true
        val initialBundled = service.getOrFetchLiteChangelog(forceRefresh = true)
        assertEquals(ChangelogHistorySource.BUNDLED, initialBundled.source)
        assertEquals(0L, initialBundled.lastSyncEpochMillis)
        assertEquals(AppChangelogCatalog.bundledLiteHistory().first().version, initialBundled.releases.first().version)

        // 2. Live fetch -> calls GITHUB_CHANGELOG_LITE_URL and returns REMOTE_LIVE
        failNetwork = false
        val live = service.getOrFetchLiteChangelog(forceRefresh = true)
        assertTrue(requestedUrls.all { it == AppChangelogCatalog.GITHUB_CHANGELOG_LITE_URL })
        assertEquals(ChangelogHistorySource.REMOTE_LIVE, live.source)
        assertTrue(live.lastSyncEpochMillis > 0L)
        assertEquals("v2026.12.02.1", live.releases.first().version)
        assertEquals("02/12/2026", live.releases.first().dateLabel)
        assertTrue(prefsRepo.getSnapshot().cachedLiteChangelogMarkdown.contains("Buscador unificado"))

        // 3. Offline with Lite cache -> returns LOCAL_CACHE (never claims REMOTE_LIVE)
        failNetwork = true
        val offlineCached = service.getOrFetchLiteChangelog(forceRefresh = true)
        assertEquals(ChangelogHistorySource.LOCAL_CACHE, offlineCached.source)
        assertEquals(live.lastSyncEpochMillis, offlineCached.lastSyncEpochMillis)
        assertEquals("v2026.12.02.1", offlineCached.releases.first().version)
    }

    @Test
    fun `StartupRefreshCoordinator refreshes CHANGELOG_LITE_md automatically`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            prefsRepo.setSyncConfig(prefsRepo.getSnapshot().syncUrl, autoSync = false, intervalHours = 0)
            prefsRepo.setAutoSolarSyncEnabled(false)
            prefsRepo.setUpdateCheckIntervalHours(0)

            val liteMd = """
                ## [2026.12.03.1] - 2026-12-03
                Sincronización automática de novedades resumidas al iniciar la aplicación.
            """.trimIndent()
            val requestedUrls = mutableListOf<String>()
            val coordinator = StartupRefreshCoordinator(
                appContext = context,
                repository = LuzIslaRepository(db, prefsRepo),
                prefsRepo = prefsRepo,
                solarFetcher = object : SolarHttpFetcher {
                    override fun fetchJson(url: String): String = ""
                },
                releaseFetcher = object : ReleaseHttpFetcher {
                    override fun get(url: String): ReleaseHttpResponse {
                        requestedUrls.add(url)
                        return if (url == AppChangelogCatalog.GITHUB_CHANGELOG_LITE_URL) {
                            ReleaseHttpResponse(200, liteMd)
                        } else {
                            ReleaseHttpResponse(404, "")
                        }
                    }
                }
            )
            coordinator.refreshOnStartup(ZoneId.of("America/Havana"))
            assertTrue(requestedUrls.contains(AppChangelogCatalog.GITHUB_CHANGELOG_LITE_URL))
            assertTrue(prefsRepo.getSnapshot().cachedLiteChangelogMarkdown.contains("Sincronización automática"))
        } finally {
            db.close()
        }
    }
}
