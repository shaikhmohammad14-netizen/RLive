package app.rlive.mumbai.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subway
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.ui.RLiveViewModel
import app.rlive.mumbai.ui.components.StationPickerSheet
import app.rlive.mumbai.ui.theme.GlassActionButton
import app.rlive.mumbai.ui.theme.GlassCard
import app.rlive.mumbai.ui.theme.GlassIconButton
import app.rlive.mumbai.ui.theme.LineBadgeChip
import app.rlive.mumbai.ui.theme.RLiveTheme
import app.rlive.mumbai.ui.theme.SectionHeader
import app.rlive.mumbai.ui.theme.StatusBadge
import app.rlive.mumbai.ui.theme.ThinGlassDivider

@Composable
fun HomeScreen(
    viewModel: RLiveViewModel,
    onScrollProgress: (Float) -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenLive: (String?) -> Unit,
    onOpenStation: (Station) -> Unit,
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

    val stations by viewModel.stations.collectAsState()
    val lines by viewModel.lines.collectAsState()
    val favIds by viewModel.favouriteStationIds.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val freshness by viewModel.freshness.collectAsState()
    val fromStation by viewModel.fromStation.collectAsState()
    val toStation by viewModel.toStation.collectAsState()

    var pickingFrom by remember { mutableStateOf(false) }
    var pickingTo by remember { mutableStateOf(false) }

    val favStations = remember(favIds, stations) { stations.filter { it.id in favIds } }
    val localLines = remember(lines) { lines.filter { it.network == "SUBURBAN" } }
    val metroLines = remember(lines) { lines.filter { it.network == "METRO" } }
    val notices = remember(freshness) { viewModel.getServiceNotices() }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // RLive Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Train,
                                contentDescription = null,
                                tint = c.onAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = c.textPrimary
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.settings),
                    onClick = onOpenSettings
                )
            }
        }

        // Open viewport breathing space so the 3D Mumbai local train is prominently visible!
        item {
            Spacer(Modifier.height(44.dp))
        }

        // Honest live status summary strip
        item {
            GlassCard(
                elevated = false,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                onClick = { onOpenLive(null) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_greeting),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary
                        )
                        Text(
                            text = "${freshness.stationsLoaded} stations • ${freshness.tripsLoaded} official trips offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(status = LiveStatus.TIMETABLE_BASED)
                }
            }
        }

        // Quick A-to-B Journey Search Card
        item {
            GlassCard(elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.quick_planner),
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.SwapVert,
                        contentDescription = stringResource(R.string.swap_stations),
                        size = 40.dp,
                        onClick = { viewModel.swapStations() }
                    )
                }
                Spacer(Modifier.height(10.dp))
                StationSelectorRow(
                    label = stringResource(R.string.from_station),
                    stationName = fromStation?.localizedName(lang) ?: "Choose starting station",
                    stationCode = fromStation?.code,
                    onClick = { pickingFrom = true }
                )
                Spacer(Modifier.height(8.dp))
                StationSelectorRow(
                    label = stringResource(R.string.to_station),
                    stationName = toStation?.localizedName(lang) ?: "Choose destination station",
                    stationCode = toStation?.code,
                    onClick = { pickingTo = true }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassActionButton(
                        text = stringResource(R.string.quick_planner_btn),
                        icon = Icons.Rounded.Route,
                        primary = true,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenPlanner
                    )
                    GlassActionButton(
                        text = stringResource(R.string.quick_live),
                        icon = Icons.Rounded.Sensors,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenLive(null) }
                    )
                }
            }
        }

        // Local Railway Shortcuts
        item {
            SectionHeader(title = stringResource(R.string.local_lines))
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(localLines, key = { it.id }) { line ->
                    GlassCard(
                        contentPadding = PaddingValues(14.dp),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.width(156.dp),
                        onClick = { onOpenLive(line.id) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LineBadgeChip(
                                code = line.shortName,
                                colorHex = line.colorHex,
                                textColorHex = line.textColorHex
                            )
                            Icon(
                                Icons.Rounded.Train,
                                contentDescription = null,
                                tint = c.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = line.localizedName(lang),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Every ${line.peakHeadwayMin}–${line.offPeakHeadwayMin} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Metro Shortcuts
        item {
            SectionHeader(title = stringResource(R.string.metro_lines))
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(metroLines, key = { it.id }) { line ->
                    GlassCard(
                        contentPadding = PaddingValues(14.dp),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.width(164.dp),
                        onClick = { onOpenLive(line.id) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LineBadgeChip(
                                code = line.shortName,
                                colorHex = line.colorHex,
                                textColorHex = line.textColorHex
                            )
                            Icon(
                                Icons.Rounded.Subway,
                                contentDescription = null,
                                tint = c.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = line.localizedName(lang),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = line.terminals,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Favourite Stations
        item {
            SectionHeader(title = stringResource(R.string.favourite_stations))
            Spacer(Modifier.height(8.dp))
            GlassCard {
                if (favStations.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = c.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.no_favourites),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )
                    }
                } else {
                    favStations.forEachIndexed { idx, st ->
                        if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenStation(st) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = null,
                                tint = c.statusEstimated,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = st.localizedName(lang),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = c.textPrimary
                                )
                                Text(
                                    text = st.code,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary
                                )
                            }
                            Text(
                                text = st.lines.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Recent Searches
        item {
            SectionHeader(title = stringResource(R.string.recent_searches))
            Spacer(Modifier.height(8.dp))
            GlassCard {
                if (recentSearches.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            tint = c.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.no_recent),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )
                    }
                } else {
                    recentSearches.take(5).forEachIndexed { idx, item ->
                        if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val from = viewModel.getStationById(item.fromStationId)
                                    val to = item.toStationId?.let { viewModel.getStationById(it) }
                                    if (from != null && to != null) {
                                        viewModel.setJourneyPair(from, to)
                                        onOpenPlanner()
                                    } else if (from != null) {
                                        onOpenStation(from)
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (item.toStationId != null) Icons.Rounded.Route else Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = c.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = item.queryLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Service & Data Status Notices
        item {
            SectionHeader(title = stringResource(R.string.service_info))
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                notices.forEach { notice ->
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = notice.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusBadge(status = notice.status)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = notice.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${notice.source} • ${notice.timestampLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted
                        )
                    }
                }
            }
        }
    }

    if (pickingFrom) {
        StationPickerSheet(
            title = stringResource(R.string.from_station),
            stations = stations,
            lines = lines,
            onDismiss = { pickingFrom = false },
            onStationSelected = {
                viewModel.selectFromStation(it)
                pickingFrom = false
            }
        )
    }

    if (pickingTo) {
        StationPickerSheet(
            title = stringResource(R.string.to_station),
            stations = stations,
            lines = lines,
            onDismiss = { pickingTo = false },
            onStationSelected = {
                viewModel.selectToStation(it)
                pickingTo = false
            }
        )
    }
}

@Composable
fun StationSelectorRow(
    label: String,
    stationName: String,
    stationCode: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = RLiveTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.inputFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (stationCode != null) c.accent else c.textMuted)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted
            )
            Text(
                text = stationName,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (stationCode != null) FontWeight.Medium else FontWeight.Normal
                ),
                color = if (stationCode != null) c.textPrimary else c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (stationCode != null) {
            Text(
                text = stationCode,
                style = MaterialTheme.typography.labelMedium,
                color = c.textSecondary
            )
        }
    }
}
