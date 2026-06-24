package eu.belaza.phs.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_summaries")
data class DailySummaryEntity(
    @PrimaryKey val date: String,
    val steps: Int,
    val activeSeconds: Int,
    val hrAvg: Int?,
    val sleepMin: Int,
    val restfulSleepMin: Int,
    val healthScore: Int?,
    val syncedAt: Long? = null,
)
