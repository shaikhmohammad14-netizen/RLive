package app.rlive.mumbai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.rlive.mumbai.RLiveApp
import app.rlive.mumbai.core.locale.AppLocaleHelper
import app.rlive.mumbai.core.model.ActiveTrain
import app.rlive.mumbai.core.model.AppLanguage
import app.rlive.mumbai.core.model.AppTheme
import app.rlive.mumbai.core.model.CommunityGpsPing
import app.rlive.mumbai.core.model.CrowdReport
import app.rlive.mumbai.core.model.DepthLevel
import app.rlive.mumbai.core.model.DeviceLocationState
import app.rlive.mumbai.core.model.FeedFreshness
import app.rlive.mumbai.core.model.GradientIntensity
import app.rlive.mumbai.core.model.Interchange
import app.rlive.mumbai.core.model.JourneyOption
import app.rlive.mumbai.core.model.LiveSharingState
import app.rlive.mumbai.core.model.ServiceNotice
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TrainDeparture
import app.rlive.mumbai.core.model.TrainRunningStatus
import app.rlive.mumbai.core.model.TransitLine
import app.rlive.mumbai.core.model.UserPreferences
import app.rlive.mumbai.data.local.RecentSearchEntity
import app.rlive.mumbai.data.local.SavedJourneyEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class RLiveViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RLiveApp
    private val repo = app.container.repository
    private val prefs = app.container.preferencesStore
    private val networkMonitor = app.container.networkMonitor
    val trackingEngine = app.container.trackingEngine

    val preferences: StateFlow<UserPreferences> = prefs.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val isReady: StateFlow<Boolean> = repo.isReady
    val stations: StateFlow<List<Station>> = repo.stations
    val lines: StateFlow<List<TransitLine>> = repo.lines
    val interchanges: StateFlow<List<Interchange>> = repo.interchanges
    val freshness: StateFlow<FeedFreshness> = repo.freshness
    val deviceLocation: StateFlow<DeviceLocationState> = trackingEngine.state

    val favouriteStationIds: StateFlow<Set<String>> = repo.favouriteStationIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val savedJourneys: StateFlow<List<SavedJourneyEntity>> = repo.savedJourneys
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSearches: StateFlow<List<RecentSearchEntity>> = repo.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val crowdReports: StateFlow<List<CrowdReport>> = repo.crowdReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val communityGpsPings: StateFlow<List<CommunityGpsPing>> = repo.recentCommunityGpsPings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _fromStation = MutableStateFlow<Station?>(null)
    val fromStation: StateFlow<Station?> = _fromStation.asStateFlow()

    private val _toStation = MutableStateFlow<Station?>(null)
    val toStation: StateFlow<Station?> = _toStation.asStateFlow()

    private val _acOnlyFilter = MutableStateFlow(false)
    val acOnlyFilter: StateFlow<Boolean> = _acOnlyFilter.asStateFlow()

    private val _routeOptions = MutableStateFlow<List<JourneyOption>>(emptyList())
    val routeOptions: StateFlow<List<JourneyOption>> = _routeOptions.asStateFlow()

    private val _selectedJourney = MutableStateFlow<JourneyOption?>(null)
    val selectedJourney: StateFlow<JourneyOption?> = _selectedJourney.asStateFlow()

    private val _selectedTrainStatus = MutableStateFlow<TrainRunningStatus?>(null)
    val selectedTrainStatus: StateFlow<TrainRunningStatus?> = _selectedTrainStatus.asStateFlow()

    private val _liveLineFilter = MutableStateFlow("ALL")
    val liveLineFilter: StateFlow<String> = _liveLineFilter.asStateFlow()

    private val _liveTrainQuery = MutableStateFlow("")
    val liveTrainQuery: StateFlow<String> = _liveTrainQuery.asStateFlow()

    private val _activeTrains = MutableStateFlow<List<ActiveTrain>>(emptyList())
    val activeTrains: StateFlow<List<ActiveTrain>> = _activeTrains.asStateFlow()

    private val _liveStation = MutableStateFlow<Station?>(null)
    val liveStation: StateFlow<Station?> = _liveStation.asStateFlow()

    private val _liveDepartures = MutableStateFlow<List<TrainDeparture>>(emptyList())
    val liveDepartures: StateFlow<List<TrainDeparture>> = _liveDepartures.asStateFlow()

    private val _sharingState = MutableStateFlow(LiveSharingState())
    val sharingState: StateFlow<LiveSharingState> = _sharingState.asStateFlow()

    private val _isRefreshingFeed = MutableStateFlow(false)
    val isRefreshingFeed: StateFlow<Boolean> = _isRefreshingFeed.asStateFlow()

    private val _liveErrorMessage = MutableStateFlow<String?>(null)
    val liveErrorMessage: StateFlow<String?> = _liveErrorMessage.asStateFlow()

    private val _lastNoticeMessage = MutableStateFlow<String?>(null)
    val lastNoticeMessage: StateFlow<String?> = _lastNoticeMessage.asStateFlow()

    private val _mapFocusStationId = MutableStateFlow<String?>(null)
    val mapFocusStationId: StateFlow<String?> = _mapFocusStationId.asStateFlow()

    private val _mapRouteStations = MutableStateFlow<List<Station>>(emptyList())
    val mapRouteStations: StateFlow<List<Station>> = _mapRouteStations.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureInitialized()
            val defaultLive = repo.getStationById("DDR") ?: repo.stations.value.firstOrNull()
            _liveStation.value = defaultLive
            val p = prefs.preferencesFlow.first()
            val backendReady = repo.isBackendConfigured(p.communityBackendUrl)
            _sharingState.value = _sharingState.value.copy(
                hasConsent = p.gpsSharingConsentGranted,
                isCrossDeviceBackendConfigured = backendReady,
                backendStatus = if (backendReady) "Cross-device backend configured" else "Local-only (no cross-device backend URL configured)"
            )
            refreshLiveDepartures()
            refreshActiveTrains()
            trackingEngine.refreshSnapshot()
        }
    }

    fun getServiceNotices(): List<ServiceNotice> = repo.getServiceNotices()
    fun getStationById(id: String): Station? = repo.getStationById(id)
    fun getLineById(id: String): TransitLine? = repo.getLineById(id)

    fun searchStations(query: String, lineFilter: String? = null): List<Station> =
        repo.searchStations(query, lineFilter, preferences.value.language)

    fun getNearbyStations(limit: Int = 6): List<Pair<Station, Double>> {
        val loc = deviceLocation.value
        return if (loc.lat != null && loc.lon != null) {
            repo.findNearbyStations(loc.lat, loc.lon, limit)
        } else emptyList()
    }

    fun getStationDepartures(stationId: String, acOnly: Boolean = false): List<TrainDeparture> =
        repo.getUpcomingDepartures(stationId, acOnly = acOnly, limit = 18)

    fun selectFromStation(station: Station) {
        _fromStation.value = station
        recomputeRoutes()
    }

    fun selectToStation(station: Station) {
        _toStation.value = station
        recomputeRoutes()
    }

    fun setJourneyPair(from: Station, to: Station) {
        _fromStation.value = from
        _toStation.value = to
        recomputeRoutes(recordRecent = true)
    }

    fun swapStations() {
        val oldFrom = _fromStation.value
        _fromStation.value = _toStation.value
        _toStation.value = oldFrom
        recomputeRoutes()
    }

    fun toggleAcOnly(enabled: Boolean) {
        _acOnlyFilter.value = enabled
        recomputeRoutes()
        refreshLiveDepartures()
        refreshActiveTrains()
    }

    fun recomputeRoutes(recordRecent: Boolean = false) {
        val from = _fromStation.value
        val to = _toStation.value
        if (from != null && to != null && from.id != to.id) {
            val routes = repo.planJourney(from.id, to.id, acOnly = _acOnlyFilter.value)
            _routeOptions.value = routes
            if (recordRecent) {
                viewModelScope.launch { repo.recordRecentJourneySearch(from, to) }
            }
        } else {
            _routeOptions.value = emptyList()
        }
    }

    fun recordRecentStation(station: Station) {
        viewModelScope.launch { repo.recordRecentStationSearch(station) }
    }

    fun selectJourney(option: JourneyOption) {
        _selectedJourney.value = option
        val pts = mutableListOf<Station>()
        option.legs.forEach { leg ->
            if (pts.lastOrNull()?.id != leg.fromStation.id) pts.add(leg.fromStation)
            pts.addAll(leg.intermediateStations)
            if (pts.lastOrNull()?.id != leg.toStation.id) pts.add(leg.toStation)
        }
        _mapRouteStations.value = pts
    }

    fun openTrainRunningStatus(trainNumber: String, lineId: String, onLoaded: (TrainRunningStatus) -> Unit = {}) {
        viewModelScope.launch {
            val status = repo.getTrainRunningStatus(trainNumber, lineId)
            if (status != null) {
                _selectedTrainStatus.value = status
                // Highlight the train's full route stops on map too!
                _mapRouteStations.value = status.stops.map { it.station }
                onLoaded(status)
            } else {
                _lastNoticeMessage.value = "Detailed timetable timeline unavailable for #$trainNumber ($lineId)"
            }
        }
    }

    fun refreshSelectedTrainStatus() {
        val cur = _selectedTrainStatus.value ?: return
        viewModelScope.launch {
            if (isOnline.value) {
                repo.syncRemoteCommunityPings(cur.lineId)
            }
            val updated = repo.getTrainRunningStatus(cur.trainNumber, cur.lineId)
            if (updated != null) {
                _selectedTrainStatus.value = updated
            }
            refreshActiveTrains()
        }
    }

    fun focusStationOnMap(station: Station) {
        _mapFocusStationId.value = station.id
        _mapRouteStations.value = emptyList()
    }

    fun clearMapRoute() {
        _mapRouteStations.value = emptyList()
    }

    fun selectLiveLine(lineId: String) {
        _liveLineFilter.value = lineId
        if (lineId != "ALL") {
            if (_liveStation.value == null || lineId !in _liveStation.value!!.lines) {
                _liveStation.value = stations.value.firstOrNull { lineId in it.lines }
            }
            _sharingState.value = _sharingState.value.copy(selectedLineId = lineId)
        }
        refreshLiveDepartures()
        refreshActiveTrains()
    }

    fun setLiveTrainQuery(query: String) {
        _liveTrainQuery.value = query
        refreshActiveTrains()
    }

    fun selectLiveStation(station: Station) {
        _liveStation.value = station
        refreshLiveDepartures()
    }

    fun refreshLiveDepartures() {
        val st = _liveStation.value ?: return
        val filter = _liveLineFilter.value.takeIf { it != "ALL" }
        _liveDepartures.value = repo.getUpcomingDepartures(
            stationId = st.id,
            lineFilter = filter,
            acOnly = _acOnlyFilter.value,
            limit = 16
        )
    }

    fun refreshActiveTrains() {
        viewModelScope.launch {
            try {
                _liveErrorMessage.value = null
                val list = repo.getActiveHybridTrains(
                    lineFilter = _liveLineFilter.value,
                    query = _liveTrainQuery.value,
                    acOnly = _acOnlyFilter.value,
                    limit = 100
                )
                _activeTrains.value = list
            } catch (e: Exception) {
                _liveErrorMessage.value = "Could not refresh timetable estimates: ${e.message ?: "unexpected error"}"
            }
        }
    }

    fun refreshFeedStatus() {
        if (_isRefreshingFeed.value) return
        viewModelScope.launch {
            _isRefreshingFeed.value = true
            _liveErrorMessage.value = null
            try {
                if (isOnline.value) {
                    val f = repo.refreshFeedStatus()
                    val remote = repo.syncRemoteCommunityPings(_liveLineFilter.value)
                    _sharingState.value = _sharingState.value.copy(
                        isCrossDeviceBackendConfigured = remote.configured,
                        backendStatus = remote.statusMessage
                    )
                    _lastNoticeMessage.value = if (remote.configured) {
                        "Synced (${f.gtfsVersion}) • ${remote.statusMessage}"
                    } else {
                        "Checked (${f.gtfsVersion}) • Official GPS unavailable · local-only mode"
                    }
                } else {
                    _lastNoticeMessage.value = "Offline — showing cached timetables & local observations"
                }
            } catch (_: Exception) {
                _liveErrorMessage.value = "Offline or unreachable feed. Using cached data."
            } finally {
                _isRefreshingFeed.value = false
                refreshLiveDepartures()
                refreshActiveTrains()
                refreshSelectedTrainStatus()
            }
        }
    }

    fun setGpsSharingConsent(granted: Boolean) {
        viewModelScope.launch {
            prefs.setGpsSharingConsent(granted)
            _sharingState.value = _sharingState.value.copy(
                hasConsent = granted,
                statusMessage = if (granted) "Consent granted. Tap Start Sharing when on a train."
                else "Consent revoked. Sharing stopped."
            )
            if (!granted) stopVoluntaryGpsSharing()
        }
    }

    fun setCommunityBackendUrl(url: String) {
        viewModelScope.launch {
            val clean = url.trim().removeSuffix("/")
            if (clean.isNotEmpty() && !repo.isBackendConfigured(clean)) {
                _lastNoticeMessage.value = "Backend URL must start with https://"
                return@launch
            }
            prefs.setCommunityBackendUrl(clean)
            val configured = repo.isBackendConfigured(clean)
            _sharingState.value = _sharingState.value.copy(
                isCrossDeviceBackendConfigured = configured,
                backendStatus = if (configured) "Configured: $clean" else "Local-only (no cross-device backend URL configured)"
            )
            _lastNoticeMessage.value = if (configured) "Cross-device HTTPS backend saved" else "Switched to local-only mode"
            refreshActiveTrains()
        }
    }

    fun prepareShareForTrain(lineId: String, trainNumber: String) {
        _sharingState.value = _sharingState.value.copy(
            selectedLineId = lineId,
            selectedTrainNumber = trainNumber
        )
    }

    fun startVoluntaryGpsSharing(lineId: String, trainNumber: String) {
        if (!_sharingState.value.hasConsent && !preferences.value.gpsSharingConsentGranted) {
            _lastNoticeMessage.value = "Please review and accept GPS sharing consent first."
            return
        }
        if (!trackingEngine.hasLocationPermission()) {
            _lastNoticeMessage.value = "Location permission required to share voluntary GPS."
            return
        }

        val sessionHash = UUID.randomUUID().toString().replace("-", "").take(12)
        val isCrossDevice = repo.isBackendConfigured(preferences.value.communityBackendUrl)
        _sharingState.value = _sharingState.value.copy(
            isSharing = true,
            hasConsent = true,
            isCrossDeviceBackendConfigured = isCrossDevice,
            selectedLineId = lineId,
            selectedTrainNumber = trainNumber.trim(),
            sessionHash = sessionHash,
            pingsUploaded = 0,
            pingsRejected = 0,
            statusMessage = if (isCrossDevice) {
                "Sharing via HTTPS backend (#$sessionHash). Waiting for accurate fix (≤150m)…"
            } else {
                "Recording locally ONLY (#$sessionHash — no backend configured). Waiting for accurate fix (≤150m)…"
            }
        )

        trackingEngine.setSharingCallback { lat, lon, acc, timeMs ->
            val current = _sharingState.value
            if (!current.isSharing) return@setSharingCallback
            viewModelScope.launch {
                val (ping, sync) = repo.recordCommunityGpsPing(
                    sessionHash = current.sessionHash,
                    lineId = current.selectedLineId,
                    trainNumber = current.selectedTrainNumber.takeIf { it.isNotBlank() },
                    lat = lat,
                    lon = lon,
                    accuracyMeters = acc,
                    reportedAtMs = timeMs
                )
                if (ping != null) {
                    _sharingState.value = _sharingState.value.copy(
                        pingsRecorded = current.pingsRecorded + 1,
                        pingsUploaded = current.pingsUploaded + sync.uploadedCount,
                        lastAcceptedMs = timeMs,
                        backendStatus = sync.statusMessage,
                        statusMessage = "Accepted near ${ping.nearestStationName} (±${acc.toInt()}m) • ${if (sync.uploadedCount > 0) "uploaded" else "local only"}"
                    )
                    refreshActiveTrains()
                    refreshSelectedTrainStatus()
                } else {
                    _sharingState.value = _sharingState.value.copy(
                        pingsRejected = current.pingsRejected + 1,
                        statusMessage = sync.statusMessage
                    )
                }
            }
        }
        trackingEngine.startUpdates(batterySaverInterval = true)
        _lastNoticeMessage.value = "Voluntary GPS sharing started for $lineId"
    }

    fun stopVoluntaryGpsSharing() {
        trackingEngine.setSharingCallback(null)
        _sharingState.value = _sharingState.value.copy(
            isSharing = false,
            statusMessage = "Sharing stopped. No location is recorded."
        )
    }

    fun clearCommunityGpsPings() {
        viewModelScope.launch {
            repo.clearCommunityGpsPings()
            refreshActiveTrains()
            refreshSelectedTrainStatus()
            _lastNoticeMessage.value = "Local Community GPS observations cleared"
        }
    }

    fun toggleFavouriteStation(stationId: String) {
        val isFav = stationId in favouriteStationIds.value
        viewModelScope.launch { repo.toggleFavouriteStation(stationId, isFav) }
    }

    fun saveCurrentJourney(from: Station, to: Station) {
        viewModelScope.launch {
            repo.saveJourney(from.id, to.id, "${from.name} → ${to.name}")
            _lastNoticeMessage.value = "Saved journey: ${from.code} → ${to.code}"
        }
    }

    fun deleteSavedJourney(id: String) {
        viewModelScope.launch { repo.deleteSavedJourney(id) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            repo.clearRecentSearches()
            _lastNoticeMessage.value = "Recent searches cleared"
        }
    }

    fun submitCrowdReport(lineId: String, station: Station, condition: String, note: String) {
        viewModelScope.launch {
            repo.submitCrowdReport(lineId, station, condition, note)
            _lastNoticeMessage.value = "Report saved locally for ${station.name}"
        }
    }

    fun consumeNotice() {
        _lastNoticeMessage.value = null
    }

    fun onLocationPermissionChanged() {
        trackingEngine.startUpdates(batterySaverInterval = true)
    }

    fun startTrackingIfPermitted() {
        if (trackingEngine.hasLocationPermission()) {
            trackingEngine.startUpdates(batterySaverInterval = true)
        }
    }

    fun onAppBackgrounded() {
        if (_sharingState.value.isSharing) stopVoluntaryGpsSharing()
        trackingEngine.stopUpdates()
    }

    fun setTheme(theme: AppTheme) { viewModelScope.launch { prefs.setTheme(theme) } }
    fun setAmbientGradient(enabled: Boolean) { viewModelScope.launch { prefs.setAmbientGradient(enabled) } }
    fun setGradientIntensity(intensity: GradientIntensity) { viewModelScope.launch { prefs.setGradientIntensity(intensity) } }
    fun setBackgroundMotion(enabled: Boolean) { viewModelScope.launch { prefs.setBackgroundMotion(enabled) } }
    fun setDepthLevel(depth: DepthLevel) { viewModelScope.launch { prefs.setDepthLevel(depth) } }
    fun setNotificationsEnabled(enabled: Boolean) { viewModelScope.launch { prefs.setNotificationsEnabled(enabled) } }
    fun setShareAnonymousReports(enabled: Boolean) { viewModelScope.launch { prefs.setShareAnonymousReports(enabled) } }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefs.setLanguage(language)
            AppLocaleHelper.applyLanguage(app, language)
        }
    }
}
