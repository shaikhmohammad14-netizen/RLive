package app.rlive.mumbai.domain

import app.rlive.mumbai.core.model.ActiveTrain
import app.rlive.mumbai.core.model.LiveStatus
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TrackingSourceType
import app.rlive.mumbai.core.model.TrainDeparture
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.data.local.CompactTimetable
import kotlin.math.abs

class TimetableEngine(private val timetable: CompactTimetable) {

    fun isServiceActive(serviceId: String, dayIndexMon0: Int): Boolean {
        val days = timetable.services[serviceId] ?: return true
        return dayIndexMon0 in days.indices && days[dayIndexMon0] == 1
    }

    /**
     * Method C of hybrid tracking: computes active train positions strictly by interpolating
     * official public GTFS timetable segments between real consecutive OSM station coordinates.
     * Always labeled TrackingSourceType.ESTIMATED_LOCATION — NEVER Verified GPS!
     */
    fun getActiveTimetableTrains(
        stationMap: Map<String, Station>,
        lineFilter: String? = null,
        query: String = "",
        acOnly: Boolean = false,
        nowSeconds: Int = GeoUtils.currentSecondsOfDayIst(),
        dayIndexMon0: Int = GeoUtils.currentDayIndexIst(),
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 60
    ): List<ActiveTrain> {
        val q = query.trim().lowercase()
        val results = ArrayList<ActiveTrain>()

        for (trip in timetable.trips) {
            if (lineFilter != null && lineFilter != "ALL" && trip.lineId != lineFilter) continue
            if (acOnly && !trip.isAc) continue
            if (!isServiceActive(trip.serviceId, dayIndexMon0)) continue
            if (trip.stopIndices.size < 2) continue

            val startDep = trip.depSeconds.first()
            val endDep = trip.depSeconds.last()
            if (endDep <= startDep) continue

            // Handle trips wrapping past midnight cleanly
            val effectiveNow = when {
                nowSeconds in startDep..endDep -> nowSeconds
                endDep >= 86400 && (nowSeconds + 86400) in startDep..endDep -> nowSeconds + 86400
                else -> continue
            }

            if (q.isNotEmpty()) {
                val matchesTrip = trip.trainNumber.lowercase().contains(q) ||
                    trip.headsign.lowercase().contains(q) ||
                    trip.lineId.lowercase().contains(q)
                if (!matchesTrip) {
                    val matchesStop = trip.stopIndices.any { sIdx ->
                        val stId = timetable.stopIds.getOrNull(sIdx)
                        val st = stId?.let { stationMap[it] }
                        st != null && (st.name.lowercase().contains(q) || st.code.lowercase().contains(q))
                    }
                    if (!matchesStop) continue
                }
            }

            // Locate current segment [i, i+1]
            var segIdx = 0
            for (i in 0 until trip.stopIndices.size - 1) {
                if (effectiveNow >= trip.depSeconds[i] && effectiveNow <= trip.depSeconds[i + 1]) {
                    segIdx = i
                    break
                }
            }

            val prevId = timetable.stopIds.getOrNull(trip.stopIndices[segIdx]) ?: continue
            val nextId = timetable.stopIds.getOrNull(trip.stopIndices[segIdx + 1]) ?: continue
            val prevStation = stationMap[prevId] ?: continue
            val nextStation = stationMap[nextId] ?: continue

            val segStart = trip.depSeconds[segIdx]
            val segEnd = trip.depSeconds[segIdx + 1]
            val segDur = (segEnd - segStart).coerceAtLeast(1)
            val progress = ((effectiveNow - segStart).toFloat() / segDur.toFloat()).coerceIn(0f, 1f)

            val interpLat = prevStation.lat + (nextStation.lat - prevStation.lat) * progress
            val interpLon = prevStation.lon + (nextStation.lon - prevStation.lon) * progress
            val currentStation = if (progress >= 0.72f) nextStation else prevStation

            val totalKm = if (trip.distMeters10.size > 1) {
                abs(trip.distMeters10.last() - trip.distMeters10.first()) / 100.0
            } else 0.0
            val avgKmPerStop = totalKm / (trip.stopIndices.size - 1).coerceAtLeast(1)
            val isFast = avgKmPerStop > 2.35 && trip.lineId in setOf("WR", "CR")
            val dirPrefix = if (trip.directionId == 0) "DOWN" else "UP"

            results.add(
                ActiveTrain(
                    trainNumber = trip.trainNumber,
                    lineId = trip.lineId,
                    directionLabel = "$dirPrefix → ${trip.headsign}",
                    headsign = trip.headsign,
                    isAc = trip.isAc,
                    isFast = isFast,
                    previousStation = prevStation,
                    currentStation = currentStation,
                    nextStation = nextStation,
                    segmentProgress = progress,
                    lat = interpLat,
                    lon = interpLon,
                    etaNextSeconds = segEnd,
                    delayMinutes = null,
                    delayNote = "No live delay feed",
                    trackingSource = TrackingSourceType.ESTIMATED_LOCATION,
                    confidencePercent = 45,
                    communityContributors = 0,
                    lastUpdatedMs = nowMs,
                    sourceLabel = "Official PTT (${timetable.feedVersion}) • Interpolated"
                )
            )
        }

        // Prioritize fast/AC locals and distribute evenly across lines when showing ALL
        return results
            .sortedWith(
                compareBy<ActiveTrain> { it.lineId }
                    .thenBy { abs(it.etaNextSeconds - nowSeconds) }
            )
            .take(limit)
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
