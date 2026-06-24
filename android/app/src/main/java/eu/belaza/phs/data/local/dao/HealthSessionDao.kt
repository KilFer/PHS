package eu.belaza.phs.data.local.dao

import androidx.room.*
import eu.belaza.phs.data.local.entity.HealthSessionEntity

@Dao
interface HealthSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: HealthSessionEntity)

    @Query("SELECT * FROM health_sessions WHERE syncedAt IS NULL ORDER BY startTs DESC")
    suspend fun getUnsynced(): List<HealthSessionEntity>

    @Query("SELECT * FROM health_sessions WHERE date(startTs / 1000, 'unixepoch', 'localtime') = :date ORDER BY startTs ASC")
    suspend fun getForDate(date: String): List<HealthSessionEntity>

    @Query("UPDATE health_sessions SET syncedAt = :now WHERE id = :id")
    suspend fun markSynced(id: String, now: Long)

    @Query("SELECT * FROM health_sessions ORDER BY startTs DESC LIMIT 100")
    suspend fun getRecent(): List<HealthSessionEntity>
}
