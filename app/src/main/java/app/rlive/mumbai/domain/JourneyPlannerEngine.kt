package app.rlive.mumbai.domain

import app.rlive.mumbai.core.model.Interchange
import app.rlive.mumbai.core.model.JourneyLeg
import app.rlive.mumbai.core.model.JourneyOption
import app.rlive.mumbai.core.model.LiveStatus
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TransitLine
import app.rlive.mumbai.core.util.GeoUtils
import java.util.PriorityQueue
import kotlin.math.ceil

class JourneyPlannerEngine(
    private val stations: List<Station>,
    private val lines: List<TransitLine>,
    private val interchanges: List<Interchange>,
    private val timetableEngine: TimetableEngine?,
    private val fareCalculator: FareCalculator
) {
    private val stationMap = stations.associateBy { it.id }
    private val lineMap = lines.associateBy { it.id }

    private data class Edge(
        val toId: String,
        val lineId: String,
        val isWalk: Boolean,
        val distKm: Double,
        val minutes: Double,
        val note: String? = null
    )

    private data class NodeKey(val stationId: String, val lineId: String)

    private data class State(
        val key: NodeKey,
        val costMinutes: Double,
        val transfers: Int,
        val path: List<Step>
    ) : Comparable<State> {
        override fun compareTo(other: State): Int = this.costMinutes.compareTo(other.costMinutes)
    }

    private data class Step(
        val fromId: String,
        val toId: String,
        val lineId: String,
        val isWalk: Boolean,
        val distKm: Double,
        val minutes: Double,
        val note: String?
    )

    private val adjacency: Map<String, List<Edge>> = buildGraph()

    private fun buildGraph(): Map<String, List<Edge>> {
        val adj = HashMap<String, MutableList<Edge>>()
        fun add(from: String, edge: Edge) {
            adj.getOrPut(from) { mutableListOf() }.add(edge)
        }

        for (line in lines) {
            val speedKmPerMin = line.avgSpeedKmh / 60.0
            for (seg in line.segments) {
                for (i in 0 until seg.size - 1) {
                    val a = stationMap[seg[i]] ?: continue
                    val b = stationMap[seg[i + 1]] ?: continue
                    // Track factor ~1.12x great-circle between consecutive stations
                    val dist = (GeoUtils.haversineKm(a.lat, a.lon, b.lat, b.lon) * 1.12).coerceAtLeast(0.6)
                    val mins = (dist / speedKmPerMin) + 0.65 // stop dwell time
                    add(a.id, Edge(b.id, line.id, false, dist, mins))
                    add(b.id, Edge(a.id, line.id, false, dist, mins))
                }
            }
        }

        for (ic in interchanges) {
            val a = stationMap[ic.fromId] ?: continue
            val b = stationMap[ic.toId] ?: continue
            val dist = GeoUtils.haversineKm(a.lat, a.lon, b.lat, b.lon)
            add(ic.fromId, Edge(ic.toId, "WALK", true, dist, ic.walkMin.toDouble(), ic.note))
            add(ic.toId, Edge(ic.fromId, "WALK", true, dist, ic.walkMin.toDouble(), ic.note))
        }
        return adj
    }

    fun findRoutes(
        fromStationId: String,
        toStationId: String,
        acOnly: Boolean = false,
        maxOptions: Int = 3
    ): List<JourneyOption> {
        if (fromStationId == toStationId) return emptyList()
        if (fromStationId !in stationMap || toStationId !in stationMap) return emptyList()

        val options = mutableListOf<JourneyOption>()
        val seenSignatures = mutableSetOf<String>()

        // 1. Fastest weighted route (small transfer penalty)
        runDijkstra(fromStationId, toStationId, transferPenalty = 6.0, metroBias = 1.0)?.let {
            val opt = buildJourneyOption(it, "Fastest Route", acOnly)
            if (seenSignatures.add(routeSignature(opt))) options.add(opt)
        }

        // 2. Fewest transfers route (high transfer penalty)
        runDijkstra(fromStationId, toStationId, transferPenalty = 24.0, metroBias = 1.0)?.let {
            val opt = buildJourneyOption(it, "Fewest Transfers", acOnly)
            if (seenSignatures.add(routeSignature(opt))) options.add(opt)
        }

        // 3. Metro-preferred alternative (when helpful across city)
        runDijkstra(fromStationId, toStationId, transferPenalty = 4.0, metroBias = 0.65)?.let {
            val opt = buildJourneyOption(it, "Metro-Friendly", acOnly)
            if (seenSignatures.add(routeSignature(opt))) options.add(opt)
        }

        return options
            .sortedWith(compareBy<JourneyOption> { it.transferCount }.thenBy { it.totalDurationMin })
            .take(maxOptions)
    }

    private fun runDijkstra(
        startId: String,
        goalId: String,
        transferPenalty: Double,
        metroBias: Double
    ): List<Step>? {
        val pq = PriorityQueue<State>()
        val best = HashMap<NodeKey, Double>()

        val startKey = NodeKey(startId, "START")
        pq.add(State(startKey, 0.0, 0, emptyList()))
        best[startKey] = 0.0

        while (pq.isNotEmpty()) {
            val cur = pq.poll() ?: break
            if (cur.costMinutes > (best[cur.key] ?: Double.MAX_VALUE) + 1e-6) continue
            if (cur.key.stationId == goalId && cur.path.isNotEmpty()) {
                return cur.path
            }

            val edges = adjacency[cur.key.stationId] ?: continue
            for (edge in edges) {
                val isLineSwitch = !edge.isWalk &&
                    cur.key.lineId != "START" &&
                    cur.key.lineId != "WALK" &&
                    cur.key.lineId != edge.lineId
                val extra = if (isLineSwitch) transferPenalty else 0.0
                val bias = if (!edge.isWalk && lineMap[edge.lineId]?.network == "METRO") metroBias else 1.0
                val stepCost = edge.minutes * bias + extra
                val nextKey = NodeKey(edge.toId, edge.lineId)
                val nextCost = cur.costMinutes + stepCost

                if (nextCost < (best[nextKey] ?: Double.MAX_VALUE)) {
                    best[nextKey] = nextCost
                    val nextTransfers = cur.transfers + if (isLineSwitch || edge.isWalk) 1 else 0
                    pq.add(
                        State(
                            key = nextKey,
                            costMinutes = nextCost,
                            transfers = nextTransfers,
                            path = cur.path + Step(
                                fromId = cur.key.stationId,
                                toId = edge.toId,
                                lineId = edge.lineId,
                                isWalk = edge.isWalk,
                                distKm = edge.distKm,
                                minutes = edge.minutes,
                                note = edge.note
                            )
                        )
                    )
                }
            }
        }
        return null
    }

    private fun buildJourneyOption(steps: List<Step>, label: String, acOnly: Boolean): JourneyOption {
        val grouped = mutableListOf<MutableList<Step>>()
        for (st in steps) {
            val last = grouped.lastOrNull()
            if (last != null && last.first().lineId == st.lineId && last.first().isWalk == st.isWalk) {
                last.add(st)
            } else {
                grouped.add(mutableListOf(st))
            }
        }

        val legs = mutableListOf<JourneyLeg>()
        var hasTimetableLeg = false
        var hasMetroLeg = false
        var hasSuburbanLeg = false
        var totalKm = 0.0
        var totalMin = 0

        for (grp in grouped) {
            val first = grp.first()
            val last = grp.last()
            val fromSt = stationMap[first.fromId] ?: continue
            val toSt = stationMap[last.toId] ?: continue
            val midStations = grp.dropLast(1).mapNotNull { stationMap[it.toId] }
            val legKm = grp.sumOf { it.distKm }
            var legMin = ceil(grp.sumOf { it.minutes }).toInt().coerceAtLeast(1)
            val isWalk = first.isWalk
            val network = lineMap[first.lineId]?.network

            val departures = if (!isWalk && network == "SUBURBAN") {
                hasSuburbanLeg = true
                timetableEngine?.getDirectTrainsBetween(
                    fromStationId = fromSt.id,
                    toStationId = toSt.id,
                    lineFilter = first.lineId,
                    acOnly = acOnly,
                    limit = 5
                ).orEmpty()
            } else {
                if (!isWalk && network == "METRO") hasMetroLeg = true
                emptyList()
            }

            if (departures.isNotEmpty()) {
                hasTimetableLeg = true
                val firstDep = departures.first()
                if (firstDep.arrivalAtTargetSeconds != null) {
                    val ttMin = ((firstDep.arrivalAtTargetSeconds - firstDep.departureSeconds + 86400) % 86400) / 60
                    if (ttMin in 1..240) legMin = ttMin
                }
            }

            totalKm += legKm
            totalMin += legMin

            legs.add(
                JourneyLeg(
                    lineId = first.lineId,
                    isWalkTransfer = isWalk,
                    fromStation = fromSt,
                    toStation = toSt,
                    intermediateStations = midStations,
                    distanceKm = legKm,
                    estimatedMinutes = legMin,
                    transferNote = first.note,
                    upcomingDepartures = departures,
                    status = when {
                        isWalk -> LiveStatus.ESTIMATED
                        departures.isNotEmpty() -> LiveStatus.TIMETABLE_BASED
                        else -> LiveStatus.ESTIMATED
                    }
                )
            )
        }

        val transferCount = (legs.count { !it.isWalkTransfer } - 1).coerceAtLeast(0)
        val fare = if (hasSuburbanLeg) {
            fareCalculator.estimateSuburbanFare(totalKm, includesMetro = hasMetroLeg)
        } else {
            fareCalculator.estimateMetroOnlyFare(totalKm)
        }

        val overallStatus = if (hasTimetableLeg && !hasMetroLeg) LiveStatus.TIMETABLE_BASED else LiveStatus.ESTIMATED
        val source = when {
            hasTimetableLeg && hasMetroLeg -> "Suburban official PTT + Metro distance estimate"
            hasTimetableLeg -> "Official public timetable (${timetableEngine?.getFeedVersion() ?: "offline"})"
            else -> "Verified OSM station topology & reference headway estimate"
        }

        return JourneyOption(
            id = legs.joinToString("-") { "${it.lineId}:${it.fromStation.id}>${it.toStation.id}" },
            label = label,
            legs = legs,
            totalDistanceKm = totalKm,
            totalDurationMin = totalMin,
            transferCount = transferCount,
            fareEstimate = fare,
            status = overallStatus,
            statusSource = source
        )
    }

    private fun routeSignature(option: JourneyOption): String =
        option.legs.filter { !it.isWalkTransfer }.joinToString("|") { it.lineId + ":" + it.fromStation.id + ">" + it.toStation.id }
}
