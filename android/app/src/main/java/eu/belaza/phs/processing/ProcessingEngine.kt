package eu.belaza.phs.processing

import eu.belaza.phs.data.local.dao.*
import eu.belaza.phs.data.local.entity.*
import eu.belaza.phs.pebble.dto.EventRecord
import eu.belaza.phs.pebble.dto.PhsSessionType
import java.text.SimpleDateFormat
import java.util.*

class ProcessingEngine(
    private val rawMinuteDao:    RawMinuteDao,
    private val healthSessionDao: HealthSessionDao,
    private val dailySummaryDao:  DailySummaryDao,
) {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    private fun toMinuteData(entities: List<RawMinuteEntity>) =
        entities.map { MinuteData(it.ts, it.steps, it.vmc, it.orientation, it.heartRateBpm, it.isInvalid) }

    suspend fun processSession(event: EventRecord) {
        val windowStart = event.sessionStartTs
        val windowEnd   = event.ts + 60L

        val rawEntities = rawMinuteDao.getUnprocessedInWindow(windowStart, windowEnd)
        val minutes     = toMinuteData(rawEntities)
        val now         = System.currentTimeMillis() / 1000L

        val sessions = when (event.sessionType) {
            PhsSessionType.SLEEP -> SleepDetector.detect(minutes)
            PhsSessionType.WALK  -> ActivityDetector.detect(minutes, "walk")
            PhsSessionType.RUN   -> ActivityDetector.detect(minutes, "run")
            else                 -> SleepDetector.detect(minutes) + ActivityDetector.detect(minutes, "walk") + ActivityDetector.detect(minutes, "run")
        }

        val hrMax = 190

        for (s in sessions) {
            val zones = HRZoneCalculator.compute(minutes, s.startTs, s.durationMin, hrMax)
            val entity = HealthSessionEntity(
                id          = "${s.startTs}_${s.type}",
                type        = s.type,
                startTs     = s.startTs,
                endTs       = s.startTs + s.durationMin * 60L,
                durationMin = s.durationMin,
                steps       = s.steps,
                hrAvg       = s.hrAvg,
                hrMin       = s.hrMin,
                hrMax       = s.hrMax,
                zone1Min    = zones.zone1Min,
                zone2Min    = zones.zone2Min,
                zone3Min    = zones.zone3Min,
                zone4Min    = zones.zone4Min,
                zone5Min    = zones.zone5Min,
            )
            healthSessionDao.upsert(entity)
        }

        rawMinuteDao.markProcessed(rawEntities.map { it.ts }, now)

        val date = dateFormat.format(Date(windowStart * 1000L))
        recalculateDay(date)
    }

    suspend fun recalculateDay(date: String) {
        val sessions = healthSessionDao.getForDate(date)
        if (sessions.isEmpty()) return

        val totalSteps      = sessions.filter { it.type in setOf("walk","run") }.sumOf { it.steps }
        val sleepMin        = sessions.filter { it.type == "sleep" }.sumOf { it.durationMin }
        val restfulSleepMin = sessions.filter { it.type == "restful_sleep" }.sumOf { it.durationMin }
        val activeSeconds   = sessions.filter { it.type in setOf("walk","run") }.sumOf { it.durationMin * 60 }

        val hrVals = sessions.mapNotNull { it.hrAvg }
        val hrAvg  = if (hrVals.isEmpty()) null else hrVals.sum() / hrVals.size

        val score = HealthScoreCalculator.computeDaily(totalSteps, sleepMin, activeSeconds, hrAvg)

        dailySummaryDao.upsert(DailySummaryEntity(
            date            = date,
            steps           = totalSteps,
            activeSeconds   = activeSeconds,
            hrAvg           = hrAvg,
            sleepMin        = sleepMin,
            restfulSleepMin = restfulSleepMin,
            healthScore     = score,
        ))
    }
}
