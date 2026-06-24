package eu.belaza.phs.processing

object HealthScoreCalculator {
    private const val STEPS_GOAL   = 10000
    private const val SLEEP_GOAL   = 480   // 8 hours in minutes
    private const val ACTIVE_GOAL  = 7200  // 2 active hours in seconds
    private const val HR_IDEAL_LOW = 50
    private const val HR_IDEAL_HIGH= 70

    fun computeDaily(steps: Int, sleepMin: Int, activeSeconds: Int, hrAvg: Int?): Int {
        if (steps == 0 && sleepMin == 0 && activeSeconds == 0) return 0

        val stepsScore  = minOf(100, steps * 100 / STEPS_GOAL)
        val sleepScore  = minOf(100, sleepMin * 100 / SLEEP_GOAL)
        val activeScore = minOf(100, activeSeconds * 100 / ACTIVE_GOAL)
        val hrScore     = if (hrAvg != null) when {
            hrAvg in HR_IDEAL_LOW..HR_IDEAL_HIGH -> 100
            hrAvg < HR_IDEAL_LOW  -> maxOf(0, 100 - (HR_IDEAL_LOW - hrAvg) * 5)
            else                  -> maxOf(0, 100 - (hrAvg - HR_IDEAL_HIGH) * 2)
        } else 50  // neutral when no HR data

        return (stepsScore * 0.30 + sleepScore * 0.30 + activeScore * 0.25 + hrScore * 0.15).toInt()
    }
}
