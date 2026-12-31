package app.rlive.mumbai.data.repository

import app.rlive.mumbai.core.model.ActiveTrain
import app.rlive.mumbai.core.model.AppLanguage
import app.rlive.mumbai.core.model.BackendSyncResult
import app.rlive.mumbai.core.model.CommunityGpsPing
import app.rlive.mumbai.core.model.CrowdReport
import app.rlive.mumbai.core.model.FeedFreshness
import app.rlive.mumbai.core.model.Interchange
import app.rlive.mumbai.core.model.JourneyOption
import app.rlive.mumbai.core.model.LiveStatus
import app.rlive.mumbai.core.model.ServiceNotice
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TrackingSourceType
import app.rlive.mumbai.core.model.TrainDeparture
import app.rlive.mumbai.core.model.TrainRunningStatus
import app.rlive.mumbai.core.model.TransitLine
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.data.local.CommunityGpsPingEntity
import app.rlive.mumbai.data.local.CrowdReportEntity
import app.rlive.mumbai.data.local.FavouriteStationEntity
import app.rlive.mumbai.data.local.InterchangeEntity
import app.rlive.mumbai.data.local.PreferencesStore
import app.rlive.mumbai.data.local.RLiveDatabase
import app.rlive.mumbai.data.local.RecentSearchEntity
import app.rlive.mumbai.data.local.SavedJourneyEntity
import app.rlive.mumbai.data.local.StationEntity
import app.rlive.mumbai.data.local.TransitAssetLoader
import app.rlive.mumbai.data.local.TransitLineEntity
import app.rlive.mumbai.data.remote.CommunityTrackingBackend
import app.rlive.mumbai.data.remote.TransitNetworkClient
import app.rlive.mumbai.data.tracking.HybridTrackingEngine
import app.rlive.mumbai.domain.FareCalculator
import app.rlive.mumbai.domain.JourneyPlannerEngine
import app.rlive.mumbai.domain.TimetableEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class TransitRepository(
    private val db: RLiveDatabase,
    private val assetLoader: TransitAssetLoader,
    private val prefs: PreferencesStore,
    private val networkClient: TransitNetworkClient,
    private val communityBackend: CommunityTrackingBackend
) {
    private val dao = db.transitDao()
    private val json = Json { ignoreUnknownKeys = true }
    private val initMutex = Mutex()

    private val _stations = MutableStateFlow<List<Station>>(emptyList())
    val stations: StateFlow<List<Station>> = _stations.asStateFlow()

    private val _lines = MutableStateFlow<List<TransitLine>>(emptyList())
    val lines: StateFlow<List<TransitLine>> = _lines.asStateFlow()

    private val _interchanges = MutableStateFlow<List<Interchange>>(emptyList())
    val interchanges: StateFlow<List<Interchange>> = _interchanges.asStateFlow()

    private val _freshness = MutableStateFlow(FeedFreshness())
    val freshness: StateFlow<FeedFreshness> = _freshness.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private var timetableEngine: TimetableEngine? = null
    private var journeyPlanner: JourneyPlannerEngine? = null
    private var fareCalculator: FareCalculator? = null
    private var stationMapCache: Map<String, Station> = emptyMap()

    val favouriteStationIds: Flow<Set<String>> =
        dao.observeFavouriteStationIds().map { it.toSet() }

    val savedJourneys: Flow<List<SavedJourneyEntity>> = dao.observeSavedJourneys()
    val recentSearches: Flow<List<RecentSearchEntity>> = dao.observeRecentSearches()

    val crowdReports: Flow<List<CrowdReport>> = dao.observeCrowdReports().map { list ->
        list.map {
            CrowdReport(
                id = it.id,
                lineId = it.lineId,
                stationId = it.stationId,
                stationName = it.stationName,
                condition = it.condition,
                note = it.note,
                reportedAtMs = it.reportedAtMs
            )
        }
    }

    val recentCommunityGpsPings: Flow<List<CommunityGpsPing>> =
        dao.observeRecentGpsPings(System.currentTimeMillis() - COMMUNITY_TTL_MS).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun ensureInitialized() {
        if (_isReady.value) return
        initMutex.withLock {
            if (_isReady.value) return
            withContext(Dispatchers.IO) {
                val assetStations = assetLoader.loadStations()
                val assetLines = assetLoader.loadLines()
                val assetInterchanges = assetLoader.loadInterchanges()
                val fares = assetLoader.loadFares()

                if (dao.stationCount() < assetStations.size) {
                    dao.insertStations(assetStations.map { it.toEntity() })
                    dao.insertLines(assetLines.map { it.toEntity() })
                    dao.insertInterchanges(assetInterchanges.map { it.toEntity() })
                    if (prefs.lastSyncMsFlow.first() == 0L) {
                        prefs.setLastSyncMs(System.currentTimeMillis())
                    }
                }

                val now = System.currentTimeMillis()
                dao.pruneOldCrowdReports(now - 24 * 3600_000L)
                dao.pruneOldCommunityGpsPings(now - COMMUNITY_TTL_MS)

                val loadedStations = dao.getAllStations().map { it.toDomain() }
                val loadedLines = dao.getAllLines().map { it.toDomain() }
                val loadedInterchanges = dao.getAllInterchanges().map { it.toDomain() }

                val tt = TimetableEngine(assetLoader.loadCompactTimetable())
                val fc = FareCalculator(fares)
                timetableEngine = tt
                fareCalculator = fc
                stationMapCache = loadedStations.associateBy { it.id }
                journeyPlanner = JourneyPlannerEngine(
                    stations = loadedStations,
                    lines = loadedLines,
                    interchanges = loadedInterchanges,
                    timetableEngine = tt,
                    fareCalculator = fc
                )

                _stations.value = loadedStations
                _lines.value = loadedLines
                _interchanges.value = loadedInterchanges
                _freshness.value = FeedFreshness(
                    gtfsVersion = tt.getFeedVersion(),
                    stationsLoaded = loadedStations.size,
                    tripsLoaded = tt.getTripCount(),
                    lastLocalSyncMs = prefs.lastSyncMsFlow.first(),
                    liveFeedStatus = LiveStatus.DATA_UNAVAILABLE,
                    liveFeedMessage = "No open public live train GPS API exists for Mumbai Suburban or Metro."
                )
                _isReady.value = true
            }
        }
    }

    suspend fun refreshFeedStatus(): FeedFreshness = withContext(Dispatchers.IO) {
        ensureInitialized()
        val result = networkClient.checkFeedMetadata()
        prefs.setLastSyncMs(result.checkedAtMs)
        val version = result.remoteGtfsVersion ?: timetableEngine?.getFeedVersion() ?: "msr-20261128.6"
        val updated = _freshness.value.copy(
            gtfsVersion = version,
            lastLocalSyncMs = result.checkedAtMs,
            liveFeedStatus = result.liveStatus,
            liveFeedMessage = result.message
        )
        _freshness.value = updated
        updated
    }

    suspend fun syncRemoteCommunityPings(lineFilter: String? = null): BackendSyncResult =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val url = prefs.preferencesFlow.first().communityBackendUrl
            val nowMs = System.currentTimeMillis()
            val res = communityBackend.fetchRecentPings(url, nowMs - COMMUNITY_TTL_MS, lineFilter)
            if (res.reachable && res.fetchedPings.isNotEmpty()) {
                for (ping in res.fetchedPings) {
                    if (HybridTrackingEngine.isValidForCommunityContribution(
                            ping.lat, ping.lon, ping.accuracyMeters, ping.reportedAtMs, nowMs
                        )
                    ) {
                        dao.insertCommunityGpsPing(ping.toEntity())
                    }
                }
            }
            dao.pruneOldCommunityGpsPings(nowMs - COMMUNITY_TTL_MS)
            res
        }

    suspend fun getActiveHybridTrains(
        lineFilter: String? = null,
        query: String = "",
        acOnly: Boolean = false,
        limit: Int = 100
    ): List<ActiveTrain> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val nowMs = System.currentTimeMillis()
        dao.pruneOldCommunityGpsPings(nowMs - COMMUNITY_TTL_MS)
        val pings = dao.getRecentGpsPings(nowMs - COMMUNITY_TTL_MS).map { it.toDomain() }
        val isCrossDeviceConfigured = communityBackend.isValidHttpsUrl(prefs.preferencesFlow.first().communityBackendUrl)

        val ttTrains = timetableEngine?.getActiveTimetableTrains(
            stationMap = stationMapCache,
            lineFilter = lineFilter,
            query = query,
            acOnly = acOnly,
            nowMs = nowMs,
            limit = limit
        ).orEmpty()

        val pingsByTrain = pings.filter { !it.trainNumber.isNullOrBlank() }.groupBy { it.trainNumber!!.trim() }
        val merged = ttTrains.map { train ->
            val matching = pingsByTrain[train.trainNumber]
            if (!matching.isNullOrEmpty()) {
                val latest = matching.maxByOrNull { it.reportedAtMs }!!
                val nearest = stationMapCache[latest.nearestStationId] ?: train.currentStation
                val contributors = matching.map { it.sessionHash }.distinct().size
                val confidence = (64 + contributors * 8).coerceAtMost(92)
                train.copy(
                    currentStation = nearest,
                    lat = latest.lat,
                    lon = latest.lon,
                    trackingSource = TrackingSourceType.COMMUNITY_GPS,
                    confidencePercent = confidence,
                    communityContributors = contributors,
                    isCrossDeviceShared = isCrossDeviceConfigured && matching.any { it.fromRemoteBackend },
                    lastUpdatedMs = latest.reportedAtMs,
                    sourceLabel = if (isCrossDeviceConfigured) {
                        "Cross-device Community GPS (±${latest.accuracyMeters.toInt()}m, $contributors)"
                    } else {
                        "On-device Community GPS only (±${latest.accuracyMeters.toInt()}m)"
                    }
                )
            } else train
        }.toMutableList()

        // Include standalone Community GPS pings for Metro or untagged train reports
        val matchedNumbers = ttTrains.map { it.trainNumber }.toSet()
        val standalonePings = pings.filter { ping ->
            (lineFilter == null || lineFilter == "ALL" || ping.lineId == lineFilter) &&
                (ping.trainNumber.isNullOrBlank() || ping.trainNumber !in matchedNumbers) &&
                (query.isBlank() ||
                    ping.lineId.contains(query, true) ||
                    ping.nearestStationName.contains(query, true) ||
                    ping.trainNumber.orEmpty().contains(query, true))
        }.groupBy { "${it.lineId}:${it.trainNumber ?: it.sessionHash}" }

        for ((_, group) in standalonePings) {
            val latest = group.maxByOrNull { it.reportedAtMs } ?: continue
            val nearest = stationMapCache[latest.nearestStationId] ?: continue
            val contributors = group.map { it.sessionHash }.distinct().size
            merged.add(
                0,
                ActiveTrain(
                    trainNumber = latest.trainNumber?.takeIf { it.isNotBlank() } ?: "GPS-${latest.lineId}",
                    lineId = latest.lineId,
                    originName = nearest.name,
                    directionLabel = "Passenger observation near ${nearest.name}",
                    headsign = nearest.name,
                    isAc = latest.lineId.startsWith("M"),
                    isFast = false,
                    previousStation = nearest,
                    currentStation = nearest,
                    nextStation = nearest,
                    segmentProgress = 0.5f,
                    overallProgress = 0.5f,
                    lat = latest.lat,
                    lon = latest.lon,
                    etaNextSeconds = GeoUtils.currentSecondsOfDayIst(),
                    delayMinutes = null,
                    delayNote = if (isCrossDeviceConfigured) "Cross-device GPS ping" else "On-device GPS only",
                    trackingSource = TrackingSourceType.COMMUNITY_GPS,
                    confidencePercent = (60 + contributors * 8).coerceAtMost(88),
                    communityContributors = contributors,
                    isCrossDeviceShared = isCrossDeviceConfigured && group.any { it.fromRemoteBackend },
                    lastUpdatedMs = latest.reportedAtMs,
                    sourceLabel = if (isCrossDeviceConfigured) "Cross-device Community GPS" else "On-device Community GPS only"
                )
            )
        }

        // Put verified/community GPS first while keeping balanced round-robin order for estimated trains!
        val prioritized = merged.filter {
            it.trackingSource == TrackingSourceType.VERIFIED_GPS || it.trackingSource == TrackingSourceType.COMMUNITY_GPS
        }
        val estimated = merged.filter {
            it.trackingSource == TrackingSourceType.ESTIMATED_LOCATION || it.trackingSource == TrackingSourceType.TRACKING_UNAVAILABLE
        }
        (prioritized + estimated).take(limit)
    }

    suspend fun getTrainRunningStatus(trainNumber: String, lineId: String): TrainRunningStatus? =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val nowMs = System.currentTimeMillis()
            dao.pruneOldCommunityGpsPings(nowMs - COMMUNITY_TTL_MS)
            val pings = dao.getRecentGpsPings(nowMs - COMMUNITY_TTL_MS)
                .filter { it.trainNumber == trainNumber && it.lineId == lineId }
                .map { it.toDomain() }
            timetableEngine?.getTrainRunningStatus(
                trainNumber = trainNumber,
                lineId = lineId,
                stationMap = stationMapCache,
                communityPings = pings,
                nowMs = nowMs
            )
        }

    suspend fun recordCommunityGpsPing(
        sessionHash: String,
        lineId: String,
        trainNumber: String?,
        lat: Double,
        lon: Double,
        accuracyMeters: Float,
        reportedAtMs: Long
    ): Pair<CommunityGpsPing?, BackendSyncResult> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val lineStations = _stations.value.filter { lineId in it.lines }
        if (lineStations.isNotEmpty() && !HybridTrackingEngine.isNearCorridor(lat, lon, lineStations)) {
            return@withContext null to BackendSyncResult(
                configured = false,
                reachable = false,
                statusMessage = "Rejected: location is >2.5 km from the $lineId corridor."
            )
        }
        val candidates = lineStations.ifEmpty { _stations.value }
        val nearest = candidates.minByOrNull { GeoUtils.haversineKm(lat, lon, it.lat, it.lon) }
            ?: return@withContext null to BackendSyncResult(
                configured = false,
                reachable = false,
                statusMessage = "Rejected: no matching station found."
            )

        val ping = CommunityGpsPing(
            sessionHash = sessionHash,
            lineId = lineId,
            trainNumber = trainNumber?.trim()?.takeIf { it.isNotBlank() },
            nearestStationId = nearest.id,
            nearestStationName = nearest.name,
            lat = lat,
            lon = lon,
            accuracyMeters = accuracyMeters,
            reportedAtMs = reportedAtMs,
            fromRemoteBackend = false
        )
        dao.insertCommunityGpsPing(ping.toEntity())
        dao.pruneOldCommunityGpsPings(System.currentTimeMillis() - COMMUNITY_TTL_MS)

        val backendUrl = prefs.preferencesFlow.first().communityBackendUrl
        val syncResult = communityBackend.uploadPing(backendUrl, ping)
        ping to syncResult
    }

    suspend fun clearCommunityGpsPings() = withContext(Dispatchers.IO) {
        dao.clearCommunityGpsPings()
    }

    fun isBackendConfigured(url: String): Boolean = communityBackend.isValidHttpsUrl(url)

    fun getStationById(id: String): Station? = _stations.value.firstOrNull { it.id == id }
    fun getLineById(id: String): TransitLine? = _lines.value.firstOrNull { it.id == id }

    fun searchStations(query: String, lineFilter: String? = null, language: AppLanguage = AppLanguage.ENGLISH): List<Station> {
        val base = if (lineFilter == null) _stations.value else _stations.value.filter { lineFilter in it.lines }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return base.sortedBy { it.localizedName(language) }
        return base.filter { st ->
            st.name.lowercase().contains(q) ||
                st.nameHi.lowercase().contains(q) ||
                st.nameMr.lowercase().contains(q) ||
                st.code.lowercase().contains(q) ||
                st.id.lowercase().contains(q)
        }.sortedWith(
            compareByDescending<Station> {
                it.code.equals(q, true) || it.name.equals(q, true)
            }.thenByDescending {
                it.name.lowercase().startsWith(q)
            }.thenBy { it.name }
        )
    }

    fun findNearbyStations(lat: Double, lon: Double, limit: Int = 8): List<Pair<Station, Double>> =
        _stations.value
            .map { it to GeoUtils.haversineKm(lat, lon, it.lat, it.lon) }
            .sortedBy { it.second }
            .take(limit)

    fun planJourney(fromId: String, toId: String, acOnly: Boolean = false): List<JourneyOption> =
        journeyPlanner?.findRoutes(fromId, toId, acOnly = acOnly).orEmpty()

    fun getUpcomingDepartures(
        stationId: String,
        lineFilter: String? = null,
        acOnly: Boolean = false,
        limit: Int = 20
    ): List<TrainDeparture> =
        timetableEngine?.getUpcomingDeparturesFromStation(
            stationId = stationId,
            lineFilter = lineFilter,
            acOnly = acOnly,
            limit = limit
        ).orEmpty()

    fun getServiceNotices(): List<ServiceNotice> = listOf(
        ServiceNotice(
            id = "notice_gtfs",
            title = "Official Suburban Timetables Bundled",
            detail = "Western (w.e.f. 1 Sep 2026), Central (5 Oct 2024 + AC 16 Apr 2025), Harbour (1 May 2026), Trans-Harbour (13 Jan 2024), and Port Line (15 Dec 2025) run fully offline.",
            lineId = null,
            status = LiveStatus.TIMETABLE_BASED,
            source = "TracksideTransport GTFS (${_freshness.value.gtfsVersion})",
            timestampLabel = GeoUtils.formatTimestamp(_freshness.value.lastLocalSyncMs)
        ),
        ServiceNotice(
            id = "notice_live_limit",
            title = "Official Live Train GPS Unavailable",
            detail = "Central Railway, Western Railway, MMOPL, MMMOCL, and MMRCL do not offer an open public live-tracking API. Active trains are honestly labeled Estimated or Community GPS.",
            lineId = null,
            status = LiveStatus.DATA_UNAVAILABLE,
            source = "RLive Feed Verification",
            timestampLabel = GeoUtils.formatTimestamp(_freshness.value.lastLocalSyncMs)
        ),
        ServiceNotice(
            id = "notice_metro",
            title = "Metro Reference Operating Windows",
            detail = "Mumbai Metro Lines 1, 2A, 7, and 3 use verified station topologies with reference operating hours and typical headways; per-minute live headways require official operator feeds.",
            lineId = "M3",
            status = LiveStatus.ESTIMATED,
            source = "MMOPL / MMMOCL / MMRCL public info",
            timestampLabel = "Offline baseline"
        )
    )

    suspend fun toggleFavouriteStation(stationId: String, currentlyFav: Boolean) {
        if (currentlyFav) dao.removeFavouriteStation(stationId)
        else dao.addFavouriteStation(FavouriteStationEntity(stationId, System.currentTimeMillis()))
    }

    suspend fun saveJourney(fromId: String, toId: String, label: String) {
        dao.saveJourney(
            SavedJourneyEntity(
                id = "$fromId->$toId",
                fromStationId = fromId,
                toStationId = toId,
                label = label,
                savedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSavedJourney(id: String) {
        dao.deleteSavedJourney(id)
    }

    suspend fun recordRecentStationSearch(station: Station) {
        dao.addRecentSearch(
            RecentSearchEntity(
                id = "st:${station.id}",
                fromStationId = station.id,
                toStationId = null,
                queryLabel = "${station.name} (${station.code})",
                searchedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordRecentJourneySearch(from: Station, to: Station) {
        dao.addRecentSearch(
            RecentSearchEntity(
                id = "jr:${from.id}->${to.id}",
                fromStationId = from.id,
                toStationId = to.id,
                queryLabel = "${from.name} → ${to.name}",
                searchedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearRecentSearches() {
        dao.clearRecentSearches()
    }

    suspend fun submitCrowdReport(lineId: String, station: Station, condition: String, note: String) {
        dao.insertCrowdReport(
            CrowdReportEntity(
                lineId = lineId,
                stationId = station.id,
                stationName = station.name,
                condition = condition,
                note = note.trim(),
                reportedAtMs = System.currentTimeMillis()
            )
        )
    }

    private fun Station.toEntity() = StationEntity(
        id = id, code = code, name = name, nameHi = nameHi, nameMr = nameMr,
        lat = lat, lon = lon, network = network,
        linesCsv = lines.joinToString(","), orderJson = json.encodeToString(order)
    )

    private fun StationEntity.toDomain() = Station(
        id = id, code = code, name = name, nameHi = nameHi, nameMr = nameMr,
        lat = lat, lon = lon, network = network,
        lines = linesCsv.split(",").filter { it.isNotBlank() },
        order = runCatching { json.decodeFromString<Map<String, Int>>(orderJson) }.getOrDefault(emptyMap())
    )

    private fun TransitLine.toEntity() = TransitLineEntity(
        id = id, name = name, nameHi = nameHi, nameMr = nameMr, shortName = shortName,
        network = network, agency = agency, colorHex = colorHex, textColorHex = textColorHex,
        terminals = terminals, firstTrain = firstTrain, lastTrain = lastTrain,
        peakHeadwayMin = peakHeadwayMin, offPeakHeadwayMin = offPeakHeadwayMin,
        avgSpeedKmh = avgSpeedKmh, acAvailable = acAvailable,
        timetableSource = timetableSource, segmentsJson = json.encodeToString(segments)
    )

    private fun TransitLineEntity.toDomain() = TransitLine(
        id = id, name = name, nameHi = nameHi, nameMr = nameMr, shortName = shortName,
        network = network, agency = agency, colorHex = colorHex, textColorHex = textColorHex,
        terminals = terminals, firstTrain = firstTrain, lastTrain = lastTrain,
        peakHeadwayMin = peakHeadwayMin, offPeakHeadwayMin = offPeakHeadwayMin,
        avgSpeedKmh = avgSpeedKmh, acAvailable = acAvailable,
        timetableSource = timetableSource,
        segments = runCatching { json.decodeFromString<List<List<String>>>(segmentsJson) }.getOrDefault(emptyList())
    )

    private fun Interchange.toEntity() = InterchangeEntity(fromId, toId, walkMin, note)
    private fun InterchangeEntity.toDomain() = Interchange(fromId, toId, walkMin, note)

    private fun CommunityGpsPingEntity.toDomain() = CommunityGpsPing(
        id = id, sessionHash = sessionHash, lineId = lineId, trainNumber = trainNumber,
        nearestStationId = nearestStationId, nearestStationName = nearestStationName,
        lat = lat, lon = lon, accuracyMeters = accuracyMeters, reportedAtMs = reportedAtMs
    )

    private fun CommunityGpsPing.toEntity() = CommunityGpsPingEntity(
        sessionHash = sessionHash, lineId = lineId, trainNumber = trainNumber,
        nearestStationId = nearestStationId, nearestStationName = nearestStationName,
        lat = lat, lon = lon, accuracyMeters = accuracyMeters, reportedAtMs = reportedAtMs
    )

    companion object {
        const val COMMUNITY_TTL_MS = 15 * 60_000L
    }
}
