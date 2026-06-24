package eu.belaza.phs.processing

data class MinuteData(
    val ts: Long,
    val steps: Int,
    val vmc: Int,
    val orientation: Int,
    val heartRateBpm: Int,  // 0 = not available / no HRM
    val isInvalid: Boolean,
)

data class DetectedSession(
    val type: String,       // "sleep"|"restful_sleep"|"nap"|"restful_nap"|"walk"|"run"
    val startTs: Long,      // unix seconds
    val durationMin: Int,
    val ongoing: Boolean,
    val steps: Int = 0,
    val hrAvg: Int? = null,
    val hrMin: Int? = null,
    val hrMax: Int? = null,
)
