package com.example.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SyncRetryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val repository = LuzIslaRepository(db, prefsRepo)
        val prefs = prefsRepo.getSnapshot()
        if (prefs.pendingRetrySources.isEmpty()) return Result.success()

        val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
        val allCleared = StartupRefreshCoordinator(
            appContext = applicationContext,
            repository = repository,
            prefsRepo = prefsRepo
        ).retryPendingSources(zoneId = zoneId)

        return if (allCleared) Result.success() else Result.retry()
    }
}

object SyncReconnectScheduler {
    internal const val RETRY_WORK_NAME = "luz_isla_reconnect_retry"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var registeredCallback: ConnectivityManager.NetworkCallback? = null
    private var debounceRetryJob: Job? = null
    @Volatile
    private var sawNetworkLost = false

    fun enqueueConnectedRetry(context: Context) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SyncRetryWorker>()
            .setConstraints(constraints)
            .build()
        wm.enqueueUniqueWork(
            RETRY_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun registerForegroundObserver(
        context: Context,
        onReconnect: suspend () -> Unit
    ) {
        if (registeredCallback != null) return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                sawNetworkLost = true
            }

            override fun onAvailable(network: Network) {
                val caps = runCatching { cm.getNetworkCapabilities(network) }.getOrNull()
                val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                if (!hasInternet) return

                debounceRetryJob?.cancel()
                debounceRetryJob = scope.launch {
                    delay(1_200L)
                    val prefs = UserPreferencesRepository(context.applicationContext).getSnapshot()
                    if (sawNetworkLost || prefs.pendingRetrySources.isNotEmpty()) {
                        sawNetworkLost = false
                        runCatching { onReconnect() }
                    }
                }
            }
        }
        val registered = runCatching {
            cm.registerDefaultNetworkCallback(callback)
            true
        }.getOrDefault(false)
        if (registered) {
            registeredCallback = callback
        }
    }

    fun unregisterForegroundObserver(context: Context) {
        val callback = registeredCallback ?: return
        registeredCallback = null
        debounceRetryJob?.cancel()
        debounceRetryJob = null
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching { cm.unregisterNetworkCallback(callback) }
    }
}
