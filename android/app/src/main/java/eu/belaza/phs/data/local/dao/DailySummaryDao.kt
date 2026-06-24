package eu.belaza.phs.data.local.dao

import androidx.room.*
import eu.belaza.phs.data.local.entity.DailySummaryEntity

@Dao
interface DailySummaryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(summary: DailySummaryEntity)

    @Query("SELECT * FROM daily_summaries WHERE date = :date")
    suspend fun getForDate(date: String): DailySummaryEntity?

    @Query("SELECT * FROM daily_summaries WHERE syncedAt IS NULL")
    suspend fun getUnsynced(): List<DailySummaryEntity>

    @Query("UPDATE daily_summaries SET syncedAt = :now WHERE date = :date")
    suspend fun markSynced(date: String, now: Long)
}
