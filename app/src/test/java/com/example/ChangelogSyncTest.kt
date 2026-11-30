package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.version.AppChangelogCatalog
import com.example.domain.version.ChangelogCategory
import com.example.sync.ChangelogSyncService
import com.example.sync.ReleaseHttpFetcher
import com.example.sync.ReleaseHttpResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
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
    fun `parseChangelogMarkdown skips unreleased, ignores comments, and maps categories cleanly`() {
        val sample = """
            # Changelog – Luz Isla

            ## [Unreleased]
            <!--
            ## [9999.01.01.1] - 9999-01-01
            ### Agregado
            - Comentario oculto
            -->
            ### Preparado para próximas versiones
            - Borrador sin publicar.

            ---

            ## [2026.11.27.16] - 2026-11-30 (`Build 26112716`)

            ### Agregado
            - **Dos workflows**: *CI automático* y `Release Oficial`.

            ### Cambiado
            - Tarjeta en *Acerca de Luz Isla*.

            ### Corregido
            - Error menor de formato.

            ### Eliminado
            - Elemento obsoleto.
        """.trimIndent()

        val releases = AppChangelogCatalog.parseChangelogMarkdown(sample)
        assertEquals(1, releases.size)

        val rel = releases.first()
        assertEquals("v2026.11.27.16", rel.version)
        assertEquals("30/11/2026", rel.dateLabel)
        assertEquals("Dos workflows", rel.highlight)
        assertEquals(4, rel.categories.size)

        assertEquals(ChangelogCategory.NUEVO, rel.categories[0].category)
        assertEquals("Dos workflows: CI automático y Release Oficial.", rel.categories[0].items.first())

        assertEquals(ChangelogCategory.MEJORADO, rel.categories[1].category)
        assertEquals("Tarjeta en Acerca de Luz Isla.", rel.categories[1].items.first())

        assertEquals(ChangelogCategory.ARREGLADO, rel.categories[2].category)
        assertEquals(ChangelogCategory.ELIMINADO, rel.categories[3].category)
    }

    @Test
    fun `ChangelogSyncService fetches remote markdown, persists cache, and falls back offline`() = runBlocking {
        val remoteMd = """
            ## [2026.12.01.1] - 2026-12-01 (`Build 26120101`)
            ### Agregado
            - **Nueva función remota**: leída directamente desde GitHub sin actualizar APK.
        """.trimIndent()

        var failNetwork = false
        val fetcher = object : ReleaseHttpFetcher {
            override fun get(url: String): ReleaseHttpResponse {
                if (failNetwork) throw IOException("Sin red")
                assertEquals(AppChangelogCatalog.GITHUB_CHANGELOG_URL, url)
                return ReleaseHttpResponse(code = 200, body = remoteMd)
            }
        }

        val service = ChangelogSyncService(prefsRepo, fetcher)
        val live = service.getOrFetchChangelog(forceRefresh = true)

        assertEquals(1, live.size)
        assertEquals("v2026.12.01.1", live.first().version)
        assertEquals("01/12/2026", live.first().dateLabel)
        assertTrue(prefsRepo.getSnapshot().cachedChangelogMarkdown.contains("Nueva función remota"))

        // Offline fallback should return the cached remote changelog
        failNetwork = true
        val offlineCached = service.getOrFetchChangelog(forceRefresh = true)
        assertEquals(1, offlineCached.size)
        assertEquals("v2026.12.01.1", offlineCached.first().version)
        assertFalse(offlineCached.first().categories.isEmpty())
    }

    @Test
    fun `ChangelogSyncService returns bundled history when network fails and cache is empty`() = runBlocking {
        val failingFetcher = object : ReleaseHttpFetcher {
            override fun get(url: String): ReleaseHttpResponse {
                throw IOException("Offline")
            }
        }
        val service = ChangelogSyncService(prefsRepo, failingFetcher)
        val fallback = service.getOrFetchChangelog(forceRefresh = true)
        assertTrue(fallback.isNotEmpty())
        assertEquals(AppChangelogCatalog.bundledReleaseHistory().first().version, fallback.first().version)
    }
}
