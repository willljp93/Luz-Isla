package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.preferences.UserPreferencesRepository
import com.example.sync.AppUpdateService
import com.example.sync.GitHubAssetDto
import com.example.sync.ReleaseHttpFetcher
import com.example.sync.ReleaseHttpResponse
import com.example.sync.UpdateChannelStatus
import com.example.sync.UpdateCheckResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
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
class AppUpdateServiceTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var storeScope: CoroutineScope
    private lateinit var prefsRepo: UserPreferencesRepository

    @Before
    fun setup() {
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { tmpFolder.newFile("update_prefs_${System.nanoTime()}.preferences_pb") }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
    }

    @After
    fun tearDown() {
        storeScope.cancel()
    }

    @Test
    fun `version comparison handles semver tags and build numbers accurately`() {
        assertTrue(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2.1",
                currentVersionName = "2.0",
                currentVersionCode = 2
            )
        )
        assertTrue(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2.0-b3",
                currentVersionName = "2.0",
                currentVersionCode = 2
            )
        )
        assertTrue(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2.0",
                releaseTitle = "Luz Isla v2.0 (Build 5)",
                currentVersionName = "2.0",
                currentVersionCode = 2
            )
        )
        assertFalse(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2.0-b2",
                currentVersionName = "2.0",
                currentVersionCode = 2
            )
        )
        assertFalse(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v1.9.5",
                currentVersionName = "2.0",
                currentVersionCode = 2
            )
        )
        assertTrue(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2026.11.23.2-b26112302",
                currentVersionName = "2026.11.23.1",
                currentVersionCode = 26112301
            )
        )
        assertTrue(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2026.11.24.1-b26112401",
                currentVersionName = "2026.11.23.5",
                currentVersionCode = 26112305
            )
        )
        assertFalse(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2026.11.23.1-b26112301",
                currentVersionName = "2026.11.23.1",
                currentVersionCode = 26112301
            )
        )
    }

    @Test
    fun `pickPreferredApkAsset selects device ABI or falls back to universal`() {
        val assets = listOf(
            GitHubAssetDto("LuzIsla-v2.1-b3-release-armeabi-v7a.apk", "https://example.com/v7a.apk"),
            GitHubAssetDto("LuzIsla-v2.1-b3-release-arm64-v8a.apk", "https://example.com/arm64.apk"),
            GitHubAssetDto("LuzIsla-v2.1-b3-release-universal.apk", "https://example.com/universal.apk")
        )

        val arm64 = AppUpdateService.pickPreferredApkAsset(assets, listOf("arm64-v8a", "armeabi-v7a"))
        assertEquals("https://example.com/arm64.apk", arm64?.browserDownloadUrl)

        val x86Fallback = AppUpdateService.pickPreferredApkAsset(assets, listOf("x86_64"))
        assertEquals("https://example.com/universal.apk", x86Fallback?.browserDownloadUrl)
    }

    @Test
    fun `checkForUpdates detects newer GitHub release, caches result, and handles offline fallback`() = runTest {
        var calls = 0
        var offline = false
        val fetcher = object : ReleaseHttpFetcher {
            override fun get(url: String): ReleaseHttpResponse {
                calls++
                if (offline) throw IOException("Sin red")
                return ReleaseHttpResponse(
                    code = 200,
                    body = """
                        {
                          "tag_name": "v2.1-b3",
                          "name": "Luz Isla v2.1 (Build 3)",
                          "body": "Mejoras solares y correcciones",
                          "prerelease": false,
                          "draft": false,
                          "published_at": "2026-11-23T12:00:00Z",
                          "html_url": "https://github.com/willljp93/Luz-Isla/releases/tag/v2.1-b3",
                          "assets": [
                            {
                              "name": "LuzIsla-v2.1-b3-release-arm64-v8a.apk",
                              "browser_download_url": "https://github.com/willljp93/Luz-Isla/releases/download/v2.1-b3/LuzIsla-v2.1-b3-release-arm64-v8a.apk",
                              "size": 12345678
                            }
                          ]
                        }
                    """.trimIndent()
                )
            }
        }
        val service = AppUpdateService(prefsRepo, fetcher)

        val first = service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            supportedAbis = listOf("arm64-v8a"),
            force = true
        )
        assertTrue(first is UpdateCheckResult.UpdateAvailable)
        first as UpdateCheckResult.UpdateAvailable
        assertEquals("v2.1-b3", first.latestTag)
        assertEquals(3, first.remoteVersionCode)
        assertTrue(first.preferredApkUrl.endsWith("arm64-v8a.apk"))
        assertEquals(1, calls)

        // Cached within 12h cooldown
        val second = service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            supportedAbis = listOf("arm64-v8a"),
            force = false
        )
        assertTrue(second is UpdateCheckResult.UpdateAvailable)
        assertEquals(1, calls)

        // Forced check while offline preserves cached release URL without throwing
        offline = true
        val third = service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            supportedAbis = listOf("arm64-v8a"),
            force = true
        )
        assertTrue(third is UpdateCheckResult.CheckFailed)
        third as UpdateCheckResult.CheckFailed
        assertEquals("v2.1-b3", third.cachedLatestTag)
        assertTrue(third.cachedReleaseUrl.contains("willljp93/Luz-Isla"))
    }

    @Test
    fun `checkForUpdates handles empty releases cleanly and exposes upcoming channels`() = runTest {
        val fetcher = object : ReleaseHttpFetcher {
            override fun get(url: String): ReleaseHttpResponse {
                return if (url.endsWith("/latest")) {
                    ReleaseHttpResponse(404, """{"message":"Not Found"}""")
                } else {
                    ReleaseHttpResponse(200, "[]")
                }
            }
        }
        val service = AppUpdateService(prefsRepo, fetcher)
        val result = service.checkForUpdates(force = true)
        assertTrue(result is UpdateCheckResult.NoReleasesYet)

        val channels = AppUpdateService.defaultDistributionChannels()
        assertEquals(
            setOf("github", "telegram", "whatsapp", "apklis"),
            channels.filter { it.status == UpdateChannelStatus.ACTIVE }.map { it.id }.toSet()
        )
        assertEquals("https://t.me/Luz_Isla", channels.first { it.id == "telegram" }.url)
        assertEquals(
            "https://whatsapp.com/channel/0029VbDi6cMIyPtYsb8FeR3a",
            channels.first { it.id == "whatsapp" }.url
        )
        assertEquals(
            "https://www.apklis.cu/application/com.threeare.luzisla",
            channels.first { it.id == "apklis" }.url
        )
        assertTrue(
            channels.none { it.status == UpdateChannelStatus.COMING_SOON }
        )
    }

    @Test
    fun `formatReleaseNotesForDisplay strips raw markdown tokens cleanly`() {
        val raw = """
            ### **Luz Isla v2026.11.25.2** (`26112502`)
            - Mejora en **Actualizaciones** y `Configuración JSON`.
            * Revisar [GitHub Releases](https://github.com/willljp93/Luz-Isla/releases)
            ---
            > Nota importante
        """.trimIndent()

        val cleaned = AppUpdateService.formatReleaseNotesForDisplay(raw)
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("`"))
        assertFalse(cleaned.contains("###"))
        assertTrue(cleaned.contains("Luz Isla v2026.11.25.2 (26112502)"))
        assertTrue(cleaned.contains("• Mejora en Actualizaciones y Configuración JSON."))
        assertTrue(cleaned.contains("• Revisar GitHub Releases"))
        assertTrue(cleaned.contains("Nota importante"))
    }

    @Test
    fun `verify identical lower and higher remote version behavior`() {
        val currentVersion = "2026.11.27.3"
        val currentCode = 26112703

        // Identical version should NOT be newer
        assertFalse(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2026.11.27.3-b26112703",
                currentVersionName = currentVersion,
                currentVersionCode = currentCode
            )
        )

        // Lower remote version should NOT be newer
        assertFalse(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2026.11.27.2-b26112702",
                currentVersionName = currentVersion,
                currentVersionCode = currentCode
            )
        )

        // Higher remote version SHOULD be newer
        assertTrue(
            AppUpdateService.isRemoteVersionNewer(
                remoteTag = "v2026.11.27.4-b26112704",
                currentVersionName = currentVersion,
                currentVersionCode = currentCode
            )
        )
    }

    @Test
    fun `detectDeviceAbiTag and status formatting deduplicate versions and recommend device ABI`() {
        assertEquals(
            "arm64-v8a",
            AppUpdateService.detectDeviceAbiTag(listOf("arm64-v8a", "armeabi-v7a"))
        )
        assertEquals(
            "armeabi-v7a",
            AppUpdateService.detectDeviceAbiTag(listOf("armeabi-v7a"))
        )
        assertEquals(
            "universal",
            AppUpdateService.detectDeviceAbiTag(emptyList())
        )
        assertEquals(
            listOf("arm64-v8a", "armeabi-v7a", "universal"),
            AppUpdateService.compatibleAbiTagsForDevice(listOf("arm64-v8a", "armeabi-v7a"))
        )
        assertEquals(
            listOf("armeabi-v7a", "universal"),
            AppUpdateService.compatibleAbiTagsForDevice(listOf("armeabi-v7a"))
        )
        assertEquals(
            "arm64-v8a",
            AppUpdateService.extractApkVariantTag("LuzIsla-v2.1-arm64-v8a.apk", "universal")
        )
        assertEquals(
            "Estás usando la última versión",
            AppUpdateService.formatUpdateStatusForDisplay("Estás usando la última versión (v2026.11.29.3-b26112903)")
        )
        assertEquals(
            "Nueva versión disponible en GitHub",
            AppUpdateService.formatUpdateStatusForDisplay("Nueva versión disponible: v99.0.0")
        )
    }

    @Test
    fun `verify BuildConfig version metadata is present and valid`() {
        assertTrue(BuildConfig.VERSION_NAME.isNotBlank())
        val (date, build) = com.example.domain.version.AppVersionConfig.parseStrictDateBuildVersion(BuildConfig.VERSION_NAME)
        val expectedCode = com.example.domain.version.AppVersionConfig.encodeCompactVersionCode(date, build)
        assertEquals(expectedCode, BuildConfig.VERSION_CODE)
        assertTrue(BuildConfig.VERSION_CODE >= 26120101)
    }

    @Test
    fun `strict version parsing rejects impossible calendar dates and out-of-range builds`() {
        val (parsedDate, parsedBuild) = com.example.domain.version.AppVersionConfig.parseStrictDateBuildVersion("2026.12.01.1")
        assertEquals(java.time.LocalDate.of(2026, 12, 1), parsedDate)
        assertEquals(1, parsedBuild)
        assertEquals(26120101, com.example.domain.version.AppVersionConfig.encodeCompactVersionCode(parsedDate, parsedBuild))

        val invalidSamples = listOf("2026.02.30.1", "2026.13.01.1", "2026.12.01.0", "2026.12.01.100", "2026.12.1.1")
        for (sample in invalidSamples) {
            val threw = try {
                com.example.domain.version.AppVersionConfig.parseStrictDateBuildVersion(sample)
                false
            } catch (_: Exception) {
                true
            }
            assertTrue("Expected failure for invalid version '$sample'", threw)
        }
    }

    @Test
    fun `checkForUpdates respects configurable 12h 24h 48h and manual-only intervals`() = runTest {
        var calls = 0
        val fetcher = object : ReleaseHttpFetcher {
            override fun get(url: String): ReleaseHttpResponse {
                calls++
                return ReleaseHttpResponse(
                    code = 200,
                    body = """
                        {
                          "tag_name": "v2.0-b2",
                          "name": "Luz Isla v2.0",
                          "body": "Versión actual",
                          "prerelease": false,
                          "draft": false,
                          "published_at": "2026-11-23T12:00:00Z",
                          "html_url": "https://github.com/willljp93/Luz-Isla/releases/tag/v2.0-b2",
                          "assets": []
                        }
                    """.trimIndent()
                )
            }
        }
        val service = AppUpdateService(prefsRepo, fetcher)
        val t0 = 1_700_000_000_000L

        // Manual-only (0h) skips network when force = false and nothing cached yet
        prefsRepo.setUpdateCheckIntervalHours(0)
        val manualSkipped = service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            force = false,
            nowMillis = t0
        )
        assertTrue(manualSkipped is UpdateCheckResult.SkippedManualOnly)
        assertEquals(0, calls)

        // Manual trigger (force = true) bypasses manual-only setting and fetches
        val forced = service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            force = true,
            nowMillis = t0
        )
        assertTrue(forced is UpdateCheckResult.UpToDate)
        assertEquals(1, calls)

        // Manual-only after cached result returns cached outcome without network call even after 72h
        val manualCached = service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            force = false,
            nowMillis = t0 + 72L * 3_600_000L
        )
        assertTrue(manualCached is UpdateCheckResult.UpToDate)
        assertEquals(1, calls)

        // 24h interval: 13h elapsed uses cache; 25h elapsed triggers network refresh
        prefsRepo.setUpdateCheckIntervalHours(24)
        service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            force = false,
            nowMillis = t0 + 13L * 3_600_000L
        )
        assertEquals(1, calls)

        service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            force = false,
            nowMillis = t0 + 25L * 3_600_000L
        )
        assertEquals(2, calls)

        // 48h interval: 30h since last check uses cache; 49h refreshes
        prefsRepo.setUpdateCheckIntervalHours(48)
        val t2 = t0 + 25L * 3_600_000L
        service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            force = false,
            nowMillis = t2 + 30L * 3_600_000L
        )
        assertEquals(2, calls)

        service.checkForUpdates(
            currentVersionName = "2.0",
            currentVersionCode = 2,
            force = false,
            nowMillis = t2 + 49L * 3_600_000L
        )
        assertEquals(3, calls)
    }
}
