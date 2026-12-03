package com.example.sync

import android.content.Context
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.time.LocalDate
import java.time.ZoneId

data class StartupRefreshReport(
    val jsonOutcome: SyncOutcome?,
    val jsonSkipped: Boolean,
    val solarOutcome: SolarSyncOutcome,
    val updateResult: UpdateCheckResult
)

/**
 * Coordinates independent startup refresh checks for each external data source
 * strictly according to that source's own preferences, cache validity, and interval.
 */
class StartupRefreshCoordinator(
    private val appContext: Context,
    private val repository: LuzIslaRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val syncClient: OkHttpClient = HttpsSyncManager.defaultClient(),
    private val solarFetcher: SolarHttpFetcher = OkHttpSolarFetcher(),
    private val releaseFetcher: ReleaseHttpFetcher = OkHttpReleaseFetcher()
) {
    suspend fun refreshOnStartup(
        zoneId: ZoneId,
        today: LocalDate = LocalDate.now(zoneId),
        nowMillis: Long = System.currentTimeMillis()
    ): StartupRefreshReport = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.getSnapshot()

        // 1. JSON source: only fetch at startup when auto-sync is enabled AND frequency is "Al abrir la app" (0h).
        // Intervals of 1h and 24h are managed periodically by ForecastSyncWorker.
        val shouldSyncJsonOnStartup = prefs.autoSyncEnabled &&
            prefs.syncIntervalHours == 0 &&
            prefs.syncUrl.isNotBlank()

        val jsonOutcome = if (shouldSyncJsonOnStartup) {
            HttpsSyncManager(
                repository = repository,
                prefsRepo = prefsRepo,
                client = syncClient,
                appContext = appContext
            ).syncFromUrl(prefs.syncUrl, forceApply = false)
        } else {
            null
        }

        // 2. Solar times (Nueva Gerona): only fetches if autoSolarSyncEnabled is true AND today's cache is missing/stale.
        val solarOutcome = SunriseSunsetService(prefsRepo, solarFetcher)
            .syncIfNeeded(zoneId = zoneId, today = today, force = false)

        // 3. GitHub Releases updates: respects prefs.updateCheckIntervalHours (12h, 24h, 48h, or 0 = manual only).
        val updateResult = AppUpdateService(prefsRepo, releaseFetcher)
            .checkForUpdates(force = false, nowMillis = nowMillis)
        AppUpdateService.notifyIfNewVersionFound(appContext, prefsRepo, updateResult)

        // 4. Refresh cached Lite changelog gently without blocking startup on network errors.
        runCatching {
            ChangelogSyncService(prefsRepo, releaseFetcher).getOrFetchLiteChangelog(forceRefresh = false)
        }

        StartupRefreshReport(
            jsonOutcome = jsonOutcome,
            jsonSkipped = !shouldSyncJsonOnStartup,
            solarOutcome = solarOutcome,
            updateResult = updateResult
        )
    }
}
