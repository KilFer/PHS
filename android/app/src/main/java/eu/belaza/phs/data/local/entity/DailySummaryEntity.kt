package eu.belaza.phs.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_summaries")
data class DailySummaryEntity(
    @PrimaryKey val date: String,
    val steps: Int,
    val activeMin: Int,
    val hrAvg: Int?,
    val sleepMin: Int,
    val restfulSleepMin: Int,
    @ColumnInfo(defaultValue = "0") val vmc: Long = 0,
    @ColumnInfo(defaultValue = "0") val sleepScore: Int = 0,
    val syncedAt: Long? = null,
)
