package eu.belaza.phs.processing

import org.junit.Assert.*
import org.junit.Test

class HRZoneCalculatorTest {

    private fun minutes(count: Int, hr: Int, ts0: Long = 0L) =
        (0 until count).map { i -> MinuteData(ts0 + i * 60L, 0, 0, 0, hr, false) }

    @Test fun `all minutes in zone 2 with hr 120, hrMax 190`() {
        // Zone 2: 60-70% HRmax = 114-133 → 120 is zone 2
        val zones = HRZoneCalculator.compute(minutes(30, hr = 120), startTs = 0L, durationMin = 30, hrMax = 190)
        assertEquals(30, zones.zone2Min)
        assertEquals(0, zones.zone1Min + zones.zone3Min + zones.zone4Min + zones.zone5Min)
    }

    @Test fun `zone 5 for very high HR`() {
        // Zone 5: >90% HRmax = >171 → 180 is zone 5 with hrMax 190
        val zones = HRZoneCalculator.compute(minutes(10, hr = 180), startTs = 0L, durationMin = 10, hrMax = 190)
        assertEquals(10, zones.zone5Min)
    }

    @Test fun `no HR data returns all zeros`() {
        val mins = (0 until 20).map { i -> MinuteData(i * 60L, 0, 0, 0, 0, false) } // hrBpm=0
        val zones = HRZoneCalculator.compute(mins, startTs = 0L, durationMin = 20, hrMax = 190)
        assertEquals(0, zones.zone1Min + zones.zone2Min + zones.zone3Min + zones.zone4Min + zones.zone5Min)
    }
}
