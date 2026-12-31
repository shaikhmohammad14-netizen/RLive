package app.rlive.mumbai.ui.screens.planner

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.rlive.mumbai.R
import app.rlive.mumbai.core.model.JourneyOption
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
fun JourneyDetailScreen(
    journey: JourneyOption,
    viewModel: RLiveViewModel,
    onBack: () -> Unit,
    onOpenMap: () -> Unit
) {
    val c = RLiveTheme.colors
    val lang = RLiveTheme.preferences.language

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
                        text = stringResource(R.string.journey_details),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.textPrimary
                    )
                    Text(
                        text = "${GeoUtils.formatDuration(journey.totalDurationMin)} · ${GeoUtils.formatDistance(journey.totalDistanceKm)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
                StatusBadge(status = journey.status)
            }
        }

        item {
            GlassCard(elevated = true) {
                Text(
                    text = stringResource(R.string.estimated_fare),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FareMetric("2nd / Std", journey.fareEstimate.secondClassRs?.let { "₹$it" } ?: "—")
                    FareMetric("1st Class", journey.fareEstimate.firstClassRs?.let { "₹$it" } ?: "—")
                    FareMetric("AC Local", journey.fareEstimate.acClassRs?.let { "₹$it" } ?: "—")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = journey.fareEstimate.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                GlassActionButton(
                    text = stringResource(R.string.view_map),
                    icon = Icons.Rounded.Map,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenMap
                )
            }
        }

        items(journey.legs) { leg ->
            val line = viewModel.getLineById(leg.lineId)
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (leg.isWalkTransfer) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.AutoMirrored.Rounded.DirectionsWalk,
                                contentDescription = null,
                                tint = c.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Transfer Walk",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LineBadgeChip(
                                code = line?.shortName ?: leg.lineId,
                                colorHex = line?.colorHex ?: "#5865F2",
                                textColorHex = line?.textColorHex ?: "#FFFFFF"
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = line?.localizedName(lang) ?: leg.lineId,
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary
                            )
                        }
                    }
                    Text(
                        text = GeoUtils.formatDuration(leg.estimatedMinutes),
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${leg.fromStation.localizedName(lang)} (${leg.fromStation.code}) → ${leg.toStation.localizedName(lang)} (${leg.toStation.code})",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = c.textPrimary
                )
                if (!leg.transferNote.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = leg.transferNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
                if (leg.intermediateStations.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${leg.intermediateStations.size} stops: " +
                            leg.intermediateStations.joinToString(" · ") { it.localizedName(lang) },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
                if (leg.upcomingDepartures.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    ThinGlassDivider()
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.next_departures),
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    leg.upcomingDepartures.forEach { dep ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${dep.trainNumber} → ${dep.headsign}${if (dep.isAc) " · AC" else ""}${if (dep.isFast) " · Fast" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = GeoUtils.formatSecondsToTime(dep.departureSeconds),
                                style = MaterialTheme.typography.labelLarge,
                                color = c.textPrimary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = GeoUtils.formatDistance(leg.distanceKm),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted
                    )
                    StatusBadge(status = leg.status)
                }
            }
        }

        item {
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "Source: ${journey.statusSource}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
            }
        }
    }
}

@Composable
private fun FareMetric(label: String, value: String) {
    val c = RLiveTheme.colors
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
    }
}
