package app.rlive.mumbai.ui.screens.live

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rlive.mumbai.R
import app.rlive.mumbai.core.model.ActiveTrain
import app.rlive.mumbai.core.model.LiveStatus
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TrackingSourceType
import app.rlive.mumbai.core.model.TransitLine
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.ui.RLiveViewModel
import app.rlive.mumbai.ui.components.StationPickerSheet
import app.rlive.mumbai.ui.theme.FilterPillChip
import app.rlive.mumbai.ui.theme.GlassActionButton
import app.rlive.mumbai.ui.theme.GlassCard
import app.rlive.mumbai.ui.theme.GlassIconButton
import app.rlive.mumbai.ui.theme.LineBadgeChip
import app.rlive.mumbai.ui.theme.RLiveTheme
import app.rlive.mumbai.ui.theme.SectionHeader
import app.rlive.mumbai.ui.theme.StatusBadge
import app.rlive.mumbai.ui.theme.ThinGlassDivider
import app.rlive.mumbai.ui.theme.TrackingBadge
import kotlinx.coroutines.delay
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScreen(
    viewModel: RLiveViewModel,
    onScrollProgress: (Float) -> Unit,
    onOpenMap: () -> Unit,
    onOpenTrainStatus: (trainNumber: String, lineId: String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val c = RLiveTheme.colors
    val lang = RLiveTheme.preferences.language
    val listState = rememberLazyListState()
    val scrollProgress by remember {
        derivedStateOf {
            (listState.firstVisibleItemIndex * 0.25f + listState.firstVisibleItemScrollOffset / 900f).coerceIn(0f, 1f)
        }
    }
    LaunchedEffect(scrollProgress) { onScrollProgress(scrollProgress) }

    val isOnline by viewModel.isOnline.collectAsState()
    val lines by viewModel.lines.collectAsState()
    val stations by viewModel.stations.collectAsState()
    val liveLineFilter by viewModel.liveLineFilter.collectAsState()
    val liveTrainQuery by viewModel.liveTrainQuery.collectAsState()
    val activeTrains by viewModel.activeTrains.collectAsState()
    val liveStation by viewModel.liveStation.collectAsState()
    val departures by viewModel.liveDepartures.collectAsState()
    val acOnly by viewModel.acOnlyFilter.collectAsState()
    val freshness by viewModel.freshness.collectAsState()
    val isRefreshing by viewModel.isRefreshingFeed.collectAsState()
    val liveError by viewModel.liveErrorMessage.collectAsState()
    val deviceLoc by viewModel.deviceLocation.collectAsState()
    val sharingState by viewModel.sharingState.collectAsState()
    val crowdReports by viewModel.crowdReports.collectAsState()
    val communityPings by viewModel.communityGpsPings.collectAsState()

    val lineMap = remember(lines) { lines.associateBy { it.id } }
    val selectedLine = remember(lines, liveLineFilter) { lines.firstOrNull { it.id == liveLineFilter } }
    val lineStations = remember(stations, liveLineFilter) {
        if (liveLineFilter == "ALL") stations else stations.filter { liveLineFilter in it.lines }
    }

    var sectionTab by remember { mutableIntStateOf(0) } // 0 = Trains & Map, 1 = Departures, 2 = Share GPS
    var pickingStation by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showConsentDialog by remember { mutableStateOf(false) }
    var selectedTrain by remember { mutableStateOf<ActiveTrain?>(null) }
    var shareTrainNumber by remember { mutableStateOf("") }
    var shareLineId by remember { mutableStateOf("WR") }

    LaunchedEffect(liveLineFilter) {
        if (liveLineFilter != "ALL") shareLineId = liveLineFilter
    }

    // Smooth periodic refresh while Live screen is visible (no background drain)
    LaunchedEffect(Unit) {
        viewModel.startTrackingIfPermitted()
        while (true) {
            viewModel.refreshActiveTrains()
            delay(20_000L)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onLocationPermissionChanged()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.live_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = c.textPrimary
                    )
                    Text(
                        text = "${activeTrains.size} active tracked • Hybrid GPS + PTT",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.refresh),
                        onClick = { viewModel.refreshFeedStatus() }
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Map,
                        contentDescription = stringResource(R.string.view_map),
                        onClick = onOpenMap
                    )
                }
            }
        }

        // Offline / Error Banner
        if (!isOnline || liveError != null) {
            item {
                GlassCard(contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (liveError != null) c.statusError else c.statusEstimated,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = liveError ?: "Offline mode active — showing bundled official timetables and local Community GPS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textPrimary
                        )
                    }
                }
            }
        }

        // Segmented Sub-tabs: Trains & Map | Departures | Share GPS
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPillChip(
                    label = "Trains & Map",
                    selected = sectionTab == 0,
                    modifier = Modifier.weight(1f)
                ) { sectionTab = 0 }
                FilterPillChip(
                    label = "Departures",
                    selected = sectionTab == 1,
                    modifier = Modifier.weight(1f)
                ) { sectionTab = 1 }
                FilterPillChip(
                    label = if (sharingState.isSharing) "Sharing ●" else "Share GPS",
                    selected = sectionTab == 2,
                    modifier = Modifier.weight(1f)
                ) { sectionTab = 2 }
            }
        }

        // Line Filter Pills (ALL + WR, CR, HR, TH, PL, M1, M2A, M7, M3)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterPillChip(label = "All", selected = liveLineFilter == "ALL") {
                        viewModel.selectLiveLine("ALL")
                    }
                }
                items(lines, key = { it.id }) { ln ->
                    FilterPillChip(label = ln.shortName, selected = ln.id == liveLineFilter) {
                        viewModel.selectLiveLine(ln.id)
                    }
                }
            }
        }

        when (sectionTab) {
            0 -> {
                // Honest Hybrid Status Card
                item {
                    GlassCard(elevated = true, contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isRefreshing) "Checking feeds…" else "Official Railway GPS Feed",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary
                            )
                            TrackingBadge(sourceType = TrackingSourceType.TRACKING_UNAVAILABLE)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "No open public real-time train GPS API exists for Mumbai rail or metro. Trains below use voluntary Community GPS when available and official timetable Estimated Locations otherwise.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TrackingBadge(sourceType = TrackingSourceType.COMMUNITY_GPS)
                            TrackingBadge(sourceType = TrackingSourceType.ESTIMATED_LOCATION)
                        }
                    }
                }

                // Embedded Interactive Mumbai Railway Radar Map
                item {
                    GlassCard(contentPadding = PaddingValues(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Interactive Live Rail Map",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary
                            )
                            Text(
                                text = "Full Map →",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.accentText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenMap)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        EmbeddedLiveRailMap(
                            lines = lines,
                            stations = stations,
                            activeTrains = activeTrains,
                            lineFilter = liveLineFilter,
                            userLat = deviceLoc.lat,
                            userLon = deviceLoc.lon,
                            onTrainTapped = { onOpenTrainStatus(it.trainNumber, it.lineId) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Pinch/drag to zoom • Tap a train marker for live running status • © OpenStreetMap contributors",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                    }
                }

                // Train Search + AC Filter
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = liveTrainQuery,
                            onValueChange = { viewModel.setLiveTrainQuery(it) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Train #, station, destination…", color = c.textMuted) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSecondary) },
                            trailingIcon = {
                                if (liveTrainQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setLiveTrainQuery("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = c.textSecondary)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = c.glassSurfaceElevated,
                                unfocusedContainerColor = c.glassSurface,
                                focusedBorderColor = c.accent,
                                unfocusedBorderColor = c.glassBorder,
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary
                            )
                        )
                        FilterPillChip(
                            label = if (acOnly) "AC" else "All",
                            selected = acOnly
                        ) { viewModel.toggleAcOnly(!acOnly) }
                    }
                }

                // Active Train List
                if (activeTrains.isEmpty()) {
                    item {
                        GlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedLine?.network == "METRO") {
                                        "${selectedLine.name}: Per-minute Metro GTFS is unavailable. Reference headway every ${selectedLine.peakHeadwayMin}–${selectedLine.offPeakHeadwayMin} min (${GeoUtils.formatTime24To12(selectedLine.firstTrain)} – ${GeoUtils.formatTime24To12(selectedLine.lastTrain)})."
                                    } else {
                                        "No active trains match this filter right now. Check the Departures tab or try another line."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                TrackingBadge(sourceType = TrackingSourceType.TRACKING_UNAVAILABLE)
                            }
                        }
                    }
                } else {
                    items(activeTrains, key = { "${it.lineId}_${it.trainNumber}_${it.trackingSource}" }) { train ->
                        val ln = lineMap[train.lineId]
                        ActiveTrainCard(
                            train = train,
                            line = ln,
                            onClick = { onOpenTrainStatus(train.trainNumber, train.lineId) }
                        )
                    }
                }
            }

            1 -> {
                // Preserved Station Departures Board
                item {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { pickingStation = true }
                                    .padding(vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Station departures (tap to search/change)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = liveStation?.localizedName(lang) ?: "Select station",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.textPrimary
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    if (selectedLine != null) {
                                        LineBadgeChip(
                                            code = selectedLine.shortName,
                                            colorHex = selectedLine.colorHex,
                                            textColorHex = selectedLine.textColorHex
                                        )
                                    }
                                }
                            }
                            FilterPillChip(
                                label = if (acOnly) stringResource(R.string.ac_only) else stringResource(R.string.all_trains),
                                selected = acOnly
                            ) { viewModel.toggleAcOnly(!acOnly) }
                        }

                        Spacer(Modifier.height(10.dp))
                        ThinGlassDivider()
                        Spacer(Modifier.height(10.dp))

                        if (selectedLine?.network == "METRO") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Metro Reference Schedule", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                TrackingBadge(sourceType = TrackingSourceType.ESTIMATED_LOCATION)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${selectedLine.terminals}\nOperating hours: ${GeoUtils.formatTime24To12(selectedLine.firstTrain)} – ${GeoUtils.formatTime24To12(selectedLine.lastTrain)} IST\nTypical headway: every ${selectedLine.peakHeadwayMin} min (peak) / ${selectedLine.offPeakHeadwayMin} min (off-peak).",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        } else if (departures.isEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "No matching departures in next 6 hours",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                TrackingBadge(sourceType = TrackingSourceType.TRACKING_UNAVAILABLE)
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.next_departures), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                StatusBadge(status = LiveStatus.TIMETABLE_BASED)
                            }
                            Spacer(Modifier.height(8.dp))
                            departures.forEachIndexed { idx, dep ->
                                if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Train, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${dep.headsign}${if (dep.isFast) " · Fast" else " · Slow"}${if (dep.isAc) " · AC" else ""}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = c.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "#${dep.trainNumber} · ${dep.lineId} · ${dep.serviceId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.textMuted
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = GeoUtils.formatSecondsToTime(dep.departureSeconds),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = c.textPrimary
                                        )
                                        Text(
                                            text = GeoUtils.formatRelativeMinutes(dep.departureSeconds),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // Voluntary Passenger GPS Sharing Panel
                item {
                    GlassCard(elevated = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = c.accentText, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Voluntary GPS Sharing", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            }
                            TrackingBadge(
                                sourceType = if (sharingState.isSharing) TrackingSourceType.COMMUNITY_GPS
                                else TrackingSourceType.TRACKING_UNAVAILABLE
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (sharingState.isCrossDeviceBackendConfigured) {
                                "Cross-device HTTPS backend active: ${sharingState.backendStatus}\nAnonymized pings (≤150m accuracy, ≤130 km/h speed check, ≤2.5 km from corridor) expire after 15 min."
                            } else {
                                "On-device only — no cross-device backend URL is configured, so pings are NOT shared with other passengers yet. Configure an HTTPS backend in Settings."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                        if (!sharingState.isCrossDeviceBackendConfigured) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Configure Backend in Settings →",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.accentText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenSettings)
                                    .padding(vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))

                        Text("Select line you are travelling on", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(lines, key = { it.id }) { ln ->
                                FilterPillChip(label = ln.shortName, selected = shareLineId == ln.id) {
                                    shareLineId = ln.id
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = shareTrainNumber,
                            onValueChange = { shareTrainNumber = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Optional Train # (e.g., 90001)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = c.inputFill,
                                unfocusedContainerColor = c.inputFill,
                                focusedBorderColor = c.accent,
                                unfocusedBorderColor = c.glassBorder,
                                focusedTextColor = c.textPrimary,
                                unfocusedTextColor = c.textPrimary
                            )
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = sharingState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (sharingState.isSharing) c.statusLive else c.textSecondary
                        )
                        Spacer(Modifier.height(10.dp))

                        if (!deviceLoc.hasPermission) {
                            GlassActionButton(
                                text = stringResource(R.string.grant_location),
                                icon = Icons.Rounded.MyLocation,
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            )
                        } else if (sharingState.isSharing) {
                            GlassActionButton(
                                text = "Stop Sharing GPS (${sharingState.pingsRecorded} recorded)",
                                icon = Icons.Rounded.Stop,
                                destructive = true,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { viewModel.stopVoluntaryGpsSharing() }
                            )
                        } else {
                            GlassActionButton(
                                text = if (sharingState.hasConsent) "Start Sharing Voluntary GPS" else "Review Consent & Start Sharing",
                                icon = Icons.Rounded.PlayArrow,
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (sharingState.hasConsent) {
                                        viewModel.startVoluntaryGpsSharing(shareLineId, shareTrainNumber)
                                    } else {
                                        showConsentDialog = true
                                    }
                                }
                            )
                        }

                        if (communityPings.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            GlassActionButton(
                                text = "Clear Local GPS Observations (${communityPings.size})",
                                icon = Icons.Rounded.DeleteOutline,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { viewModel.clearCommunityGpsPings() }
                            )
                        }
                    }
                }

                // Device GPS & Cell Tower disclosure
                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.your_gps_location), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (deviceLoc.lat != null && deviceLoc.lon != null) {
                                "Device: ${String.format("%.5f", deviceLoc.lat)}, ${String.format("%.5f", deviceLoc.lon)} (±${deviceLoc.accuracyMeters?.toInt() ?: 0} m)\n" +
                                    "Validation: ${if (deviceLoc.isAccurateEnough) "Accuracy OK" else "Too noisy (>150m)"} · ${if (deviceLoc.isWithinMumbaiRegion) "In Mumbai region" else "Outside Mumbai"}"
                            } else {
                                "Waiting for GPS fix or permission not yet granted."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        ThinGlassDivider()
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CellTower, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.cell_info_title), style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${deviceLoc.cellInfoSummary}\n${stringResource(R.string.cell_info_disclosure)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                }

                // Voluntary crowd reports
                item {
                    SectionHeader(
                        title = stringResource(R.string.crowd_reports),
                        actionLabel = "Add",
                        onAction = { if (liveStation != null) showReportDialog = true }
                    )
                    Spacer(Modifier.height(6.dp))
                    GlassCard {
                        if (crowdReports.isEmpty()) {
                            Text(stringResource(R.string.no_crowd_reports), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        } else {
                            crowdReports.take(5).forEachIndexed { idx, rep ->
                                if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 6.dp))
                                Text(
                                    text = "${rep.stationName} (${rep.lineId}) • ${rep.condition}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = c.textPrimary
                                )
                                if (rep.note.isNotBlank()) {
                                    Text(rep.note, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                                Text(GeoUtils.formatTimestamp(rep.reportedAtMs), style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        GlassActionButton(
                            text = stringResource(R.string.submit_crowd_report),
                            icon = Icons.Rounded.ChatBubbleOutline,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { if (liveStation != null) showReportDialog = true }
                        )
                    }
                }
            }
        }
    }

    // Train detail modal bottom sheet
    selectedTrain?.let { tr ->
        val ln = lineMap[tr.lineId]
        ModalBottomSheet(
            onDismissRequest = { selectedTrain = null },
            containerColor = c.glassSurfaceElevated,
            contentColor = c.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (ln != null) {
                            LineBadgeChip(code = ln.shortName, colorHex = ln.colorHex, textColorHex = ln.textColorHex)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Train #${tr.trainNumber}", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                    }
                    TrackingBadge(sourceType = tr.trackingSource, confidencePercent = tr.confidencePercent)
                }
                Text(
                    text = "${tr.directionLabel}${if (tr.isFast) " · Fast" else " · Slow"}${if (tr.isAc) " · AC" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                ThinGlassDivider()
                Text(
                    text = "Previous: ${tr.previousStation.name} (${tr.previousStation.code})\n" +
                        "Current / Last Confirmed: ${tr.currentStation.name} (${tr.currentStation.code})\n" +
                        "Next Stop: ${tr.nextStation.name} (${tr.nextStation.code})\n" +
                        "ETA Next Stop: ${GeoUtils.formatSecondsToTime(tr.etaNextSeconds)} (${GeoUtils.formatRelativeMinutes(tr.etaNextSeconds)})\n" +
                        "Delay: ${tr.delayMinutes?.let { "$it min" } ?: tr.delayNote}\n" +
                        "Last Updated: ${GeoUtils.formatTimestamp(tr.lastUpdatedMs)}\n" +
                        "Source: ${tr.sourceLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                GlassActionButton(
                    text = "Contribute Voluntary GPS for #${tr.trainNumber}",
                    icon = Icons.Rounded.MyLocation,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        shareLineId = tr.lineId
                        shareTrainNumber = tr.trainNumber
                        selectedTrain = null
                        sectionTab = 2
                    }
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Explicit Consent Dialog before voluntary GPS sharing
    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            containerColor = c.glassSurfaceElevated,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("Voluntary GPS Sharing Consent") },
            text = {
                Text(
                    text = "RLive only records GPS when you tap Start Sharing:\n\n" +
                        "• Uses an anonymized random session hash (no name, phone, email, or IMEI).\n" +
                        "• Stored locally in Room on this device and expires after 15 minutes.\n" +
                        "• Accuracy validation rejects noisy fixes (>150m) and locations outside Mumbai.\n" +
                        "• Stops immediately when you tap Stop Sharing or close the app.\n" +
                        "• Never sent to any external server until an authorized backend is configured.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setGpsSharingConsent(true)
                    showConsentDialog = false
                    if (deviceLoc.hasPermission) {
                        viewModel.startVoluntaryGpsSharing(shareLineId, shareTrainNumber)
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }) { Text("I Agree & Continue", color = c.accentText) }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) {
                    Text(stringResource(R.string.cancel), color = c.textSecondary)
                }
            }
        )
    }

    if (pickingStation) {
        StationPickerSheet(
            title = "Select station for departures",
            stations = if (lineStations.isNotEmpty()) lineStations else stations,
            lines = lines,
            onDismiss = { pickingStation = false },
            onStationSelected = {
                viewModel.selectLiveStation(it)
                pickingStation = false
            }
        )
    }

    if (showReportDialog && liveStation != null) {
        val conditions = listOf("On Time", "Minor Delay", "Crowded", "Very Crowded")
        var chosen by remember { mutableStateOf(conditions.first()) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = c.glassSurfaceElevated,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            title = { Text("Voluntary Observation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Saved locally for ${liveStation!!.name} ($liveLineFilter). No server upload without consent.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(conditions) { cond ->
                            FilterPillChip(label = cond, selected = cond == chosen) { chosen = cond }
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text("Optional platform/delay note") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.glassBorder
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val lineUse = if (liveLineFilter == "ALL") liveStation!!.lines.firstOrNull() ?: "WR" else liveLineFilter
                    viewModel.submitCrowdReport(lineUse, liveStation!!, chosen, note)
                    showReportDialog = false
                }) { Text("Save", color = c.textPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text(stringResource(R.string.cancel), color = c.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun ActiveTrainCard(
    train: ActiveTrain,
    line: TransitLine?,
    onClick: () -> Unit
) {
    val c = RLiveTheme.colors
    GlassCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                LineBadgeChip(
                    code = line?.shortName ?: train.lineId,
                    colorHex = line?.colorHex ?: "#5865F2",
                    textColorHex = line?.textColorHex ?: "#FFFFFF"
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#${train.trainNumber}${if (train.isFast) " · Fast" else ""}${if (train.isAc) " · AC" else ""}",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = train.directionLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            TrackingBadge(
                sourceType = train.trackingSource,
                confidencePercent = train.confidencePercent
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Prev: ${train.previousStation.code}",
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted
            )
            Text(
                text = when {
                    train.segmentProgress <= 0.12f -> "At ${train.previousStation.name}"
                    train.segmentProgress >= 0.88f -> "Arriving ${train.nextStation.name}"
                    else -> "${train.previousStation.code} → ${train.nextStation.code}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = c.textPrimary
            )
            Text(
                text = "Next: ${train.nextStation.code}",
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { train.segmentProgress.coerceIn(0.05f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50)),
            color = if (train.trackingSource == TrackingSourceType.COMMUNITY_GPS) c.statusCommunity else c.accent,
            trackColor = c.inputFill
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ETA ${train.nextStation.code}: ${GeoUtils.formatSecondsToTime(train.etaNextSeconds)} · ${train.delayNote}",
                style = MaterialTheme.typography.labelSmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = GeoUtils.formatTimeOnly(train.lastUpdatedMs),
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted
            )
        }
    }
}

@Composable
private fun EmbeddedLiveRailMap(
    lines: List<TransitLine>,
    stations: List<Station>,
    activeTrains: List<ActiveTrain>,
    lineFilter: String,
    userLat: Double?,
    userLon: Double?,
    onTrainTapped: (ActiveTrain) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = RLiveTheme.colors
    var zoom by remember { mutableFloatStateOf(1.25f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    val stationMap = remember(stations) { stations.associateBy { it.id } }
    val lineColorMap = remember(lines) { lines.associate { it.id to Color(GeoUtils.parseColorHex(it.colorHex)) } }

    val minLat = 18.87
    val maxLat = 19.55
    val minLon = 72.76
    val maxLon = 73.28

    var lastSize by remember { mutableStateOf(androidx.compose.ui.geometry.Size(1f, 1f)) }

    fun project(lat: Double, lon: Double, w: Float, h: Float): Offset {
        val nx = ((lon - minLon) / (maxLon - minLon)).toFloat()
        val ny = (1.0 - (lat - minLat) / (maxLat - minLat)).toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val bx = nx * w * 0.86f + w * 0.07f
        val by = ny * h * 0.86f + h * 0.07f
        return Offset(cx + (bx - cx) * zoom + panX, cy + (by - cy) * zoom + panY)
    }

    Box(
        modifier = modifier
            .background(if (c.isLight) Color(0xFFECEFF3) else Color(0xFF10131A))
            .border(1.dp, c.glassBorder, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, z, _ ->
                    zoom = (zoom * z).coerceIn(0.85f, 5.5f)
                    panX += pan.x
                    panY += pan.y
                }
            }
            .pointerInput(activeTrains, zoom, panX, panY) {
                detectTapGestures { tap ->
                    val hit = activeTrains.minByOrNull { tr ->
                        val p = project(tr.lat, tr.lon, lastSize.width, lastSize.height)
                        hypot((tap.x - p.x).toDouble(), (tap.y - p.y).toDouble())
                    }
                    if (hit != null) {
                        val p = project(hit.lat, hit.lon, lastSize.width, lastSize.height)
                        if (hypot((tap.x - p.x).toDouble(), (tap.y - p.y).toDouble()) < 44.0) {
                            onTrainTapped(hit)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            lastSize = size
            val w = size.width
            val h = size.height

            // Draw rail & metro corridors
            for (ln in lines) {
                val active = lineFilter == "ALL" || lineFilter == ln.id
                val col = Color(GeoUtils.parseColorHex(ln.colorHex))
                for (seg in ln.segments) {
                    val pts = seg.mapNotNull { stationMap[it] }
                    for (i in 0 until pts.size - 1) {
                        drawLine(
                            color = col.copy(alpha = if (active) 0.9f else 0.22f),
                            start = project(pts[i].lat, pts[i].lon, w, h),
                            end = project(pts[i + 1].lat, pts[i + 1].lon, w, h),
                            strokeWidth = if (active) 4.5f else 2.2f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Draw stations
            for (st in stations) {
                val p = project(st.lat, st.lon, w, h)
                val onLine = lineFilter == "ALL" || lineFilter in st.lines
                drawCircle(
                    color = (if (c.isLight) Color(0xFF232428) else Color.White).copy(alpha = if (onLine) 0.65f else 0.16f),
                    radius = if (st.lines.size > 1) 4.0f else 2.2f,
                    center = p
                )
            }

            // Draw active hybrid train markers
            for (tr in activeTrains) {
                val p = project(tr.lat, tr.lon, w, h)
                val isComm = tr.trackingSource == TrackingSourceType.COMMUNITY_GPS
                val col = if (isComm) Color(0xFF5865F2) else (lineColorMap[tr.lineId] ?: Color(0xFFF0B232))
                drawCircle(color = col.copy(alpha = 0.28f), radius = if (isComm) 16f else 11f, center = p)
                drawCircle(color = Color.White, radius = if (isComm) 8.5f else 6.5f, center = p)
                drawCircle(color = col, radius = if (isComm) 6.0f else 4.2f, center = p)
            }

            // Draw user device GPS dot if known
            if (userLat != null && userLon != null) {
                val up = project(userLat, userLon, w, h)
                drawCircle(Color(0x4423A559), radius = 16f, center = up)
                drawCircle(Color(0xFF23A559), radius = 6.5f, center = up)
                drawCircle(Color.White, radius = 2.8f, center = up)
            }
        }
    }
}
