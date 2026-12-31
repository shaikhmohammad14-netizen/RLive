package app.rlive.mumbai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransitDao {
    @Query("SELECT COUNT(*) FROM stations")
    suspend fun stationCount(): Int

    @Query("SELECT * FROM stations ORDER BY name ASC")
    fun observeAllStations(): Flow<List<StationEntity>>

    @Query("SELECT * FROM stations ORDER BY name ASC")
    suspend fun getAllStations(): List<StationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStations(items: List<StationEntity>)

    @Query("SELECT * FROM transit_lines")
    fun observeAllLines(): Flow<List<TransitLineEntity>>

    @Query("SELECT * FROM transit_lines")
    suspend fun getAllLines(): List<TransitLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLines(items: List<TransitLineEntity>)

    @Query("SELECT * FROM interchanges")
    suspend fun getAllInterchanges(): List<InterchangeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInterchanges(items: List<InterchangeEntity>)

    @Query("SELECT stationId FROM favourite_stations ORDER BY addedAtMs DESC")
    fun observeFavouriteStationIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavouriteStation(item: FavouriteStationEntity)

    @Query("DELETE FROM favourite_stations WHERE stationId = :stationId")
    suspend fun removeFavouriteStation(stationId: String)

    @Query("SELECT * FROM saved_journeys ORDER BY savedAtMs DESC")
    fun observeSavedJourneys(): Flow<List<SavedJourneyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveJourney(item: SavedJourneyEntity)

    @Query("DELETE FROM saved_journeys WHERE id = :id")
    suspend fun deleteSavedJourney(id: String)

    @Query("SELECT * FROM recent_searches ORDER BY searchedAtMs DESC LIMIT 12")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addRecentSearch(item: RecentSearchEntity)

    @Query("DELETE FROM recent_searches")
    suspend fun clearRecentSearches()

    @Query("SELECT * FROM crowd_reports ORDER BY reportedAtMs DESC LIMIT 40")
    fun observeCrowdReports(): Flow<List<CrowdReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrowdReport(item: CrowdReportEntity)

    @Query("DELETE FROM crowd_reports WHERE reportedAtMs < :cutoffMs")
    suspend fun pruneOldCrowdReports(cutoffMs: Long)

    @Query("SELECT * FROM community_gps_pings WHERE reportedAtMs >= :sinceMs ORDER BY reportedAtMs DESC LIMIT 60")
    fun observeRecentGpsPings(sinceMs: Long): Flow<List<CommunityGpsPingEntity>>

    @Query("SELECT * FROM community_gps_pings WHERE reportedAtMs >= :sinceMs ORDER BY reportedAtMs DESC LIMIT 60")
    suspend fun getRecentGpsPings(sinceMs: Long): List<CommunityGpsPingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommunityGpsPing(item: CommunityGpsPingEntity)

    @Query("DELETE FROM community_gps_pings WHERE reportedAtMs < :cutoffMs")
    suspend fun pruneOldCommunityGpsPings(cutoffMs: Long)

    @Query("DELETE FROM community_gps_pings")
    suspend fun clearCommunityGpsPings()
}
