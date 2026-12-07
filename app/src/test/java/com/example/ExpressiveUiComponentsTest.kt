package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.domain.model.Circuit
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleType
import com.example.domain.model.ThemeMode
import com.example.ui.components.AdaptiveScreenHeader
import com.example.ui.components.AllFavoritesSegmentedSwitch
import com.example.ui.components.MaterialTimePickerModal
import com.example.ui.components.StateNoticeCard
import com.example.ui.components.TimezonePickerDialog
import com.example.ui.screens.circuits.CircuitSelectorDialog
import com.example.ui.screens.circuits.GroupMembersPickerDialog
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.settings.DayNightTimeDialog
import com.example.ui.screens.settings.ExportBundle
import com.example.ui.screens.settings.ExportConfigDialog
import com.example.ui.screens.settings.ModifiedJsonWarningDialog
import com.example.ui.screens.settings.PendingModifiedImportWarning
import com.example.ui.theme.LocalAtmosphericBlurSupported
import com.example.ui.theme.LocalElectricAnimationsEnabled
import com.example.ui.theme.LocalExpressiveMotionEnabled
import com.example.ui.theme.LocalLiteMode
import com.example.ui.theme.LuzIslaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class ExpressiveUiComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun luzIslaThemePropagatesExpressiveMotionPreference() {
        var enableElectric by mutableStateOf(true)
        var liteMode by mutableStateOf(false)
        var observedMotion = false
        var observedElectric = false
        var observedLite = false
        var observedBlur = false

        composeRule.setContent {
            LuzIslaTheme(
                themeMode = ThemeMode.DARK,
                enableElectricAnimations = enableElectric,
                liteMode = liteMode
            ) {
                observedMotion = LocalExpressiveMotionEnabled.current
                observedElectric = LocalElectricAnimationsEnabled.current
                observedLite = LocalLiteMode.current
                observedBlur = LocalAtmosphericBlurSupported.current
                Text("Tema")
            }
        }

        composeRule.waitForIdle()
        assertTrue(observedMotion)
        assertTrue(observedElectric)
        assertFalse(observedLite)

        enableElectric = false
        composeRule.waitForIdle()
        assertTrue(observedMotion)
        assertFalse(observedElectric)

        enableElectric = true
        liteMode = true
        composeRule.waitForIdle()
        assertFalse(observedMotion)
        assertFalse(observedElectric)
        assertTrue(observedLite)
        assertFalse(observedBlur)
    }

    @Test
    fun expressiveFloatingBottomBarMaintainsTouchTargetsAndSelectionOnNarrowScreen() {
        val tabs = listOf(
            NavTabItem(HomeRoute, "Inicio", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavTabItem(CalendarRoute, "Calendario", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_calendar"),
            NavTabItem(CircuitsRoute, "Circuitos", Icons.Filled.Tune, Icons.Outlined.Tune, "nav_circuits"),
            NavTabItem(SettingsRoute, "Ajustes", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
        )
        var selectedRoute by mutableStateOf<Any>(HomeRoute)

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT) {
                Box(modifier = Modifier.width(320.dp)) {
                    ExpressiveFloatingBottomBar(
                        tabs = tabs,
                        isSelected = { it.route == selectedRoute },
                        hasAppUpdateAvailable = true,
                        isDark = false,
                        blurSupported = true,
                        motionEnabled = true,
                        onSelectTab = { selectedRoute = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("main_bottom_bar").assertIsDisplayed()
        tabs.forEach { tab ->
            composeRule.onNodeWithTag(tab.testTag)
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
        }
        composeRule.onNodeWithTag("nav_home").assertIsSelected()
        composeRule.onNodeWithTag("nav_calendar").performClick()
        composeRule.waitForIdle()
        assertEquals(CalendarRoute, selectedRoute)
    }

    @Test
    fun sharedExpressiveComponentsRenderActionsAndSegmentedSwitch() {
        var filterAll by mutableStateOf(true)
        var actionClicked = false

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT) {
                Column {
                    AdaptiveScreenHeader(
                        title = "Circuitos",
                        subtitle = "Gestión local",
                        onNavigateBack = {}
                    )
                    AllFavoritesSegmentedSwitch(
                        allSelected = filterAll,
                        favoritesSelected = !filterAll,
                        onSelectAll = { filterAll = true },
                        onSelectFavorites = { filterAll = false },
                        allTestTag = "seg_all",
                        favoritesTestTag = "seg_fav"
                    )
                    StateNoticeCard(
                        icon = Icons.Filled.Bolt,
                        title = "Sin datos",
                        subtitle = "Sincroniza para actualizar",
                        actionLabel = "Reintentar",
                        onAction = { actionClicked = true },
                        testTag = "notice_card"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_back_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("seg_fav").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.waitForIdle()
        assertFalse(filterAll)

        composeRule.onNodeWithTag("notice_card").assertIsDisplayed()
        composeRule.onNodeWithText("Reintentar").performClick()
        assertTrue(actionClicked)
    }

    @Test
    fun onboardingAdvancesAcrossExpressiveSteps() {
        var finished = false
        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.SYSTEM) {
                OnboardingScreen(
                    initialThemeMode = ThemeMode.SYSTEM,
                    initialDynamicColor = false,
                    initialUseSystemTimezone = true,
                    initialManualTimezoneId = "America/Havana",
                    initialUse24h = false,
                    onThemeChanged = {},
                    onDynamicColorChanged = {},
                    onFinish = { _, _, _ -> finished = true }
                )
            }
        }

        composeRule.onNodeWithText("1. Apariencia de la aplicación").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2. Zona horaria de referencia").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("3. Formato de hora").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_finish_button").performClick()
        assertTrue(finished)
    }

    @Test
    fun expressiveSettingsDialogsAndPickersRenderWithAccessibleTouchTargetsAtCompactWidth() {
        var mode by mutableStateOf("export")

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                Box(modifier = Modifier.width(360.dp)) {
                    when (mode) {
                        "export" -> ExportConfigDialog(
                            bundle = ExportBundle(
                                alphanumericCode = "LUZ1-DEMO1234567890",
                                jsonText = "{}",
                                generatedAtMillis = 1_796_500_000_000L,
                                configVersion = 26120601,
                                configVersionName = "2026.12.06.1"
                            ),
                            use24h = true,
                            zoneId = ZoneId.of("America/Havana"),
                            onCopyCode = {},
                            onShareCode = {},
                            onSaveJson = {},
                            onDismiss = {}
                        )
                        "warning" -> ModifiedJsonWarningDialog(
                            warning = PendingModifiedImportWarning(
                                rawJson = "{}",
                                errorMessage = "La suma SHA-256 no coincide con el contenido."
                            ),
                            onContinueAnyway = {},
                            onCancel = {}
                        )
                        "solar" -> DayNightTimeDialog(
                            isAutoMode = true,
                            isSyncing = false,
                            statusMessage = "Sincronizado",
                            cachedDate = "2026-12-06",
                            initialSunriseMinutes = 6 * 60 + 35,
                            initialSunsetMinutes = 18 * 60 + 20,
                            use24h = false,
                            onSyncNow = {},
                            onSelectAuto = {},
                            onSaveManual = { _, _ -> },
                            onDismiss = {}
                        )
                        "timezone" -> TimezonePickerDialog(
                            currentZoneId = "America/Havana",
                            use24h = false,
                            isUsingSystemTimezone = false,
                            onUseSystemTimezone = {},
                            onSelect = {},
                            onDismiss = {}
                        )
                        "time" -> MaterialTimePickerModal(
                            title = "Hora de inicio",
                            initialHour = 8,
                            initialMinute = 30,
                            use24h = true,
                            onDismiss = {},
                            onConfirm = { _, _ -> }
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("export_config_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Exportación generada").assertIsDisplayed()
        composeRule.onNodeWithText("Guardar archivo JSON").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Cerrar").assertHeightIsAtLeast(48.dp)

        composeRule.runOnIdle { mode = "warning" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("modified_json_warning_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("modified_json_confirm_anyway_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("modified_json_cancel_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)

        composeRule.runOnIdle { mode = "solar" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("day_night_time_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("solar_dialog_sync_now_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("solar_dialog_confirm_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)

        composeRule.runOnIdle { mode = "timezone" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("timezone_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("tz_use_system_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("tz_dialog_apply_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("tz_cancel_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)

        composeRule.runOnIdle { mode = "time" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("time_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Aceptar").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Cancelar").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun expressiveCircuitSelectorAndGroupMembersPickerRenderWithAccessibleTouchTargets() {
        val circuits = listOf(
            Circuit(
                code = "A210",
                customName = "Centro",
                comment = "Nueva Gerona",
                groupId = "g1",
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                isFavorite = true,
                isPrimaryHome = true,
                displayOrder = 0,
                createdAt = 1L,
                updatedAt = 1L
            ),
            Circuit(
                code = "A220",
                customName = "Sierra Caballos",
                comment = "Subestación",
                groupId = null,
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                isFavorite = false,
                isPrimaryHome = false,
                displayOrder = 1,
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        val group = ScheduleGroup(
            id = "g1",
            name = "Grupo 1",
            description = "Rotación A",
            serviceDurationMinutes = 240,
            outageDurationMinutes = 720,
            referenceEpochMillis = 0L,
            phaseOffsetMinutes = 0,
            isActive = true,
            memberCodes = listOf("A210")
        )
        val cycle = RotationCycle(
            id = "c1",
            name = "Ciclo 4x12",
            description = "",
            serviceDurationMinutes = 240,
            outageDurationMinutes = 720,
            referenceEpochMillis = 0L,
            orderedGroupIds = listOf("g1"),
            isActive = true
        )

        var showMembersPicker by mutableStateOf(true)
        var pickedCode = ""

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Box(modifier = Modifier.width(360.dp)) {
                    if (showMembersPicker) {
                        GroupMembersPickerDialog(
                            groupName = "Grupo 1",
                            allCircuits = circuits,
                            initialSelectedCodes = setOf("A210"),
                            currentGroupId = "g1",
                            targetCycleId = "c1",
                            groups = listOf(group),
                            cycles = listOf(cycle),
                            onDismiss = {},
                            onConfirm = {}
                        )
                    } else {
                        CircuitSelectorDialog(
                            title = "Elegir circuito",
                            circuits = circuits,
                            selectedCode = "A210",
                            onSelect = { pickedCode = it },
                            onDismiss = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Circuitos de Grupo 1").assertIsDisplayed()
        composeRule.onNodeWithText("Ciclo: Ciclo 4x12").assertIsDisplayed()
        composeRule.onNodeWithText("Aplicar (1)").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Cancelar").assertHeightIsAtLeast(48.dp)

        composeRule.runOnIdle { showMembersPicker = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Elegir circuito").assertIsDisplayed()
        composeRule.onNodeWithText("Cerrar").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("A220 – Sierra Caballos").performClick()
        assertEquals("A220", pickedCode)
    }
}
