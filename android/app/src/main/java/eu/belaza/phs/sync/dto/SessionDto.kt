package eu.belaza.phs.sync.dto

import com.google.gson.annotations.SerializedName

data class SessionDto(
    @SerializedName("id")           val id: String,
    @SerializedName("type")         val type: String,
    @SerializedName("start_ts")     val start_ts: Long,
    @SerializedName("end_ts")       val end_ts: Long,
    @SerializedName("duration_min") val duration_min: Int,
    @SerializedName("steps")        val steps: Int,
    @SerializedName("hr_avg")       val hr_avg: Int?,
    @SerializedName("hr_min")       val hr_min: Int?,
    @SerializedName("hr_max")       val hr_max: Int?,
    @SerializedName("zone1_min")    val zone1_min: Int,
    @SerializedName("zone2_min")    val zone2_min: Int,
    @SerializedName("zone3_min")    val zone3_min: Int,
    @SerializedName("zone4_min")    val zone4_min: Int,
    @SerializedName("zone5_min")    val zone5_min: Int,
    @SerializedName("ongoing")      val ongoing: Boolean,
)
