package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.sync.AppUpdateWorker
import com.example.sync.ForecastSyncWorker
import com.example.sync.SolarSyncWorker
import com.example.sync.StartupRefreshCoordinator
import com.example.sync.SyncReconnectScheduler
import com.example.widget.LauncherIconManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LuzIslaApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val startedActivityIds = linkedSetOf<Int>()

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            runCatching {
                val prefsRepo = UserPreferencesRepository(applicationContext)
                prefsRepo.ensureMigrated()
                val prefs = prefsRepo.getSnapshot()
                ForecastSyncWorker.schedule(
                    context = applicationContext,
                    enabled = prefs.autoSyncEnabled && prefs.syncUrl.isNotBlank(),
                    intervalHours = prefs.syncIntervalHours
                )
                SolarSyncWorker.schedule(
                    context = applicationContext,
                    enabled = prefs.autoSolarSyncEnabled
                )
                AppUpdateWorker.schedule(
                    context = applicationContext,
                    enabled = prefs.notifyAppUpdates,
                    intervalHours = prefs.updateCheckIntervalHours
                )
                com.example.widget.WidgetUpdateHelper.refreshAllWidgets(applicationContext)
            }
        }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

            override fun onActivityStarted(activity: Activity) {
                startedActivityIds.add(System.identityHashCode(activity))
                LauncherIconManager.setAppInForeground(true)
                SyncReconnectScheduler.registerForegroundObserver(applicationContext) {
                    val prefsRepo = UserPreferencesRepository(applicationContext)
                    val db = AppDatabase.getInstance(applicationContext)
                    val repository = LuzIslaRepository(db, prefsRepo)
                    val prefs = prefsRepo.getSnapshot()
                    if (prefs.pendingRetrySources.isNotEmpty()) {
                        val zoneId = ScheduleEngine.effectiveZone(prefs.useSystemTimezone, prefs.manualTimezoneId)
                        StartupRefreshCoordinator(applicationContext, repository, prefsRepo)
                            .retryPendingSources(zoneId = zoneId)
                    }
                }
            }

            override fun onActivityResumed(activity: Activity) {
                startedActivityIds.add(System.identityHashCode(activity))
                LauncherIconManager.setAppInForeground(true)
            }

            override fun onActivityPaused(activity: Activity) = Unit

            override fun onActivityStopped(activity: Activity) {
                startedActivityIds.remove(System.identityHashCode(activity))
                if (startedActivityIds.isEmpty() && !activity.isChangingConfigurations) {
                    LauncherIconManager.setAppInForeground(false)
                    SyncReconnectScheduler.unregisterForegroundObserver(applicationContext)
                    appScope.launch {
                        LauncherIconManager.flushPendingIfBackground(applicationContext)
                    }
                }
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

            override fun onActivityDestroyed(activity: Activity) {
                startedActivityIds.remove(System.identityHashCode(activity))
                if (startedActivityIds.isEmpty() && !activity.isChangingConfigurations) {
                    LauncherIconManager.setAppInForeground(false)
                    SyncReconnectScheduler.unregisterForegroundObserver(applicationContext)
                }
            }
        })
    }
}
