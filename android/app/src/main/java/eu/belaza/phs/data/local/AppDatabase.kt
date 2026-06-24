package eu.belaza.phs.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import eu.belaza.phs.data.local.dao.*
import eu.belaza.phs.data.local.entity.*

@Database(
    entities = [RawMinuteEntity::class, HealthSessionEntity::class, DailySummaryEntity::class],
    version  = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rawMinuteDao(): RawMinuteDao
    abstract fun healthSessionDao(): HealthSessionDao
    abstract fun dailySummaryDao(): DailySummaryDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "phs.db").build()
    }
}
