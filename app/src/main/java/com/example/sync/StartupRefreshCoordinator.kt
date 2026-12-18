package com.example.sync

import android.content.Context
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.notifications.ScheduleNotificationManager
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
 * Coordinates independent startup and reconnect refresh checks for each enabled data source.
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
        prefsRepo.ensureMigrated()
        val prefs = prefsRepo.getSnapshot()

        // 1. JSON source: ALWAYS check on app open when autoSyncEnabled is on.
        val shouldSyncJsonOnStartup = prefs.autoSyncEnabled && prefs.syncUrl.isNotBlank()
        val jsonOutcome = if (shouldSyncJsonOnStartup) {
            runConfigSync(prefs.syncUrl)
        } else {
            prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_CONFIG)
            null
        }

        // 2. Solar times (Nueva Gerona): check on app open when autoSolarSyncEnabled is true & today's cache missing.
        val solarOutcome = if (prefs.autoSolarSyncEnabled) {
            runSolarSync(zoneId = zoneId, today = today, nowMillis = nowMillis)
        } else {
            prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_SOLAR)
            SolarSyncOutcome.SkippedManualMode(
                sunriseMinutes = prefs.sunriseMinutes,
                sunsetMinutes = prefs.sunsetMinutes
            )
        }

        // 3. GitHub Releases updates: ALWAYS check on app open when notifyAppUpdates is enabled.
        val updateResult = if (prefs.notifyAppUpdates) {
            runUpdateCheck(nowMillis = nowMillis, ignoreIntervalGate = true)
        } else {
            prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_UPDATE)
            UpdateCheckResult.SkippedManualOnly(prefs.latestKnownTag)
        }

        // 4. Refresh cached Lite changelog gently without blocking startup on network errors.
        runCatching {
            ChangelogSyncService(prefsRepo, releaseFetcher).getOrFetchLiteChangelog(forceRefresh = false)
        }

        // Surface offline banner if any active source failed offline and enqueue background reconnect retry.
        val anyNetworkFailure = (jsonOutcome is SyncOutcome.Failure &&
            (jsonOutcome.errorType == SyncErrorType.NETWORK_ERROR || jsonOutcome.errorType == SyncErrorType.HTTP_ERROR)) ||
            (shouldSyncJsonOnStartup.not() &&
                (solarOutcome is SolarSyncOutcome.OfflineFallback || updateResult is UpdateCheckResult.CheckFailed))

        if (anyNetworkFailure) {
            prefsRepo.markSyncFailureNow(nowMillis)
        }

        if (prefsRepo.getSnapshot().pendingRetrySources.isNotEmpty()) {
            SyncReconnectScheduler.enqueueConnectedRetry(appContext)
        }

        StartupRefreshReport(
            jsonOutcome = jsonOutcome,
            jsonSkipped = !shouldSyncJsonOnStartup,
            solarOutcome = solarOutcome,
            updateResult = updateResult
        )
    }

    suspend fun retryPendingSources(
        zoneId: ZoneId,
        today: LocalDate = LocalDate.now(zoneId),
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean = withContext(Dispatchers.IO) {
        prefsRepo.ensureMigrated()
        val prefs = prefsRepo.getSnapshot()
        val pending = prefs.pendingRetrySources
        if (pending.isEmpty()) return@withContext true

        if (UserPreferencesRepository.RETRY_SOURCE_CONFIG in pending) {
            if (prefs.autoSyncEnabled && prefs.syncUrl.isNotBlank()) {
                runConfigSync(prefs.syncUrl)
            } else {
                prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_CONFIG)
            }
        }

        if (UserPreferencesRepository.RETRY_SOURCE_SOLAR in pending) {
            if (prefs.autoSolarSyncEnabled) {
                runSolarSync(zoneId = zoneId, today = today, nowMillis = nowMillis)
            } else {
                prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_SOLAR)
            }
        }

        if (UserPreferencesRepository.RETRY_SOURCE_UPDATE in pending) {
            if (prefs.notifyAppUpdates) {
                runUpdateCheck(nowMillis = nowMillis, ignoreIntervalGate = true)
            } else {
                prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_UPDATE)
            }
        }

        prefsRepo.getSnapshot().pendingRetrySources.isEmpty()
    }

    private suspend fun runConfigSync(url: String): SyncOutcome {
        val outcome = HttpsSyncManager(
            repository = repository,
            prefsRepo = prefsRepo,
            client = syncClient,
            appContext = appContext
        ).syncFromUrl(url, forceApply = false)

        if (outcome is SyncOutcome.Updated) {
            val summary = outcome.changeSummary
            if (summary != null && summary.hasMaterialChanges) {
                ScheduleNotificationManager.notifyNewForecastIfNeeded(
                    context = appContext,
                    prefsRepo = prefsRepo,
                    summary = summary,
                    circuitCount = outcome.circuitCount
                )
            }
        }
        return outcome
    }

    private suspend fun runSolarSync(
        zoneId: ZoneId,
        today: LocalDate,
        nowMillis: Long
    ): SolarSyncOutcome {
        val outcome = SunriseSunsetService(prefsRepo, solarFetcher)
            .syncIfNeeded(zoneId = zoneId, today = today, force = false)
        when {
            outcome is SolarSyncOutcome.SyncedFromNetwork && outcome.isNewDay && outcome.timesChanged ->
                prefsRepo.triggerPendingSolarBanner(nowMillis)
            outcome is SolarSyncOutcome.UsedTodayCache ->
                prefsRepo.clearPendingSolarBanner()
        }
        return outcome
    }

    private suspend fun runUpdateCheck(
        nowMillis: Long,
        ignoreIntervalGate: Boolean
    ): UpdateCheckResult {
        val updateResult = AppUpdateService(prefsRepo, releaseFetcher)
            .checkForUpdates(force = false, nowMillis = nowMillis, ignoreIntervalGate = ignoreIntervalGate)
        AppUpdateService.notifyIfNewVersionFound(appContext, prefsRepo, updateResult)
        return updateResult
    }
}
