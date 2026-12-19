package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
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
import com.example.domain.engine.CalendarWeekStart
import com.example.domain.model.Circuit
import com.example.domain.model.ManualException
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleType
import com.example.ui.screens.calendar.CalendarScreen
import com.example.ui.screens.calendar.CalendarViewMode
import com.example.ui.screens.calendar.CalendarViewModel
import com.example.ui.screens.circuits.CircuitsPrimaryTab
import com.example.ui.screens.circuits.CircuitsScreen
import com.example.ui.screens.circuits.CircuitsViewModel
import com.example.ui.screens.circuits.ProgrammingSubTab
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1200dp")
class ProgrammingAndCalendarImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var testDispatcher: kotlinx.coroutines.test.TestDispatcher
    private lateinit var testScope: CoroutineScope
    private lateinit var storeScope: CoroutineScope
    private val zone = ZoneId.of("America/Havana")

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: LuzIslaRepository
    private lateinit var prefsRepo: UserPreferencesRepository
    private val viewModelStores = mutableListOf<ViewModelStore>()

    private fun <T : ViewModel> registerVm(factory: () -> T, clazz: Class<T>): T {
        val store = ViewModelStore()
        viewModelStores += store
        return ViewModelProvider(
            store,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = factory() as VM
            }
        )[clazz]
    }

    private fun epochAt(date: LocalDate, hour: Int = 0, minute: Int = 0): Long =
        date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        testDispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(testDispatcher)
        testScope = CoroutineScope(SupervisorJob() + testDispatcher)
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefsFile = File(tempFolder.newFolder(), "improvements_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { prefsFile }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        repository = LuzIslaRepository(db, prefsRepo)
    }

    @After
    fun tearDown() {
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()
        testScope.cancel()
        storeScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun soloVigentes_filtersCyclesAndGroups_keepsSharedGroup_andPersistsAcrossRestart(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        repository.upsertCircuit(Circuit(code = "A210", scheduleType = ScheduleType.ROTATING, groupId = "g_shared"))
        repository.upsertCircuit(Circuit(code = "A220", scheduleType = ScheduleType.ROTATING, groupId = "g_gov"))

        repository.upsertGroup(ScheduleGroup(id = "g_shared", name = "G Compartido", referenceEpochMillis = now, memberCodes = listOf("A210"), isActive = true))
        repository.upsertGroup(ScheduleGroup(id = "g_old", name = "G Antiguo", referenceEpochMillis = now, isActive = true))
        repository.upsertGroup(ScheduleGroup(id = "g_gov", name = "G Vigente", referenceEpochMillis = now, memberCodes = listOf("A220"), isActive = true))
        repository.upsertGroup(ScheduleGroup(id = "g_future", name = "G Futuro", referenceEpochMillis = now, isActive = true))
        repository.upsertGroup(ScheduleGroup(id = "g_inact", name = "G Inactivo", referenceEpochMillis = now, isActive = false))
        repository.upsertGroup(ScheduleGroup(id = "g_orphan", name = "G Huérfano", referenceEpochMillis = now, isActive = true))

        repository.upsertCycle(
            RotationCycle(
                id = "cyc_old",
                name = "Histórico",
                referenceEpochMillis = now - 10L * 86_400_000L,
                orderedGroupIds = listOf("g_shared", "g_old"),
                isActive = true
            )
        )
        repository.upsertCycle(
            RotationCycle(
                id = "cyc_gov",
                name = "Vigente",
                referenceEpochMillis = now - 2L * 86_400_000L,
                orderedGroupIds = listOf("g_shared", "g_gov"),
                isActive = true
            )
        )
        repository.upsertCycle(
            RotationCycle(
                id = "cyc_future",
                name = "Futuro",
                referenceEpochMillis = now + 5L * 86_400_000L,
                orderedGroupIds = listOf("g_future"),
                isActive = true
            )
        )
        repository.upsertCycle(
            RotationCycle(
                id = "cyc_inactive",
                name = "Inactivo",
                referenceEpochMillis = now - 1L * 86_400_000L,
                orderedGroupIds = listOf("g_inact"),
                isActive = false
            )
        )

        val vm1 = registerVm({ CircuitsViewModel(context, repository, prefsRepo) }, CircuitsViewModel::class.java)
        val collect1 = testScope.launch { vm1.uiState.collect {} }
        try {
            val allState = vm1.uiState.first { !it.isLoading && it.cycles.size == 4 }
            assertEquals("cyc_gov", allState.governingCycleIdNow)
            assertEquals("cyc_gov", allState.cycles.first().id)
            assertFalse(allState.onlyCurrentProgramming)
            assertEquals(4, allState.displayedCycles.size)
            assertEquals(6, allState.displayedGroups.size)

            vm1.setOnlyCurrentProgramming(true).join()
            val filtered = vm1.uiState.first { it.onlyCurrentProgramming }
            assertEquals(listOf("cyc_gov"), filtered.displayedCycles.map { it.id })
            assertEquals(3, filtered.hiddenCyclesCount)
            assertEquals(listOf("g_shared", "g_gov"), filtered.displayedGroups.map { it.id })
            assertEquals(4, filtered.hiddenGroupsCount)
        } finally {
            collect1.cancel()
        }

        // Simulate app restart with new ViewModel reading same UserPreferencesRepository
        val vm2 = registerVm({ CircuitsViewModel(context, repository, prefsRepo) }, CircuitsViewModel::class.java)
        val collect2 = testScope.launch { vm2.uiState.collect {} }
        try {
            val restored = vm2.uiState.first { !it.isLoading }
            assertTrue(restored.onlyCurrentProgramming)
            assertEquals(listOf("cyc_gov"), restored.displayedCycles.map { it.id })
            assertEquals(listOf("g_shared", "g_gov"), restored.displayedGroups.map { it.id })
        } finally {
            collect2.cancel()
        }
    }

    @Test
    fun soloVigentes_noCyclesUsesActiveGroups_andCyclesWithoutGoverningShowEmpty(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        repository.upsertGroup(ScheduleGroup(id = "g_act", name = "Activo", referenceEpochMillis = now, isActive = true))
        repository.upsertGroup(ScheduleGroup(id = "g_off", name = "Inactivo", referenceEpochMillis = now, isActive = false))

        val vm = registerVm({ CircuitsViewModel(context, repository, prefsRepo) }, CircuitsViewModel::class.java)
        val collectJob = testScope.launch { vm.uiState.collect {} }
        try {
            vm.setOnlyCurrentProgramming(true).join()
            val noCyclesState = vm.uiState.first { !it.isLoading && it.onlyCurrentProgramming && it.groups.size == 2 }
            assertEquals(listOf("g_act"), noCyclesState.displayedGroups.map { it.id })
            assertEquals(1, noCyclesState.hiddenGroupsCount)

            // Add an inactive cycle -> cycles exist, governingCycleIdNow == null -> both displayed lists empty
            repository.upsertCycle(
                RotationCycle(
                    id = "cyc_only_inact",
                    name = "Pausado",
                    referenceEpochMillis = System.currentTimeMillis() - 86_400_000L,
                    orderedGroupIds = listOf("g_act"),
                    isActive = false
                )
            )
            val pausedState = vm.uiState.first { it.cycles.size == 1 }
            assertNull(pausedState.governingCycleIdNow)
            assertTrue(pausedState.displayedCycles.isEmpty())
            assertTrue(pausedState.displayedGroups.isEmpty())
            assertEquals(1, pausedState.hiddenCyclesCount)
            assertEquals(2, pausedState.hiddenGroupsCount)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun circuitsScreen_soloVigentes_uiToggleShowsHiddenCount_andNonDestructiveEmptyRestore() {
        runBlocking<Unit> {
            val now = System.currentTimeMillis()
            repository.upsertGroup(ScheduleGroup(id = "g_gov", name = "G Vigente", referenceEpochMillis = now, isActive = true))
            repository.upsertCycle(
                RotationCycle(
                    id = "cyc_gov",
                    name = "Ciclo Actual",
                    referenceEpochMillis = now - 86_400_000L,
                    orderedGroupIds = listOf("g_gov"),
                    isActive = true
                )
            )
            repository.upsertCycle(
                RotationCycle(
                    id = "cyc_old",
                    name = "Ciclo Viejo",
                    referenceEpochMillis = now - 10L * 86_400_000L,
                    orderedGroupIds = emptyList(),
                    isActive = false
                )
            )
        }

        val vm = registerVm({ CircuitsViewModel(context, repository, prefsRepo) }, CircuitsViewModel::class.java)
        vm.selectPrimaryTab(CircuitsPrimaryTab.PROGRAMMING)
        vm.selectProgrammingSubTab(ProgrammingSubTab.CYCLES)
        runBlocking { vm.uiState.first { !it.isLoading } }

        composeRule.setContent {
            LuzIslaTheme {
                CircuitsScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_primary_tab_programming").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("cycle_card_cyc_gov").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Toggle is visible on CYCLES, enables filter, shows hidden banner
        composeRule.onNodeWithTag("programming_only_current_toggle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("cycles_hidden_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cycles_hidden_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Ciclo Viejo").assertDoesNotExist()

        // Visible on GROUPS, hidden on FIXED
        composeRule.onNodeWithTag("admin_tab_groups").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("programming_only_current_toggle").assertIsDisplayed()

        composeRule.onNodeWithTag("admin_tab_fixed").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("programming_only_current_toggle").assertDoesNotExist()

        // Back to CYCLES and turn off cyc_gov -> non-destructive empty card + "Mostrar todos"
        composeRule.onNodeWithTag("admin_tab_cycles").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("cycle_active_switch_cyc_gov").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_active_switch_cyc_gov"))
        composeRule.onNodeWithTag("cycle_active_switch_cyc_gov").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("circuits_no_current_cycle_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("circuits_no_current_cycle_card"))
        composeRule.onNodeWithTag("circuits_no_current_cycle_card").assertIsDisplayed()
        composeRule.onNodeWithText("Mostrar todos").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("cycle_card_cyc_old").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_card_cyc_old"))
        composeRule.onNodeWithText("Ciclo Viejo").assertIsDisplayed()
    }

    @Test
    fun calendarViewModel_enforcesMinDateFromEarliestCycle_andWeeklyBoundary_andResetsWhenEmpty(): Unit = runBlocking {
        val dec1 = LocalDate.of(2026, 12, 1)
        val dec5 = LocalDate.of(2026, 12, 5)
        val dec10 = LocalDate.of(2026, 12, 10)
        val dec12 = LocalDate.of(2026, 12, 12)

        repository.upsertCircuit(Circuit(code = "A210", groupId = "g1", scheduleType = ScheduleType.ROTATING, isActive = true))
        repository.upsertGroup(ScheduleGroup(id = "g1", name = "Grupo 1", referenceEpochMillis = epochAt(dec5, 12), memberCodes = listOf("A210")))
        repository.upsertCycle(RotationCycle(id = "cyc_1", name = "C1", referenceEpochMillis = epochAt(dec5, 12), orderedGroupIds = listOf("g1")))
        repository.upsertCycle(RotationCycle(id = "cyc_2", name = "C2", referenceEpochMillis = epochAt(dec12, 8), orderedGroupIds = listOf("g1")))
        prefsRepo.setCalendarWeekStart(CalendarWeekStart.MONDAY_ISO)

        val vm = registerVm({ CalendarViewModel(repository, prefsRepo) }, CalendarViewModel::class.java)
        val collectJob = testScope.launch { vm.uiState.collect {} }
        try {
            vm.selectDate(dec10)
            val s10 = vm.uiState.first { it.selectedDate == dec10 && it.minCalendarDate == dec5 }
            assertEquals(dec5, s10.minCalendarDate)
            assertTrue(s10.canNavigatePrevious)

            // Direct selectDate before Dec 5 clamps to Dec 5
            vm.selectDate(dec1)
            val sClamped = vm.uiState.first { it.selectedDate == dec5 }
            assertEquals(dec5, sClamped.selectedDate)
            assertFalse(sClamped.canNavigatePrevious)

            // Step back daily stays on Dec 5
            vm.shiftCalendarPeriod(-1)
            assertEquals(dec5, vm.uiState.value.selectedDate)

            // Weekly view: week containing Dec 5 (Nov 30..Dec 6) is allowed, prev week blocked
            vm.selectViewMode(CalendarViewMode.WEEKLY_7_DAYS)
            val sWeekBoundary = vm.uiState.first { it.viewMode == CalendarViewMode.WEEKLY_7_DAYS }
            assertEquals(LocalDate.of(2026, 11, 30), sWeekBoundary.weekStart)
            assertFalse(sWeekBoundary.canNavigatePrevious)
            vm.shiftCalendarPeriod(-1)
            assertEquals(dec5, vm.uiState.value.selectedDate)

            // Next week moves to Dec 12 (week Dec 7..Dec 13), then back returns to Dec 5
            vm.shiftCalendarPeriod(1)
            val sNextWeek = vm.uiState.first { it.selectedDate == dec12 }
            assertTrue(sNextWeek.canNavigatePrevious)
            vm.shiftCalendarPeriod(-1)
            val sBackWeek = vm.uiState.first { it.selectedDate == dec5 }
            assertEquals(dec5, sBackWeek.selectedDate)

            // Deleting earliest cycle raises minDate to Dec 12 and auto-adjusts selectedDate
            repository.deleteCycle("cyc_1")
            val sAfterDelete1 = vm.uiState.first { it.minCalendarDate == dec12 && it.selectedDate == dec12 }
            assertEquals(dec12, sAfterDelete1.selectedDate)

            // Deleting last cycle removes min limit (unlimited)
            repository.deleteCycle("cyc_2")
            val sUnlimited = vm.uiState.first { it.minCalendarDate == null }
            assertTrue(sUnlimited.canNavigatePrevious)
            vm.selectDate(dec1)
            assertEquals(dec1, vm.uiState.first { it.selectedDate == dec1 }.selectedDate)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun calendarViewModel_includesDatedPreCycleExceptionsInMinDate(): Unit = runBlocking {
        val dec7 = LocalDate.of(2026, 12, 7)
        val dec10 = LocalDate.of(2026, 12, 10)
        repository.upsertCircuit(Circuit(code = "A210", scheduleType = ScheduleType.CUSTOM, isActive = true))
        repository.upsertCycle(RotationCycle(id = "cyc_1", name = "C1", referenceEpochMillis = epochAt(dec10, 8), orderedGroupIds = emptyList()))
        repository.upsertManualException(
            ManualException(
                id = "ex_early",
                circuitCode = "A210",
                dateEpochDay = dec7.toEpochDay(),
                startMinuteOfDay = 480,
                endMinuteOfDay = 720,
                hasService = false,
                reason = "Mantenimiento previo"
            )
        )
        val vm = registerVm({ CalendarViewModel(repository, prefsRepo) }, CalendarViewModel::class.java)
        val collectJob = testScope.launch { vm.uiState.collect {} }
        try {
            val state = vm.uiState.first { !it.isLoading && it.snapshot.cycles.size == 1 && it.snapshot.manualExceptions.size == 1 }
            assertEquals(dec7, state.minCalendarDate)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun calendarScreen_disablesPreviousButtonsAnd3DWheelAtMinDate() {
        val dec5 = LocalDate.of(2026, 12, 5)
        runBlocking<Unit> {
            repository.upsertCircuit(Circuit(code = "A210", groupId = "g1", scheduleType = ScheduleType.ROTATING, isActive = true))
            repository.upsertGroup(ScheduleGroup(id = "g1", name = "Grupo 1", referenceEpochMillis = epochAt(dec5, 0), memberCodes = listOf("A210")))
            repository.upsertCycle(RotationCycle(id = "cyc_1", name = "C1", referenceEpochMillis = epochAt(dec5, 0), orderedGroupIds = listOf("g1")))
            prefsRepo.setCalendarWeekStart(CalendarWeekStart.MONDAY_ISO)
        }

        val vm = registerVm({ CalendarViewModel(repository, prefsRepo) }, CalendarViewModel::class.java)
        vm.selectDate(dec5)

        composeRule.setContent {
            LuzIslaTheme {
                CalendarScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) { !vm.uiState.value.isLoading && vm.uiState.value.minCalendarDate == dec5 }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calendar_prev_day").assertIsNotEnabled()

        vm.selectViewMode(CalendarViewMode.WEEKLY_7_DAYS)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_prev_week").assertIsNotEnabled()
        composeRule.onAllNodesWithText("Previo al 1.er ciclo").onFirst().assertIsDisplayed()

        vm.selectViewMode(CalendarViewMode.BY_CIRCUIT)
        composeRule.waitForIdle()
        // Initial wheel centers at Dec 5 12:00 while minMillis is Dec 5 00:00 -> step -4h x3 reaches minMillis
        repeat(3) {
            composeRule.onNodeWithTag("timeline_3d_prev").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("timeline_3d_prev").assertIsNotEnabled()
    }

    @Test
    fun repository_deleteCycle_optionalCascadeDeletesOnlyExclusive_preservesShared_andCreatesBackup(): Unit = runBlocking {
        repository.upsertCircuit(Circuit(code = "C_EXCL", groupId = "g_excl", scheduleType = ScheduleType.ROTATING, isActive = true))
        repository.upsertCircuit(Circuit(code = "C_BOTH", groupId = "g_excl", scheduleType = ScheduleType.ROTATING, isActive = true))

        repository.upsertGroup(ScheduleGroup(id = "g_excl", name = "Exclusivo", referenceEpochMillis = 1_000L, memberCodes = listOf("C_EXCL", "C_BOTH")))
        repository.upsertGroup(ScheduleGroup(id = "g_shared", name = "Compartido", referenceEpochMillis = 1_000L, memberCodes = emptyList()))
        repository.upsertGroup(ScheduleGroup(id = "g_other", name = "Otro Ciclo", referenceEpochMillis = 2_000L, memberCodes = listOf("C_BOTH")))

        repository.upsertCycle(RotationCycle(id = "cyc_target", name = "Objetivo", referenceEpochMillis = 1_000L, orderedGroupIds = listOf("g_excl", "g_shared")))
        repository.upsertCycle(RotationCycle(id = "cyc_keep", name = "Vigente", referenceEpochMillis = 2_000L, orderedGroupIds = listOf("g_shared", "g_other")))

        // Delete without cascade -> keeps exclusive and shared groups
        repository.upsertCycle(RotationCycle(id = "cyc_temp", name = "Temp", referenceEpochMillis = 500L, orderedGroupIds = listOf("g_excl")))
        repository.deleteCycle("cyc_temp", deleteExclusiveGroups = false)
        assertTrue(db.scheduleGroupDao().getAllOnce().any { it.id == "g_excl" })

        // Delete WITH cascade -> removes cyc_target and g_excl, keeps g_shared & g_other, updates circuits, saves backup
        repository.deleteCycle("cyc_target", deleteExclusiveGroups = true)

        assertTrue(db.rotationCycleDao().getAllOnce().none { it.id == "cyc_target" })
        val remainingGroupIds = db.scheduleGroupDao().getAllOnce().map { it.id }.toSet()
        assertFalse("g_excl" in remainingGroupIds)
        assertTrue("g_shared" in remainingGroupIds)
        assertTrue("g_other" in remainingGroupIds)

        val cExcl = db.circuitDao().getByCode("C_EXCL")!!
        assertNull(cExcl.groupId)
        assertEquals(ScheduleType.CUSTOM.name, cExcl.scheduleType)

        val cBoth = db.circuitDao().getByCode("C_BOTH")!!
        assertEquals("g_other", cBoth.groupId)
        assertEquals(ScheduleType.ROTATING.name, cBoth.scheduleType)

        assertNotNull(db.configBackupDao().getLatest())
    }

    @Test
    fun circuitsScreen_deleteCycleDialog_hidesCascadeOnGoverningAndShowsUncheckedOnOld() {
        runBlocking<Unit> {
            val now = System.currentTimeMillis()
            repository.upsertGroup(ScheduleGroup(id = "g_shared", name = "G Compartido", referenceEpochMillis = now, isActive = true))
            repository.upsertGroup(ScheduleGroup(id = "g_old_excl", name = "G Viejo Exclusivo", referenceEpochMillis = now, isActive = true))
            repository.upsertGroup(ScheduleGroup(id = "g_gov_excl", name = "G Vigente Exclusivo", referenceEpochMillis = now, isActive = true))

            repository.upsertCycle(
                RotationCycle(
                    id = "cyc_old",
                    name = "Ciclo Viejo",
                    referenceEpochMillis = now - 10L * 86_400_000L,
                    orderedGroupIds = listOf("g_old_excl", "g_shared"),
                    isActive = true
                )
            )
            repository.upsertCycle(
                RotationCycle(
                    id = "cyc_gov",
                    name = "Ciclo Vigente",
                    referenceEpochMillis = now - 86_400_000L,
                    orderedGroupIds = listOf("g_gov_excl", "g_shared"),
                    isActive = true
                )
            )
        }

        val vm = registerVm({ CircuitsViewModel(context, repository, prefsRepo) }, CircuitsViewModel::class.java)
        vm.selectPrimaryTab(CircuitsPrimaryTab.PROGRAMMING)
        vm.selectProgrammingSubTab(ProgrammingSubTab.CYCLES)
        runBlocking { vm.uiState.first { !it.isLoading } }

        composeRule.setContent {
            LuzIslaTheme {
                CircuitsScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_primary_tab_programming").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("cycle_options_button_cyc_gov").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Governing cycle: open gear options tray, no cascade checkbox on delete
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_options_button_cyc_gov"))
        composeRule.onNodeWithTag("cycle_delete_button_cyc_gov").assertDoesNotExist()
        composeRule.onNodeWithTag("cycle_options_button_cyc_gov").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_delete_button_cyc_gov"))
        composeRule.onNodeWithTag("cycle_delete_button_cyc_gov").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_delete_cycle_exclusive_checkbox").assertDoesNotExist()
        composeRule.onNodeWithText("dejarán de rotar automáticamente", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("circuits_delete_cancel_button").performClick()
        composeRule.waitForIdle()

        // Non-governing cycle: open gear options tray, shows unchecked checkbox, shared group note, deletes exclusive when checked
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("cycle_options_button_cyc_old").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_options_button_cyc_old"))
        composeRule.onNodeWithTag("cycle_options_button_cyc_old").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_delete_button_cyc_old"))
        composeRule.onNodeWithTag("cycle_delete_button_cyc_old").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_delete_cycle_exclusive_checkbox")
            .assertIsDisplayed()
            .assertIsOff()
            .performClick()
        composeRule.onNodeWithTag("circuits_delete_confirm_button").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("cycle_card_cyc_old").fetchSemanticsNodes().isEmpty()
        }

        runBlocking<Unit> {
            assertTrue(db.rotationCycleDao().getAllOnce().none { it.id == "cyc_old" })
            assertTrue(db.scheduleGroupDao().getAllOnce().none { it.id == "g_old_excl" })
            assertTrue(db.scheduleGroupDao().getAllOnce().any { it.id == "g_shared" })
        }
    }

    @Test
    fun circuitsScreen_duplicateCycle_cancelCreatesNothing_confirmClonesInactiveWithoutMutatingOriginals() {
        runBlocking<Unit> {
            val now = System.currentTimeMillis()
            repository.upsertCircuit(Circuit(code = "C1", groupId = "g1", scheduleType = ScheduleType.ROTATING, isActive = true))
            repository.upsertCircuit(Circuit(code = "C2", groupId = "g2", scheduleType = ScheduleType.ROTATING, isActive = true))
            repository.upsertGroup(ScheduleGroup(id = "g1", name = "G1", referenceEpochMillis = now, memberCodes = listOf("C1"), isActive = true))
            repository.upsertGroup(ScheduleGroup(id = "g2", name = "G2", referenceEpochMillis = now, memberCodes = listOf("C2"), isActive = true))
            repository.upsertCycle(
                RotationCycle(
                    id = "cyc_orig",
                    name = "Ciclo Base",
                    description = "Rotación principal",
                    serviceDurationMinutes = 180,
                    outageDurationMinutes = 540,
                    referenceEpochMillis = now - 86_400_000L,
                    orderedGroupIds = listOf("g1", "g2"),
                    isActive = true
                )
            )
        }

        val vm = registerVm({ CircuitsViewModel(context, repository, prefsRepo) }, CircuitsViewModel::class.java)
        vm.selectPrimaryTab(CircuitsPrimaryTab.PROGRAMMING)
        vm.selectProgrammingSubTab(ProgrammingSubTab.CYCLES)
        runBlocking { vm.uiState.first { !it.isLoading } }

        composeRule.setContent {
            LuzIslaTheme {
                CircuitsScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_primary_tab_programming").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("cycle_options_button_cyc_orig").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Cancel leaves DB clean (zero orphans)
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_options_button_cyc_orig"))
        composeRule.onNodeWithTag("cycle_duplicate_button_cyc_orig").assertDoesNotExist()
        composeRule.onNodeWithTag("cycle_options_button_cyc_orig").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_duplicate_button_cyc_orig"))
        composeRule.onNodeWithTag("cycle_duplicate_button_cyc_orig").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Duplicar ciclo").assertIsDisplayed()
        composeRule.onNodeWithText("Cancelar").performClick()
        composeRule.waitForIdle()
        runBlocking<Unit> {
            assertEquals(1, db.rotationCycleDao().getAllOnce().size)
            assertEquals(2, db.scheduleGroupDao().getAllOnce().size)
        }

        // Confirm creates inactive copy with cloned groups & preserves originals and circuit.groupId
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_options_button_cyc_orig"))
        composeRule.onNodeWithTag("cycle_options_button_cyc_orig").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("cycle_duplicate_button_cyc_orig"))
        composeRule.onNodeWithTag("cycle_duplicate_button_cyc_orig").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Guardar").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) { vm.uiState.value.cycles.size == 2 }

        runBlocking<Unit> {
            val allCycles = db.rotationCycleDao().getAllOnce().map { it.toDomain() }
            assertEquals(2, allCycles.size)
            val copiedCycle = allCycles.first { it.id != "cyc_orig" }
            assertEquals("Ciclo Base (copia)", copiedCycle.name)
            assertFalse(copiedCycle.isActive)
            assertEquals(180, copiedCycle.serviceDurationMinutes)
            assertEquals(540, copiedCycle.outageDurationMinutes)
            assertEquals(2, copiedCycle.orderedGroupIds.size)
            assertTrue(copiedCycle.orderedGroupIds.none { it == "g1" || it == "g2" })

            val allGroups = db.scheduleGroupDao().getAllOnce().map { it.toDomain() }
            assertEquals(4, allGroups.size)
            val clonedFirst = allGroups.first { it.id == copiedCycle.orderedGroupIds[0] }
            val clonedSecond = allGroups.first { it.id == copiedCycle.orderedGroupIds[1] }
            assertEquals("G1 (copia)", clonedFirst.name)
            assertEquals(listOf("C1"), clonedFirst.memberCodes)
            assertFalse(clonedFirst.isActive)
            assertEquals("G2 (copia)", clonedSecond.name)
            assertEquals(listOf("C2"), clonedSecond.memberCodes)
            assertFalse(clonedSecond.isActive)

            // Original groups & circuit.groupId untouched; governing cycle remains cyc_orig
            assertEquals("g1", db.circuitDao().getByCode("C1")!!.groupId)
            assertEquals("g2", db.circuitDao().getByCode("C2")!!.groupId)
            assertEquals("cyc_orig", vm.uiState.value.governingCycleIdNow)
        }
    }

    @Test
    fun circuitsScreen_duplicateGroup_preservesMembersAndTiming_defaultsSinCiclo_andKeepsOriginalIntact() {
        val refMillis = epochAt(LocalDate.of(2026, 12, 1), 6, 0)
        runBlocking<Unit> {
            repository.upsertCircuit(Circuit(code = "C0", groupId = "g0", scheduleType = ScheduleType.ROTATING, isActive = true))
            repository.upsertCircuit(Circuit(code = "C1", groupId = "g1", scheduleType = ScheduleType.ROTATING, isActive = true))
            repository.upsertCircuit(Circuit(code = "C2", groupId = "g1", scheduleType = ScheduleType.ROTATING, isActive = true))
            repository.upsertGroup(
                ScheduleGroup(
                    id = "g0",
                    name = "G0",
                    serviceDurationMinutes = 180,
                    outageDurationMinutes = 540,
                    referenceEpochMillis = refMillis,
                    phaseOffsetMinutes = 0,
                    isActive = true,
                    memberCodes = listOf("C0")
                )
            )
            repository.upsertGroup(
                ScheduleGroup(
                    id = "g1",
                    name = "G1",
                    description = "Bloque mañana",
                    serviceDurationMinutes = 180,
                    outageDurationMinutes = 540,
                    referenceEpochMillis = refMillis,
                    phaseOffsetMinutes = 180,
                    isActive = true,
                    memberCodes = listOf("C1", "C2")
                )
            )
            repository.upsertCycle(
                RotationCycle(
                    id = "cyc_1",
                    name = "Ciclo 3x9",
                    serviceDurationMinutes = 180,
                    outageDurationMinutes = 540,
                    referenceEpochMillis = refMillis,
                    orderedGroupIds = listOf("g0", "g1"),
                    isActive = true
                )
            )
        }

        val vm = registerVm({ CircuitsViewModel(context, repository, prefsRepo) }, CircuitsViewModel::class.java)
        vm.selectPrimaryTab(CircuitsPrimaryTab.PROGRAMMING)
        vm.selectProgrammingSubTab(ProgrammingSubTab.GROUPS)
        runBlocking { vm.uiState.first { !it.isLoading } }

        composeRule.setContent {
            LuzIslaTheme {
                CircuitsScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("circuits_primary_tab_programming").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_tab_groups").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("group_options_button_g1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Verify gear tray exclusivity between g0 and g1 and access duplicate + members inside tray
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("group_options_button_g0"))
        composeRule.onNodeWithTag("group_options_button_g0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("group_actions_row_g0").assertExists()

        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("group_options_button_g1"))
        composeRule.onNodeWithTag("group_duplicate_button_g1").assertDoesNotExist()
        composeRule.onNodeWithTag("group_options_button_g1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("group_actions_row_g0").assertDoesNotExist()
        composeRule.onNodeWithTag("group_members_button_g1").assertExists()
        composeRule.onNodeWithTag("circuits_lazy_column").performScrollToNode(hasTestTag("group_duplicate_button_g1"))
        composeRule.onNodeWithTag("group_duplicate_button_g1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Duplicar grupo").assertIsDisplayed()
        composeRule.onNodeWithText("Guardar").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) { vm.uiState.value.groups.size == 3 }

        runBlocking<Unit> {
            val groups = db.scheduleGroupDao().getAllOnce().map { it.toDomain() }
            assertEquals(3, groups.size)
            val copied = groups.first { it.id != "g0" && it.id != "g1" }
            assertNotEquals("g1", copied.id)
            assertEquals("G1 (copia)", copied.name)
            assertEquals("Bloque mañana", copied.description)
            assertEquals(listOf("C1", "C2"), copied.memberCodes)
            assertEquals(180, copied.serviceDurationMinutes)
            assertEquals(540, copied.outageDurationMinutes)
            assertEquals(refMillis, copied.referenceEpochMillis)
            assertEquals(180, copied.phaseOffsetMinutes)
            assertTrue(copied.isActive)

            // Original group and cycle membership stay completely untouched; C1/C2 keep g1
            val original = groups.first { it.id == "g1" }
            assertEquals(listOf("C1", "C2"), original.memberCodes)
            val cyc = db.rotationCycleDao().getAllOnce().first().toDomain()
            assertEquals(listOf("g0", "g1"), cyc.orderedGroupIds)
            assertEquals("g1", db.circuitDao().getByCode("C1")!!.groupId)
        }
    }
}
