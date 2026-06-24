package eu.belaza.phs.processing

data class ZoneMinutes(
    val zone1Min: Int, val zone2Min: Int, val zone3Min: Int,
    val zone4Min: Int, val zone5Min: Int,
)

object HRZoneCalculator {
    fun compute(minutes: List<MinuteData>, startTs: Long, durationMin: Int, hrMax: Int): ZoneMinutes {
        val endTs = startTs + durationMin * 60L
        var z1 = 0; var z2 = 0; var z3 = 0; var z4 = 0; var z5 = 0
        for (m in minutes) {
            if (m.ts < startTs || m.ts >= endTs || m.heartRateBpm <= 0) continue
            val pct = m.heartRateBpm * 100.0 / hrMax
            when {
                pct < 60  -> z1++
                pct < 70  -> z2++
                pct < 80  -> z3++
                pct < 90  -> z4++
                else      -> z5++
            }
        }
        return ZoneMinutes(z1, z2, z3, z4, z5)
    }
}
