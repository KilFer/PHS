package eu.belaza.phs.processing

import java.util.Calendar
import java.util.TimeZone

object SleepDetector {

    private val WEIGHTS = intArrayOf(10, 15, 28, 31, 85, 15, 10, 0, 0)
    private const val HALF_WIDTH            = 4
    private const val MAX_SLEEP_SCORE       = 330.0
    private const val FORCE_WAKE_SCORE      = 8000.0
    private const val FORCE_WAKE_VMC        = 10000
    private const val MIN_SLEEP_MINUTES     = 5
    private const val MAX_WAKE_EARLY        = 14
    private const val MAX_WAKE_LATE         = 11
    private const val EARLY_SLEEP_OFFSET    = 60
    private const val MIN_SLEEP_CYCLE       = 60
    private const val MIN_VALID_VMC         = 20
    private const val MAX_ACTIVE_PCT        = 89
    private const val MAX_AVG_VMC           = 180.0
    private const val VMC_CLIP              = 1000
    private const val MIN_LEN_ACTIVE_CHECK  = 39
    private const val MAX_DEEP_SCORE        = 160.0
    private const val MIN_DEEP_COUNT        = 20
    private const val MAX_RESTFUL           = 8
    private const val MIN_WORN_VMC          = 4
    private const val MAX_NOT_WORN_VMC      = 2500
    private const val NOT_WORN_CONFIRM      = 180
    private const val NOT_WORN_OVERLAP      = 150
    private const val NAP_START_MOD         = 12 * 60
    private const val NAP_END_MOD           = 21 * 60
    private const val MAX_NAP_MIN           = 3 * 60

    private fun isWatchFlat(orientation: Int): Boolean {
        val zBits = (orientation shr 4) and 0xF
        return zBits == 0x0 || zBits == 0x8
    }

    private data class NotWornRun(val startTs: Long, val lenMin: Int)

    private fun buildNotWornRuns(minutes: List<MinuteData>): List<NotWornRun> {
        val runs = mutableListOf<NotWornRun>()
        var runStart: Long? = null
        var runLen = 0
        var prevOri: Int? = null
        var prevVmc: Int? = null

        for (m in minutes) {
            val vmc = m.vmc
            val ori = m.orientation
            var maybe = false
            if (prevOri != null) {
                if (ori == prevOri) maybe = true
                if (vmc < MIN_WORN_VMC && (prevVmc ?: 0) < MIN_WORN_VMC) maybe = true
            }
            if (isWatchFlat(ori)) maybe = true
            if (vmc > MAX_NOT_WORN_VMC) maybe = false

            if (maybe) {
                if (runStart == null) runStart = m.ts
                runLen++
            } else {
                if (runStart != null && runLen >= NOT_WORN_CONFIRM) runs.add(NotWornRun(runStart!!, runLen))
                runStart = null; runLen = 0
            }
            prevOri = ori; prevVmc = vmc
        }
        if (runStart != null && runLen >= NOT_WORN_CONFIRM) runs.add(NotWornRun(runStart!!, runLen))
        return runs
    }

    private fun isNotWornDuringSleep(runs: List<NotWornRun>, sleepStart: Long, lenMin: Int): Boolean {
        val sessionEnd = sleepStart + lenMin * 60L
        for (r in runs) {
            val runEnd = r.startTs + r.lenMin * 60L
            val overlapStart = maxOf(r.startTs, sleepStart)
            val overlapEnd   = minOf(runEnd, sessionEnd)
            if ((overlapEnd - overlapStart) / 60 >= NOT_WORN_OVERLAP) return true
            val maxStart = sleepStart + (lenMin / 10) * 60L
            val minEnd   = sleepStart + (lenMin - lenMin / 8) * 60L
            if (r.startTs <= maxStart && runEnd >= minEnd) return true
        }
        return false
    }

    private fun computeSleepScore(minutes: List<MinuteData>, centerIdx: Int): Double {
        var score = 0
        for (j in WEIGHTS.indices) {
            val idx = centerIdx - HALF_WIDTH + j
            val vmc = if (idx in minutes.indices) minutes[idx].vmc else 0
            score += WEIGHTS[j] * vmc
        }
        return score / 100.0
    }

    private fun aggregateHr(minutes: List<MinuteData>, startTs: Long, lenMin: Int): Triple<Int?, Int?, Int?> {
        val endTs = startTs + lenMin * 60L
        val vals = minutes
            .filter { it.ts >= startTs && it.ts < endTs && it.heartRateBpm > 0 }
            .map { it.heartRateBpm }
        if (vals.isEmpty()) return Triple(null, null, null)
        return Triple(vals.sum() / vals.size, vals.min(), vals.max())
    }

    private fun minuteOfDay(ts: Long): Int {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        cal.timeInMillis = ts * 1000L
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    private fun relabelNaps(sessions: MutableList<DetectedSession>): List<DetectedSession> {
        var lastNapStart = -1L; var lastNapEnd = -1L
        for (i in sessions.indices) {
            val s = sessions[i]
            if (s.type == "sleep" && !s.ongoing) {
                val startMod = minuteOfDay(s.startTs)
                val endMod   = minuteOfDay(s.startTs + s.durationMin * 60L)
                if (s.durationMin <= MAX_NAP_MIN
                    && startMod >= NAP_START_MOD && startMod <= NAP_END_MOD
                    && endMod   >= NAP_START_MOD && endMod   <= NAP_END_MOD) {
                    sessions[i] = s.copy(type = "nap")
                    lastNapStart = s.startTs; lastNapEnd = s.startTs + s.durationMin * 60L
                }
            } else if (s.type == "restful_sleep" && lastNapStart >= 0) {
                if (s.startTs >= lastNapStart && s.startTs < lastNapEnd) {
                    sessions[i] = s.copy(type = "restful_nap")
                }
            }
        }
        return sessions
    }

    fun detect(minutes: List<MinuteData>): List<DetectedSession> {
        if (minutes.size < HALF_WIDTH * 2 + 1) return emptyList()

        val notWornRuns = buildNotWornRuns(minutes)
        val results = mutableListOf<DetectedSession>()

        var sleepStart: Long? = null
        var consecutiveSleep = 0; var consecutiveAwake = 0
        var vmcSum = 0; var numNonZero = 0; var minsSinceStart = 0
        var deepStart: Long? = null; var deepCount = 0; var nonDeepCount = 0
        val pendingDeep = mutableListOf<Pair<Long, Int>>()

        fun closeDeep(endTs: Long) {
            deepStart?.let { ds ->
                val len = ((endTs - ds) / 60).toInt()
                if (len >= MIN_DEEP_COUNT && pendingDeep.size < MAX_RESTFUL) pendingDeep.add(ds to len)
                deepStart = null
            }
        }

        fun commitSleep(sessionEnd: Long, ongoing: Boolean) {
            val ss = sleepStart ?: return
            val len = ((sessionEnd - ss) / 60).toInt()
            if (!ongoing && len < MIN_SLEEP_CYCLE) return
            if (isNotWornDuringSleep(notWornRuns, ss, len)) return
            val (hrAvg, hrMin, hrMax) = aggregateHr(minutes, ss, len)
            results.add(DetectedSession("sleep", ss, len, ongoing, hrAvg = hrAvg, hrMin = hrMin, hrMax = hrMax))
            for ((ds, dl) in pendingDeep) {
                val (rAvg, rMin, rMax) = aggregateHr(minutes, ds, dl)
                results.add(DetectedSession("restful_sleep", ds, dl, ongoing, hrAvg = rAvg, hrMin = rMin, hrMax = rMax))
            }
        }

        fun resetState() {
            sleepStart = null; consecutiveSleep = 0; consecutiveAwake = 0
            vmcSum = 0; numNonZero = 0; minsSinceStart = 0
            deepStart = null; deepCount = 0; nonDeepCount = 0; pendingDeep.clear()
        }

        for (i in HALF_WIDTH until minutes.size) {
            val m = minutes[i]
            val score      = computeSleepScore(minutes, i)
            val vmc        = m.vmc
            val isSleepMin = score <= MAX_SLEEP_SCORE
            val isDeepMin  = score <= MAX_DEEP_SCORE

            if (isSleepMin) { consecutiveSleep++; consecutiveAwake = 0 }
            else            { consecutiveSleep = 0; consecutiveAwake++ }
            if (vmc > MIN_VALID_VMC) numNonZero++

            if (sleepStart == null) {
                if (consecutiveSleep >= MIN_SLEEP_MINUTES) {
                    sleepStart = m.ts - consecutiveSleep * 60L
                    minsSinceStart = consecutiveSleep
                    vmcSum = 0; numNonZero = 0
                }
            } else {
                minsSinceStart = ((m.ts - sleepStart!!) / 60).toInt()
                vmcSum += minOf(VMC_CLIP, vmc)

                val wakeThreshold = if (minsSinceStart < EARLY_SLEEP_OFFSET) MAX_WAKE_EARLY else MAX_WAKE_LATE
                var shouldEnd = false; var shouldReject = false

                if (consecutiveAwake >= wakeThreshold) shouldEnd = true
                if (vmc > FORCE_WAKE_VMC || score > FORCE_WAKE_SCORE) shouldEnd = true
                if (minsSinceStart > MIN_LEN_ACTIVE_CHECK) {
                    if ((numNonZero * 100) / minsSinceStart > MAX_ACTIVE_PCT) { shouldEnd = true; shouldReject = true }
                    if (vmcSum.toDouble() / minsSinceStart > MAX_AVG_VMC)     { shouldEnd = true; shouldReject = true }
                }

                if (isDeepMin) {
                    nonDeepCount = 0; deepCount++
                    if (deepStart == null && deepCount >= MIN_DEEP_COUNT) deepStart = m.ts - (deepCount - 1) * 60L
                } else {
                    deepCount = 0
                    if (deepStart != null && ++nonDeepCount > 1) closeDeep(m.ts - 60L)
                }

                if (shouldEnd) {
                    val sessionEnd = m.ts - consecutiveAwake * 60L
                    closeDeep(sessionEnd)
                    if (!shouldReject) commitSleep(sessionEnd, false)
                    resetState()
                }
            }
        }

        if (sleepStart != null) {
            val last = minutes.last()
            closeDeep(last.ts)
            commitSleep(last.ts, true)
        }

        return relabelNaps(results)
    }
}
