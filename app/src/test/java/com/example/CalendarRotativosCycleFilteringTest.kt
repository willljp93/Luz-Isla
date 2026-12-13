package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.ui.screens.calendar.CalendarScreen
import com.example.ui.screens.calendar.CalendarViewMode
import com.example.ui.screens.calendar.CalendarViewModel
import com.example.ui.theme.LuzIslaTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1200dp")
class CalendarRotativosCycleFilteringTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = CoroutineScope(SupervisorJob() + testDispatcher)
    private val zone = ZoneId.of("America/Havana")

    private lateinit var db: AppDatabase
    private lateinit var repository: LuzIslaRepository
    private lateinit var prefsRepo: UserPreferencesRepository

    private fun epochAt(date: LocalDate, hour: Int, minute: Int = 0): Long {
        return date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val prefsFile = File(tempFolder.newFolder(), "test_rotativos_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { prefsFile }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        repository = LuzIslaRepository(db, prefsRepo)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        testScope.cancel()
        db.close()
    }

    @Test
    fun `resolveEffectiveGroupsForDay shows only governing active cycle on each date and only new cycle on switch day`() {
        val nov22 = LocalDate.of(2026, 11, 22)
        val dec3 = LocalDate.of(2026, 12, 3)
        val dec4 = LocalDate.of(2026, 12, 4)
        val dec7 = LocalDate.of(2026, 12, 7)

        val refOld = epochAt(nov22, 12, 0)
        val refNew = epochAt(dec4, 8, 0)

        val circuits = listOf(
            Circuit(code = "A210", groupId = "g1_old", scheduleType = ScheduleType.ROTATING, isActive = true),
            Circuit(code = "A999", groupId = "g2_old", scheduleType = ScheduleType.ROTATING, isActive = true),
            Circuit(code = "A050", groupId = "g_loose", scheduleType = ScheduleType.ROTATING, isActive = true)
        )
        val g1Old = ScheduleGroup(
            id = "g1_old",
            name = "G1 4x12",
            referenceEpochMillis = refOld,
            isActive = true,
            memberCodes = listOf("A210")
        )
        // Contains A999 which is NOT in the new cycle — must still be hidden once cyc_new takes over!
        val g2Old = ScheduleGroup(
            id = "g2_old",
            name = "G2 4x12",
            referenceEpochMillis = refOld,
            isActive = true,
            memberCodes = listOf("A999")
        )
        val g1New = ScheduleGroup(
            id = "g1_new",
            name = "G1 3x12",
            serviceDurationMinutes = 180,
            outageDurationMinutes = 720,
            referenceEpochMillis = refNew,
            isActive = true,
            memberCodes = listOf("A210")
        )
        val gLoose = ScheduleGroup(
            id = "g_loose",
            name = "Grupo Suelto",
            referenceEpochMillis = refOld,
            isActive = true,
            memberCodes = listOf("A050")
        )
        val cycOld = RotationCycle(
            id = "cyc_old",
            name = "Ciclo 12x4",
            referenceEpochMillis = refOld,
            orderedGroupIds = listOf("g1_old", "g2_old"),
            isActive = true
        )
        val cycNew = RotationCycle(
            id = "cyc_new",
            name = "3h/12h",
            serviceDurationMinutes = 180,
            outageDurationMinutes = 720,
            referenceEpochMillis = refNew,
            orderedGroupIds = listOf("g1_new"),
            isActive = true
        )
        val snapshot = ScheduleSnapshot(
            circuits = circuits,
            groups = listOf(g1Old, g2Old, g1New, gLoose),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList(),
            cycles = listOf(cycOld, cycNew)
        )

        // Before earliest cycle -> no cycle & no groups
        assertNull(ScheduleEngine.resolveGoverningActiveCycleForDay(snapshot, nov22.minusDays(1), zone))
        assertTrue(ScheduleEngine.resolveEffectiveGroupsForDay(snapshot, nov22.minusDays(1), zone).isEmpty())

        // Activation day of Cycle 1
        val nov22Info = ScheduleEngine.resolveGoverningActiveCycleForDay(snapshot, nov22, zone)!!
        assertEquals("cyc_old", nov22Info.cycle.id)
        assertTrue(nov22Info.isActivationDay)
        assertEquals(
            listOf("g1_old", "g2_old"),
            ScheduleEngine.resolveEffectiveGroupsForDay(snapshot, nov22, zone).map { it.first.id }
        )

        // Regular day of Cycle 1
        val dec3Info = ScheduleEngine.resolveGoverningActiveCycleForDay(snapshot, dec3, zone)!!
        assertEquals("cyc_old", dec3Info.cycle.id)
        assertFalse(dec3Info.isActivationDay)
        assertEquals(
            listOf("g1_old", "g2_old"),
            ScheduleEngine.resolveEffectiveGroupsForDay(snapshot, dec3, zone).map { it.first.id }
        )

        // Exact transition day Dec 4 -> ONLY new cycle & its groups (no g1_old, g2_old, or g_loose)
        val dec4Info = ScheduleEngine.resolveGoverningActiveCycleForDay(snapshot, dec4, zone)!!
        assertEquals("cyc_new", dec4Info.cycle.id)
        assertTrue(dec4Info.isActivationDay)
        assertEquals(
            listOf("g1_new"),
            ScheduleEngine.resolveEffectiveGroupsForDay(snapshot, dec4, zone).map { it.first.id }
        )

        // Subsequent day Dec 7 -> ONLY new cycle, not activation day
        val dec7Info = ScheduleEngine.resolveGoverningActiveCycleForDay(snapshot, dec7, zone)!!
        assertEquals("cyc_new", dec7Info.cycle.id)
        assertFalse(dec7Info.isActivationDay)
        assertEquals(
            listOf("g1_new"),
            ScheduleEngine.resolveEffectiveGroupsForDay(snapshot, dec7, zone).map { it.first.id }
        )

        // When cycOld is inactive, Dec 3 must NOT show inactive cycle groups
        val inactiveOldSnapshot = snapshot.copy(
            cycles = listOf(cycOld.copy(isActive = false), cycNew)
        )
        assertNull(ScheduleEngine.resolveGoverningActiveCycleForDay(inactiveOldSnapshot, dec3, zone))
        assertTrue(ScheduleEngine.resolveEffectiveGroupsForDay(inactiveOldSnapshot, dec3, zone).isEmpty())
    }

    @Test
    fun `calendar screen removes Modo de vista, highlights cycle indicator, and filters Rotativos to active cycle`(): Unit = runBlocking {
        val nov22 = LocalDate.of(2026, 11, 22)
        val dec4 = LocalDate.of(2026, 12, 4)
        val dec7 = LocalDate.of(2026, 12, 7)
        val refOld = epochAt(nov22, 12, 0)
        val refNew = epochAt(dec4, 8, 0)

        repository.upsertCircuit(Circuit(code = "A210", customName = "Camilo", groupId = "g1_old", scheduleType = ScheduleType.ROTATING, isActive = true))
        repository.upsertCircuit(Circuit(code = "A999", customName = "Antiguo", groupId = "g2_old", scheduleType = ScheduleType.ROTATING, isActive = true))
        repository.upsertCircuit(Circuit(code = "A050", customName = "Suelto", groupId = "g_loose", scheduleType = ScheduleType.ROTATING, isActive = true))

        repository.upsertGroup(ScheduleGroup(id = "g1_old", name = "G1 4x12", referenceEpochMillis = refOld, isActive = true, memberCodes = listOf("A210")))
        repository.upsertGroup(ScheduleGroup(id = "g2_old", name = "G2 4x12", referenceEpochMillis = refOld, isActive = true, memberCodes = listOf("A999")))
        repository.upsertGroup(ScheduleGroup(id = "g_loose", name = "Grupo Suelto", referenceEpochMillis = refOld, isActive = true, memberCodes = listOf("A050")))
        repository.upsertGroup(
            ScheduleGroup(
                id = "g1_new",
                name = "G1 3x12",
                serviceDurationMinutes = 180,
                outageDurationMinutes = 720,
                referenceEpochMillis = refNew,
                isActive = true,
                memberCodes = listOf("A210")
            )
        )

        repository.upsertCycle(
            RotationCycle(
                id = "cyc_old",
                name = "Ciclo 12x4",
                referenceEpochMillis = refOld,
                orderedGroupIds = listOf("g1_old", "g2_old"),
                isActive = true
            )
        )
        repository.upsertCycle(
            RotationCycle(
                id = "cyc_new",
                name = "3h/12h",
                serviceDurationMinutes = 180,
                outageDurationMinutes = 720,
                referenceEpochMillis = refNew,
                orderedGroupIds = listOf("g1_new"),
                isActive = true
            )
        )

        val vm = CalendarViewModel(repository, prefsRepo)
        val collectJob = testScope.launch { vm.uiState.collect {} }
        try {
            vm.selectDate(dec7)
            vm.uiState.first { it.selectedDate == dec7 && it.groupTimelines.map { g -> g.group.id } == listOf("g1_new") }

            composeRule.setContent {
                LuzIslaTheme {
                    CalendarScreen(viewModel = vm)
                }
            }
            composeRule.waitForIdle()

            // "Modo de vista" label removed
            composeRule.onNodeWithText("Modo de vista").assertDoesNotExist()

            // Regular day shows cycle indicator (not highlighted as activation day)
            composeRule.onNodeWithTag("calendar_active_cycle_indicator", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithText("Ciclo: 3h/12h", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("calendar_cycle_activation_badge", useUnmergedTree = true).assertDoesNotExist()

            // Switch to Rotativos on Dec 7 -> ONLY G1 3x12 is visible; superseded & loose groups hidden
            composeRule.onNodeWithTag("calendar_mode_groups").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("G1 3x12").assertIsDisplayed()
            composeRule.onNodeWithText("G1 4x12").assertDoesNotExist()
            composeRule.onNodeWithText("G2 4x12").assertDoesNotExist()
            composeRule.onNodeWithText("Grupo Suelto").assertDoesNotExist()

            // Navigate to Dec 4 (activation day) -> highlighted activation badge + still only G1 3x12
            vm.selectDate(dec4)
            vm.uiState.first { it.selectedDate == dec4 && it.activeCycleBanner?.isActivationDay == true }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("calendar_cycle_activation_badge", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithText("Nuevo ciclo: 3h/12h", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithText("G1 3x12").assertIsDisplayed()
            composeRule.onNodeWithText("G1 4x12").assertDoesNotExist()

            // Switch to Weekly mode during the week of Dec 4 -> week activation badge appears
            vm.selectViewMode(CalendarViewMode.WEEKLY_7_DAYS)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("calendar_cycle_activation_badge", useUnmergedTree = true).assertIsDisplayed()

            // Navigate before Cycle 1 (Nov 20) -> clamped to earliest cycle date (Nov 22);
            // deactivating cyc_old while cyc_new (Dec 4) remains active leaves Nov 22 with empty notice card
            vm.selectViewMode(CalendarViewMode.GROUPS)
            vm.selectDate(LocalDate.of(2026, 11, 20))
            val clampedNov22 = vm.uiState.first { it.selectedDate == nov22 && !it.canNavigatePrevious }
            assertEquals(nov22, clampedNov22.selectedDate)
            assertFalse(clampedNov22.canNavigatePrevious)

            repository.toggleCycleActive("cyc_old")
            vm.uiState.first { it.selectedDate == nov22 && it.groupTimelines.isEmpty() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("calendar_no_groups_notice").assertIsDisplayed()
        } finally {
            collectJob.cancel()
        }
    }
}
