package eu.belaza.phs.data.local.dao

import androidx.room.*
import eu.belaza.phs.data.local.entity.RawMinuteEntity

@Dao
interface RawMinuteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(minutes: List<RawMinuteEntity>)

    @Query("SELECT * FROM raw_minutes WHERE ts >= :startTs AND ts <= :endTs AND processedAt IS NULL ORDER BY ts ASC")
    suspend fun getUnprocessedInWindow(startTs: Long, endTs: Long): List<RawMinuteEntity>

    @Query("SELECT * FROM raw_minutes WHERE ts >= :startTs AND ts < :endTs ORDER BY ts ASC")
    suspend fun getAllInWindow(startTs: Long, endTs: Long): List<RawMinuteEntity>

    @Query("UPDATE raw_minutes SET processedAt = :now WHERE ts IN (:tsList)")
    suspend fun markProcessed(tsList: List<Long>, now: Long)
}
