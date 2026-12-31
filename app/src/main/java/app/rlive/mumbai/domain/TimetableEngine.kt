package app.rlive.mumbai.domain

import app.rlive.mumbai.core.model.ActiveTrain
import app.rlive.mumbai.core.model.CommunityGpsPing
import app.rlive.mumbai.core.model.LiveStatus
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TrackingSourceType
import app.rlive.mumbai.core.model.TrainDeparture
import app.rlive.mumbai.core.model.TrainRunningStatus
import app.rlive.mumbai.core.model.TrainStopStatus
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.data.local.CompactTimetable
import app.rlive.mumbai.data.local.CompactTrip
import kotlin.math.abs

class TimetableEngine(private val timetable: CompactTimetable) {

    fun isServiceActive(serviceId: String, dayIndexMon0: Int): Boolean {
        val days = timetable.services[serviceId] ?: return true
        return dayIndexMon0 in days.indices && days[dayIndexMon0] == 1
    }

    /**
     * Method C of hybrid tracking: computes active train positions by interpolating
     * official public GTFS timetable segments between real consecutive OSM stations.
     *
     * FIXES v1.1.0 BUGS:
     * 1. Balanced round-robin selection across ALL active lines (WR, CR, HR, TH, PL)
     *    when lineFilter == "ALL" instead of alphabetical CR-only cutoff!
     * 2. Prefers mid-segment active trains rather than only 0-second arriving trains.
     * 3. Always labeled ESTIMATED_LOCATION (never LIVE / Verified GPS).
     */
    fun getActiveTimetableTrains(
        stationMap: Map<String, Station>,
        lineFilter: String? = null,
        query: String = "",
        acOnly: Boolean = false,
        nowSeconds: Int = GeoUtils.currentSecondsOfDayIst(),
        dayIndexMon0: Int = GeoUtils.currentDayIndexIst(),
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 100
    ): List<ActiveTrain> {
        val q = query.trim().lowercase()
        val byLine = LinkedHashMap<String, MutableList<ActiveTrain>>()

        for (trip in timetable.trips) {
            if (lineFilter != null && lineFilter != "ALL" && trip.lineId != lineFilter) continue
            if (acOnly && !trip.isAc) continue
            if (!isServiceActive(trip.serviceId, dayIndexMon0)) continue
            if (trip.stopIndices.size < 2) continue

            val startDep = trip.depSeconds.first()
            val endDep = trip.depSeconds.last()
            if (endDep <= startDep) continue

            val effectiveNow = when {
                nowSeconds in startDep..endDep -> nowSeconds
                endDep >= 86400 && (nowSeconds + 86400) in startDep..endDep -> nowSeconds + 86400
                else -> continue
            }

            if (q.isNotEmpty() && !tripMatchesQuery(trip, q, stationMap)) continue

            val active = buildActiveTrain(trip, effectiveNow, stationMap, nowMs) ?: continue
            byLine.getOrPut(trip.lineId) { mutableListOf() }.add(active)
        }

        // Within each line, prioritize mid-segment moving trains (variety of progress bars) & AC/Fast
        val sortedBuckets = byLine.values.map { list ->
            list.sortedWith(
                compareBy<ActiveTrain> {
                    if (it.segmentProgress in 0.08f..0.90f) 0 else 1
                }.thenByDescending { it.isAc }
                    .thenBy { abs(it.segmentProgress - 0.5f) }
            )
        }

        // Round-robin interleave across WR, CR, HR, TH, PL so every line shows on map & list!
        val interleaved = ArrayList<ActiveTrain>(limit)
        val maxLen = sortedBuckets.maxOfOrNull { it.size } ?: 0
        var i = 0
        while (i < maxLen && interleaved.size < limit) {
            for (bucket in sortedBuckets) {
                if (i < bucket.size && interleaved.size < limit) {
                    interleaved.add(bucket[i])
                }
            }
            i++
        }
        return interleaved
    }

    /**
     * Builds the complete station-by-station running-status timeline for the 4th-reference-image
     * Train Running Status screen, optionally updated with validated Community GPS pings!
     */
    fun getTrainRunningStatus(
        trainNumber: String,
        lineId: String,
        stationMap: Map<String, Station>,
        communityPings: List<CommunityGpsPing> = emptyList(),
        nowSeconds: Int = GeoUtils.currentSecondsOfDayIst(),
        dayIndexMon0: Int = GeoUtils.currentDayIndexIst(),
        nowMs: Long = System.currentTimeMillis()
    ): TrainRunningStatus? {
        val trip = timetable.trips.firstOrNull {
            it.trainNumber == trainNumber && it.lineId == lineId && isServiceActive(it.serviceId, dayIndexMon0)
        } ?: timetable.trips.firstOrNull {
            it.trainNumber == trainNumber && it.lineId == lineId
        } ?: return null

        val stopStations = trip.stopIndices.toList().mapNotNull { idx ->
            timetable.stopIds.getOrNull(idx)?.let { stationMap[it] }
        }
        if (stopStations.size < 2 || stopStations.size != trip.stopIndices.size) return null

        val startDep = trip.depSeconds.first()
        val endDep = trip.depSeconds.last()
        val effectiveNow = when {
            nowSeconds in startDep..endDep -> nowSeconds
            endDep >= 86400 && (nowSeconds + 86400) in startDep..endDep -> nowSeconds + 86400
            nowSeconds < startDep -> startDep // upcoming
            else -> endDep // completed
        }

        // Default timetable segment index & progress
        var segIdx = 0
        var segProgress = 0f
        when {
            effectiveNow <= startDep -> {
                segIdx = 0
                segProgress = 0f
            }
            effectiveNow >= endDep -> {
                segIdx = trip.stopIndices.size - 2
                segProgress = 1f
            }
            else -> {
                for (i in 0 until trip.stopIndices.size - 1) {
                    if (effectiveNow in trip.depSeconds[i]..trip.depSeconds[i + 1]) {
                        segIdx = i
                        val dur = (trip.depSeconds[i + 1] - trip.depSeconds[i]).coerceAtLeast(1)
                        segProgress = ((effectiveNow - trip.depSeconds[i]).toFloat() / dur).coerceIn(0f, 1f)
                        break
                    }
                }
            }
        }

        var trackingSource = TrackingSourceType.ESTIMATED_LOCATION
        var confidence = 45
        var contributors = 0
        var isCrossDevice = false
        var lastUpdatedMs = nowMs
        var sourceLabel = "Official PTT (${timetable.feedVersion}) • Timetable estimated"
        var delayMin: Int? = null
        var delayNote = "No live delay feed"

        // If fresh validated Community GPS pings exist for this exact train, update progression & ETA!
        val latestPing = communityPings.maxByOrNull { it.reportedAtMs }
        if (latestPing != null) {
            contributors = communityPings.map { it.sessionHash }.distinct().size
            isCrossDevice = communityPings.any { it.fromRemoteBackend }
            lastUpdatedMs = latestPing.reportedAtMs
            trackingSource = TrackingSourceType.COMMUNITY_GPS
            confidence = (64 + contributors * 8).coerceAtMost(92)
            sourceLabel = if (isCrossDevice) {
                "Cross-device Community GPS (±${latestPing.accuracyMeters.toInt()}m, $contributors contributor${if (contributors > 1) "s" else ""})"
            } else {
                "On-device Community GPS only (±${latestPing.accuracyMeters.toInt()}m — no backend configured)"
            }

            // Snap validated GPS observation to nearest stop index along THIS train's route
            val nearestIdx = stopStations.indices.minByOrNull { idx ->
                GeoUtils.haversineKm(latestPing.lat, latestPing.lon, stopStations[idx].lat, stopStations[idx].lon)
            } ?: segIdx
            val gpsSec = ((latestPing.reportedAtMs / 1000L) + 19800L).mod(86400L).toInt()
            val schedAtNearest = trip.depSeconds[nearestIdx]
            var deltaMin = (gpsSec - schedAtNearest) / 60
            if (deltaMin < -720) deltaMin += 1440
            if (deltaMin > 720) deltaMin -= 1440
            if (deltaMin in -20..180) {
                delayMin = deltaMin
                delayNote = when {
                    deltaMin <= 1 -> "On time (Community GPS)"
                    else -> "Delayed ~$deltaMin min (Community GPS)"
                }
            }
            segIdx = nearestIdx.coerceIn(0, stopStations.size - 2)
            segProgress = if (nearestIdx == stopStations.size - 1) 1f else 0.15f
        }

        val originDist = trip.distMeters10.first().toDouble()
        val totalDistKm = abs(trip.distMeters10.last() - originDist) / 100.0
        val shiftSec = (delayMin ?: 0) * 60

        val stops = stopStations.mapIndexed { idx, st ->
            val sched = trip.depSeconds[idx]
            val distKm = abs(trip.distMeters10[idx] - originDist) / 100.0
            val est = sched + shiftSec
            val isOrigin = idx == 0
            val isDest = idx == stopStations.size - 1
            val isPassed = when {
                segProgress >= 1f && idx <= segIdx + 1 -> true
                else -> idx < segIdx || (idx == segIdx && segProgress > 0.25f)
            }
            val isCurrent = (idx == segIdx && segProgress <= 0.72f) || (idx == segIdx + 1 && segProgress > 0.72f)
            val isNext = !isDest && idx == segIdx + 1 && segProgress <= 0.72f

            TrainStopStatus(
                sequence = idx + 1,
                station = st,
                distanceFromOriginKm = distKm,
                scheduledArrSec = if (isOrigin) null else sched,
                scheduledDepSec = if (isDest) null else sched,
                estimatedArrSec = if (isOrigin) null else est,
                estimatedDepSec = if (isDest) null else est,
                actualArrSec = if (!isOrigin && trackingSource == TrackingSourceType.COMMUNITY_GPS && idx == segIdx) est else null,
                actualDepSec = if (!isDest && trackingSource == TrackingSourceType.COMMUNITY_GPS && idx == segIdx) est else null,
                delayMinutes = delayMin,
                isPassed = isPassed,
                isCurrent = isCurrent,
                isNext = isNext,
                isOrigin = isOrigin,
                isDestination = isDest
            )
        }

        val prevSt = stopStations[segIdx]
        val nextSt = stopStations[(segIdx + 1).coerceAtMost(stopStations.size - 1)]
        val curSt = if (segProgress >= 0.72f) nextSt else prevSt
        val overallProgress = ((segIdx + segProgress) / (stopStations.size - 1).coerceAtLeast(1)).coerceIn(0f, 1f)

        val avgKmPerStop = totalDistKm / (trip.stopIndices.size - 1).coerceAtLeast(1)
        val isFast = avgKmPerStop > 2.35 && trip.lineId in setOf("WR", "CR")
        val dirWord = if (trip.directionId == 0) "DOWN" else "UP"
        val trainName = buildString {
            append(stopStations.first().name)
            append(" – ")
            append(stopStations.last().name)
            if (trip.isAc) append(" AC")
            append(if (isFast) " Fast" else " Slow")
            append(" Local")
        }

        val currentLabel = when {
            effectiveNow < startDep -> "Scheduled to depart ${stopStations.first().name} at ${GeoUtils.formatSecondsToTime(startDep)}"
            effectiveNow >= endDep && delayMin == null -> "Completed timetable run at ${stopStations.last().name}"
            segProgress <= 0.12f -> "At ${prevSt.name}"
            segProgress >= 0.88f -> "Arriving ${nextSt.name}"
            else -> "Between ${prevSt.name} & ${nextSt.name}"
        }

        return TrainRunningStatus(
            trainNumber = trip.trainNumber,
            trainName = trainName,
            lineId = trip.lineId,
            serviceId = trip.serviceId,
            originStation = stopStations.first(),
            destinationStation = stopStations.last(),
            directionLabel = "$dirWord → ${trip.headsign}",
            isAc = trip.isAc,
            isFast = isFast,
            currentLocationLabel = currentLabel,
            previousStation = prevSt,
            currentStation = curSt,
            nextStation = nextSt,
            currentStopIndex = segIdx,
            segmentProgress = segProgress,
            overallProgress = overallProgress,
            totalDistanceKm = totalDistKm,
            delayMinutes = delayMin,
            delayNote = delayNote,
            trackingSource = trackingSource,
            confidencePercent = confidence,
            communityContributors = contributors,
            isCrossDeviceShared = isCrossDevice,
            lastUpdatedMs = lastUpdatedMs,
            sourceLabel = sourceLabel,
            stops = stops
        )
    }

    private fun buildActiveTrain(
        trip: CompactTrip,
        effectiveNow: Int,
        stationMap: Map<String, Station>,
        nowMs: Long
    ): ActiveTrain? {
        var segIdx = 0
        for (i in 0 until trip.stopIndices.size - 1) {
            if (effectiveNow in trip.depSeconds[i]..trip.depSeconds[i + 1]) {
                segIdx = i
                break
            }
        }
        val originId = timetable.stopIds.getOrNull(trip.stopIndices.first()) ?: return null
        val prevId = timetable.stopIds.getOrNull(trip.stopIndices[segIdx]) ?: return null
        val nextId = timetable.stopIds.getOrNull(trip.stopIndices[segIdx + 1]) ?: return null
        val originName = stationMap[originId]?.name ?: originId
        val prevStation = stationMap[prevId] ?: return null
        val nextStation = stationMap[nextId] ?: return null

        val segStart = trip.depSeconds[segIdx]
        val segEnd = trip.depSeconds[segIdx + 1]
        val segDur = (segEnd - segStart).coerceAtLeast(1)
        val progress = ((effectiveNow - segStart).toFloat() / segDur.toFloat()).coerceIn(0f, 1f)
        val overallProgress = ((segIdx + progress) / (trip.stopIndices.size - 1).coerceAtLeast(1)).coerceIn(0f, 1f)

        val interpLat = prevStation.lat + (nextStation.lat - prevStation.lat) * progress
        val interpLon = prevStation.lon + (nextStation.lon - prevStation.lon) * progress
        val currentStation = if (progress >= 0.72f) nextStation else prevStation

        val totalKm = if (trip.distMeters10.size > 1) {
            abs(trip.distMeters10.last() - trip.distMeters10.first()) / 100.0
        } else 0.0
        val avgKmPerStop = totalKm / (trip.stopIndices.size - 1).coerceAtLeast(1)
        val isFast = avgKmPerStop > 2.35 && trip.lineId in setOf("WR", "CR")
        val dirPrefix = if (trip.directionId == 0) "DOWN" else "UP"

        return ActiveTrain(
            trainNumber = trip.trainNumber,
            lineId = trip.lineId,
            originName = originName,
            directionLabel = "$dirPrefix → ${trip.headsign}",
            headsign = trip.headsign,
            isAc = trip.isAc,
            isFast = isFast,
            previousStation = prevStation,
            currentStation = currentStation,
            nextStation = nextStation,
            segmentProgress = progress,
            overallProgress = overallProgress,
            lat = interpLat,
            lon = interpLon,
            etaNextSeconds = segEnd,
            delayMinutes = null,
            delayNote = "No live delay feed",
            trackingSource = TrackingSourceType.ESTIMATED_LOCATION,
            confidencePercent = 45,
            communityContributors = 0,
            isCrossDeviceShared = false,
            lastUpdatedMs = nowMs,
            sourceLabel = "Official PTT (${timetable.feedVersion}) • Estimated"
        )
    }

    private fun tripMatchesQuery(trip: CompactTrip, q: String, stationMap: Map<String, Station>): Boolean {
        if (trip.trainNumber.lowercase().contains(q) ||
            trip.headsign.lowercase().contains(q) ||
            trip.lineId.lowercase().contains(q)
        ) return true
        return trip.stopIndices.any { sIdx ->
            val stId = timetable.stopIds.getOrNull(sIdx)
            val st = stId?.let { stationMap[it] }
            st != null && (st.name.lowercase().contains(q) || st.code.lowercase().contains(q))
        }
    }

    fun getUpcomingDeparturesFromStation(
        stationId: String,
        lineFilter: String? = null,
        acOnly: Boolean = false,
        nowSeconds: Int = GeoUtils.currentSecondsOfDayIst(),
        dayIndexMon0: Int = GeoUtils.currentDayIndexIst(),
        limit: Int = 20
    ): List<TrainDeparture> {
        val sIdx = timetable.stopToIndex[stationId] ?: return emptyList()
        val tripIndices = timetable.tripsByStop[sIdx]
        val results = ArrayList<TrainDeparture>()

        for (tIdx in tripIndices) {
            val trip = timetable.trips[tIdx]
            if (lineFilter != null && trip.lineId != lineFilter) continue
            if (acOnly && !trip.isAc) continue
            if (!isServiceActive(trip.serviceId, dayIndexMon0)) continue

            val pos = trip.stopIndices.indexOf(sIdx)
            if (pos < 0 || pos >= trip.stopIndices.size - 1) continue

            val dep = trip.depSeconds[pos]
            val delta = wrappedForwardDelta(nowSeconds, dep)
            if (delta > 6 * 3600) continue

            val avgKmPerStop = if (trip.distMeters10.size > 1) {
                val totalKm = abs(trip.distMeters10.last() - trip.distMeters10.first()) / 100.0
                totalKm / (trip.stopIndices.size - 1)
            } else 1.5

            results.add(
                TrainDeparture(
                    trainNumber = trip.trainNumber,
                    lineId = trip.lineId,
                    routeId = trip.routeId,
                    serviceId = trip.serviceId,
                    isAc = trip.isAc,
                    directionId = trip.directionId,
                    headsign = trip.headsign,
                    departureSeconds = dep,
                    totalStops = trip.stopIndices.size,
                    stopSequence = pos + 1,
                    isFast = avgKmPerStop > 2.35 && trip.lineId in setOf("WR", "CR"),
                    status = LiveStatus.TIMETABLE_BASED,
                    sourceLabel = "Official PTT (${timetable.feedVersion}) • No live GPS feed"
                )
            )
        }

        return results
            .sortedBy { wrappedForwardDelta(nowSeconds, it.departureSeconds) }
            .take(limit)
    }

    fun getDirectTrainsBetween(
        fromStationId: String,
        toStationId: String,
        lineFilter: String? = null,
        acOnly: Boolean = false,
        nowSeconds: Int = GeoUtils.currentSecondsOfDayIst(),
        dayIndexMon0: Int = GeoUtils.currentDayIndexIst(),
        limit: Int = 8
    ): List<TrainDeparture> {
        val fromIdx = timetable.stopToIndex[fromStationId] ?: return emptyList()
        val toIdx = timetable.stopToIndex[toStationId] ?: return emptyList()
        val tripIndices = timetable.tripsByStop[fromIdx]
        val results = ArrayList<TrainDeparture>()

        for (tIdx in tripIndices) {
            val trip = timetable.trips[tIdx]
            if (lineFilter != null && trip.lineId != lineFilter) continue
            if (acOnly && !trip.isAc) continue
            if (!isServiceActive(trip.serviceId, dayIndexMon0)) continue

            val fPos = trip.stopIndices.indexOf(fromIdx)
            val tPos = trip.stopIndices.indexOf(toIdx)
            if (fPos < 0 || tPos <= fPos) continue

            val dep = trip.depSeconds[fPos]
            val arr = trip.depSeconds[tPos]
            val distKm = abs(trip.distMeters10[tPos] - trip.distMeters10[fPos]) / 100.0
            val stopsBetween = tPos - fPos
            val isFast = distKm > 6.0 && (distKm / stopsBetween.coerceAtLeast(1)) > 2.4 && trip.lineId in setOf("WR", "CR")

            results.add(
                TrainDeparture(
                    trainNumber = trip.trainNumber,
                    lineId = trip.lineId,
                    routeId = trip.routeId,
                    serviceId = trip.serviceId,
                    isAc = trip.isAc,
                    directionId = trip.directionId,
                    headsign = trip.headsign,
                    departureSeconds = dep,
                    arrivalAtTargetSeconds = arr,
                    totalStops = stopsBetween + 1,
                    stopSequence = fPos + 1,
                    distanceToTargetKm = distKm,
                    isFast = isFast,
                    status = LiveStatus.TIMETABLE_BASED,
                    sourceLabel = "Official PTT (${timetable.feedVersion})"
                )
            )
        }

        return results
            .sortedBy { wrappedForwardDelta(nowSeconds, it.departureSeconds) }
            .take(limit)
    }

    fun getTripCount(): Int = timetable.trips.size
    fun getFeedVersion(): String = timetable.feedVersion

    private fun wrappedForwardDelta(nowSec: Int, depSec: Int): Int {
        var diff = depSec - nowSec
        if (diff < -120) diff += 86400
        return diff
    }
}
