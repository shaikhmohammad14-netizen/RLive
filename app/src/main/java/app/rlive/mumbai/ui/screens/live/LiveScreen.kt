package app.rlive.mumbai.ui.screens.live

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rlive.mumbai.R
import app.rlive.mumbai.core.model.LiveStatus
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

@Composable
fun LiveScreen(
    viewModel: RLiveViewModel,
    onScrollProgress: (Float) -> Unit,
    onOpenMap: () -> Unit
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

    val lines by viewModel.lines.collectAsState()
    val stations by viewModel.stations.collectAsState()
    val liveLineFilter by viewModel.liveLineFilter.collectAsState()
    val liveStation by viewModel.liveStation.collectAsState()
    val departures by viewModel.liveDepartures.collectAsState()
    val acOnly by viewModel.acOnlyFilter.collectAsState()
    val freshness by viewModel.freshness.collectAsState()
    val isRefreshing by viewModel.isRefreshingFeed.collectAsState()
    val deviceLoc by viewModel.deviceLocation.collectAsState()
    val crowdReports by viewModel.crowdReports.collectAsState()

    val selectedLine = remember(lines, liveLineFilter) { lines.firstOrNull { it.id == liveLineFilter } }
    val lineStations = remember(stations, liveLineFilter) { stations.filter { liveLineFilter in it.lines } }

    var pickingStation by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onLocationPermissionChanged()
    }

    LaunchedEffect(Unit) {
        viewModel.startTrackingIfPermitted()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                        text = "Hybrid status • Honest data attribution",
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

        // Honest live data status banner
        item {
            GlassCard(elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isRefreshing) "Checking public feed…" else "Live Train GPS Feed",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary
                    )
                    StatusBadge(status = freshness.liveFeedStatus)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.live_honesty_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Feed: ${freshness.gtfsVersion} • Checked: ${GeoUtils.formatTimestamp(freshness.lastLocalSyncMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted
                )
            }
        }

        // Line selector
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(lines, key = { it.id }) { ln ->
                    FilterPillChip(
                        label = ln.shortName,
                        selected = ln.id == liveLineFilter
                    ) {
                        viewModel.selectLiveLine(ln.id)
                    }
                }
            }
        }

        // Station selector + AC filter + Departures board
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
                            text = "Selected station (tap to change)",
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
                    ) {
                        viewModel.toggleAcOnly(!acOnly)
                    }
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
                        Text(
                            text = "Metro Reference Schedule",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary
                        )
                        StatusBadge(status = LiveStatus.ESTIMATED)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${selectedLine.terminals}\nOperating hours: ${selectedLine.firstTrain} – ${selectedLine.lastTrain} IST\nTypical headway: every ${selectedLine.peakHeadwayMin} min (peak) / ${selectedLine.offPeakHeadwayMin} min (off-peak).\nPer-minute live metro positions are not published via open API.",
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
                        StatusBadge(status = LiveStatus.DATA_UNAVAILABLE)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.next_departures),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary
                        )
                        StatusBadge(status = LiveStatus.TIMETABLE_BASED)
                    }
                    Spacer(Modifier.height(8.dp))
                    departures.forEachIndexed { idx, dep ->
                        if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Train,
                                contentDescription = null,
                                tint = c.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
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
                                    text = "Train #${dep.trainNumber} • ${dep.serviceId}",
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

        // Passenger GPS / GNSS & Cellular transparency card
        item {
            SectionHeader(title = "Hybrid Positioning Inputs")
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.your_gps_location),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary
                        )
                    }
                    StatusBadge(
                        status = if (deviceLoc.lat != null) LiveStatus.VERIFIED_LIVE else LiveStatus.DATA_UNAVAILABLE
                    )
                }
                Spacer(Modifier.height(6.dp))
                if (!deviceLoc.hasPermission) {
                    Text(
                        text = "Permission not granted. Grant location to see your device coordinates and nearby Mumbai stations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    GlassActionButton(
                        text = stringResource(R.string.grant_location),
                        icon = Icons.Rounded.LocationOn,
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
                } else if (deviceLoc.lat != null && deviceLoc.lon != null) {
                    Text(
                        text = "Device: ${String.format("%.5f", deviceLoc.lat)}, ${String.format("%.5f", deviceLoc.lon)} (±${deviceLoc.accuracyMeters?.toInt() ?: 0} m)\nProvider: ${deviceLoc.provider} • Updated: ${GeoUtils.formatTimestamp(deviceLoc.timestampMs ?: 0L)}\nNote: This is your phone's position, not automatically a train's position.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                } else {
                    Text(
                        text = "Permission granted, waiting for GNSS/network fix on device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }

                Spacer(Modifier.height(12.dp))
                ThinGlassDivider()
                Spacer(Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CellTower, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.cell_info_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary
                    )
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
            Spacer(Modifier.height(8.dp))
            GlassCard {
                if (crowdReports.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_crowd_reports),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    GlassActionButton(
                        text = stringResource(R.string.submit_crowd_report),
                        icon = Icons.Rounded.ChatBubbleOutline,
                        primary = false,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { if (liveStation != null) showReportDialog = true }
                    )
                } else {
                    crowdReports.take(6).forEachIndexed { idx, rep ->
                        if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${rep.stationName} (${rep.lineId}) • ${rep.condition}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = c.textPrimary
                                )
                                if (rep.note.isNotBlank()) {
                                    Text(text = rep.note, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                                Text(
                                    text = "${rep.source} • ${GeoUtils.formatTimestamp(rep.reportedAtMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted
                                )
                            }
                            StatusBadge(status = LiveStatus.ESTIMATED)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    GlassActionButton(
                        text = stringResource(R.string.submit_crowd_report),
                        icon = Icons.Rounded.ChatBubbleOutline,
                        primary = false,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { if (liveStation != null) showReportDialog = true }
                    )
                }
            }
        }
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
                        text = "Stored locally on this device for ${liveStation!!.name} ($liveLineFilter). No server upload occurs without consent.",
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
                        placeholder = { Text("Optional platform/crowd note") },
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
                    viewModel.submitCrowdReport(liveLineFilter, liveStation!!, chosen, note)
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
