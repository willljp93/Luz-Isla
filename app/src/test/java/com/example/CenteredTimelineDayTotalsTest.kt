package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.FixedScheduleRule
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.model.ThemeMode
import com.example.ui.components.CircuitDetailBottomSheet
import com.example.ui.screens.calendar.CalendarScreen
import com.example.ui.screens.calendar.CalendarViewModel
import com.example.ui.theme.LuzIslaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h900dp")
class CenteredTimelineDayTotalsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var storeScope: CoroutineScope
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var repository: LuzIslaRepository
    private val viewModelStores = mutableListOf<androidx.lifecycle.ViewModelStore>()

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { tmpFolder.newFile("centered_totals_${System.nanoTime()}.preferences_pb") }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        repository = LuzIslaRepository(db, prefsRepo)
    }

    @After
    fun tearDown() {
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()
        storeScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    private fun dayMask(dayOfWeekValue: Int): Int = 1 shl (dayOfWeekValue - 1)

    @Test
    fun `circuit detail sheet keeps 24h day totals when center timeline on now is enabled`() {
        val zone = ScheduleEngine.HAVANA_ZONE
        val today = LocalDate.of(2026, 12, 3)
        val todayBit = dayMask(today.dayOfWeek.value)
        val otherDaysMask = 0b1111111 and todayBit.inv()

        val circuit = Circuit(
            code = "A220",
            customName = "Circuito A220",
            scheduleType = ScheduleType.FIXED,
            isActive = true
        )
        // Today (00:00–24:00): 12:00–17:00 = 5h service, 19h outage.
        // Other days: 00:00–24:00 = 24h service.
        // At 14:00 today, ±12h window [02:00 today .. 02:00 tomorrow] would sum to 7h / 17h!
        val snapshot = ScheduleSnapshot(
            circuits = listOf(circuit),
            groups = emptyList(),
            cycles = emptyList(),
            fixedRules = listOf(
                FixedScheduleRule(
                    id = "rule_today",
                    circuitCode = "A220",
                    daysOfWeekMask = todayBit,
                    startMinuteOfDay = 12 * 60,
                    endMinuteOfDay = 17 * 60
                ),
                FixedScheduleRule(
                    id = "rule_other",
                    circuitCode = "A220",
                    daysOfWeekMask = otherDaysMask,
                    startMinuteOfDay = 0,
                    endMinuteOfDay = 24 * 60
                )
            ),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )

        val nowInstant = today.atTime(14, 0).atZone(zone).toInstant()
        val evaluation = ScheduleEngine.evaluateCircuit(circuit, snapshot, nowInstant, zone)
        val (wStart, wEnd) = ScheduleEngine.centeredWindowBounds(nowInstant.toEpochMilli())
        val centeredSummary = ScheduleEngine.summarizeTimelineDurations(
            ScheduleEngine.buildTimelineForRange(
                circuitCode = "A220",
                snapshot = snapshot,
                rangeStartMillis = wStart,
                rangeEndMillis = wEnd,
                zoneId = zone
            )
        )
        assertEquals("7h", ScheduleEngine.formatDurationHuman(centeredSummary.serviceMillis))

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                CircuitDetailBottomSheet(
                    evaluation = evaluation,
                    snapshot = snapshot,
                    nowMillis = nowInstant.toEpochMilli(),
                    use24h = false,
                    zoneId = zone,
                    enableElectricAnimations = false,
                    centerTimelineOnNow = true,
                    onDismiss = {},
                    onToggleFavorite = {},
                    onSetPrimaryHome = {},
                    onShareText = {},
                    onOpenInCalendar = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("detail_day_hours_summary").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("detail_day_hours_summary")) and hasText("Totales del día (24h)")
        ).assertIsDisplayed()
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("detail_day_hours_summary")) and hasText("5h")
        ).assertIsDisplayed()
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("detail_day_hours_summary")) and hasText("19h")
        ).assertIsDisplayed()
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("detail_day_hours_summary")) and hasText("7h")
        ).assertDoesNotExist()
    }

    @Test
    fun `calendar screen uses full 24h day segments for totals when center timeline on now is enabled`() {
        val zone = ScheduleEngine.HAVANA_ZONE
        val nowMillis = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val todayBit = dayMask(today.dayOfWeek.value)
        val otherDaysMask = 0b1111111 and todayBit.inv()

        runBlocking<Unit> {
            prefsRepo.setTimezonePreference(useSystem = false, manualTimezoneId = zone.id)
            prefsRepo.setCenterTimelineOnNow(true)
            prefsRepo.setEnableElectricAnimations(false)
            repository.upsertCircuit(
                Circuit(
                    code = "A220",
                    customName = "Circuito A220",
                    scheduleType = ScheduleType.FIXED,
                    isActive = true,
                    isPrimaryHome = true
                )
            )
            repository.upsertFixedRule(
                FixedScheduleRule(
                    id = "cal_rule_today",
                    circuitCode = "A220",
                    daysOfWeekMask = todayBit,
                    startMinuteOfDay = 12 * 60,
                    endMinuteOfDay = 17 * 60
                )
            )
            repository.upsertFixedRule(
                FixedScheduleRule(
                    id = "cal_rule_other",
                    circuitCode = "A220",
                    daysOfWeekMask = otherDaysMask,
                    startMinuteOfDay = 0,
                    endMinuteOfDay = 24 * 60
                )
            )
        }

        val vmStore = androidx.lifecycle.ViewModelStore()
        viewModelStores += vmStore
        val viewModel = androidx.lifecycle.ViewModelProvider(
            vmStore,
            CalendarViewModel.Factory(repository, prefsRepo)
        )[CalendarViewModel::class.java]
        viewModel.selectDate(today)
        val loadedState = runBlocking {
            withTimeout(10_000) {
                viewModel.uiState.first { !it.isLoading && it.circuitTimelines.isNotEmpty() && it.selectedDate == today && it.centerTimelineOnNow }
            }
        }
        assertTrue(loadedState.centerTimelineOnNow)
        assertNotNull(loadedState.windowStartMillis)
        assertNotNull(loadedState.windowEndMillis)

        val row = loadedState.circuitTimelines.first { it.circuit.code == "A220" }
        val fullDaySummary = ScheduleEngine.summarizeTimelineDurations(row.fullDaySegments)
        assertEquals("5h", ScheduleEngine.formatDurationHuman(fullDaySummary.serviceMillis))
        assertEquals("19h", ScheduleEngine.formatDurationHuman(fullDaySummary.outageMillis))

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                CalendarScreen(viewModel = viewModel)
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_mode_by_circuit").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_lazy_column")
            .performScrollToNode(hasTestTag("calendar_day_hours_summary"))
        composeRule.onNodeWithTag("calendar_day_hours_summary").assertIsDisplayed()
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("calendar_day_hours_summary")) and hasText("Totales del día (24h)")
        ).assertIsDisplayed()
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("calendar_day_hours_summary")) and hasText("5h")
        ).assertIsDisplayed()
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("calendar_day_hours_summary")) and hasText("19h")
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Detalle del día:", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Ventana actual (±12h):", substring = true).assertDoesNotExist()
        val serviceSeg = row.fullDaySegments.first { it.state == com.example.domain.model.ScheduledState.SERVICE_SCHEDULED }
        val expectedServiceRange = "${ScheduleEngine.formatTime(serviceSeg.startMillis, loadedState.use24h, loadedState.zoneId)}\u2060–\u2060${ScheduleEngine.formatTime(serviceSeg.endMillis, loadedState.use24h, loadedState.zoneId)}"
        composeRule.onNodeWithTag("calendar_lazy_column")
            .performScrollToNode(hasText("Con servicio (5h)"))
        composeRule.onNodeWithText("Con servicio (5h)").assertIsDisplayed()
        composeRule.onNodeWithText(expectedServiceRange).assertIsDisplayed()
        composeRule.onNodeWithText("Sin servicio (12h)").assertExists()
        composeRule.onNodeWithText("Sin servicio (7h)").assertExists()
    }

    @Test
    fun `calendar detallado hoy button returns directly to today without shifting backward`() {
        val zone = ScheduleEngine.HAVANA_ZONE
        val nowMillis = System.currentTimeMillis()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()

        runBlocking<Unit> {
            prefsRepo.setTimezonePreference(useSystem = false, manualTimezoneId = zone.id)
            prefsRepo.setCenterTimelineOnNow(true)
            prefsRepo.setEnableElectricAnimations(false)
            repository.upsertCircuit(
                Circuit(
                    code = "A220",
                    customName = "Circuito A220",
                    scheduleType = ScheduleType.FIXED,
                    isActive = true,
                    isPrimaryHome = true
                )
            )
            repository.upsertFixedRule(
                FixedScheduleRule(
                    id = "cal_rule_all",
                    circuitCode = "A220",
                    daysOfWeekMask = 0b1111111,
                    startMinuteOfDay = 8 * 60,
                    endMinuteOfDay = 16 * 60
                )
            )
        }

        val vmStore = androidx.lifecycle.ViewModelStore()
        viewModelStores += vmStore
        val viewModel = androidx.lifecycle.ViewModelProvider(
            vmStore,
            CalendarViewModel.Factory(repository, prefsRepo)
        )[CalendarViewModel::class.java]
        runBlocking {
            withTimeout(10_000) {
                viewModel.uiState.first { !it.isLoading && it.circuitTimelines.isNotEmpty() }
            }
        }

        composeRule.setContent {
            LuzIslaTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                CalendarScreen(viewModel = viewModel)
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_mode_by_circuit").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Navigate 2 days forward, then press Hoy
        composeRule.onNodeWithTag("calendar_next_day").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_next_day").performClick()
        composeRule.waitForIdle()
        assertEquals(today.plusDays(2), viewModel.uiState.value.selectedDate)

        composeRule.onNodeWithTag("calendar_today_button").performClick()
        composeRule.waitForIdle()
        assertEquals(today, viewModel.uiState.value.selectedDate)
        composeRule.onNodeWithText("AHORA •", substring = true).assertIsDisplayed()

        // Navigate 2 days backward, then press Hoy
        composeRule.onNodeWithTag("calendar_prev_day").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_prev_day").performClick()
        composeRule.waitForIdle()
        assertEquals(today.minusDays(2), viewModel.uiState.value.selectedDate)

        composeRule.onNodeWithTag("calendar_today_button").performClick()
        composeRule.waitForIdle()
        assertEquals(today, viewModel.uiState.value.selectedDate)
        composeRule.onNodeWithText("AHORA •", substring = true).assertIsDisplayed()
    }
}
