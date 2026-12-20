package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.CalendarWeekStart
import com.example.ui.screens.calendar.CalendarScreen
import com.example.ui.screens.calendar.CalendarViewMode
import com.example.ui.screens.calendar.CalendarViewModel
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.theme.LuzIslaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import kotlinx.coroutines.launch
import org.robolectric.annotation.Config
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1200dp")
class CalendarWeeklyViewNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = CoroutineScope(SupervisorJob() + testDispatcher)

    private lateinit var db: AppDatabase
    private lateinit var repository: LuzIslaRepository
    private lateinit var prefsRepo: UserPreferencesRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val prefsFile = File(tempFolder.newFolder(), "test_calendar_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { prefsFile }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        repository = LuzIslaRepository(db, prefsRepo)

        runBlocking {
            repository.upsertCircuit(
                com.example.domain.model.Circuit(
                    code = "101",
                    customName = "Circuito 101",
                    scheduleType = com.example.domain.model.ScheduleType.ROTATING,
                    isActive = true
                )
            )
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        testScope.cancel()
        db.close()
    }

    @Test
    fun testWeeklyNavigationAndPeriodShift(): Unit = runBlocking {
        val vm = CalendarViewModel(repository, prefsRepo)
        val collectJob = testScope.launch { vm.uiState.collect {} }
        try {
            val initialDate = LocalDate.of(2026, 12, 9) // Wednesday
            vm.selectDate(initialDate)
            val s0 = vm.uiState.first { it.selectedDate == initialDate }
            assertEquals(initialDate, s0.selectedDate)

            // 1. In DAILY_COMPARATIVE, shift moves by 1 day
            vm.selectViewMode(CalendarViewMode.DAILY_COMPARATIVE)
            vm.shiftCalendarPeriod(1)
            val s1 = vm.uiState.first { it.selectedDate == LocalDate.of(2026, 12, 10) }
            assertEquals(LocalDate.of(2026, 12, 10), s1.selectedDate)

            vm.shiftCalendarPeriod(-1)
            val s2 = vm.uiState.first { it.selectedDate == LocalDate.of(2026, 12, 9) }
            assertEquals(LocalDate.of(2026, 12, 9), s2.selectedDate)

            // 2. In WEEKLY_7_DAYS, shift moves by 1 week (7 days) and preserves Wednesday
            vm.selectViewMode(CalendarViewMode.WEEKLY_7_DAYS)
            val s3 = vm.uiState.first { it.viewMode == CalendarViewMode.WEEKLY_7_DAYS }
            assertEquals(DayOfWeek.WEDNESDAY, s3.selectedDate.dayOfWeek)

            vm.shiftCalendarPeriod(1)
            val s4 = vm.uiState.first { it.selectedDate == LocalDate.of(2026, 12, 16) }
            assertEquals(LocalDate.of(2026, 12, 16), s4.selectedDate)
            assertEquals(DayOfWeek.WEDNESDAY, s4.selectedDate.dayOfWeek)

            vm.shiftCalendarPeriod(-1)
            val s5 = vm.uiState.first { it.selectedDate == LocalDate.of(2026, 12, 9) }
            assertEquals(LocalDate.of(2026, 12, 9), s5.selectedDate)
            assertEquals(DayOfWeek.WEDNESDAY, s5.selectedDate.dayOfWeek)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun testWeekStartConfigurationChanges(): Unit = runBlocking {
        val vm = CalendarViewModel(repository, prefsRepo)
        val collectJob = testScope.launch { vm.uiState.collect {} }
        try {
            val date = LocalDate.of(2026, 12, 9) // Wednesday
            vm.selectDate(date)
            vm.selectViewMode(CalendarViewMode.WEEKLY_7_DAYS)

            // Sunday start
            prefsRepo.setCalendarWeekStart(CalendarWeekStart.SUNDAY)
            val stateSunday = vm.uiState.first { it.calendarWeekStart == CalendarWeekStart.SUNDAY }
            assertEquals(LocalDate.of(2026, 12, 6), stateSunday.weekStart)
            assertEquals(LocalDate.of(2026, 12, 12), stateSunday.weekEnd)
            assertEquals(7, stateSunday.weeklyTimeline.size)
            assertEquals(LocalDate.of(2026, 12, 6), stateSunday.weeklyTimeline.keys.first())
            assertEquals(LocalDate.of(2026, 12, 12), stateSunday.weeklyTimeline.keys.last())

            // Monday ISO start
            prefsRepo.setCalendarWeekStart(CalendarWeekStart.MONDAY_ISO)
            val stateMonday = vm.uiState.first { it.calendarWeekStart == CalendarWeekStart.MONDAY_ISO }
            assertEquals(LocalDate.of(2026, 12, 7), stateMonday.weekStart)
            assertEquals(LocalDate.of(2026, 12, 13), stateMonday.weekEnd)
            assertEquals(7, stateMonday.weeklyTimeline.size)
            assertEquals(LocalDate.of(2026, 12, 7), stateMonday.weeklyTimeline.keys.first())
            assertEquals(LocalDate.of(2026, 12, 13), stateMonday.weeklyTimeline.keys.last())

            // Selected date was kept as Dec 9
            assertEquals(LocalDate.of(2026, 12, 9), stateMonday.selectedDate)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun testSelectDayWithinWeekPreservesWeekRange(): Unit = runBlocking {
        val vm = CalendarViewModel(repository, prefsRepo)
        val collectJob = testScope.launch { vm.uiState.collect {} }
        try {
            prefsRepo.setCalendarWeekStart(CalendarWeekStart.MONDAY_ISO)
            vm.selectViewMode(CalendarViewMode.WEEKLY_7_DAYS)
            vm.selectDate(LocalDate.of(2026, 12, 7)) // Monday

            val initialStart = vm.uiState.first { it.calendarWeekStart == CalendarWeekStart.MONDAY_ISO && it.selectedDate == LocalDate.of(2026, 12, 7) }.weekStart
            val initialEnd = vm.uiState.value.weekEnd

            // Select Friday Dec 11
            vm.selectDate(LocalDate.of(2026, 12, 11))
            val updated = vm.uiState.first { it.selectedDate == LocalDate.of(2026, 12, 11) }
            assertEquals(LocalDate.of(2026, 12, 11), updated.selectedDate)
            assertEquals(initialStart, updated.weekStart)
            assertEquals(initialEnd, updated.weekEnd)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun testCalendarScreenWeeklyUiElements(): Unit = runBlocking {
        val vm = CalendarViewModel(repository, prefsRepo)
        prefsRepo.setCalendarWeekStart(CalendarWeekStart.MONDAY_ISO)
        vm.selectViewMode(CalendarViewMode.WEEKLY_7_DAYS)
        val fixedDate = LocalDate.of(2026, 12, 9)
        vm.selectDate(fixedDate)

        composeRule.setContent {
            LuzIslaTheme {
                CalendarScreen(viewModel = vm)
            }
        }

        // Verify weekly header elements
        composeRule.onNodeWithTag("calendar_current_week_button").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_prev_week").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_next_week").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_week_number").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_week_range").assertIsDisplayed()

        // Verify days of the week in Monday ISO exist without redundant date pill or selection badge
        composeRule.onNodeWithTag("calendar_week_day_2026-12-07").assertIsDisplayed()
        composeRule.onNodeWithText("LUN 07").assertDoesNotExist()
        composeRule.onNodeWithText("Seleccionado").assertDoesNotExist()
        composeRule.onAllNodesWithText("Detalle").onFirst().assertIsDisplayed()
    }

    @Test
    fun testSettingsWeekStartSelection(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsVm = SettingsViewModel(context, repository, prefsRepo)

        composeRule.setContent {
            LuzIslaTheme {
                SettingsScreen(viewModel = settingsVm)
            }
        }

        // Navigate to Zona horaria y formato
        composeRule.onNodeWithTag("settings_hub_timezone_format").performClick()

        // Scroll to and verify week start options
        composeRule.onNodeWithTag("settings_detail_list")
            .performScrollToNode(hasTestTag("calendar_week_start_preference"))

        composeRule.onNodeWithTag("calendar_week_start_preference").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_week_start_automatic").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_week_start_sunday").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_week_start_monday_iso").assertIsDisplayed()

        // Select Sunday
        composeRule.onNodeWithTag("calendar_week_start_sunday").performClick()
        composeRule.waitForIdle()
        assertEquals(CalendarWeekStart.SUNDAY, awaitWeekStart(CalendarWeekStart.SUNDAY))

        // Select Monday ISO
        composeRule.onNodeWithTag("calendar_week_start_monday_iso").performClick()
        composeRule.waitForIdle()
        assertEquals(CalendarWeekStart.MONDAY_ISO, awaitWeekStart(CalendarWeekStart.MONDAY_ISO))
    }

    private suspend fun awaitWeekStart(expected: CalendarWeekStart): CalendarWeekStart =
        withTimeoutOrNull(5_000L) {
            prefsRepo.preferencesFlow.first { it.calendarWeekStart == expected }.calendarWeekStart
        } ?: prefsRepo.getSnapshot().calendarWeekStart
}
