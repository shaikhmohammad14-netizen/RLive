package app.rlive.mumbai.ui.screens.station

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.rlive.mumbai.R
import app.rlive.mumbai.core.model.LiveStatus
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.ui.RLiveViewModel
import app.rlive.mumbai.ui.theme.GlassActionButton
import app.rlive.mumbai.ui.theme.GlassCard
import app.rlive.mumbai.ui.theme.GlassIconButton
import app.rlive.mumbai.ui.theme.LineBadgeChip
import app.rlive.mumbai.ui.theme.RLiveTheme
import app.rlive.mumbai.ui.theme.StatusBadge
import app.rlive.mumbai.ui.theme.ThinGlassDivider

@Composable
fun StationDetailScreen(
    station: Station,
    viewModel: RLiveViewModel,
    onBack: () -> Unit,
    onOpenMap: (Station) -> Unit,
    onPlanFrom: (Station) -> Unit,
    onPlanTo: (Station) -> Unit
) {
    val c = RLiveTheme.colors
    val lang = RLiveTheme.preferences.language
    val favIds by viewModel.favouriteStationIds.collectAsState()
    val isFav = station.id in favIds
    val lines by viewModel.lines.collectAsState()
    val interchanges by viewModel.interchanges.collectAsState()
    val lineMap = remember(lines) { lines.associateBy { it.id } }

    val departures = remember(station.id) { viewModel.getStationDepartures(station.id) }
    val stationInterchanges = remember(station.id, interchanges) {
        interchanges.filter { it.fromId == station.id || it.toId == station.id }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    onClick = onBack
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = station.localizedName(lang),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.textPrimary
                    )
                    Text(
                        text = "${station.code} • ${if (station.network == "METRO") "Mumbai Metro" else "Suburban Rail"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
                GlassIconButton(
                    icon = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = "Favourite",
                    tint = if (isFav) c.statusEstimated else c.textPrimary,
                    onClick = { viewModel.toggleFavouriteStation(station.id) }
                )
            }
        }

        // Names & Lines overview
        item {
            GlassCard(elevated = true) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    station.lines.forEach { lid ->
                        val ln = lineMap[lid]
                        if (ln != null) {
                            LineBadgeChip(
                                code = "${ln.shortName} · ${ln.name}",
                                colorHex = ln.colorHex,
                                textColorHex = ln.textColorHex
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "English: ${station.name}\nHindi: ${station.nameHi}\nMarathi: ${station.nameMr}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "OSM Coordinates: ${String.format("%.5f", station.lat)}, ${String.format("%.5f", station.lon)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassActionButton(
                        text = "From here",
                        icon = Icons.Rounded.Route,
                        primary = true,
                        modifier = Modifier.weight(1f),
                        onClick = { onPlanFrom(station) }
                    )
                    GlassActionButton(
                        text = "To here",
                        icon = Icons.Rounded.Route,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        onClick = { onPlanTo(station) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                GlassActionButton(
                    text = stringResource(R.string.view_map),
                    icon = Icons.Rounded.Map,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenMap(station) }
                )
            }
        }

        // Interchanges
        if (stationInterchanges.isNotEmpty()) {
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Interchange Connections",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    stationInterchanges.forEachIndexed { idx, ic ->
                        val otherId = if (ic.fromId == station.id) ic.toId else ic.fromId
                        val other = viewModel.getStationById(otherId)
                        if (other != null) {
                            if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                            Text(
                                text = "${other.localizedName(lang)} (${other.code}) · ${ic.walkMin} min walk",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = c.textPrimary
                            )
                            Text(
                                text = ic.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Next departures
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.next_departures),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary
                    )
                    StatusBadge(
                        status = if (departures.isNotEmpty()) LiveStatus.TIMETABLE_BASED else LiveStatus.ESTIMATED
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (station.network == "METRO") {
                    val metroLine = station.lines.firstOrNull()?.let { lineMap[it] }
                    Text(
                        text = "Metro station (${metroLine?.name ?: "Mumbai Metro"}).\nOperating window: ${GeoUtils.formatTime24To12(metroLine?.firstTrain ?: "05:30")} – ${GeoUtils.formatTime24To12(metroLine?.lastTrain ?: "23:00")} IST.\nTypical headway: every ${metroLine?.peakHeadwayMin ?: 5}–${metroLine?.offPeakHeadwayMin ?: 8} min.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                } else if (departures.isEmpty()) {
                    Text(
                        text = "No departures listed in the next 6 hours for the current service day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                } else {
                    departures.take(12).forEachIndexed { idx, dep ->
                        if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Train, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${dep.headsign}${if (dep.isFast) " · Fast" else ""}${if (dep.isAc) " · AC" else ""}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.textPrimary
                                )
                                Text(
                                    text = "#${dep.trainNumber} · ${dep.lineId}",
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
}
