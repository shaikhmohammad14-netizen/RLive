package app.rlive.mumbai.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StationEntity::class,
        TransitLineEntity::class,
        InterchangeEntity::class,
        FavouriteStationEntity::class,
        SavedJourneyEntity::class,
        RecentSearchEntity::class,
        CrowdReportEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class RLiveDatabase : RoomDatabase() {
    abstract fun transitDao(): TransitDao

    companion object {
        @Volatile
        private var INSTANCE: RLiveDatabase? = null

        fun getInstance(context: Context): RLiveDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RLiveDatabase::class.java,
                    "rlive_transit.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
