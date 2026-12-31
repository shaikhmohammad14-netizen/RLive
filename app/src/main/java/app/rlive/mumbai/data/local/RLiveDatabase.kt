package app.rlive.mumbai.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StationEntity::class,
        TransitLineEntity::class,
        InterchangeEntity::class,
        FavouriteStationEntity::class,
        SavedJourneyEntity::class,
        RecentSearchEntity::class,
        CrowdReportEntity::class,
        CommunityGpsPingEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class RLiveDatabase : RoomDatabase() {
    abstract fun transitDao(): TransitDao

    companion object {
        @Volatile
        private var INSTANCE: RLiveDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `community_gps_pings` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionHash` TEXT NOT NULL,
                        `lineId` TEXT NOT NULL,
                        `trainNumber` TEXT,
                        `nearestStationId` TEXT NOT NULL,
                        `nearestStationName` TEXT NOT NULL,
                        `lat` REAL NOT NULL,
                        `lon` REAL NOT NULL,
                        `accuracyMeters` REAL NOT NULL,
                        `reportedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): RLiveDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RLiveDatabase::class.java,
                    "rlive_transit.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
