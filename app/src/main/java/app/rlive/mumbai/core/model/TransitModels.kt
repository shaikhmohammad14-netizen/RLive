package app.rlive.mumbai.core.model

import kotlinx.serialization.Serializable

enum class LiveStatus(val displayLabel: String) {
    VERIFIED_LIVE("Verified GPS"),
    COMMUNITY_GPS("Community GPS"),
    ESTIMATED("Estimated Location"),
    TIMETABLE_BASED("Estimated Location"),
    DATA_UNAVAILABLE("Tracking Unavailable")
}

enum class TrackingSourceType(val displayLabel: String) {
    VERIFIED_GPS("Verified GPS"),
    COMMUNITY_GPS("Community GPS"),
    ESTIMATED_LOCATION("Estimated Location"),
    TRACKING_UNAVAILABLE("Tracking Unavailable")
}

@Serializable
data class Station(
    val id: String,
    val code: String,
    val name: String,
    val nameHi: String,
    val nameMr: String,
    val lat: Double,
    val lon: Double,
    val network: String, // SUBURBAN or METRO
    val lines: List<String>,
    val order: Map<String, Int> = emptyMap()
) {
    fun localizedName(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> name
        AppLanguage.HINDI -> nameHi.ifBlank { name }
        AppLanguage.MARATHI -> nameMr.ifBlank { name }
    }
}

@Serializable
data class TransitLine(
    val id: String,
    val name: String,
    val nameHi: String,
    val nameMr: String,
    val shortName: String,
    val network: String, // SUBURBAN or METRO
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
    val segments: List<List<String>>
) {
    fun localizedName(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> name
        AppLanguage.HINDI -> nameHi.ifBlank { name }
        AppLanguage.MARATHI -> nameMr.ifBlank { name }
    }
}

@Serializable
data class Interchange(
    val fromId: String,
    val toId: String,
    val walkMin: Int,
    val note: String
)

@Serializable
data class FareSlab(
    val fromKm: Int,
    val toKm: Int,
    val secondBasic: Int,
    val firstBasic: Int,
    val acBasic: Int
)

@Serializable
data class FareTableAsset(
    val source: String,
    val slabs: List<FareSlab>,
    val metroNote: String
)

data class FareEstimate(
    val distanceKm: Double,
    val secondClassRs: Int?,
    val firstClassRs: Int?,
    val acClassRs: Int?,
    val isMetroIncluded: Boolean,
    val note: String,
    val status: LiveStatus = LiveStatus.ESTIMATED
)

data class TrainDeparture(
    val trainNumber: String,
    val lineId: String,
    val routeId: String,
    val serviceId: String,
    val isAc: Boolean,
    val directionId: Int,
    val headsign: String,
    val departureSeconds: Int,
    val arrivalAtTargetSeconds: Int? = null,
    val totalStops: Int,
    val stopSequence: Int,
    val distanceToTargetKm: Double? = null,
    val isFast: Boolean = false,
    val status: LiveStatus = LiveStatus.TIMETABLE_BASED,
    val sourceLabel: String = "Official public timetable (TracksideTransport GTFS)"
)

data class ActiveTrain(
    val trainNumber: String,
    val lineId: String,
    val directionLabel: String, // e.g., "DOWN → Virar" or "UP → CSMT"
    val headsign: String,
    val isAc: Boolean,
    val isFast: Boolean,
    val previousStation: Station,
    val currentStation: Station, // last confirmed or nearest interpolated station
    val nextStation: Station,
    val segmentProgress: Float, // 0f..1f between previousStation and nextStation
    val lat: Double,
    val lon: Double,
    val etaNextSeconds: Int,
    val delayMinutes: Int?, // null = no live delay data available
    val delayNote: String,
    val trackingSource: TrackingSourceType,
    val confidencePercent: Int, // 0..100 honest confidence score
    val communityContributors: Int = 0,
    val lastUpdatedMs: Long,
    val sourceLabel: String
)

data class CommunityGpsPing(
    val id: Long = 0,
    val sessionHash: String, // anonymized random per-session token (no PII/IMEI/account)
    val lineId: String,
    val trainNumber: String?,
    val nearestStationId: String,
    val nearestStationName: String,
    val lat: Double,
    val lon: Double,
    val accuracyMeters: Float,
    val reportedAtMs: Long
)

data class JourneyLeg(
    val lineId: String,
    val isWalkTransfer: Boolean,
    val fromStation: Station,
    val toStation: Station,
    val intermediateStations: List<Station>,
    val distanceKm: Double,
    val estimatedMinutes: Int,
    val transferNote: String? = null,
    val upcomingDepartures: List<TrainDeparture> = emptyList(),
    val status: LiveStatus
)

data class JourneyOption(
    val id: String,
    val label: String,
    val legs: List<JourneyLeg>,
    val totalDistanceKm: Double,
    val totalDurationMin: Int,
    val transferCount: Int,
    val fareEstimate: FareEstimate,
    val status: LiveStatus,
    val statusSource: String
)

data class DeviceLocationState(
    val hasPermission: Boolean = false,
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracyMeters: Float? = null,
    val timestampMs: Long? = null,
    val provider: String? = null,
    val isAccurateEnough: Boolean = false,
    val isWithinMumbaiRegion: Boolean = false,
    val cellInfoSummary: String = "Unavailable — OS/permission restricted"
)

data class LiveSharingState(
    val isSharing: Boolean = false,
    val hasConsent: Boolean = false,
    val selectedLineId: String = "WR",
    val selectedTrainNumber: String = "",
    val sessionHash: String = "",
    val pingsRecorded: Int = 0,
    val lastAcceptedMs: Long? = null,
    val statusMessage: String = "Not sharing. Voluntary opt-in only."
)

data class CrowdReport(
    val id: Long = 0,
    val lineId: String,
    val stationId: String,
    val stationName: String,
    val condition: String,
    val note: String,
    val reportedAtMs: Long,
    val source: String = "Voluntary local report (on-device)"
)

data class FeedFreshness(
    val gtfsVersion: String = "msr-20261128.6",
    val stationsLoaded: Int = 0,
    val tripsLoaded: Int = 0,
    val lastLocalSyncMs: Long = 0L,
    val liveFeedStatus: LiveStatus = LiveStatus.DATA_UNAVAILABLE,
    val liveFeedMessage: String = "No public live-tracking API available for Mumbai Suburban or Metro."
)

data class ServiceNotice(
    val id: String,
    val title: String,
    val detail: String,
    val lineId: String?,
    val status: LiveStatus,
    val source: String,
    val timestampLabel: String
)
