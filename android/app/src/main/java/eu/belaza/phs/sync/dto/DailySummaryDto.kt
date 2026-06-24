package eu.belaza.phs.sync.dto

import com.google.gson.annotations.SerializedName

data class DailySummaryDto(
    @SerializedName("date")              val date: String,
    @SerializedName("steps")             val steps: Int,
    @SerializedName("active_min")        val active_min: Int,
    @SerializedName("hr_avg")            val hr_avg: Int?,
    @SerializedName("sleep_min")         val sleep_min: Int,
    @SerializedName("restful_sleep_min") val restful_sleep_min: Int,
    @SerializedName("sleep_score")       val sleep_score: Int,
    @SerializedName("vmc")               val vmc: Long,
)
