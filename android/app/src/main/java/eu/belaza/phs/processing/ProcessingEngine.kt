package eu.belaza.phs.processing

import eu.belaza.phs.data.local.entity.DailySummaryEntity
import eu.belaza.phs.data.local.entity.HealthSessionEntity
import eu.belaza.phs.data.local.entity.RawMinuteEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// Output type
// ---------------------------------------------------------------------------

data class ProcessingResult(
    val sessions: List<HealthSessionEntity>,
    val dailySummaries: List<DailySummaryEntity>,
)

// ---------------------------------------------------------------------------
// Engine — pure Kotlin, no Room/DAO dependencies
// ---------------------------------------------------------------------------

object ProcessingEngine {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)

    /** Default hrMax used for HR-zone calculation when no biometric data is available. */
    private const val DEFAULT_HR_MAX = 190

    // -----------------------------------------------------------------------
    // Public entry point
    // -----------------------------------------------------------------------

    fun process(rawMinutes: List<RawMinuteEntity>): ProcessingResult {
        if (rawMinutes.isEmpty()) return ProcessingResult(emptyList(), emptyList())

        // 1. Map raw entities → internal MinuteData
        val minutes = rawMinutes.map { e ->
            MinuteData(
                ts           = e.ts,
                steps        = e.steps,
                vmc          = e.vmc,
                orientation  = e.orientation,
                heartRateBpm = e.heartRateBpm,
                isInvalid    = e.isInvalid,
            )
        }

        // 2 & 3. Run detectors
        val sleepSessions    = SleepDetector.detect(minutes)
        val walkSessions     = ActivityDetector.detect(minutes, "walk")
        val runSessions      = ActivityDetector.detect(minutes, "run")
        val allDetected      = sleepSessions + walkSessions + runSessions

        // 4. Compute HR zones for each session and map to entities
        val sessionEntities = allDetected.map { s ->
            val zones = HRZoneCalculator.compute(minutes, s.startTs, s.durationMin, DEFAULT_HR_MAX)
            HealthSessionEntity(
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
                ongoing     = s.ongoing,
            )
        }

        // 5. Build one DailySummaryEntity per calendar date present in the input
        val dailySummaries = buildDailySummaries(rawMinutes, sessionEntities)

        return ProcessingResult(sessionEntities, dailySummaries)
    }

    // -----------------------------------------------------------------------
    // Daily summary construction
    // -----------------------------------------------------------------------

    private fun buildDailySummaries(
        rawMinutes: List<RawMinuteEntity>,
        sessions: List<HealthSessionEntity>,
    ): List<DailySummaryEntity> {
        // Collect all calendar dates present in the raw input
        val dates: Set<String> = rawMinutes
            .map { dateFormat.format(Date(it.ts * 1000L)) }
            .toSet()

        return dates.map { date -> buildSummaryForDate(date, rawMinutes, sessions) }
    }

    private fun buildSummaryForDate(
        date: String,
        rawMinutes: List<RawMinuteEntity>,
        sessions: List<HealthSessionEntity>,
    ): DailySummaryEntity {
        // Sessions that start on this calendar date
        val daySessions = sessions.filter { s ->
            dateFormat.format(Date(s.startTs * 1000L)) == date
        }

        // Aggregate steps and active time from walk/run sessions
        val activitySessions = daySessions.filter { it.type in setOf("walk", "run") }
        val totalSteps       = activitySessions.sumOf { it.steps }
        val activeMin        = activitySessions.sumOf { it.durationMin }

        // Sleep durations
        val sleepMin        = daySessions.filter { it.type == "sleep" }.sumOf { it.durationMin }
        val restfulSleepMin = daySessions.filter { it.type == "restful_sleep" }.sumOf { it.durationMin }

        // HR average across all sessions that report one
        val hrVals = daySessions.mapNotNull { it.hrAvg }
        val hrAvg  = if (hrVals.isEmpty()) null else hrVals.sum() / hrVals.size

        // VMC sum from raw minutes belonging to this date
        val vmc: Long = rawMinutes
            .filter { dateFormat.format(Date(it.ts * 1000L)) == date }
            .sumOf { it.vmc.toLong() }

        // 6. Sleep score via HealthScoreCalculator (activeSeconds = activeMin * 60)
        val sleepScore = HealthScoreCalculator.computeDaily(
            steps         = totalSteps,
            sleepMin      = sleepMin,
            activeSeconds = activeMin * 60,
            hrAvg         = hrAvg,
        )

        return DailySummaryEntity(
            date            = date,
            steps           = totalSteps,
            activeMin       = activeMin,
            hrAvg           = hrAvg,
            sleepMin        = sleepMin,
            restfulSleepMin = restfulSleepMin,
            vmc             = vmc,
            sleepScore      = sleepScore,
        )
    }
}
