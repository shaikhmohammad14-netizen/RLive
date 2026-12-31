package app.rlive.mumbai.ui.screens.live

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rlive.mumbai.core.model.TrackingSourceType
import app.rlive.mumbai.core.model.TrainRunningStatus
import app.rlive.mumbai.core.model.TrainStopStatus
import app.rlive.mumbai.core.model.TransitLine
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.ui.theme.LineBadgeChip
import app.rlive.mumbai.ui.theme.RLiveTheme
import app.rlive.mumbai.ui.theme.ThinGlassDivider
import app.rlive.mumbai.ui.theme.TrackingBadge

/**
 * Full-screen station-by-station Train Running Status timeline matching the 4th reference image:
 * - Accent header with train number, name, route summary, day chip, and progress bar
 * - Dark slate column header ("Arrival" | "Day 1 • Date" | "Departure")
 * - Vertical route ribbon with station dots and live train marker positioned accurately
 * - 12-hour AM/PM scheduled, estimated, and actual times
 * - Sticky bottom bar with current location, last updated time, source/confidence, and refresh
 */
@Composable
fun TrainRunningStatusScreen(
    status: TrainRunningStatus,
    line: TransitLine?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenMap: () -> Unit,
    onShareGps: (lineId: String, trainNumber: String) -> Unit
) {
    val c = RLiveTheme.colors
    val lang = RLiveTheme.preferences.language
    val listState = rememberLazyListState()

    val headerBg = if (c.isDiscordLight) Color(0xFF5865F2) else c.glassSurfaceElevated
    val headerFg = if (c.isDiscordLight) Color.White else c.textPrimary
    val headerSubFg = if (c.isDiscordLight) Color(0xFFE0E4FF) else c.textSecondary
    val subBarBg = if (c.isDiscordLight) Color(0xFF2B2D31) else Color(0xFF15181F)
    val trackBg = if (c.isLight) Color(0xFFD6DCFF) else Color(0xFF2F3545)
    val trackActive = when (status.trackingSource) {
        TrackingSourceType.VERIFIED_GPS -> c.statusLive
        TrackingSourceType.COMMUNITY_GPS -> Color(0xFF5865F2)
        TrackingSourceType.ESTIMATED_LOCATION -> Color(0xFF5865F2)
        TrackingSourceType.TRACKING_UNAVAILABLE -> c.textMuted
    }
    val surfaceBg = if (c.isDiscordLight) Color(0xFFFFFFFF) else c.glassSurface

    // Auto-scroll smoothly near the current stop on open
    LaunchedEffect(status.trainNumber, status.currentStopIndex) {
        val target = (status.currentStopIndex - 2).coerceAtLeast(0)
        listState.scrollToItem(target)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (c.isDiscordLight) Color(0xFFF2F3F5) else c.backgroundBase)
    ) {
        // 1. Top Accent Header (matching 4th reference image top bar)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = headerFg
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${status.trainNumber} – ${status.trainName}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = headerFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${status.originStation.localizedName(lang)} (${status.originStation.code}) → ${status.destinationStation.localizedName(lang)} (${status.destinationStation.code})",
                        style = MaterialTheme.typography.bodySmall,
                        color = headerSubFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onOpenMap) {
                    Icon(Icons.Rounded.Map, contentDescription = "Open map", tint = headerFg)
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = headerFg)
                }
            }

            Spacer(Modifier.height(4.dp))

            // Compact chips row (Today / Line / Direction / Fast / AC)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = if (c.isDiscordLight) 0.22f else 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = headerFg
                    )
                }
                if (line != null) {
                    LineBadgeChip(
                        code = line.shortName,
                        colorHex = line.colorHex,
                        textColorHex = line.textColorHex
                    )
                }
                Text(
                    text = status.directionLabel +
                        (if (status.isFast) " · Fast" else " · Slow") +
                        (if (status.isAc) " · AC" else ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = headerSubFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))

            // Overall journey progress bar
            LinearProgressIndicator(
                progress = { status.overallProgress.coerceIn(0.02f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (c.isDiscordLight) Color.White else c.accent,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
            Spacer(Modifier.height(4.dp))
        }

        // 2. Column Header Strip ("Arrival" | "Day 1 • Thu, 31 Dec" | "Departure")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(subBarBg)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Arrival",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                modifier = Modifier.width(74.dp),
                textAlign = TextAlign.Start
            )
            Text(
                text = "Day 1 · ${GeoUtils.formatDayHeader(status.lastUpdatedMs)}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFFE5E7EB),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Departure",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                modifier = Modifier.width(74.dp),
                textAlign = TextAlign.End
            )
        }

        // 3. Station-by-Station Vertical Timeline
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(surfaceBg),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            itemsIndexed(status.stops, key = { _, stop -> "${stop.sequence}_${stop.station.id}" }) { index, stop ->
                val isFirst = index == 0
                val isLast = index == status.stops.lastIndex
                val showTrainMarkerBetween = index == status.currentStopIndex
                TimelineStopRow(
                    stop = stop,
                    isFirst = isFirst,
                    isLast = isLast,
                    showTrainOnThisRow = showTrainMarkerBetween,
                    segmentProgress = if (showTrainMarkerBetween) status.segmentProgress else 0f,
                    lang = lang,
                    trackBg = trackBg,
                    trackActive = trackActive,
                    hasActualDelay = status.delayMinutes != null
                )
                if (!isLast) {
                    ThinGlassDivider(Modifier.padding(start = 124.dp, end = 12.dp))
                }
            }
        }

        // 4. Sticky Bottom Status Card (matching 4th reference image footer!)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = if (c.isDiscordLight) Color(0xFFFFFFFF) else c.glassSurfaceElevated,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, c.divider)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TrackingBadge(
                                sourceType = status.trackingSource,
                                confidencePercent = status.confidencePercent
                            )
                            Text(
                                text = "Updated ${GeoUtils.formatTimeOnly(status.lastUpdatedMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textMuted
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = status.currentLocationLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Prev: ${status.previousStation.code} · Next: ${status.nextStation.code} · ${status.delayNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = status.sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    // Circular Refresh button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(c.accent)
                            .clickable(onClick = onRefresh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh status",
                            tint = c.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.inputFill)
                            .clickable { onShareGps(status.lineId, status.trainNumber) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = c.accentText, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Contribute GPS",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.accentText
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.inputFill)
                            .clickable(onClick = onOpenMap)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Map, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "View on Map",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineStopRow(
    stop: TrainStopStatus,
    isFirst: Boolean,
    isLast: Boolean,
    showTrainOnThisRow: Boolean,
    segmentProgress: Float,
    lang: app.rlive.mumbai.core.model.AppLanguage,
    trackBg: Color,
    trackActive: Color,
    hasActualDelay: Boolean
) {
    val c = RLiveTheme.colors
    val rowBg = if (stop.isCurrent) {
        if (c.isDiscordLight) Color(0xFFF3F4FE) else c.accent.copy(alpha = 0.10f)
    } else Color.Transparent

    val delayColor = when {
        stop.delayMinutes == null -> c.textSecondary
        stop.delayMinutes <= 1 -> c.statusLive
        stop.delayMinutes <= 5 -> c.statusEstimated
        else -> c.statusError
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .background(rowBg)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // LEFT: Arrival (12-hour AM/PM)
        Column(
            modifier = Modifier.width(74.dp),
            horizontalAlignment = Alignment.Start
        ) {
            if (stop.isOrigin) {
                Text(
                    text = "Start",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textSecondary
                )
            } else {
                Text(
                    text = stop.scheduledArrSec?.let { GeoUtils.formatSecondsToTime(it) } ?: "—",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (stop.isCurrent) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = c.textPrimary,
                    maxLines = 1
                )
                val secondTime = stop.actualArrSec ?: stop.estimatedArrSec
                if (secondTime != null) {
                    Text(
                        text = if (stop.actualArrSec != null) {
                            GeoUtils.formatSecondsToTime(secondTime)
                        } else if (hasActualDelay) {
                            "Est ${GeoUtils.formatSecondsToTime(secondTime)}"
                        } else {
                            "Scheduled"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasActualDelay) delayColor else c.textMuted,
                        maxLines = 1
                    )
                }
            }
        }

        // CENTER: Vertical Track Ribbon + Dot + Live Train Icon
        Box(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val h = size.height
                val topY = if (isFirst) h / 2f else 0f
                val botY = if (isLast) h / 2f else h

                // Full background ribbon
                drawLine(
                    color = trackBg,
                    start = Offset(cx, topY),
                    end = Offset(cx, botY),
                    strokeWidth = 10f,
                    cap = StrokeCap.Round
                )

                // Filled progress ribbon
                if (stop.isPassed || showTrainOnThisRow) {
                    val fillEndY = if (showTrainOnThisRow && !isLast) {
                        (h / 2f) + (h / 2f) * segmentProgress.coerceIn(0f, 1f)
                    } else botY
                    val fillStartY = if (stop.isPassed || showTrainOnThisRow) topY else h / 2f
                    drawLine(
                        color = trackActive,
                        start = Offset(cx, fillStartY),
                        end = Offset(cx, fillEndY),
                        strokeWidth = 10f,
                        cap = StrokeCap.Round
                    )
                }

                // Station dot
                val dotRadius = if (stop.isCurrent || stop.isOrigin || stop.isDestination) 8.5f else 6.5f
                drawCircle(
                    color = if (stop.isPassed || stop.isCurrent) trackActive else Color.White,
                    radius = dotRadius,
                    center = Offset(cx, h / 2f)
                )
                drawCircle(
                    color = if (stop.isPassed || stop.isCurrent) Color.White else trackActive,
                    radius = if (stop.isPassed || stop.isCurrent) 3.5f else dotRadius - 2f,
                    center = Offset(cx, h / 2f)
                )
            }

            // Overlay crisp circular Train Icon on active segment!
            if (showTrainOnThisRow) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(trackActive)
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Train,
                        contentDescription = "Current train position",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // MIDDLE: Station name, code, real distance km, honest status label
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        ) {
            Text(
                text = stop.station.localizedName(lang),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (stop.isCurrent || stop.isOrigin || stop.isDestination) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (stop.isPassed && !stop.isCurrent) c.textSecondary else c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${GeoUtils.formatDistance(stop.distanceFromOriginKm)} · ${stop.station.code}",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    maxLines = 1
                )
                val tag = when {
                    stop.isCurrent -> "Current"
                    stop.isNext -> "Next"
                    stop.isPassed -> "Passed"
                    else -> null
                }
                if (tag != null) {
                    Text(
                        text = "• $tag",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = when {
                            stop.isCurrent -> c.accentText
                            stop.isNext -> c.statusEstimated
                            else -> c.textMuted
                        }
                    )
                }
            }
        }

        // RIGHT: Departure (12-hour AM/PM)
        Column(
            modifier = Modifier.width(74.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (stop.isDestination) {
                Text(
                    text = "End",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textSecondary
                )
            } else {
                Text(
                    text = stop.scheduledDepSec?.let { GeoUtils.formatSecondsToTime(it) } ?: "—",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (stop.isCurrent) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = c.textPrimary,
                    maxLines = 1
                )
                val secondTime = stop.actualDepSec ?: stop.estimatedDepSec
                if (secondTime != null) {
                    Text(
                        text = if (stop.actualDepSec != null) {
                            GeoUtils.formatSecondsToTime(secondTime)
                        } else if (hasActualDelay) {
                            "Est ${GeoUtils.formatSecondsToTime(secondTime)}"
                        } else {
                            "Scheduled"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasActualDelay) delayColor else c.textMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
