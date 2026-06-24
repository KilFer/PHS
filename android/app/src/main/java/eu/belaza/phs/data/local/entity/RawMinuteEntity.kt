package eu.belaza.phs.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "raw_minutes")
data class RawMinuteEntity(
    @PrimaryKey val ts: Long,
    val steps: Int,
    val vmc: Int,
    val orientation: Int,
    val heartRateBpm: Int,
    val isInvalid: Boolean,
    val processedAt: Long? = null,
)
