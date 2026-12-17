package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class PrimaryFavoriteWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        triggerAsyncRefresh(context, schedulePeriodic = true)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        triggerAsyncRefresh(context, schedulePeriodic = false)
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        super.onRestored(context, oldWidgetIds, newWidgetIds)
        handleWidgetRestored(context, oldWidgetIds, newWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        handleWidgetDeleted(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action == WidgetUpdateHelper.ACTION_WIDGET_REFRESH ||
            action == Intent.ACTION_CONFIGURATION_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AppWidgetManager.ACTION_APPWIDGET_RESTORED
        ) {
            triggerAsyncRefresh(context, schedulePeriodic = false)
        }
    }
}

class ConfigurableCircuitWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        triggerAsyncRefresh(context, schedulePeriodic = true)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        triggerAsyncRefresh(context, schedulePeriodic = false)
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        super.onRestored(context, oldWidgetIds, newWidgetIds)
        handleWidgetRestored(context, oldWidgetIds, newWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        handleWidgetDeleted(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action == WidgetUpdateHelper.ACTION_WIDGET_REFRESH ||
            action == Intent.ACTION_CONFIGURATION_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AppWidgetManager.ACTION_APPWIDGET_RESTORED
        ) {
            triggerAsyncRefresh(context, schedulePeriodic = false)
        }
    }
}

class FavoritesSummaryWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        triggerAsyncRefresh(context, schedulePeriodic = true)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        triggerAsyncRefresh(context, schedulePeriodic = false)
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        super.onRestored(context, oldWidgetIds, newWidgetIds)
        handleWidgetRestored(context, oldWidgetIds, newWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        handleWidgetDeleted(context, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action == WidgetUpdateHelper.ACTION_WIDGET_REFRESH ||
            action == Intent.ACTION_CONFIGURATION_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AppWidgetManager.ACTION_APPWIDGET_RESTORED
        ) {
            triggerAsyncRefresh(context, schedulePeriodic = false)
        }
    }
}

private fun AppWidgetProvider.handleWidgetRestored(
    context: Context,
    oldWidgetIds: IntArray,
    newWidgetIds: IntArray
) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            runCatching {
                val prefsRepo = UserPreferencesRepository(context)
                val snapshot = prefsRepo.getSnapshot()
                for (i in oldWidgetIds.indices) {
                    if (i >= newWidgetIds.size) break
                    val oldId = oldWidgetIds[i]
                    val newId = newWidgetIds[i]
                    snapshot.widgetCircuitMap[oldId]?.let { code ->
                        prefsRepo.setWidgetCircuit(newId, code)
                    }
                    snapshot.widgetStyleMap[oldId]?.let { style ->
                        prefsRepo.setWidgetInstanceStyle(newId, style)
                    }
                    snapshot.widgetConfigMap[oldId]?.let { instanceCfg ->
                        prefsRepo.setWidgetInstanceConfig(newId, instanceCfg)
                    }
                }
                prefsRepo.removeWidgetCircuits(oldWidgetIds)
            }
            runCatching {
                WidgetUpdateHelper.refreshAllWidgets(context)
            }
            runCatching {
                WidgetRefreshWorker.ensureScheduled(context)
            }
        } finally {
            pending.finish()
        }
    }
}

private fun AppWidgetProvider.handleWidgetDeleted(
    context: Context,
    appWidgetIds: IntArray
) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            runCatching {
                UserPreferencesRepository(context).removeWidgetCircuits(appWidgetIds)
            }
        } finally {
            pending.finish()
        }
    }
}

private fun AppWidgetProvider.triggerAsyncRefresh(context: Context, schedulePeriodic: Boolean) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            runCatching {
                WidgetUpdateHelper.refreshAllWidgets(context)
            }
            if (schedulePeriodic) {
                runCatching {
                    WidgetRefreshWorker.ensureScheduled(context)
                }
            }
        } finally {
            pending.finish()
        }
    }
}

class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        runCatching {
            WidgetUpdateHelper.refreshAllWidgets(applicationContext)
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "luz_isla_widget_refresh"

        fun ensureScheduled(context: Context) {
            val req = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
