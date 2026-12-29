package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VoterEntity::class,
        DistrictManifestEntity::class,
        LoadErrorLogEntity::class,
        SavedVoterEntity::class,
        CandidateEntity::class,
        SearchHistoryEntity::class,
        AppSettingEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun voterDao(): VoterDao
    abstract fun manifestDao(): ManifestDao
    abstract fun errorLogDao(): ErrorLogDao
    abstract fun savedVoterDao(): SavedVoterDao
    abstract fun candidateDao(): CandidateDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_voters_district_upazila ON voters (district, upazila)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_voters_district_upazila_union ON voters (district, upazila, `union`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_voters_name ON voters (name)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_voters_father ON voters (father)")
            }
        }

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "shadow_voter_emerald_2027.db",
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
