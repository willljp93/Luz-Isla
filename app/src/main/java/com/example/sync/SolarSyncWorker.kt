package com.example.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.preferences.UserPreferencesRepository
import com.example.domain.engine.ScheduleEngine
import java.util.concurrent.TimeUnit

class SolarSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UserPreferencesRepository(applicationContext)
        prefsRepo.ensureMigrated()
        val prefs = prefsRepo.getSnapshot()
        if (!prefs.autoSolarSyncEnabled) {
            prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_SOLAR)
            return Result.success()
        }

        val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
        val outcome = SunriseSunsetService(prefsRepo).syncIfNeeded(zoneId = zoneId, force = false)
        if (outcome is SolarSyncOutcome.SyncedFromNetwork && outcome.isNewDay && outcome.timesChanged) {
            prefsRepo.triggerPendingSolarBanner()
        }
        return when (outcome) {
            is SolarSyncOutcome.OfflineFallback -> Result.retry()
            else -> Result.success()
        }
    }

    companion object {
        internal const val WORK_NAME = "luz_isla_periodic_solar_sync"
        private const val INTERVAL_HOURS = 24L

        fun schedule(context: Context, enabled: Boolean) {
            val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<SolarSyncWorker>(
                INTERVAL_HOURS,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
