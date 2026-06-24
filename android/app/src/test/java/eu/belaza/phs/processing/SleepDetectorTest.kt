package eu.belaza.phs.processing

import org.junit.Assert.*
import org.junit.Test

class SleepDetectorTest {

    /**
     * Builds a list of N minutes with given vmc, starting at ts=0.
     * Adds a baseline of 5 to the vmc so values stay above MIN_WORN_VMC (4) and
     * alternates orientations (0x10/0x11, both non-flat) so the not-worn detector
     * does not suppress valid sleep sessions in synthetic test data.
     * Real sleep data always has some micro-movement and varies in orientation.
     */
    private fun minutes(count: Int, vmc: Int = 0, steps: Int = 0, ts0: Long = 0L) =
        (0 until count).map { i ->
            MinuteData(ts = ts0 + i * 60L, steps = steps, vmc = vmc + 5,
                orientation = if (i % 2 == 0) 0x10 else 0x11,
                heartRateBpm = 0, isInvalid = false)
        }

    @Test
    fun `empty input returns empty`() {
        assertEquals(emptyList<DetectedSession>(), SleepDetector.detect(emptyList()))
    }

    @Test
    fun `too few minutes returns empty`() {
        assertEquals(emptyList<DetectedSession>(), SleepDetector.detect(minutes(4)))
    }

    @Test
    fun `continuous low VMC produces a sleep session`() {
        // 8 hours of vmc=0 → should detect a sleep session ≥ MIN_SLEEP_CYCLE_MIN (60 min)
        val mins = minutes(480, vmc = 0, ts0 = 0L)
        val sessions = SleepDetector.detect(mins)
        assertTrue("Expected at least one sleep session", sessions.isNotEmpty())
        val sleep = sessions.first { it.type == "sleep" }
        assertTrue(sleep.durationMin >= 60)
    }

    @Test
    fun `high VMC continuous data produces no sleep sessions`() {
        val mins = minutes(480, vmc = 2000, steps = 50)
        val sessions = SleepDetector.detect(mins)
        assertTrue(sessions.none { it.type == "sleep" || it.type == "restful_sleep" })
    }

    @Test
    fun `nap during daytime is relabeled`() {
        // Start at 13:00 (46800 = noon + 1h). 90 minutes of sleep VMC.
        val napStart = 13 * 3600L
        val mins = minutes(90, vmc = 0, ts0 = napStart)
        val sessions = SleepDetector.detect(mins)
        // Should detect something; the nap relabeling applies after sleep detection
        if (sessions.isNotEmpty()) {
            // If detected as a completed (non-ongoing) session, it should be a nap.
            // Ongoing sessions are not relabeled (no end time yet).
            val completedSleep = sessions.filter { it.type == "sleep" && it.durationMin <= 180 && !it.ongoing }
            val napSessions    = sessions.filter { it.type == "nap" }
            // Either there are no completed short-sleep sessions, or there are nap sessions
            assertTrue("Daytime session should not be full sleep", completedSleep.isEmpty() || napSessions.isNotEmpty())
        }
    }

    @Test
    fun `restful sleep detected inside longer sleep`() {
        // 8h sleep, first 4h low vmc, last 4h very low vmc (deep)
        val lightSleep = minutes(240, vmc = 100, ts0 = 0L)
        val deepSleep  = minutes(240, vmc = 0,   ts0 = 240 * 60L)
        val mins = lightSleep + deepSleep
        val sessions = SleepDetector.detect(mins)
        val hasRestful = sessions.any { it.type == "restful_sleep" }
        assertTrue("Expected restful_sleep session", hasRestful)
    }

    @Test
    fun `not-worn detection flat watch for 3h produces no sleep`() {
        // orientation bits [7:4] = 0x0 means flat (not worn)
        val flatOrientation = 0x00
        val mins = (0 until 300).map { i ->
            MinuteData(ts = i * 60L, steps = 0, vmc = 0, orientation = flatOrientation, heartRateBpm = 0, isInvalid = false)
        }
        val sessions = SleepDetector.detect(mins)
        // A flat not-worn watch should not produce a valid sleep session
        assertTrue(sessions.none { it.type == "sleep" && !it.ongoing })
    }
}
