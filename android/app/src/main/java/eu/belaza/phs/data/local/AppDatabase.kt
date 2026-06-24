package eu.belaza.phs.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import eu.belaza.phs.data.local.dao.*
import eu.belaza.phs.data.local.entity.*

@Database(
    entities = [RawMinuteEntity::class, HealthSessionEntity::class, DailySummaryEntity::class],
    version  = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rawMinuteDao(): RawMinuteDao
    abstract fun healthSessionDao(): HealthSessionDao
    abstract fun dailySummaryDao(): DailySummaryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE health_sessions ADD COLUMN ongoing INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE daily_summaries ADD COLUMN vmc INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE daily_summaries RENAME COLUMN activeSeconds TO activeMin")
                database.execSQL("ALTER TABLE daily_summaries RENAME COLUMN healthScore TO sleepScore")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "phs.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
