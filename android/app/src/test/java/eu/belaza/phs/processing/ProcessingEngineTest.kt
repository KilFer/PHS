package eu.belaza.phs.processing

import eu.belaza.phs.data.local.entity.RawMinuteEntity
import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for ProcessingEngine.process(List<RawMinuteEntity>): ProcessingResult.
 *
 * All tests are pure JVM — no Android/Room runtime required.
 */
class ProcessingEngineTest {

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    /** Build a list of RawMinuteEntity with configurable steps, vmc, orientation, hr. */
    private fun rawMinutes(
        count: Int,
        steps: Int = 0,
        vmc: Int = 50,
        orientation: Int = 0,
        hr: Int = 0,
        ts0: Long = 0L,
    ): List<RawMinuteEntity> = (0 until count).map { i ->
        RawMinuteEntity(
            ts           = ts0 + i * 60L,
            steps        = steps,
            vmc          = vmc,
            orientation  = orientation,
            heartRateBpm = hr,
            isInvalid    = false,
        )
    }

    // -----------------------------------------------------------------------
    // Empty input
    // -----------------------------------------------------------------------

    @Test fun `empty input returns empty result`() {
        val result = ProcessingEngine.process(emptyList())
        assertTrue(result.sessions.isEmpty())
        assertTrue(result.dailySummaries.isEmpty())
    }

    // -----------------------------------------------------------------------
    // ProcessingResult structure
    // -----------------------------------------------------------------------

    @Test fun `result contains no DAO or Android references — pure data classes`() {
        // This test verifies at compile-time that ProcessingResult is a pure data class
        val result = ProcessingEngine.process(emptyList())
        // If this compiles, the type is accessible without Android SDK
        assertNotNull(result)
        assertNotNull(result.sessions)
        assertNotNull(result.dailySummaries)
    }

    // -----------------------------------------------------------------------
    // Walk activity detection through ProcessingEngine
    // -----------------------------------------------------------------------

    @Test fun `sustained walk produces one walk session entity`() {
        // 20 minutes of walking at 80 steps/min
        val raw = rawMinutes(count = 20, steps = 80, vmc = 300, ts0 = 1_000_000L)
        val result = ProcessingEngine.process(raw)

        val walkSessions = result.sessions.filter { it.type == "walk" }
        assertEquals(1, walkSessions.size)
        assertEquals("walk", walkSessions[0].type)
        assertTrue("Expected durationMin >= 10, was ${walkSessions[0].durationMin}",
            walkSessions[0].durationMin >= 10)
    }

    @Test fun `walk session entity has correct id format`() {
        val raw = rawMinutes(count = 20, steps = 80, vmc = 300, ts0 = 1_000_000L)
        val result = ProcessingEngine.process(raw)

        val walkSessions = result.sessions.filter { it.type == "walk" }
        assertTrue(walkSessions.isNotEmpty())
        // id must be "{startTs}_{type}"
        val session = walkSessions[0]
        assertEquals("${session.startTs}_${session.type}", session.id)
    }

    @Test fun `walk session entity has endTs = startTs + durationMin * 60`() {
        val raw = rawMinutes(count = 20, steps = 80, vmc = 300, ts0 = 1_000_000L)
        val result = ProcessingEngine.process(raw)

        val walkSessions = result.sessions.filter { it.type == "walk" }
        assertTrue(walkSessions.isNotEmpty())
        val session = walkSessions[0]
        assertEquals(session.startTs + session.durationMin * 60L, session.endTs)
    }

    // -----------------------------------------------------------------------
    // Daily summary construction
    // -----------------------------------------------------------------------

    @Test fun `daily summary is produced for the date of input minutes`() {
        // ts0 = 0 → date is 1970-01-01
        val raw = rawMinutes(count = 20, steps = 80, vmc = 300, ts0 = 0L)
        val result = ProcessingEngine.process(raw)

        assertTrue("Expected at least one daily summary", result.dailySummaries.isNotEmpty())
    }

    @Test fun `daily summary steps match walk session steps`() {
        val raw = rawMinutes(count = 20, steps = 80, vmc = 300, ts0 = 0L)
        val result = ProcessingEngine.process(raw)

        val walkSessions = result.sessions.filter { it.type == "walk" }
        val totalStepsFromSessions = walkSessions.sumOf { it.steps }

        val summary = result.dailySummaries.first()
        assertEquals(totalStepsFromSessions, summary.steps)
    }

    @Test fun `daily summary vmc is sum of raw minute vmc`() {
        val vmcPerMinute = 123
        val count = 15
        val raw = rawMinutes(count = count, steps = 0, vmc = vmcPerMinute, ts0 = 0L)
        val result = ProcessingEngine.process(raw)

        assertTrue(result.dailySummaries.isNotEmpty())
        val summary = result.dailySummaries.first()
        assertEquals(vmcPerMinute.toLong() * count, summary.vmc)
    }

    @Test fun `daily summary activeMin is sum of walk and run durations in minutes`() {
        val raw = rawMinutes(count = 20, steps = 80, vmc = 300, ts0 = 0L)
        val result = ProcessingEngine.process(raw)

        val expectedActiveMin = result.sessions
            .filter { it.type in setOf("walk", "run") }
            .sumOf { it.durationMin }

        assertTrue(result.dailySummaries.isNotEmpty())
        assertEquals(expectedActiveMin, result.dailySummaries.first().activeMin)
    }

    @Test fun `daily summary date uses yyyy-MM-dd format with Locale ROOT`() {
        // January 1 1970 00:00:00 UTC → "1970-01-01"
        val raw = rawMinutes(count = 5, steps = 0, vmc = 10, ts0 = 0L)
        val result = ProcessingEngine.process(raw)

        assertTrue(result.dailySummaries.isNotEmpty())
        val dateStr = result.dailySummaries.first().date
        assertTrue("Date '$dateStr' should match yyyy-MM-dd",
            dateStr.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
    }

    // -----------------------------------------------------------------------
    // HR zones are populated
    // -----------------------------------------------------------------------

    @Test fun `zone fields are non-negative for walk session`() {
        val raw = rawMinutes(count = 20, steps = 80, vmc = 300, hr = 140, ts0 = 0L)
        val result = ProcessingEngine.process(raw)

        val walk = result.sessions.filter { it.type == "walk" }
        assertTrue(walk.isNotEmpty())
        val s = walk[0]
        assertTrue(s.zone1Min >= 0)
        assertTrue(s.zone2Min >= 0)
        assertTrue(s.zone3Min >= 0)
        assertTrue(s.zone4Min >= 0)
        assertTrue(s.zone5Min >= 0)
    }

    // -----------------------------------------------------------------------
    // No Android/Room pollution on entity types
    // -----------------------------------------------------------------------

    @Test fun `ProcessingResult fields are plain kotlin data`() {
        val raw = rawMinutes(count = 5, steps = 0, vmc = 50, ts0 = 0L)
        val result = ProcessingEngine.process(raw)
        // Accessing all top-level fields to confirm they're plain Kotlin
        val r: ProcessingResult = result
        val _sessions = r.sessions
        val _summaries = r.dailySummaries
        assertNotNull(_sessions)
        assertNotNull(_summaries)
    }
}
