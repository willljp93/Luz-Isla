package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.ScheduledState
import com.example.widget.LauncherIconManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LauncherIconManagerTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        LauncherIconManager.resetForTests()
        val pm = context.packageManager
        pm.setComponentEnabledSetting(
            ComponentName(context.packageName, "com.example.LauncherDefault"),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        pm.setComponentEnabledSetting(
            ComponentName(context.packageName, "com.example.LauncherService"),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        pm.setComponentEnabledSetting(
            ComponentName(context.packageName, "com.example.LauncherOutage"),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }

    @After
    fun tearDown() {
        LauncherIconManager.resetForTests()
    }

    @Test
    fun `launcher icon changes are deferred while app is in foreground and flushed on exit`() {
        val pm = context.packageManager
        val cnDefault = ComponentName(context.packageName, "com.example.LauncherDefault")
        val cnService = ComponentName(context.packageName, "com.example.LauncherService")
        val cnOutage = ComponentName(context.packageName, "com.example.LauncherOutage")

        // Simulate user inside the app when home circuit state flips from service to outage
        LauncherIconManager.setAppInForeground(true)
        LauncherIconManager.syncLauncherIcon(context, dynamicEnabled = true, primaryHomeState = ScheduledState.SERVICE_SCHEDULED)
        assertTrue(LauncherIconManager.hasPendingSync())
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(cnDefault))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, pm.getComponentEnabledSetting(cnService))

        LauncherIconManager.syncLauncherIcon(context, dynamicEnabled = true, primaryHomeState = ScheduledState.OUTAGE_SCHEDULED)
        assertTrue(LauncherIconManager.hasPendingSync())
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(cnDefault))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, pm.getComponentEnabledSetting(cnOutage))

        // Leaving app to background flushes the latest target alias safely
        LauncherIconManager.setAppInForeground(false)
        LauncherIconManager.flushPendingIfBackground(context)

        assertFalse(LauncherIconManager.hasPendingSync())
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(cnOutage))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, pm.getComponentEnabledSetting(cnDefault))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, pm.getComponentEnabledSetting(cnService))
    }

    @Test
    fun `background sync updates launcher icon immediately when app is not foreground`() {
        val pm = context.packageManager
        val cnDefault = ComponentName(context.packageName, "com.example.LauncherDefault")
        val cnService = ComponentName(context.packageName, "com.example.LauncherService")
        val cnOutage = ComponentName(context.packageName, "com.example.LauncherOutage")

        LauncherIconManager.setAppInForeground(false)
        LauncherIconManager.syncLauncherIcon(context, dynamicEnabled = true, primaryHomeState = ScheduledState.SERVICE_SCHEDULED)

        assertFalse(LauncherIconManager.hasPendingSync())
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, pm.getComponentEnabledSetting(cnService))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, pm.getComponentEnabledSetting(cnDefault))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, pm.getComponentEnabledSetting(cnOutage))
    }
}
