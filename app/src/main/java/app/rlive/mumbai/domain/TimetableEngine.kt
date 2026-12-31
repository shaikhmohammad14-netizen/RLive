package app.rlive.mumbai.domain

import app.rlive.mumbai.core.model.LiveStatus
import app.rlive.mumbai.core.model.TrainDeparture
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.data.local.CompactTimetable
import kotlin.math.abs

class TimetableEngine(private val timetable: CompactTimetable) {

    fun isServiceActive(serviceId: String, dayIndexMon0: Int): Boolean {
        val days = timetable.services[serviceId] ?: return true
        return dayIndexMon0 in days.indices && days[dayIndexMon0] == 1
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
            if (pos < 0 || pos >= trip.stopIndices.size - 1) continue // exclude terminating arrival

            val dep = trip.depSeconds[pos]
            val delta = wrappedForwardDelta(nowSeconds, dep)
            if (delta > 6 * 3600) continue // next 6 hours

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
