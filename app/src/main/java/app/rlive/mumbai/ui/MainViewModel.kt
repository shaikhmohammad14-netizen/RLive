package app.rlive.mumbai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.rlive.mumbai.RLiveApp
import app.rlive.mumbai.core.locale.AppLocaleHelper
import app.rlive.mumbai.core.model.AppLanguage
import app.rlive.mumbai.core.model.AppTheme
import app.rlive.mumbai.core.model.CrowdReport
import app.rlive.mumbai.core.model.DepthLevel
import app.rlive.mumbai.core.model.DeviceLocationState
import app.rlive.mumbai.core.model.FeedFreshness
import app.rlive.mumbai.core.model.GradientIntensity
import app.rlive.mumbai.core.model.Interchange
import app.rlive.mumbai.core.model.JourneyOption
import app.rlive.mumbai.core.model.ServiceNotice
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TrainDeparture
import app.rlive.mumbai.core.model.TransitLine
import app.rlive.mumbai.core.model.UserPreferences
import app.rlive.mumbai.data.local.RecentSearchEntity
import app.rlive.mumbai.data.local.SavedJourneyEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RLiveViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RLiveApp
    private val repo = app.container.repository
    private val prefs = app.container.preferencesStore
    val trackingEngine = app.container.trackingEngine

    val preferences: StateFlow<UserPreferences> = prefs.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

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

    private val _liveLineFilter = MutableStateFlow("WR")
    val liveLineFilter: StateFlow<String> = _liveLineFilter.asStateFlow()

    private val _liveStation = MutableStateFlow<Station?>(null)
    val liveStation: StateFlow<Station?> = _liveStation.asStateFlow()

    private val _liveDepartures = MutableStateFlow<List<TrainDeparture>>(emptyList())
    val liveDepartures: StateFlow<List<TrainDeparture>> = _liveDepartures.asStateFlow()

    private val _isRefreshingFeed = MutableStateFlow(false)
    val isRefreshingFeed: StateFlow<Boolean> = _isRefreshingFeed.asStateFlow()

    private val _lastNoticeMessage = MutableStateFlow<String?>(null)
    val lastNoticeMessage: StateFlow<String?> = _lastNoticeMessage.asStateFlow()

    private val _mapFocusStationId = MutableStateFlow<String?>(null)
    val mapFocusStationId: StateFlow<String?> = _mapFocusStationId.asStateFlow()

    private val _mapRouteStations = MutableStateFlow<List<Station>>(emptyList())
    val mapRouteStations: StateFlow<List<Station>> = _mapRouteStations.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureInitialized()
            // Default live board station to Dadar (WR) — real central hub
            val defaultLive = repo.getStationById("DDR") ?: repo.stations.value.firstOrNull()
            _liveStation.value = defaultLive
            refreshLiveDepartures()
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

    fun focusStationOnMap(station: Station) {
        _mapFocusStationId.value = station.id
        _mapRouteStations.value = emptyList()
    }

    fun clearMapRoute() {
        _mapRouteStations.value = emptyList()
    }

    fun selectLiveLine(lineId: String) {
        _liveLineFilter.value = lineId
        val lineStation = stations.value.firstOrNull { lineId in it.lines }
        if (_liveStation.value == null || lineId !in _liveStation.value!!.lines) {
            _liveStation.value = lineStation
        }
        refreshLiveDepartures()
    }

    fun selectLiveStation(station: Station) {
        _liveStation.value = station
        if (station.lines.isNotEmpty() && _liveLineFilter.value !in station.lines) {
            _liveLineFilter.value = station.lines.first()
        }
        refreshLiveDepartures()
    }

    fun refreshLiveDepartures() {
        val st = _liveStation.value ?: return
        _liveDepartures.value = repo.getUpcomingDepartures(
            stationId = st.id,
            lineFilter = _liveLineFilter.value,
            acOnly = _acOnlyFilter.value,
            limit = 16
        )
    }

    fun refreshFeedStatus() {
        if (_isRefreshingFeed.value) return
        viewModelScope.launch {
            _isRefreshingFeed.value = true
            val f = repo.refreshFeedStatus()
            _isRefreshingFeed.value = false
            _lastNoticeMessage.value = "Feed checked (${f.gtfsVersion}). Live GPS feed: ${f.liveFeedStatus.displayLabel}."
            refreshLiveDepartures()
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
        trackingEngine.startUpdates()
    }

    fun startTrackingIfPermitted() {
        if (trackingEngine.hasLocationPermission()) trackingEngine.startUpdates()
    }

    fun stopTracking() {
        trackingEngine.stopUpdates()
    }

    // Persistent appearance & app settings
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
