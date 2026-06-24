package eu.belaza.phs.processing

import kotlin.math.roundToInt

object ActivityDetector {
    private const val WALK_MIN = 40;  private const val WALK_MAX = 130
    private const val RUN_MIN  = 131; private const val RUN_MAX  = 255
    private const val MAX_INACTIVE = 6; private const val MIN_SESSION = 10

    fun detect(minutes: List<MinuteData>, type: String): List<DetectedSession> {
        val minSteps = if (type == "walk") WALK_MIN else RUN_MIN
        val maxSteps = if (type == "walk") WALK_MAX else RUN_MAX

        val sessions = mutableListOf<DetectedSession>()
        var startTs: Long? = null; var inactiveCount = 0; var totalSteps = 0

        fun close(endTs: Long, ongoing: Boolean) {
            val len = ((endTs - startTs!! + 30L) / 60).toInt()
            if (len >= MIN_SESSION) {
                val (hrAvg, hrMin, hrMax) = aggregateHr(minutes, startTs!!, len)
                sessions.add(DetectedSession(type, startTs!!, len, ongoing, totalSteps, hrAvg, hrMin, hrMax))
            }
            startTs = null; inactiveCount = 0; totalSteps = 0
        }

        for (m in minutes) {
            val isActive = m.steps in minSteps..maxSteps
            if (isActive) {
                if (startTs == null) startTs = m.ts - 60L
                inactiveCount = 0; totalSteps += m.steps
            } else if (startTs != null) {
                if (inactiveCount >= MAX_INACTIVE) close(m.ts - inactiveCount * 60L, false)
                else { inactiveCount++; totalSteps += m.steps }
            }
        }
        if (startTs != null) close(minutes.last().ts - inactiveCount * 60L, true)
        return sessions
    }

    private fun aggregateHr(minutes: List<MinuteData>, startTs: Long, lenMin: Int): Triple<Int?, Int?, Int?> {
        val endTs = startTs + lenMin * 60L
        val vals = minutes.filter { it.ts >= startTs && it.ts < endTs && it.heartRateBpm > 0 }.map { it.heartRateBpm }
        if (vals.isEmpty()) return Triple(null, null, null)
        return Triple((vals.sum().toDouble() / vals.size).roundToInt(), vals.minOrNull() ?: 0, vals.maxOrNull() ?: 0)
    }
}
