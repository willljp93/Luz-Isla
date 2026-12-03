package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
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
                com.example.widget.WidgetUpdateHelper.refreshAllWidgets(applicationContext)
            }
        }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

            override fun onActivityStarted(activity: Activity) {
                startedActivityIds.add(System.identityHashCode(activity))
                LauncherIconManager.setAppInForeground(true)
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
                }
            }
        })
    }
}
