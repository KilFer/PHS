package eu.belaza.phs.processing

import org.junit.Assert.*
import org.junit.Test

class HealthScoreCalculatorTest {

    @Test fun `perfect day scores 100`() {
        val score = HealthScoreCalculator.computeDaily(
            steps = 10000, sleepMin = 480, activeSeconds = 7200, hrAvg = 65
        )
        assertTrue("Expected score near 100, got $score", score >= 90)
    }

    @Test fun `no data scores 0`() {
        val score = HealthScoreCalculator.computeDaily(
            steps = 0, sleepMin = 0, activeSeconds = 0, hrAvg = null
        )
        assertEquals(0, score)
    }

    @Test fun `score is in 0-100 range`() {
        val score = HealthScoreCalculator.computeDaily(
            steps = 5000, sleepMin = 360, activeSeconds = 3600, hrAvg = 72
        )
        assertTrue(score in 0..100)
    }
}
