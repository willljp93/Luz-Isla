package com.example

import com.example.data.local.RotationCycleEntity
import com.example.domain.engine.ScheduleEngine
import com.example.domain.model.Circuit
import com.example.domain.model.CyclePhaseMode
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.model.ScheduledState
import com.example.transfer.ConfigCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Regresión del 6x6 publicado por la Empresa Eléctrica Isla de la Juventud
 * desde el 28-12-2026: 7 grupos escalonados cada 1 h, con un salto mayor
 * antes de G5. En modo Automático la app ajustaba la afectación a 36 h y
 * reescribía los desfases como índice * 6 h; en Personalizado debe conservar
 * paso 60 min, desfases exactos y afectación de 6 h.
 */
class CycleCustomPhaseTest {

    private val date: LocalDate = LocalDate.of(2026, 12, 28)

    private fun havanaMillis(day: LocalDate, hour: Int, minute: Int = 0): Long =
        day.atTime(LocalTime.of(hour, minute))
            .atZone(ScheduleEngine.HAVANA_ZONE)
            .toInstant()
            .toEpochMilli()

    // grupo -> (circuitos, desfase min, inicios de servicio el 28-12)
    private val groupsSpec = listOf(
        Triple(listOf("A480", "A090"), 0, listOf(9, 21)),
        Triple(listOf("A210", "A050"), 60, listOf(10, 22)),
        Triple(listOf("A070", "A133"), 120, listOf(11, 23)),
        Triple(listOf("A060"), 180, listOf(0, 12)),
        Triple(listOf("A220", "A040"), 360, listOf(3, 15)),
        Triple(listOf("A010", "A310", "A330", "A340"), 420, listOf(4, 16)),
        Triple(listOf("A147"), 480, listOf(5, 17))
    )

    private fun buildSnapshot(): ScheduleSnapshot {
        val ref = havanaMillis(date, 9, 0)
        val groups = groupsSpec.mapIndexed { idx, (codes, offset, _) ->
            ScheduleGroup(
                id = "g${idx + 1}",
                name = "6x6 G${idx + 1}",
                serviceDurationMinutes = 360,
                outageDurationMinutes = 360,
                referenceEpochMillis = ref,
                phaseOffsetMinutes = offset,
                memberCodes = codes
            )
        }
        val circuits = groupsSpec.flatMapIndexed { idx, (codes, _, _) ->
            codes.map { Circuit(code = it, groupId = "g${idx + 1}", scheduleType = ScheduleType.ROTATING) }
        }
        val cycle = RotationCycle(
            id = "cyc_6x6_20261228",
            name = "6h/6h",
            description = "28.12.26",
            serviceDurationMinutes = 360,
            outageDurationMinutes = 360,
            referenceEpochMillis = ref,
            orderedGroupIds = groups.map { it.id },
            isActive = true,
            phaseMode = CyclePhaseMode.CUSTOM,
            customPhaseStepMinutes = 60,
            customPhaseOffsetsMinutes = groupsSpec.map { it.second }
        )
        return ScheduleSnapshot(
            circuits = circuits,
            groups = groups,
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList(),
            cycles = listOf(cycle)
        )
    }

    @Test
    fun `custom 6x6 cycle keeps 6h outage and exact offsets instead of 36h`() {
        val cycle = buildSnapshot().cycles.single()
        assertTrue(cycle.isCustomPhase)
        assertEquals(60, cycle.phaseStepMinutes)
        assertEquals(360, cycle.effectiveOutageMinutes)
        assertEquals(
            listOf(0, 60, 120, 180, 360, 420, 480),
            cycle.orderedGroupIds.indices.map { cycle.phaseOffsetForGroup(it) }
        )
        // El mismo ciclo en Automático sí estiraba a 36 h: contraste histórico.
        val automatic = cycle.copy(
            phaseMode = CyclePhaseMode.AUTOMATIC,
            customPhaseStepMinutes = null,
            customPhaseOffsetsMinutes = emptyList()
        )
        assertEquals(36 * 60, automatic.effectiveOutageMinutes)
        assertEquals(2, automatic.maxGroupsSupported)
    }

    @Test
    fun `seven staggered groups match published service windows on 2026-12-28`() {
        val snapshot = buildSnapshot()
        groupsSpec.forEachIndexed { idx, (codes, _, starts) ->
            codes.forEach { code ->
                val circuit = snapshot.circuits.first { it.code == code }
                starts.forEach { startHour ->
                    val inside = ScheduleEngine.evaluateCircuit(
                        circuit,
                        snapshot,
                        Instant.ofEpochMilli(havanaMillis(date, startHour, 30))
                    )
                    assertEquals(
                        "$code G${idx + 1} debe tener servicio a las $startHour:30",
                        ScheduledState.SERVICE_SCHEDULED,
                        inside.state
                    )
                    assertEquals(
                        havanaMillis(date, (startHour + 6) % 24, 0) +
                            if (startHour + 6 >= 24) 24 * 3600_000L else 0L,
                        inside.currentIntervalEndMillis
                    )
                }
                // Media hora después de que termina el primer bloque: sin servicio.
                val firstEnd = (starts.first() + 6) % 24
                val outside = ScheduleEngine.evaluateCircuit(
                    circuit,
                    snapshot,
                    Instant.ofEpochMilli(havanaMillis(date, firstEnd, 30))
                )
                assertEquals(
                    "$code G${idx + 1} debe estar sin servicio a las $firstEnd:30",
                    ScheduledState.OUTAGE_SCHEDULED,
                    outside.state
                )
            }
        }
        // A220 (casa de William): servicio 15-21 y 3-9.
        val a220 = snapshot.circuits.first { it.code == "A220" }
        val evening = ScheduleEngine.evaluateCircuit(
            a220, snapshot, Instant.ofEpochMilli(havanaMillis(date, 18, 0))
        )
        assertEquals(ScheduledState.SERVICE_SCHEDULED, evening.state)
        assertEquals(havanaMillis(date, 21, 0), evening.currentIntervalEndMillis)
        assertEquals(havanaMillis(date.plusDays(1), 3, 0), evening.nextServiceStartMillis)
    }

    @Test
    fun `custom phase survives JSON export import and Room entity round trip`() {
        val snapshot = buildSnapshot()
        val payload = ConfigCodec.snapshotToPayload(
            snapshot = snapshot,
            configVersion = 26122801,
            includePersonalData = true,
            nowIso = "2026-12-28T21:00:00Z"
        )
        val json = ConfigCodec.encodeToJson(payload)
        assertTrue(json.contains("\"CUSTOM\""))
        assertTrue(json.contains("\"customPhaseStepMinutes\""))

        val decoded = ConfigCodec.decodeFromJson(json)
        val cycle = decoded.snapshot.cycles.single()
        assertEquals(CyclePhaseMode.CUSTOM, cycle.phaseMode)
        assertEquals(60, cycle.customPhaseStepMinutes)
        assertEquals(listOf(0, 60, 120, 180, 360, 420, 480), cycle.customPhaseOffsetsMinutes)
        assertEquals(360, cycle.effectiveOutageMinutes)
        assertEquals(
            listOf(0, 60, 120, 180, 360, 420, 480),
            decoded.snapshot.groups.sortedBy { it.id }.map { it.phaseOffsetMinutes }
        )

        val entity = RotationCycleEntity.fromDomain(cycle)
        assertEquals("CUSTOM", entity.phaseMode)
        assertEquals(60, entity.customPhaseStepMinutes)
        assertEquals("0,60,120,180,360,420,480", entity.customPhaseOffsetsCsv)
        assertEquals(cycle.normalized(), entity.toDomain())
    }

    @Test
    fun `legacy JSON without phase fields infers custom from staggered groups`() {
        val snapshot = buildSnapshot()
        val legacyCycle = snapshot.cycles.single().copy(
            phaseMode = CyclePhaseMode.AUTOMATIC,
            customPhaseStepMinutes = null,
            customPhaseOffsetsMinutes = emptyList()
        )
        val json = ConfigCodec.encodeToJson(
            ConfigCodec.snapshotToPayload(
                snapshot = snapshot.copy(cycles = listOf(legacyCycle)),
                configVersion = 1,
                includePersonalData = true,
                nowIso = "2026-12-28T21:00:00Z"
            )
        ).replace(Regex(""",\s*"phaseMode":\s*"AUTOMATIC",\s*"customPhaseStepMinutes":\s*null,\s*"customPhaseOffsetsMinutes":\s*\[\]"""), "")
        val decoded = ConfigCodec.decodeFromJson(json, verifySha256 = false)
        val inferred = decoded.snapshot.cycles.single()
        assertEquals(CyclePhaseMode.CUSTOM, inferred.phaseMode)
        assertEquals(60, inferred.customPhaseStepMinutes)
        assertEquals(listOf(0, 60, 120, 180, 360, 420, 480), inferred.customPhaseOffsetsMinutes)
        assertEquals(360, inferred.effectiveOutageMinutes)
    }
}
