package eu.belaza.phs.processing

import org.junit.Assert.*
import org.junit.Test

class ActivityDetectorTest {

    private fun minutes(count: Int, steps: Int, ts0: Long = 0L) =
        (0 until count).map { i -> MinuteData(ts0 + i * 60L, steps, 500, 0, 0, false) }

    @Test fun `no sessions from empty`() = assertEquals(emptyList<DetectedSession>(), ActivityDetector.detect(emptyList(), "walk"))

    @Test fun `walk detected from sustained 80 steps per minute`() {
        val mins = minutes(20, steps = 80)
        val sessions = ActivityDetector.detect(mins, "walk")
        assertEquals(1, sessions.size)
        assertEquals("walk", sessions[0].type)
        assertTrue(sessions[0].durationMin >= 10)
    }

    @Test fun `run detected from sustained 150 steps per minute`() {
        val mins = minutes(20, steps = 150)
        val sessions = ActivityDetector.detect(mins, "run")
        assertEquals(1, sessions.size)
        assertEquals("run", sessions[0].type)
    }

    @Test fun `short walk under 10 min is ignored`() {
        val mins = minutes(8, steps = 80)
        val sessions = ActivityDetector.detect(mins, "walk")
        assertTrue(sessions.isEmpty())
    }

    @Test fun `walk session ends after 6 minutes of inactivity`() {
        val active   = minutes(15, steps = 80, ts0 = 0L)
        val inactive = minutes(8,  steps = 0,  ts0 = 15 * 60L)
        val active2  = minutes(15, steps = 80, ts0 = 23 * 60L)
        val sessions = ActivityDetector.detect(active + inactive + active2, "walk")
        assertEquals("Expected 2 walk sessions", 2, sessions.size)
    }

    @Test fun `run steps not matched as walk`() {
        val mins = minutes(20, steps = 150)
        val sessions = ActivityDetector.detect(mins, "walk")
        assertTrue(sessions.isEmpty())
    }
}
