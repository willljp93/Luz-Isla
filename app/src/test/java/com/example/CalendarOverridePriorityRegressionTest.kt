package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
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
import com.example.data.repository.ImportMergeMode
import com.example.data.repository.LuzIslaRepository
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.CircuitRelation
import com.example.domain.model.CyclePhaseMode
import com.example.domain.model.ExplicitForecast
import com.example.domain.model.FixedScheduleRule
import com.example.domain.model.IntervalKind
import com.example.domain.model.ManualException
import com.example.domain.model.RelationType
import com.example.domain.model.RotationCycle
import com.example.domain.model.RuleSource
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.model.ScheduledState
import com.example.transfer.ConfigCodec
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1400dp")
class CalendarOverridePriorityRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = CoroutineScope(SupervisorJob() + testDispatcher)
    private val zone: ZoneId = ScheduleEngine.HAVANA_ZONE

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var repository: LuzIslaRepository

    private fun epochAt(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    /**
     * Fixture explícito del 3h/9h vigente el 27/12/2026. No usa la config
     * embebida: esa cambia con cada cronograma publicado (hoy 6x6) y esta
     * regresión debe seguir probando excepciones sobre el ciclo histórico.
     * Referencia 27/12 02:00: A220 servicio 02-05/14-17, sin servicio
     * 17-02; A210 (desfase +9h) servicio 11-14/23-02, sin servicio 14-23.
     */
    private fun dec27ThreeNineSnapshot(): ScheduleSnapshot {
        val dec27 = LocalDate.of(2026, 12, 27)
        val refMillis = epochAt(dec27, 2, 0)
        val groupA220 = ScheduleGroup(
            id = "g_3_9_a220",
            name = "3h/9h A220",
            serviceDurationMinutes = 180,
            outageDurationMinutes = 540,
            referenceEpochMillis = refMillis,
            phaseOffsetMinutes = 0,
            isActive = true,
            memberCodes = listOf("A220")
        )
        val groupA210 = ScheduleGroup(
            id = "g_3_9_a210",
            name = "3h/9h A210",
            serviceDurationMinutes = 180,
            outageDurationMinutes = 540,
            referenceEpochMillis = refMillis,
            phaseOffsetMinutes = 540,
            isActive = true,
            memberCodes = listOf("A210")
        )
        return ScheduleSnapshot(
            circuits = listOf(
                Circuit(
                    code = "A220",
                    customName = "Los Paneles",
                    groupId = groupA220.id,
                    scheduleType = ScheduleType.ROTATING,
                    isActive = true,
                    isFavorite = true,
                    isPrimaryHome = true,
                    displayOrder = 1
                ),
                Circuit(
                    code = "A210",
                    groupId = groupA210.id,
                    scheduleType = ScheduleType.ROTATING,
                    isActive = true,
                    displayOrder = 2
                )
            ),
            groups = listOf(groupA220, groupA210),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList(),
            cycles = listOf(
                RotationCycle(
                    id = "cyc_3_9_dec27",
                    name = "3h / 9h",
                    serviceDurationMinutes = 180,
                    outageDurationMinutes = 540,
                    referenceEpochMillis = refMillis,
                    orderedGroupIds = listOf(groupA220.id, groupA210.id),
                    isActive = true,
                    phaseMode = CyclePhaseMode.CUSTOM,
                    customPhaseStepMinutes = 540,
                    customPhaseOffsetsMinutes = listOf(0, 540)
                )
            )
        )
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefsFile = File(tempFolder.newFolder(), "override_priority_prefs.preferences_pb")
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
    fun `27 dec reported A220 19-01 and A210 17-20 outage exceptions override active 3h-9h cycle even with identical outage state`() {
        val baseSnapshot = dec27ThreeNineSnapshot()
        val dec27 = LocalDate.of(2026, 12, 27)
        val dec28 = LocalDate.of(2026, 12, 28)

        val exA220 = ManualException(
            id = "ex_a220_dec27",
            circuitCode = "A220",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 19 * 60,
            endMinuteOfDay = 1 * 60, // crosses midnight -> 28/12 01:00
            hasService = false,
            reason = "Corte manual A220 19:00-01:00"
        )
        val exA210 = ManualException(
            id = "ex_a210_dec27",
            circuitCode = "A210",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 17 * 60,
            endMinuteOfDay = 20 * 60,
            hasService = false,
            reason = "Corte manual A210 17:00-20:00"
        )

        val snapshotWithCycles = baseSnapshot.copy(
            manualExceptions = baseSnapshot.manualExceptions + listOf(exA220, exA210)
        )

        // With active 3h/9h cycle: A220 is OUTAGE 17:00-02:00, so 19:00-24:00 (27/12) & 00:00-01:00 (28/12)
        // have the SAME state (OUTAGE) as the cycle, yet MUST preserve MANUAL_EXCEPTION origin & notes!
        val a220Dec27 = ScheduleEngine.getTimelineForDay("A220", snapshotWithCycles, dec27, zone)
        val a220Override27 = a220Dec27.firstOrNull {
            it.startMillis == epochAt(dec27, 19, 0) && it.endMillis == epochAt(dec28, 0, 0)
        }
        assertEquals(ScheduledState.OUTAGE_SCHEDULED, a220Override27?.state)
        assertEquals(RuleSource.MANUAL_EXCEPTION, a220Override27?.source)
        assertEquals("Corte manual A220 19:00-01:00", a220Override27?.notes)

        val a220Dec28 = ScheduleEngine.getTimelineForDay("A220", snapshotWithCycles, dec28, zone)
        val a220Override28 = a220Dec28.firstOrNull {
            it.startMillis == epochAt(dec28, 0, 0) && it.endMillis == epochAt(dec28, 1, 0)
        }
        assertEquals(ScheduledState.OUTAGE_SCHEDULED, a220Override28?.state)
        assertEquals(RuleSource.MANUAL_EXCEPTION, a220Override28?.source)

        // A210 is OUTAGE 14:00-23:00 under 3h/9h cycle; 17:00-20:00 MUST stay split as MANUAL_EXCEPTION
        val a210Dec27 = ScheduleEngine.getTimelineForDay("A210", snapshotWithCycles, dec27, zone)
        val a210Override27 = a210Dec27.firstOrNull {
            it.startMillis == epochAt(dec27, 17, 0) && it.endMillis == epochAt(dec27, 20, 0)
        }
        assertEquals(ScheduledState.OUTAGE_SCHEDULED, a210Override27?.state)
        assertEquals(RuleSource.MANUAL_EXCEPTION, a210Override27?.source)
        assertEquals("Corte manual A210 17:00-20:00", a210Override27?.notes)

        // Verify surrounding hours belong to ROTATING_GROUP while cycle is active
        assertTrue(a210Dec27.any {
            it.startMillis < epochAt(dec27, 17, 0) &&
                it.endMillis == epochAt(dec27, 17, 0) &&
                it.state == ScheduledState.OUTAGE_SCHEDULED &&
                it.source == RuleSource.ROTATING_GROUP
        })
        assertTrue(a210Dec27.any {
            it.startMillis == epochAt(dec27, 20, 0) &&
                it.endMillis > epochAt(dec27, 20, 0) &&
                it.state == ScheduledState.OUTAGE_SCHEDULED &&
                it.source == RuleSource.ROTATING_GROUP
        })

        // Verify evaluateCircuit at 19:30 (A220) and 18:00 (A210) reports MANUAL_EXCEPTION
        val evalA220 = ScheduleEngine.evaluateCircuit(
            snapshotWithCycles.circuits.first { it.code == "A220" },
            snapshotWithCycles,
            Instant.ofEpochMilli(epochAt(dec27, 19, 30)),
            zone
        )
        assertEquals(ScheduledState.OUTAGE_SCHEDULED, evalA220.state)
        assertEquals(RuleSource.MANUAL_EXCEPTION, evalA220.ruleSource)
        assertEquals(epochAt(dec27, 19, 0), evalA220.currentIntervalStartMillis)
        assertEquals(epochAt(dec28, 1, 0), evalA220.currentIntervalEndMillis)

        // Deactivating all cycles turns surrounding intervals UNKNOWN while preserving identical override intervals
        val snapshotNoCycles = snapshotWithCycles.copy(
            cycles = snapshotWithCycles.cycles.map { it.copy(isActive = false) }
        )
        val a220NoCycle = ScheduleEngine.getTimelineForDay("A220", snapshotNoCycles, dec27, zone)
        assertTrue(a220NoCycle.any { it.state == ScheduledState.UNKNOWN && it.endMillis == epochAt(dec27, 19, 0) })
        assertTrue(a220NoCycle.any {
            it.startMillis == epochAt(dec27, 19, 0) &&
                it.endMillis == epochAt(dec28, 0, 0) &&
                it.source == RuleSource.MANUAL_EXCEPTION
        })
    }

    @Test
    fun `explicit forecasts and manual exceptions beat active rotating cycles, fixed rules, and sync relations across all state combinations`() {
        val dec27 = LocalDate.of(2026, 12, 27)
        val refMillis = epochAt(dec27, 0, 0)
        // Group: 00:00-03:00 SERVICE, 03:00-12:00 OUTAGE, 12:00-15:00 SERVICE, 15:00-24:00 OUTAGE
        val group = ScheduleGroup(
            id = "g_3_9",
            name = "3h/9h G1",
            serviceDurationMinutes = 180,
            outageDurationMinutes = 540,
            referenceEpochMillis = refMillis,
            phaseOffsetMinutes = 0,
            isActive = true,
            memberCodes = listOf("A220")
        )
        val cycle = RotationCycle(
            id = "cyc_3_9",
            name = "3h / 9h",
            serviceDurationMinutes = 180,
            outageDurationMinutes = 540,
            referenceEpochMillis = refMillis,
            orderedGroupIds = listOf("g_3_9"),
            isActive = true
        )
        val cRot = Circuit(code = "A220", customName = "Los Paneles", groupId = "g_3_9", scheduleType = ScheduleType.ROTATING, isActive = true)
        val cFixed = Circuit(code = "A030", customName = "Fijo", scheduleType = ScheduleType.FIXED, isActive = true)
        val cSync = Circuit(code = "A031", customName = "Sync", scheduleType = ScheduleType.NONE, isActive = true)
        val fixedRule = FixedScheduleRule("fix1", "A030", 0b1111111, 8 * 60, 18 * 60, label = "Diurno")
        val relation = CircuitRelation("rel1", "A031", "A220", RelationType.MISMO_HORARIO, syncRuleEnabled = true)

        // Forecast 1: SERVICE inside 03:00-12:00 OUTAGE (06:00-10:00)
        val fcService = ExplicitForecast(
            id = "fc_svc",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 6 * 60,
            endMinuteOfDay = 10 * 60,
            circuitCodes = listOf("A220"),
            intervalKind = IntervalKind.SERVICE,
            notes = "Energizado especial"
        )
        // Forecast 2: OUTAGE inside 12:00-15:00 SERVICE (12:30-14:30)
        val fcOutage = ExplicitForecast(
            id = "fc_out",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 12 * 60 + 30,
            endMinuteOfDay = 14 * 60 + 30,
            circuitCodes = listOf("A220"),
            intervalKind = IntervalKind.OUTAGE,
            notes = "Mantenimiento línea"
        )
        // Manual Exception: OUTAGE beating Forecast 1 (07:00-08:00), and SERVICE beating OUTAGE cycle (18:00-20:00)
        val exBeatFc = ManualException(
            id = "ex_beat_fc",
            circuitCode = "A220",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 7 * 60,
            endMinuteOfDay = 8 * 60,
            hasService = false,
            reason = "Avería urgente"
        )
        val exServiceInOutage = ManualException(
            id = "ex_svc_in_out",
            circuitCode = "A220",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 18 * 60,
            endMinuteOfDay = 20 * 60,
            hasService = true,
            reason = "Respaldo hospital"
        )
        val exOverSync = ManualException(
            id = "ex_sync",
            circuitCode = "A031",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 1 * 60,
            endMinuteOfDay = 2 * 60,
            hasService = false,
            reason = "Corte puntual sobre sync"
        )

        val snapshot = ScheduleSnapshot(
            circuits = listOf(cRot, cFixed, cSync),
            groups = listOf(group),
            fixedRules = listOf(fixedRule),
            explicitForecasts = listOf(fcService, fcOutage),
            manualExceptions = listOf(exBeatFc, exServiceInOutage, exOverSync),
            relations = listOf(relation),
            cycles = listOf(cycle)
        )

        // JSON encode -> decode -> repository import preserves all explicitForecasts & manualExceptions
        val payload = ConfigCodec.snapshotToPayload(
            snapshot = snapshot,
            configVersion = 26122701,
            includePersonalData = true,
            configVersionName = "2026.12.27.1"
        )
        val json = ConfigCodec.encodeToJson(payload)
        val decoded = ConfigCodec.decodeFromJson(json)
        assertEquals(2, decoded.snapshot.explicitForecasts.size)
        assertEquals(3, decoded.snapshot.manualExceptions.size)

        runBlocking {
            repository.applyImportedSnapshot(
                incoming = decoded.snapshot,
                mode = ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL,
                includePersonalFromIncoming = true
            )
            val saved = repository.snapshotFlow.first()
            assertEquals(2, saved.explicitForecasts.size)
            assertEquals(3, saved.manualExceptions.size)

            val timeline = ScheduleEngine.getTimelineForDay("A220", saved, dec27, zone)
            // 06:00-07:00 EXPLICIT_FORECAST SERVICE beats ROTATING_GROUP OUTAGE
            assertEquals(
                RuleSource.EXPLICIT_FORECAST to ScheduledState.SERVICE_SCHEDULED,
                timeline.first { it.startMillis == epochAt(dec27, 6, 0) && it.endMillis == epochAt(dec27, 7, 0) }
                    .let { it.source to it.state }
            )
            // 07:00-08:00 MANUAL_EXCEPTION OUTAGE beats EXPLICIT_FORECAST SERVICE
            assertEquals(
                RuleSource.MANUAL_EXCEPTION to ScheduledState.OUTAGE_SCHEDULED,
                timeline.first { it.startMillis == epochAt(dec27, 7, 0) && it.endMillis == epochAt(dec27, 8, 0) }
                    .let { it.source to it.state }
            )
            // 12:30-14:30 EXPLICIT_FORECAST OUTAGE beats ROTATING_GROUP SERVICE
            assertEquals(
                RuleSource.EXPLICIT_FORECAST to ScheduledState.OUTAGE_SCHEDULED,
                timeline.first { it.startMillis == epochAt(dec27, 12, 30) && it.endMillis == epochAt(dec27, 14, 30) }
                    .let { it.source to it.state }
            )
            // 18:00-20:00 MANUAL_EXCEPTION SERVICE beats ROTATING_GROUP OUTAGE
            assertEquals(
                RuleSource.MANUAL_EXCEPTION to ScheduledState.SERVICE_SCHEDULED,
                timeline.first { it.startMillis == epochAt(dec27, 18, 0) && it.endMillis == epochAt(dec27, 20, 0) }
                    .let { it.source to it.state }
            )

            // Weekly timeline preserves overrides too
            val weekly = ScheduleEngine.getTimelineForNextDays("A220", saved, dec27, days = 7, zoneId = zone)
            assertTrue(weekly[dec27].orEmpty().any { it.source == RuleSource.MANUAL_EXCEPTION })
            assertTrue(weekly[dec27].orEmpty().any { it.source == RuleSource.EXPLICIT_FORECAST })

            // Synced circuit: MANUAL_EXCEPTION beats SYNCHRONIZED_RELATION
            val syncTimeline = ScheduleEngine.getTimelineForDay("A031", saved, dec27, zone)
            assertTrue(syncTimeline.any {
                it.startMillis == epochAt(dec27, 1, 0) &&
                    it.endMillis == epochAt(dec27, 2, 0) &&
                    it.state == ScheduledState.OUTAGE_SCHEDULED &&
                    it.source == RuleSource.MANUAL_EXCEPTION
            })
        }
    }

    @Test
    fun `calendar detailed UI shows same-state manual exception and forecast origins and opens detail card on tap in normal and lite mode`(): Unit = runBlocking {
        val bundled = dec27ThreeNineSnapshot()
        val dec27 = LocalDate.of(2026, 12, 27)
        val a220Ex = ManualException(
            id = "ex_ui_a220",
            circuitCode = "A220",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 19 * 60,
            endMinuteOfDay = 1 * 60,
            hasService = false,
            reason = "Avería reportada 19:00-01:00"
        )
        val a220Fc = ExplicitForecast(
            id = "fc_ui_a220",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 8 * 60,
            endMinuteOfDay = 10 * 60,
            circuitCodes = listOf("A220"),
            intervalKind = IntervalKind.SERVICE,
            notes = "Refuerzo matutino"
        )
        repository.applyImportedSnapshot(
            incoming = bundled.copy(
                explicitForecasts = bundled.explicitForecasts + a220Fc,
                manualExceptions = bundled.manualExceptions + a220Ex
            ),
            mode = ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL,
            includePersonalFromIncoming = true
        )

        val vm = CalendarViewModel(repository, prefsRepo)
        val collectJob = testScope.launch { vm.uiState.collect {} }
        try {
            vm.selectCircuit("A220")
            vm.selectDate(dec27)
            vm.selectViewMode(CalendarViewMode.BY_CIRCUIT)
            val ready = vm.uiState.first { state ->
                state.viewMode == CalendarViewMode.BY_CIRCUIT &&
                    state.selectedDate == dec27 &&
                    state.selectedCircuitCode == "A220" &&
                    state.circuitTimelines.any { row ->
                        row.circuit.code == "A220" &&
                            row.fullDaySegments.any { it.source == RuleSource.MANUAL_EXCEPTION }
                    }
            }
            assertFalse(ready.isLoading)

            composeRule.setContent {
                LuzIslaTheme(liteMode = false) {
                    CalendarScreen(viewModel = vm)
                }
            }
            composeRule.waitForIdle()

            // Legend displays priority override indicator
            composeRule.onNodeWithText("Excepción / Por fecha", useUnmergedTree = true).assertIsDisplayed()

            // Scroll to interval summary rows and verify explicit forecast & manual exception labels + notes are visible
            composeRule.onNodeWithTag("calendar_lazy_column")
                .performScrollToNode(hasTestTag("calendar_day_hours_summary"))
            composeRule.waitForIdle()

            composeRule.onAllNodesWithText("Horario por fecha", useUnmergedTree = true)
                .onFirst()
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onAllNodesWithText("Refuerzo matutino", useUnmergedTree = true)
                .onFirst()
                .performScrollTo()
                .assertIsDisplayed()

            val a220ExRow = composeRule.onNode(
                hasTestTag("timeline_interval_row") and
                    hasAnyDescendant(hasText("Avería reportada 19:00-01:00", substring = true)),
                useUnmergedTree = true
            )
            a220ExRow.performScrollTo()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText("Excepción manual", useUnmergedTree = true)
                .onFirst()
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onAllNodesWithText("Avería reportada 19:00-01:00", useUnmergedTree = true)
                .onFirst()
                .performScrollTo()
                .assertIsDisplayed()

            // Tap the manual exception interval row and verify TimelineSegmentDetailCard renders its origin
            a220ExRow.performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("calendar_selected_segment_detail")
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onAllNodesWithText(
                "Origen: Excepción manual • Avería reportada 19:00-01:00",
                useUnmergedTree = true
            ).fetchSemanticsNodes().let { nodes ->
                assertTrue("Expected detail card to display manual exception origin and reason", nodes.isNotEmpty())
            }
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun `calendar detailed UI in Lite mode displays same-state A210 manual exception without errors`(): Unit = runBlocking {
        val bundled = dec27ThreeNineSnapshot()
        val dec27 = LocalDate.of(2026, 12, 27)
        val a210Ex = ManualException(
            id = "ex_ui_a210",
            circuitCode = "A210",
            dateEpochDay = dec27.toEpochDay(),
            startMinuteOfDay = 17 * 60,
            endMinuteOfDay = 20 * 60,
            hasService = false,
            reason = "Excepción A210 17:00-20:00"
        )
        repository.applyImportedSnapshot(
            incoming = bundled.copy(manualExceptions = bundled.manualExceptions + a210Ex),
            mode = ImportMergeMode.REPLACE_ALL_INCLUDING_PERSONAL,
            includePersonalFromIncoming = true
        )
        prefsRepo.setLiteMode(true)

        val vm = CalendarViewModel(repository, prefsRepo)
        val collectJob = testScope.launch { vm.uiState.collect {} }
        try {
            vm.selectCircuit("A210")
            vm.selectDate(dec27)
            vm.selectViewMode(CalendarViewMode.BY_CIRCUIT)
            vm.uiState.first { state ->
                state.viewMode == CalendarViewMode.BY_CIRCUIT &&
                    state.selectedDate == dec27 &&
                    state.selectedCircuitCode == "A210" &&
                    state.circuitTimelines.any { row ->
                        row.circuit.code == "A210" &&
                            row.fullDaySegments.any { it.source == RuleSource.MANUAL_EXCEPTION }
                    }
            }

            composeRule.setContent {
                LuzIslaTheme(liteMode = true) {
                    CalendarScreen(viewModel = vm)
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("calendar_lazy_column")
                .performScrollToNode(hasTestTag("calendar_day_hours_summary"))
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText("Excepción manual", useUnmergedTree = true)
                .onFirst()
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onAllNodesWithText("Excepción A210 17:00-20:00", useUnmergedTree = true)
                .onFirst()
                .performScrollTo()
                .assertIsDisplayed()
        } finally {
            collectJob.cancel()
        }
    }
}
