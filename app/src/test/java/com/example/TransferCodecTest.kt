package com.example

import com.example.domain.model.Circuit
import com.example.domain.model.CyclePhaseMode
import com.example.domain.model.RotationCycle
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleSnapshot
import com.example.domain.model.ScheduleType
import com.example.domain.version.AppVersionConfig
import com.example.sync.HttpsSyncManager
import com.example.transfer.ConfigCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class TransferCodecTest {

    @Test
    fun `alphanumeric code round-trip preserves circuits and strips personal data when requested`() {
        val snapshot = ScheduleSnapshot(
            circuits = listOf(
                Circuit(
                    code = "A210",
                    customName = "Mi Casa",
                    comment = "Reparto Camilo",
                    scheduleType = ScheduleType.ROTATING,
                    groupId = "g1",
                    isFavorite = true,
                    isPrimaryHome = true
                ),
                Circuit(code = "A030", scheduleType = ScheduleType.FIXED)
            ),
            groups = listOf(ScheduleGroup("g1", "Grupo 1", referenceEpochMillis = 1_700_000_000_000L)),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList(),
            cycles = listOf(
                RotationCycle(
                    id = "cyc1",
                    name = "Ciclo 4x12",
                    serviceDurationMinutes = 240,
                    outageDurationMinutes = 720,
                    referenceEpochMillis = 1_700_000_000_000L,
                    orderedGroupIds = listOf("g1")
                )
            )
        )

        val payload = ConfigCodec.snapshotToPayload(
            snapshot = snapshot,
            configVersion = 3,
            includePersonalData = false,
            nowIso = "2026-11-22T14:30:00Z"
        )
        val code = ConfigCodec.encodeToAlphanumericCode(payload)
        assertTrue(code.startsWith("LUZ1-"))

        val decoded = ConfigCodec.decodeFromAlphanumericCode(code)
        assertTrue(decoded.sha256Verified)
        assertEquals(3, decoded.payload.configVersion)
        assertEquals(1_795_357_800_000L, ConfigCodec.parseGeneratedAtMillis(decoded.payload.generatedAtIso))
        assertEquals(2, decoded.snapshot.circuits.size)
        assertEquals(1, decoded.snapshot.cycles.size)
        assertEquals("Ciclo 4x12", decoded.snapshot.cycles.first().name)
        val a210 = decoded.snapshot.circuits.first { it.code == "A210" }
        assertEquals("", a210.customName)
        assertEquals("", a210.comment)
        assertFalse(a210.isFavorite)
        assertFalse(a210.isPrimaryHome)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `corrupted alphanumeric code is rejected without altering data`() {
        val snapshot = ScheduleSnapshot(
            circuits = listOf(Circuit("A210", scheduleType = ScheduleType.NONE)),
            groups = emptyList(),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )
        val payload = ConfigCodec.snapshotToPayload(snapshot, configVersion = 1, includePersonalData = false)
        val code = ConfigCodec.encodeToAlphanumericCode(payload)
        val chars = code.toCharArray()
        val mid = chars.size / 2
        chars[mid] = if (chars[mid] == 'A') 'B' else 'A'
        ConfigCodec.decodeFromAlphanumericCode(String(chars))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `incompatible code version throws informative error`() {
        ConfigCodec.decodeFromAlphanumericCode("LUZ9-ABCDEFGHJKLMNPQRST")
    }

    @Test
    fun `json export and import preserves cycles, version and summary counts`() {
        val largeCircuits = (1..40).map { i ->
            Circuit(
                code = "A${100 + i}",
                customName = "Circuito Prueba $i",
                comment = "Reparto $i",
                scheduleType = ScheduleType.ROTATING,
                groupId = "g1"
            )
        }
        val snapshot = ScheduleSnapshot(
            circuits = largeCircuits,
            groups = listOf(ScheduleGroup("g1", "Grupo 1", referenceEpochMillis = 1_700_000_000_000L)),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList(),
            cycles = listOf(
                RotationCycle(
                    id = "cyc_json",
                    name = "Ciclo General",
                    serviceDurationMinutes = 240,
                    outageDurationMinutes = 720,
                    referenceEpochMillis = 1_700_000_000_000L,
                    orderedGroupIds = listOf("g1")
                )
            )
        )
        val payload = ConfigCodec.snapshotToPayload(
            snapshot = snapshot,
            configVersion = 26112301,
            configVersionName = "2026.11.23.1",
            includePersonalData = true,
            sourceName = "Exportación Local",
            nowIso = "2026-11-22T18:00:00Z"
        )
        val jsonText = ConfigCodec.encodeToJson(payload, pretty = true)
        val decoded = ConfigCodec.decodeFromJson(jsonText)
        val summary = ConfigCodec.buildSummary(decoded)

        assertTrue(decoded.sha256Verified)
        assertEquals(26112301, summary.configVersion)
        assertEquals("2026.11.23.1", summary.configVersionName)
        assertEquals("2026.11.23.1", summary.displayVersion)
        assertEquals(40, summary.circuitCount)
        assertEquals(1, summary.cycleCount)
        assertNotNull(ConfigCodec.parseGeneratedAtMillis(summary.generatedAtIso))
    }

    @Test
    fun `AppVersionConfig computes YYYY_MM_DD_N daily exports and build codes accurately`() {
        val nov23 = LocalDate.of(2026, 11, 23)
        val nov24 = LocalDate.of(2026, 11, 24)

        val (firstName, firstBuild) = AppVersionConfig.nextDailyExportVersion(nov23, "", 0)
        assertEquals("2026.11.23.1", firstName)
        assertEquals(1, firstBuild)
        assertEquals(26112301, AppVersionConfig.encodeCompactVersionCode(nov23, firstBuild))

        val (secondName, secondBuild) = AppVersionConfig.nextDailyExportVersion(nov23, "2026-11-23", firstBuild)
        assertEquals("2026.11.23.2", secondName)
        assertEquals(2, secondBuild)
        assertEquals(26112302, AppVersionConfig.encodeCompactVersionCode(nov23, secondBuild))

        val (nextDayName, nextDayBuild) = AppVersionConfig.nextDailyExportVersion(nov24, "2026-11-23", secondBuild)
        assertEquals("2026.11.24.1", nextDayName)
        assertEquals(1, nextDayBuild)
        assertEquals("2026.11.24.1", AppVersionConfig.formatConfigVersionDisplay(26112401))
    }

    @Test
    fun `default github config file decodes cleanly without pinning mutable remote counts or version`() {
        val candidateA = File("../ConfCircuitos/luz_isla_config.json")
        val candidateB = File("ConfCircuitos/luz_isla_config.json")
        val configFile = if (candidateA.exists()) candidateA else candidateB
        assertTrue("Expected ConfCircuitos/luz_isla_config.json to exist", configFile.exists())

        val rawText = configFile.readText(Charsets.UTF_8)
        val decoded = ConfigCodec.decodeFromJson(rawText, verifySha256 = true)
        assertTrue("Expected at least one circuit in ConfCircuitos/luz_isla_config.json", decoded.snapshot.circuits.isNotEmpty())
        assertTrue("Expected positive configVersion in ConfCircuitos/luz_isla_config.json", decoded.payload.configVersion > 0)
    }

    @Test
    fun `verifySha256 false allows hand-edited json while default verifySha256 true rejects mismatch`() {
        val snapshot = ScheduleSnapshot(
            circuits = listOf(Circuit("A210", scheduleType = ScheduleType.FIXED)),
            groups = emptyList(),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )
        val payload = ConfigCodec.snapshotToPayload(snapshot, configVersion = 10, includePersonalData = false)
        val tampered = ConfigCodec.encodeToJson(payload, pretty = true)
            .replace("\"configVersion\": 10", "\"configVersion\": 11")

        var strictFailed = false
        try {
            ConfigCodec.decodeFromJson(tampered)
        } catch (_: IllegalArgumentException) {
            strictFailed = true
        }
        assertTrue(strictFailed)

        val lenient = ConfigCodec.decodeFromJson(tampered, verifySha256 = false)
        assertFalse(lenient.sha256Verified)
        assertEquals(11, lenient.payload.configVersion)
    }

    @Test
    fun `normalizeSyncUrl rewrites github blob links, encodes spaces, and migrates legacy URLs`() {
        assertEquals(
            "https://raw.githubusercontent.com/willljp93/Luz-Isla/main/ConfCircuitos/luz_isla_config.json",
            HttpsSyncManager.normalizeSyncUrl(
                "https://github.com/willljp93/Luz-Isla/blob/main/ConfCircuitos/luz_isla_config.json"
            )
        )
        assertEquals(
            "https://raw.githubusercontent.com/willljp93/Luz-Isla/main/Carpeta%20Prueba/custom.json",
            HttpsSyncManager.normalizeSyncUrl(
                "https://github.com/willljp93/Luz-Isla/blob/main/Carpeta Prueba/custom.json"
            )
        )
        assertEquals(
            HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL,
            HttpsSyncManager.normalizeSyncUrl(HttpsSyncManager.LEGACY_GITHUB_SYNC_URL)
        )
        assertEquals(
            HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL,
            HttpsSyncManager.normalizeSyncUrl(HttpsSyncManager.LEGACY_SPACED_GITHUB_SYNC_URL)
        )
        assertEquals(
            HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL,
            HttpsSyncManager.normalizeSyncUrl("  ${HttpsSyncManager.DEFAULT_GITHUB_SYNC_URL}  ")
        )
    }

    @Test
    fun `json without sha256 decodes cleanly as MISSING while typed codec exceptions classify errors`() {
        val noHashJson = """
            {
              "schemaVersion": 1,
              "configVersion": 2,
              "circuits": [
                { "code": "A210", "scheduleType": "CUSTOM" }
              ]
            }
        """.trimIndent()
        val decoded = ConfigCodec.decodeFromJson(noHashJson, verifySha256 = true)
        assertFalse(decoded.sha256Verified)
        assertEquals(com.example.transfer.Sha256Status.MISSING, decoded.sha256Status)

        val badSchema = """{"schemaVersion":4,"configVersion":1,"circuits":[{"code":"A210"}]}"""
        var gotSchemaError = false
        try {
            ConfigCodec.decodeFromJson(badSchema)
        } catch (_: com.example.transfer.ConfigCodecException.IncompatibleSchemaException) {
            gotSchemaError = true
        }
        assertTrue(gotSchemaError)

        val unrelated = """{"status":"ok"}"""
        var gotIncompatibleConfig = false
        try {
            ConfigCodec.decodeFromJson(unrelated)
        } catch (_: com.example.transfer.ConfigCodecException.IncompatibleConfigException) {
            gotIncompatibleConfig = true
        }
        assertTrue(gotIncompatibleConfig)

        var gotMalformed = false
        try {
            ConfigCodec.decodeFromJson("{ not valid json")
        } catch (_: com.example.transfer.ConfigCodecException.MalformedJsonException) {
            gotMalformed = true
        }
        assertTrue(gotMalformed)

        val oversized = ByteArray(100) { 'x'.code.toByte() }
        var gotTooLarge = false
        try {
            ConfigCodec.readBytesWithLimit(oversized.inputStream(), maxBytes = 64)
        } catch (_: com.example.transfer.ConfigCodecException.PayloadTooLargeException) {
            gotTooLarge = true
        }
        assertTrue(gotTooLarge)
    }

    @Test
    fun `group memberCodes round-trips when non-empty and omits empty default for v1 sha256 compatibility`() {
        val snapshotWithMembers = ScheduleSnapshot(
            circuits = listOf(Circuit("A210", groupId = "g2", scheduleType = ScheduleType.ROTATING)),
            groups = listOf(
                ScheduleGroup("g1", "G1 4x12", referenceEpochMillis = 1_700_000_000_000L, memberCodes = listOf("A210")),
                ScheduleGroup("g2", "G1 3x12", referenceEpochMillis = 1_750_000_000_000L, memberCodes = emptyList())
            ),
            fixedRules = emptyList(),
            explicitForecasts = emptyList(),
            manualExceptions = emptyList(),
            relations = emptyList()
        )
        val payload = ConfigCodec.snapshotToPayload(
            snapshot = snapshotWithMembers,
            configVersion = 26120401,
            includePersonalData = false,
            nowIso = "2026-12-04T12:00:00Z"
        )
        val jsonText = ConfigCodec.encodeToJson(payload, pretty = false)
        assertTrue(jsonText.contains("\"memberCodes\":[\"A210\"]"))
        assertFalse(jsonText.contains("\"memberCodes\":[]"))

        val decodedJson = ConfigCodec.decodeFromJson(jsonText, verifySha256 = true)
        assertTrue(decodedJson.sha256Verified)
        assertEquals(listOf("A210"), decodedJson.snapshot.groups.first { it.id == "g1" }.memberCodes)
        assertTrue(decodedJson.snapshot.groups.first { it.id == "g2" }.memberCodes.isEmpty())

        val code = ConfigCodec.encodeToAlphanumericCode(payload)
        val decodedCode = ConfigCodec.decodeFromAlphanumericCode(code)
        assertTrue(decodedCode.sha256Verified)
        assertEquals(listOf("A210"), decodedCode.snapshot.groups.first { it.id == "g1" }.memberCodes)

        // Interim explicit empty memberCodes array hashed into sha256 also verifies cleanly
        val explicitEmptyBody = """{"schemaVersion":1,"configVersion":26120401,"configVersionName":"","generatedAtIso":"2026-12-04T12:00:00Z","sourceName":"Luz Isla","includesPersonalData":false,"circuits":[],"groups":[{"id":"g2","name":"G1 3x12","description":"","serviceDurationMinutes":240,"outageDurationMinutes":720,"referenceEpochMillis":1750000000000,"phaseOffsetMinutes":0,"isActive":true,"memberCodes":[]}],"fixedRules":[],"explicitForecasts":[],"manualExceptions":[],"relations":[],"cycles":[],"sha256":""}"""
        val explicitEmptyHash = ConfigCodec.sha256Hex(explicitEmptyBody.toByteArray(Charsets.UTF_8))
        val explicitEmptySigned = explicitEmptyBody.replace("\"sha256\":\"\"", "\"sha256\":\"$explicitEmptyHash\"")
        val decodedExplicitEmpty = ConfigCodec.decodeFromJson(explicitEmptySigned, verifySha256 = true)
        assertTrue(decodedExplicitEmpty.sha256Verified)
    }

    @Test
    fun `legacy signed json without phase fields verifies and infers custom staggered cycle`() {
        // JSON firmado antes del desfase personalizado: sin phaseMode ni
        // campos custom, grupos 6x6 escalonados 0/60 y afectación 360.
        val legacyBody = """{"schemaVersion":1,"configVersion":26122801,"configVersionName":"","generatedAtIso":"2026-12-28T12:00:00Z","sourceName":"Luz Isla","includesPersonalData":false,"circuits":[],"groups":[{"id":"g1","name":"6x6 G1","description":"","serviceDurationMinutes":360,"outageDurationMinutes":360,"referenceEpochMillis":1798462800000,"phaseOffsetMinutes":0,"isActive":true},{"id":"g2","name":"6x6 G2","description":"","serviceDurationMinutes":360,"outageDurationMinutes":360,"referenceEpochMillis":1798462800000,"phaseOffsetMinutes":60,"isActive":true}],"fixedRules":[],"explicitForecasts":[],"manualExceptions":[],"relations":[],"cycles":[{"id":"cyc6x6","name":"6h/6h","description":"","serviceDurationMinutes":360,"outageDurationMinutes":360,"referenceEpochMillis":1798462800000,"orderedGroupIds":["g1","g2"],"isActive":true}],"sha256":""}"""
        val legacyHash = ConfigCodec.sha256Hex(legacyBody.toByteArray(Charsets.UTF_8))
        val legacySigned = legacyBody.replace("\"sha256\":\"\"", "\"sha256\":\"$legacyHash\"")
        val decoded = ConfigCodec.decodeFromJson(legacySigned, verifySha256 = true)
        assertTrue(decoded.sha256Verified)
        val cycle = decoded.snapshot.cycles.single()
        assertEquals(CyclePhaseMode.CUSTOM, cycle.phaseMode)
        assertEquals(listOf(0, 60), cycle.customPhaseOffsetsMinutes)
        assertEquals(360, cycle.effectiveOutageMinutes)

        // Misma firma con los defectos explícitos (memberCodes [] y los tres
        // campos de fase por defecto) también verifica e infiere CUSTOM.
        val explicitBody = legacyBody
            .replace("\"phaseOffsetMinutes\":0,\"isActive\":true}", "\"phaseOffsetMinutes\":0,\"isActive\":true,\"memberCodes\":[]}")
            .replace("\"phaseOffsetMinutes\":60,\"isActive\":true}", "\"phaseOffsetMinutes\":60,\"isActive\":true,\"memberCodes\":[]}")
            .replace(
                "\"orderedGroupIds\":[\"g1\",\"g2\"],\"isActive\":true}",
                "\"orderedGroupIds\":[\"g1\",\"g2\"],\"isActive\":true,\"phaseMode\":\"AUTOMATIC\",\"customPhaseStepMinutes\":null,\"customPhaseOffsetsMinutes\":[]}"
            )
        val explicitHash = ConfigCodec.sha256Hex(explicitBody.toByteArray(Charsets.UTF_8))
        val explicitSigned = explicitBody.replace("\"sha256\":\"\"", "\"sha256\":\"$explicitHash\"")
        val decodedExplicit = ConfigCodec.decodeFromJson(explicitSigned, verifySha256 = true)
        assertTrue(decodedExplicit.sha256Verified)
        val explicitCycle = decodedExplicit.snapshot.cycles.single()
        assertEquals(CyclePhaseMode.CUSTOM, explicitCycle.phaseMode)
        assertEquals(listOf(0, 60), explicitCycle.customPhaseOffsetsMinutes)
        assertEquals(360, explicitCycle.effectiveOutageMinutes)
    }
}
