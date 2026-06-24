package eu.belaza.phs.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "health_sessions")
data class HealthSessionEntity(
    @PrimaryKey val id: String,
    val type: String,
    val startTs: Long,
    val endTs: Long,
    val durationMin: Int,
    val steps: Int,
    val hrAvg: Int?,
    val hrMin: Int?,
    val hrMax: Int?,
    val zone1Min: Int = 0,
    val zone2Min: Int = 0,
    val zone3Min: Int = 0,
    val zone4Min: Int = 0,
    val zone5Min: Int = 0,
    @ColumnInfo(defaultValue = "0") val ongoing: Boolean = false,
    val syncedAt: Long? = null,
)
