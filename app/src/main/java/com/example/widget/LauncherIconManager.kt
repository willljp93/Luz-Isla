package com.example.widget

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.VisibleForTesting
import com.example.domain.model.ScheduledState

object LauncherIconManager {

    private const val ALIAS_DEFAULT = "com.example.LauncherDefault"
    private const val ALIAS_SERVICE = "com.example.LauncherService"
    private const val ALIAS_OUTAGE = "com.example.LauncherOutage"

    private val lock = Any()

    @Volatile
    private var appInForeground: Boolean = false

    @Volatile
    private var pendingSync: Pair<Boolean, ScheduledState?>? = null

    fun setAppInForeground(inForeground: Boolean) {
        appInForeground = inForeground
    }

    fun isAppInForeground(): Boolean = appInForeground

    fun hasPendingSync(): Boolean = pendingSync != null

    @VisibleForTesting
    fun resetForTests() {
        synchronized(lock) {
            appInForeground = false
            pendingSync = null
        }
    }

    fun syncLauncherIcon(
        context: Context,
        dynamicEnabled: Boolean,
        primaryHomeState: ScheduledState?
    ) {
        val targetAlias = resolveTargetAlias(dynamicEnabled, primaryHomeState)
        synchronized(lock) {
            if (isAliasStateAlreadyApplied(context, targetAlias)) {
                pendingSync = null
                return
            }
            if (appInForeground) {
                pendingSync = dynamicEnabled to primaryHomeState
                return
            }
            pendingSync = null
        }
        applyLauncherAlias(context, targetAlias)
    }

    fun flushPendingIfBackground(context: Context) {
        val targetAlias: String = synchronized(lock) {
            if (appInForeground) return
            val pending = pendingSync ?: return
            pendingSync = null
            resolveTargetAlias(pending.first, pending.second)
        }
        if (!isAliasStateAlreadyApplied(context, targetAlias)) {
            applyLauncherAlias(context, targetAlias)
        }
    }

    private fun resolveTargetAlias(
        dynamicEnabled: Boolean,
        primaryHomeState: ScheduledState?
    ): String = when {
        !dynamicEnabled -> ALIAS_DEFAULT
        primaryHomeState == ScheduledState.SERVICE_SCHEDULED -> ALIAS_SERVICE
        primaryHomeState == ScheduledState.OUTAGE_SCHEDULED -> ALIAS_OUTAGE
        else -> ALIAS_DEFAULT
    }

    private fun isAliasStateAlreadyApplied(context: Context, targetAlias: String): Boolean {
        val pm = context.packageManager
        val aliases = listOf(ALIAS_DEFAULT, ALIAS_SERVICE, ALIAS_OUTAGE)
        return runCatching {
            aliases.all { aliasName ->
                val cn = ComponentName(context.packageName, aliasName)
                val desiredState = if (aliasName == targetAlias) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                pm.getComponentEnabledSetting(cn) == desiredState
            }
        }.getOrDefault(false)
    }

    private fun applyLauncherAlias(context: Context, targetAlias: String) {
        val pm = context.packageManager
        val aliases = listOf(ALIAS_DEFAULT, ALIAS_SERVICE, ALIAS_OUTAGE)
        // Enable the target alias first so there is never an instant without an active launcher entry
        val orderedAliases = listOf(targetAlias) + aliases.filter { it != targetAlias }
        runCatching {
            orderedAliases.forEach { aliasName ->
                val cn = ComponentName(context.packageName, aliasName)
                val desiredState = if (aliasName == targetAlias) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                if (pm.getComponentEnabledSetting(cn) != desiredState) {
                    pm.setComponentEnabledSetting(
                        cn,
                        desiredState,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
