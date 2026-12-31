package app.rlive.mumbai.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stations")
data class StationEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val nameHi: String,
    val nameMr: String,
    val lat: Double,
    val lon: Double,
    val network: String,
    val linesCsv: String,
    val orderJson: String
)

@Entity(tableName = "transit_lines")
data class TransitLineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val nameHi: String,
    val nameMr: String,
    val shortName: String,
    val network: String,
    val agency: String,
    val colorHex: String,
    val textColorHex: String,
    val terminals: String,
    val firstTrain: String,
    val lastTrain: String,
    val peakHeadwayMin: Int,
    val offPeakHeadwayMin: Int,
    val avgSpeedKmh: Int,
    val acAvailable: Boolean,
    val timetableSource: String,
    val segmentsJson: String
)

@Entity(tableName = "interchanges", primaryKeys = ["fromId", "toId"])
data class InterchangeEntity(
    val fromId: String,
    val toId: String,
    val walkMin: Int,
    val note: String
)

@Entity(tableName = "favourite_stations")
data class FavouriteStationEntity(
    @PrimaryKey val stationId: String,
    val addedAtMs: Long
)

@Entity(tableName = "saved_journeys")
data class SavedJourneyEntity(
    @PrimaryKey val id: String,
    val fromStationId: String,
    val toStationId: String,
    val label: String,
    val savedAtMs: Long
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val id: String,
    val fromStationId: String,
    val toStationId: String?,
    val queryLabel: String,
    val searchedAtMs: Long
)

@Entity(tableName = "crowd_reports")
data class CrowdReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lineId: String,
    val stationId: String,
    val stationName: String,
    val condition: String,
    val note: String,
    val reportedAtMs: Long
)

@Entity(tableName = "community_gps_pings")
data class CommunityGpsPingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionHash: String,
    val lineId: String,
    val trainNumber: String?,
    val nearestStationId: String,
    val nearestStationName: String,
    val lat: Double,
    val lon: Double,
    val accuracyMeters: Float,
    val reportedAtMs: Long
)
