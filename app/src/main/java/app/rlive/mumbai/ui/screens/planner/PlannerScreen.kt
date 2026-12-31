package app.rlive.mumbai.ui.screens.planner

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import app.rlive.mumbai.core.model.JourneyOption
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.ui.RLiveViewModel
import app.rlive.mumbai.ui.components.StationPickerSheet
import app.rlive.mumbai.ui.screens.home.StationSelectorRow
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
fun PlannerScreen(
    viewModel: RLiveViewModel,
    onScrollProgress: (Float) -> Unit,
    onOpenJourneyDetail: (JourneyOption) -> Unit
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
    val fromStation by viewModel.fromStation.collectAsState()
    val toStation by viewModel.toStation.collectAsState()
    val acOnly by viewModel.acOnlyFilter.collectAsState()
    val routes by viewModel.routeOptions.collectAsState()
    val savedJourneys by viewModel.savedJourneys.collectAsState()
    val lineMap = remember(lines) { lines.associateBy { it.id } }

    var pickingFrom by remember { mutableStateOf(false) }
    var pickingTo by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.planner_title),
                style = MaterialTheme.typography.displaySmall,
                color = c.textPrimary
            )
            Text(
                text = "Central · Western · Harbour · Trans-Harbour · Port · Metro 1/2A/7/3",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary
            )
        }

        item {
            GlassCard(elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPillChip(label = stringResource(R.string.all_trains), selected = !acOnly) {
                            viewModel.toggleAcOnly(false)
                        }
                        FilterPillChip(label = stringResource(R.string.ac_only), selected = acOnly) {
                            viewModel.toggleAcOnly(true)
                        }
                    }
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
                    stationName = fromStation?.localizedName(lang) ?: "Select starting station",
                    stationCode = fromStation?.code,
                    onClick = { pickingFrom = true }
                )
                Spacer(Modifier.height(8.dp))
                StationSelectorRow(
                    label = stringResource(R.string.to_station),
                    stationName = toStation?.localizedName(lang) ?: "Select destination station",
                    stationCode = toStation?.code,
                    onClick = { pickingTo = true }
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassActionButton(
                        text = stringResource(R.string.plan_journey),
                        icon = Icons.Rounded.Route,
                        primary = true,
                        enabled = fromStation != null && toStation != null && fromStation?.id != toStation?.id,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.recomputeRoutes(recordRecent = true) }
                    )
                    GlassActionButton(
                        text = stringResource(R.string.save),
                        icon = Icons.Rounded.BookmarkBorder,
                        primary = false,
                        enabled = fromStation != null && toStation != null && fromStation?.id != toStation?.id,
                        onClick = {
                            val f = fromStation
                            val t = toStation
                            if (f != null && t != null) viewModel.saveCurrentJourney(f, t)
                        }
                    )
                }
            }
        }

        // Route Results
        if (fromStation == null || toStation == null) {
            item {
                GlassCard {
                    Text(
                        text = stringResource(R.string.select_origin_dest),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                }
            }
        } else if (routes.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = stringResource(R.string.no_route_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                }
            }
        } else {
            item {
                SectionHeader(title = stringResource(R.string.route_options))
            }
            items(routes, key = { it.id }) { option ->
                GlassCard(
                    elevated = false,
                    onClick = {
                        viewModel.selectJourney(option)
                        onOpenJourneyDetail(option)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                text = "${GeoUtils.formatDistance(option.totalDistanceKm)} · ${
                                    if (option.transferCount == 0) stringResource(R.string.direct)
                                    else "${option.transferCount} ${stringResource(R.string.transfers)}"
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                        Text(
                            text = GeoUtils.formatDuration(option.totalDurationMin),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    // Visual leg badges chain
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        option.legs.forEachIndexed { idx, leg ->
                            if (idx > 0) {
                                Text("→", color = c.textMuted, style = MaterialTheme.typography.labelMedium)
                            }
                            if (leg.isWalkTransfer) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.DirectionsWalk,
                                    contentDescription = "Walk transfer",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                val ln = lineMap[leg.lineId]
                                LineBadgeChip(
                                    code = ln?.shortName ?: leg.lineId,
                                    colorHex = ln?.colorHex ?: "#5865F2",
                                    textColorHex = ln?.textColorHex ?: "#FFFFFF"
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val fareText = option.fareEstimate.secondClassRs?.let { rs ->
                            "${stringResource(R.string.estimated_fare)}: ₹$rs" +
                                (option.fareEstimate.firstClassRs?.let { " / ₹$it (1st)" } ?: "")
                        } ?: "Fare unavailable"
                        Text(
                            text = fareText,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusBadge(status = option.status)
                    }
                    val firstDep = option.legs.firstOrNull { !it.isWalkTransfer }?.upcomingDepartures?.firstOrNull()
                    if (firstDep != null) {
                        Spacer(Modifier.height(8.dp))
                        ThinGlassDivider()
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Next timetable train #${firstDep.trainNumber}: ${GeoUtils.formatSecondsToTime(firstDep.departureSeconds)} (${GeoUtils.formatRelativeMinutes(firstDep.departureSeconds)})${if (firstDep.isAc) " · AC" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textPrimary
                        )
                    }
                }
            }
        }

        // Saved Journeys
        if (savedJourneys.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = stringResource(R.string.saved_journeys))
                Spacer(Modifier.height(8.dp))
                GlassCard {
                    savedJourneys.forEachIndexed { idx, sj ->
                        if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val f = viewModel.getStationById(sj.fromStationId)
                                    val t = viewModel.getStationById(sj.toStationId)
                                    if (f != null && t != null) viewModel.setJourneyPair(f, t)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Route,
                                contentDescription = null,
                                tint = c.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = sj.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = { viewModel.deleteSavedJourney(sj.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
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
