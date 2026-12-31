package app.rlive.mumbai.ui.screens.explore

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rlive.mumbai.R
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.ui.RLiveViewModel
import app.rlive.mumbai.ui.theme.FilterPillChip
import app.rlive.mumbai.ui.theme.GlassActionButton
import app.rlive.mumbai.ui.theme.GlassCard
import app.rlive.mumbai.ui.theme.GlassIconButton
import app.rlive.mumbai.ui.theme.LineBadgeChip
import app.rlive.mumbai.ui.theme.RLiveTheme
import app.rlive.mumbai.ui.theme.SectionHeader
import app.rlive.mumbai.ui.theme.ThinGlassDivider

@Composable
fun ExploreScreen(
    viewModel: RLiveViewModel,
    onScrollProgress: (Float) -> Unit,
    onOpenStation: (Station) -> Unit,
    onOpenMap: () -> Unit,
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
    val interchanges by viewModel.interchanges.collectAsState()
    val deviceLoc by viewModel.deviceLocation.collectAsState()

    var query by remember { mutableStateOf("") }
    var selectedLineId by remember { mutableStateOf<String?>(null) }

    val lineMap = remember(lines) { lines.associateBy { it.id } }
    val nearby = remember(deviceLoc, stations) { viewModel.getNearbyStations(5) }
    val filteredStations = remember(query, selectedLineId, stations, lang) {
        viewModel.searchStations(query, selectedLineId)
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
                        text = stringResource(R.string.explore_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = c.textPrimary
                    )
                    Text(
                        text = "${stations.size} verified stations · ${lines.size} lines",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton(
                        icon = Icons.Rounded.Map,
                        contentDescription = stringResource(R.string.view_map),
                        onClick = onOpenMap
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.settings),
                        onClick = onOpenSettings
                    )
                }
            }
        }

        // Open Network Map CTA
        item {
            GlassActionButton(
                text = "Open Interactive Mumbai Rail & Metro Map",
                icon = Icons.Rounded.Map,
                primary = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenMap
            )
        }

        // Search input
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.search_station_hint), color = c.textMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSecondary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear), tint = c.textSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.glassSurfaceElevated,
                    unfocusedContainerColor = c.glassSurface,
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.glassBorder,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                )
            )
        }

        // Line filter pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterPillChip(label = "All", selected = selectedLineId == null) {
                        selectedLineId = null
                    }
                }
                items(lines, key = { it.id }) { line ->
                    FilterPillChip(label = line.shortName, selected = selectedLineId == line.id) {
                        selectedLineId = if (selectedLineId == line.id) null else line.id
                    }
                }
            }
        }

        // Nearby stations when GPS available
        if (nearby.isNotEmpty() && query.isBlank() && selectedLineId == null) {
            item {
                SectionHeader(title = stringResource(R.string.nearby_stations))
                Spacer(Modifier.height(8.dp))
                GlassCard {
                    nearby.forEachIndexed { idx, (st, distKm) ->
                        if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenStation(st) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.NearMe, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.localizedName(lang), style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                Text(st.code, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                            Text(GeoUtils.formatDistance(distKm), style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
                        }
                    }
                }
            }
        }

        // Major interchanges overview
        if (query.isBlank() && selectedLineId == null) {
            item {
                SectionHeader(title = stringResource(R.string.interchange_hubs))
                Spacer(Modifier.height(8.dp))
                GlassCard {
                    interchanges.take(8).forEachIndexed { idx, ic ->
                        val a = viewModel.getStationById(ic.fromId)
                        val b = viewModel.getStationById(ic.toId)
                        if (a != null && b != null) {
                            if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenStation(a) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${a.localizedName(lang)} ↔ ${b.localizedName(lang)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ic.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${ic.walkMin} min",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "${stringResource(R.string.all_stations)} (${filteredStations.size})")
        }

        item {
            GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                val displayList = filteredStations.take(45)
                displayList.forEachIndexed { idx, st ->
                    if (idx > 0) ThinGlassDivider(Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenStation(st) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = st.localizedName(lang),
                                style = MaterialTheme.typography.bodyLarge,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${st.code} • ${if (st.network == "METRO") "Metro" else "Suburban"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            st.lines.take(3).forEach { lid ->
                                val ln = lineMap[lid]
                                if (ln != null) {
                                    LineBadgeChip(
                                        code = ln.shortName,
                                        colorHex = ln.colorHex,
                                        textColorHex = ln.textColorHex
                                    )
                                }
                            }
                        }
                    }
                }
                if (filteredStations.size > 45) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Showing first 45 of ${filteredStations.size} stations. Use search or line filter to narrow results.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted
                    )
                }
            }
        }
    }
}
