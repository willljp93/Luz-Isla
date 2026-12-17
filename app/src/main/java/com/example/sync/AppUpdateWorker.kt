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
import java.util.concurrent.TimeUnit

class AppUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UserPreferencesRepository(applicationContext)
        prefsRepo.ensureMigrated()
        val prefs = prefsRepo.getSnapshot()
        if (!prefs.notifyAppUpdates) {
            prefsRepo.clearSourcePendingRetry(UserPreferencesRepository.RETRY_SOURCE_UPDATE)
            return Result.success()
        }

        val service = AppUpdateService(prefsRepo)
        val result = service.checkForUpdates(force = true)
        AppUpdateService.notifyIfNewVersionFound(applicationContext, prefsRepo, result)

        return when (result) {
            is UpdateCheckResult.CheckFailed -> Result.retry()
            else -> Result.success()
        }
    }

    companion object {
        internal const val WORK_NAME = "luz_isla_periodic_app_update_check"

        fun schedule(context: Context, enabled: Boolean, intervalHours: Int) {
            val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
            val normalized = UserPreferencesRepository.normalizeUpdateCheckInterval(intervalHours)
            if (!enabled || normalized <= 0) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(
                normalized.toLong(),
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
