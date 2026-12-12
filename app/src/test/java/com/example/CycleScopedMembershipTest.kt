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
import com.example.domain.model.CircuitRelation
import com.example.domain.model.RelationType
import com.example.domain.model.RotationCycle
import com.example.domain.model.RuleSource
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.model.ScheduledState
import com.example.ui.screens.circuits.GroupMembersPickerDialog
import com.example.ui.screens.circuits.RelationEditorDialog
import com.example.ui.theme.LuzIslaTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CycleScopedMembershipTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @get:Rule
    val composeRule = createComposeRule()

    private val zone: ZoneId = ScheduleEngine.HAVANA_ZONE

    private fun createInMemoryRepository(): Pair<AppDatabase, LuzIslaRepository> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dataStore = PreferenceDataStoreFactory.create(
            produceFile = { tempFolder.newFile("cycle_scoped_${System.nanoTime()}.preferences_pb") }
        )
        val prefsRepo = UserPreferencesRepository(dataStore)
        return db to LuzIslaRepository(db, prefsRepo)
    }

    private fun epochAt(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `updateGroupMembers and saveGroupWithCycle allow reusing circuits across different cycles while preserving intra-cycle exclusivity`() = runTest {
        val (db, repo) = createInMemoryRepository()
        try {
            val ref1 = epochAt(LocalDate.of(2026, 11, 22), 12)
            val ref2 = epochAt(LocalDate.of(2026, 12, 4), 8)

            val cA210 = Circuit(code = "A210", customName = "Camilo", groupId = "g1_old", scheduleType = ScheduleType.ROTATING)
            val cA050 = Circuit(code = "A050", groupId = "g1_old", scheduleType = ScheduleType.ROTATING)
            val cA060 = Circuit(code = "A060", groupId = "g2_old", scheduleType = ScheduleType.ROTATING)

            val g1Old = ScheduleGroup(
                id = "g1_old",
                name = "G1 4x12",
                serviceDurationMinutes = 240,
                outageDurationMinutes = 720,
                referenceEpochMillis = ref1,
                phaseOffsetMinutes = 0,
                memberCodes = listOf("A210", "A050")
            )
            val g2Old = ScheduleGroup(
                id = "g2_old",
                name = "G2 4x12",
                serviceDurationMinutes = 240,
                outageDurationMinutes = 720,
                referenceEpochMillis = ref1,
                phaseOffsetMinutes = 240,
                memberCodes = listOf("A060")
            )
            val cycOld = RotationCycle(
                id = "cyc_old",
                name = "Ciclo 12x4",
                serviceDurationMinutes = 240,
                outageDurationMinutes = 720,
                referenceEpochMillis = ref1,
                orderedGroupIds = listOf("g1_old", "g2_old"),
                isActive = true
            )
            val cycNew = RotationCycle(
                id = "cyc_new",
                name = "3h/12h",
                serviceDurationMinutes = 180,
                outageDurationMinutes = 720,
                referenceEpochMillis = ref2,
                orderedGroupIds = emptyList(),
                isActive = true
            )

            repo.upsertCircuit(cA210)
            repo.upsertCircuit(cA050)
            repo.upsertCircuit(cA060)
            repo.upsertGroup(g1Old)
            repo.upsertGroup(g2Old)
            repo.upsertCycle(cycOld)
            repo.upsertCycle(cycNew)

            // Save G1 3x12 inside cyc_new with A210 + A050 (already in g1_old of cyc_old)
            val g1New = ScheduleGroup(
                id = "g1_new",
                name = "G1 3x12",
                referenceEpochMillis = ref2
            )
            repo.saveGroupWithCycle(g1New, setOf("A210", "A050"), targetCycleId = "cyc_new")

            var snap = repo.getCurrentSnapshot()
            assertEquals(setOf("A210", "A050"), snap.membersOfGroup("g1_old").toSet())
            assertEquals(setOf("A210", "A050"), snap.membersOfGroup("g1_new").toSet())
            assertTrue("g1_new" in snap.cycles.first { it.id == "cyc_new" }.orderedGroupIds)

            // Save G2 3x12 inside the SAME cyc_new containing A210 -> removes A210 from g1_new, NOT from g1_old!
            val g2New = ScheduleGroup(
                id = "g2_new",
                name = "G2 3x12",
                referenceEpochMillis = ref2
            )
            repo.saveGroupWithCycle(g2New, setOf("A210", "A060"), targetCycleId = "cyc_new")

            snap = repo.getCurrentSnapshot()
            assertEquals(setOf("A210", "A050"), snap.membersOfGroup("g1_old").toSet())
            assertEquals(setOf("A060"), snap.membersOfGroup("g2_old").toSet())
            assertEquals(setOf("A050"), snap.membersOfGroup("g1_new").toSet())
            assertEquals(setOf("A210", "A060"), snap.membersOfGroup("g2_new").toSet())

            // Direct circuit edit keeps 1 group per cycle
            val updatedA210 = snap.circuits.first { it.code == "A210" }
            repo.upsertCircuitWithGroups(updatedA210, setOf("g1_old", "g2_old", "g1_new"))
            snap = repo.getCurrentSnapshot()
            // Last selected within cyc_old wins ("g2_old"), plus "g1_new" in cyc_new
            assertFalse("A210" in snap.membersOfGroup("g1_old"))
            assertTrue("A210" in snap.membersOfGroup("g2_old"))
            assertTrue("A210" in snap.membersOfGroup("g1_new"))
            assertFalse("A210" in snap.membersOfGroup("g2_new"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `option A filters inactive cycles and toggleCycleActive switches active status across cycle and groups`() = runTest {
        val (db, repo) = createInMemoryRepository()
        try {
            val ref1 = epochAt(LocalDate.of(2026, 11, 22), 12)
            val ref2 = epochAt(LocalDate.of(2026, 12, 4), 8)
            val evalTime = epochAt(LocalDate.of(2026, 12, 4), 9) // Service in cyc_new (08:00..11:00)

            val circuit = Circuit(code = "A210", groupId = "g1_old", scheduleType = ScheduleType.ROTATING)
            val g1Old = ScheduleGroup(
                id = "g1_old",
                name = "G1 4x12",
                serviceDurationMinutes = 240,
                outageDurationMinutes = 720,
                referenceEpochMillis = ref1,
                phaseOffsetMinutes = 0,
                isActive = true,
                memberCodes = listOf("A210")
            )
            val g1New = ScheduleGroup(
                id = "g1_new",
                name = "G1 3x12",
                serviceDurationMinutes = 180,
                outageDurationMinutes = 720,
                referenceEpochMillis = ref2,
                phaseOffsetMinutes = 0,
                isActive = false,
                memberCodes = listOf("A210")
            )
            val cycOld = RotationCycle(
                id = "cyc_old",
                name = "Ciclo 12x4",
                serviceDurationMinutes = 240,
                outageDurationMinutes = 720,
                referenceEpochMillis = ref1,
                orderedGroupIds = listOf("g1_old"),
                isActive = true
            )
            val cycNew = RotationCycle(
                id = "cyc_new",
                name = "3h/12h",
                serviceDurationMinutes = 180,
                outageDurationMinutes = 720,
                referenceEpochMillis = ref2,
                orderedGroupIds = listOf("g1_new"),
                isActive = false
            )

            repo.upsertCircuit(circuit)
            repo.upsertGroup(g1Old)
            repo.upsertGroup(g1New)
            repo.upsertCycle(cycOld)
            repo.upsertCycle(cycNew)

            // With cyc_new inactive, evaluation falls back to active cyc_old
            var snap = repo.getCurrentSnapshot()
            var eval = ScheduleEngine.evaluateCircuit(circuit, snap, Instant.ofEpochMilli(evalTime), zone)
            assertEquals("g1_old", eval.group?.id)

            // Toggle cyc_new ON and cyc_old OFF -> uses cyc_new
            repo.toggleCycleActive("cyc_new")
            repo.toggleCycleActive("cyc_old")
            snap = repo.getCurrentSnapshot()
            assertTrue(snap.cycles.first { it.id == "cyc_new" }.isActive)
            assertTrue(snap.groups.first { it.id == "g1_new" }.isActive)
            assertFalse(snap.cycles.first { it.id == "cyc_old" }.isActive)
            assertFalse(snap.groups.first { it.id == "g1_old" }.isActive)

            eval = ScheduleEngine.evaluateCircuit(circuit, snap, Instant.ofEpochMilli(evalTime), zone)
            assertEquals("g1_new", eval.group?.id)
            assertEquals(ScheduledState.SERVICE_SCHEDULED, eval.state)
            assertEquals(RuleSource.ROTATING_GROUP, eval.ruleSource)

            // Toggle cyc_new OFF too -> both inactive -> UNKNOWN
            repo.toggleCycleActive("cyc_new")
            snap = repo.getCurrentSnapshot()
            eval = ScheduleEngine.evaluateCircuit(circuit, snap, Instant.ofEpochMilli(evalTime), zone)
            assertEquals(ScheduledState.UNKNOWN, eval.state)
            assertEquals(RuleSource.NONE, eval.ruleSource)
        } finally {
            db.close()
        }
    }

    @Test
    fun `option B automatically switches cycles by referenceEpochMillis and splits transition day cleanly`() {
        val dec3 = LocalDate.of(2026, 12, 3)
        val dec4 = LocalDate.of(2026, 12, 4)
        val dec5 = LocalDate.of(2026, 12, 5)
        val refOld = epochAt(LocalDate.of(2026, 12, 3), 0, 0) // Dec 3 00:00 -> service 00:00..04:00, outage 04:00..16:00, service 16:00..20:00, outage 20:00..08:00 Dec 4
        val refNew = epochAt(dec4, 8, 0) // Dec 4 08:00 -> service 08:00..11:00, outage 11:00..23:00, service 23:00..02:00 Dec 5

        val circuit = Circuit(code = "A210", groupId = "g1_old", scheduleType = ScheduleType.ROTATING)
        val g1Old = ScheduleGroup(
            id = "g1_old",
            name = "G1 4x12",
            serviceDurationMinutes = 240,
            outageDurationMinutes = 720,
            referenceEpochMillis = refOld,
            phaseOffsetMinutes = 0,
            isActive = true,
            memberCodes = listOf("A210")
        )
        val g1New = ScheduleGroup(
            id = "g1_new",
            name = "G1 3x12",
            serviceDurationMinutes = 180,
            outageDurationMinutes = 720,
            referenceEpochMillis = refNew,
            phaseOffsetMinutes = 0,
            isActive = true,
            memberCodes = listOf("A210")
        )
        val cycOld = RotationCycle(
            id = "cyc_old",
            name = "Ciclo 12x4",
            serviceDurationMinutes = 240,
            outageDurationMinutes = 720,
            referenceEpochMillis = refOld,
            orderedGroupIds = listOf("g1_old"),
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
            circuits = listOf(circuit),
            groups = listOf(g1Old, g1New),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList(),
            cycles = listOf(cycOld, cycNew)
        )

        // Past date (Dec 3 17:00) uses cycOld (SERVICE 16:00..20:00)
        val evalDec3 = ScheduleEngine.evaluateCircuit(circuit, snapshot, Instant.ofEpochMilli(epochAt(dec3, 17)), zone)
        assertEquals("g1_old", evalDec3.group?.id)
        assertEquals(ScheduledState.SERVICE_SCHEDULED, evalDec3.state)

        // Dec 4 06:00 (before 08:00 transition) still uses cycOld (OUTAGE 20:00..08:00)
        val evalDec4Early = ScheduleEngine.evaluateCircuit(circuit, snapshot, Instant.ofEpochMilli(epochAt(dec4, 6)), zone)
        assertEquals("g1_old", evalDec4Early.group?.id)
        assertEquals(ScheduledState.OUTAGE_SCHEDULED, evalDec4Early.state)

        // Dec 4 09:00 (after 08:00 transition) switches to cycNew (SERVICE 08:00..11:00)
        val evalDec4New = ScheduleEngine.evaluateCircuit(circuit, snapshot, Instant.ofEpochMilli(epochAt(dec4, 9)), zone)
        assertEquals("g1_new", evalDec4New.group?.id)
        assertEquals(ScheduledState.SERVICE_SCHEDULED, evalDec4New.state)

        // Transition day Dec 4 timeline splits cleanly at 08:00
        val daySegments = ScheduleEngine.getTimelineForDay(circuit.code, snapshot, dec4, zone)
        assertEquals(4, daySegments.size)
        // 00:00..08:00 -> OUTAGE (from cycOld)
        assertEquals(epochAt(dec4, 0), daySegments[0].startMillis)
        assertEquals(epochAt(dec4, 8), daySegments[0].endMillis)
        assertEquals(ScheduledState.OUTAGE_SCHEDULED, daySegments[0].state)
        // 08:00..11:00 -> SERVICE (from cycNew)
        assertEquals(epochAt(dec4, 8), daySegments[1].startMillis)
        assertEquals(epochAt(dec4, 11), daySegments[1].endMillis)
        assertEquals(ScheduledState.SERVICE_SCHEDULED, daySegments[1].state)
        // 11:00..23:00 -> OUTAGE (from cycNew)
        assertEquals(epochAt(dec4, 11), daySegments[2].startMillis)
        assertEquals(epochAt(dec4, 23), daySegments[2].endMillis)
        assertEquals(ScheduledState.OUTAGE_SCHEDULED, daySegments[2].state)
        // 23:00..24:00 -> SERVICE (from cycNew)
        assertEquals(epochAt(dec4, 23), daySegments[3].startMillis)
        assertEquals(epochAt(dec5, 0), daySegments[3].endMillis)
        assertEquals(ScheduledState.SERVICE_SCHEDULED, daySegments[3].state)

        // Group range visibility helper respects transition boundaries
        val dec3Start = epochAt(dec3, 0)
        val dec4Start = epochAt(dec4, 0)
        val dec5Start = epochAt(dec5, 0)
        assertTrue(ScheduleEngine.isGroupEffectiveInRange(g1Old, snapshot, dec3Start, dec4Start))
        assertFalse(ScheduleEngine.isGroupEffectiveInRange(g1New, snapshot, dec3Start, dec4Start))
        assertTrue(ScheduleEngine.isGroupEffectiveInRange(g1Old, snapshot, dec4Start, dec5Start))
        assertTrue(ScheduleEngine.isGroupEffectiveInRange(g1New, snapshot, dec4Start, dec5Start))
        assertFalse(ScheduleEngine.isGroupEffectiveInRange(g1Old, snapshot, dec5Start, epochAt(LocalDate.of(2026, 12, 6), 0)))
        assertTrue(ScheduleEngine.isGroupEffectiveInRange(g1New, snapshot, dec5Start, epochAt(LocalDate.of(2026, 12, 6), 0)))
    }

    @Test
    fun `GroupMembersPickerDialog allows picking circuits from other cycles while hiding same-cycle duplicates`() {
        val ref1 = epochAt(LocalDate.of(2026, 11, 22), 12)
        val ref2 = epochAt(LocalDate.of(2026, 12, 4), 8)

        val circuits = listOf(
            Circuit(code = "A210", customName = "Camilo", groupId = "g1_old", scheduleType = ScheduleType.ROTATING),
            Circuit(code = "A050", customName = "Santa Fe", groupId = "g2_new", scheduleType = ScheduleType.ROTATING),
            Circuit(code = "A030", customName = "Fijo", scheduleType = ScheduleType.FIXED)
        )
        val g1Old = ScheduleGroup(id = "g1_old", name = "G1 4x12", referenceEpochMillis = ref1, memberCodes = listOf("A210"))
        val g1New = ScheduleGroup(id = "g1_new", name = "G1 3x12", referenceEpochMillis = ref2, memberCodes = emptyList())
        val g2New = ScheduleGroup(id = "g2_new", name = "G2 3x12", referenceEpochMillis = ref2, memberCodes = listOf("A050"))
        val cycOld = RotationCycle(id = "cyc_old", name = "Ciclo 12x4", referenceEpochMillis = ref1, orderedGroupIds = listOf("g1_old"))
        val cycNew = RotationCycle(id = "cyc_new", name = "3h/12h", referenceEpochMillis = ref2, orderedGroupIds = listOf("g1_new", "g2_new"))

        var confirmed: Set<String>? = null
        composeRule.setContent {
            LuzIslaTheme {
                GroupMembersPickerDialog(
                    groupName = "G1 3x12",
                    allCircuits = circuits,
                    initialSelectedCodes = emptySet(),
                    currentGroupId = "g1_new",
                    targetCycleId = "cyc_new",
                    groups = listOf(g1Old, g1New, g2New),
                    cycles = listOf(cycOld, cycNew),
                    onDismiss = {},
                    onConfirm = { confirmed = it }
                )
            }
        }
        composeRule.waitForIdle()

        // A210 belongs only to cyc_old -> must be visible with "En otro ciclo: G1 4x12 (Ciclo 12x4)"
        composeRule.onNodeWithText("A210 – Camilo").assertIsDisplayed()
        composeRule.onNodeWithText("En otro ciclo: G1 4x12 (Ciclo 12x4)").assertIsDisplayed()
        // A030 has no group -> visible
        composeRule.onNodeWithText("A030 – Fijo").assertIsDisplayed()
        // A050 is already in G2 3x12 of the SAME cycle cyc_new -> hidden!
        composeRule.onNodeWithText("A050 – Santa Fe").assertDoesNotExist()

        composeRule.onNodeWithText("A210 – Camilo").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Aplicar (1)").performClick()
        composeRule.waitForIdle()

        assertEquals(setOf("A210"), confirmed)
    }

    @Test
    fun `issue 25 - dates before earliest active cycle evaluate to UNKNOWN consistently across engine and cycle views`() {
        val nov21 = LocalDate.of(2026, 11, 21)
        val nov22 = LocalDate.of(2026, 11, 22)
        val nov23 = LocalDate.of(2026, 11, 23)
        val ref1 = epochAt(nov22, 12, 0)
        val ref2 = epochAt(LocalDate.of(2026, 12, 4), 8, 0)

        val circuit = Circuit(code = "A210", groupId = "g1", scheduleType = ScheduleType.ROTATING)
        val g1 = ScheduleGroup(
            id = "g1",
            name = "G1",
            serviceDurationMinutes = 240,
            outageDurationMinutes = 720,
            referenceEpochMillis = ref1,
            phaseOffsetMinutes = 0,
            isActive = true,
            memberCodes = listOf("A210")
        )
        val g2 = ScheduleGroup(
            id = "g2",
            name = "G2",
            serviceDurationMinutes = 180,
            outageDurationMinutes = 720,
            referenceEpochMillis = ref2,
            phaseOffsetMinutes = 0,
            isActive = true,
            memberCodes = listOf("A210")
        )
        val cyc1 = RotationCycle(
            id = "cyc1",
            name = "Ciclo 1",
            serviceDurationMinutes = 240,
            outageDurationMinutes = 720,
            referenceEpochMillis = ref1,
            orderedGroupIds = listOf("g1"),
            isActive = true
        )
        val cyc2 = RotationCycle(
            id = "cyc2",
            name = "Ciclo 2",
            serviceDurationMinutes = 180,
            outageDurationMinutes = 720,
            referenceEpochMillis = ref2,
            orderedGroupIds = listOf("g2"),
            isActive = true
        )
        val snapshot = ScheduleSnapshot(
            circuits = listOf(circuit),
            groups = listOf(g1, g2),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList(),
            cycles = listOf(cyc1, cyc2)
        )

        val candidates = ScheduleEngine.resolveCandidateRotatingGroups(circuit, snapshot)
        // Before earliest cycle's activation day -> no rotating group active, timeline is UNKNOWN
        assertEquals(null, ScheduleEngine.selectEffectiveRotatingGroupAt(candidates, epochAt(nov21, 18, 0)))
        assertFalse(ScheduleEngine.isGroupEffectiveInRange(g1, snapshot, epochAt(nov21, 0, 0), epochAt(nov22, 0, 0)))
        assertEquals(null, ScheduleEngine.resolveGoverningActiveCycleForDay(snapshot, nov21, zone))
        assertTrue(ScheduleEngine.resolveEffectiveGroupsForDay(snapshot, nov21, zone).isEmpty())

        val evalNov21 = ScheduleEngine.evaluateCircuit(circuit, snapshot, Instant.ofEpochMilli(epochAt(nov21, 18, 0)), zone)
        assertEquals(ScheduledState.UNKNOWN, evalNov21.state)
        assertEquals(RuleSource.NONE, evalNov21.ruleSource)

        // On activation day Nov 22, modular schedule matches resolveGoverningActiveCycleForDay:
        // 00:00..12:00 OUTAGE, 12:00..16:00 SERVICE, 16:00..24:00 OUTAGE
        val nov22Segments = ScheduleEngine.getTimelineForDay("A210", snapshot, nov22, zone)
        assertEquals(3, nov22Segments.size)
        assertEquals(ScheduledState.OUTAGE_SCHEDULED, nov22Segments[0].state)
        assertEquals(epochAt(nov22, 12, 0), nov22Segments[0].endMillis)
        assertEquals(ScheduledState.SERVICE_SCHEDULED, nov22Segments[1].state)
        assertEquals(epochAt(nov22, 16, 0), nov22Segments[1].endMillis)
        assertEquals(ScheduledState.OUTAGE_SCHEDULED, nov22Segments[2].state)
        assertEquals(epochAt(nov23, 0, 0), nov22Segments[2].endMillis)
        assertTrue(ScheduleEngine.isGroupEffectiveInRange(g1, snapshot, epochAt(nov22, 0, 0), epochAt(nov23, 0, 0)))
    }

    @Test
    fun `issue 26 - saving a second synchronized relation disables previous active sync and dialog warns user`() = runTest {
        val (db, repo) = createInMemoryRepository()
        try {
            val a210 = Circuit(code = "A210", customName = "Camilo")
            val a060 = Circuit(code = "A060", customName = "Nueva Gerona")
            val a080 = Circuit(code = "A080", customName = "Chacón")
            repo.upsertCircuit(a210)
            repo.upsertCircuit(a060)
            repo.upsertCircuit(a080)

            val firstSync = CircuitRelation(
                id = "rel_1",
                sourceCircuitCode = "A210",
                targetCircuitCode = "A060",
                relationType = RelationType.MISMO_HORARIO,
                syncRuleEnabled = true
            )
            val infoRel = CircuitRelation(
                id = "rel_info",
                sourceCircuitCode = "A210",
                targetCircuitCode = "A080",
                relationType = RelationType.INFORMATIVA,
                syncRuleEnabled = false
            )
            repo.upsertRelation(firstSync)
            repo.upsertRelation(infoRel)

            // Saving another active synchronized relation for A210 automatically turns off sync on rel_1
            val secondSync = CircuitRelation(
                id = "rel_2",
                sourceCircuitCode = "A210",
                targetCircuitCode = "A080",
                relationType = RelationType.DEPENDIENTE,
                syncRuleEnabled = true
            )
            repo.upsertRelation(secondSync)

            val stored = repo.getCurrentSnapshot().relations.associateBy { it.id }
            assertFalse(stored.getValue("rel_1").syncRuleEnabled)
            assertTrue(stored.getValue("rel_2").syncRuleEnabled)
            assertFalse(stored.getValue("rel_info").syncRuleEnabled)

            composeRule.setContent {
                LuzIslaTheme {
                    RelationEditorDialog(
                        circuits = listOf(a210, a060, a080),
                        existing = null,
                        existingRelations = listOf(stored.getValue("rel_2"), stored.getValue("rel_info")),
                        onDismiss = {},
                        onSave = { _, _, _, _, _, _ -> }
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("relation_sync_conflict_warning").performScrollTo().assertIsDisplayed()
        } finally {
            db.close()
        }
    }
}
