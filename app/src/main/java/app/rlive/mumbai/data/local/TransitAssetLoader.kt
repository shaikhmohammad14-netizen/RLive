package app.rlive.mumbai.data.local

import android.content.Context
import app.rlive.mumbai.core.model.FareTableAsset
import app.rlive.mumbai.core.model.Interchange
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TransitLine
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

@Serializable
data class CalendarAsset(
    val feedVersion: String,
    val services: Map<String, ServiceEntry>
)

@Serializable
data class ServiceEntry(
    val days: List<Int>,
    val start: String,
    val end: String
)

data class CompactTrip(
    val trainNumber: String,
    val routeId: String,
    val lineId: String,
    val serviceId: String,
    val directionId: Int,
    val isAc: Boolean,
    val headsign: String,
    val stopIndices: IntArray,
    val depSeconds: IntArray,
    val distMeters10: IntArray // shape_dist_traveled * 100 (i.e. 0.01 km units)
)

data class CompactTimetable(
    val feedVersion: String,
    val stopIds: List<String>,
    val stopToIndex: Map<String, Int>,
    val services: Map<String, List<Int>>,
    val trips: List<CompactTrip>,
    val tripsByStop: Array<IntArray>
)

class TransitAssetLoader(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    fun loadStations(): List<Station> {
        val text = context.assets.open("stations.json").bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }

    fun loadLines(): List<TransitLine> {
        val text = context.assets.open("lines.json").bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }

    fun loadInterchanges(): List<Interchange> {
        val text = context.assets.open("interchanges.json").bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }

    fun loadFares(): FareTableAsset {
        val text = context.assets.open("fares.json").bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }

    fun loadCalendar(): CalendarAsset {
        val text = context.assets.open("calendar.json").bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }

    fun loadCompactTimetable(): CompactTimetable {
        val cal = loadCalendar()
        var stopIds: List<String> = emptyList()
        var routeIds: List<String> = emptyList()
        var serviceIds: List<String> = emptyList()
        val trips = ArrayList<CompactTrip>(3400)

        context.assets.open("gtfs_compact.bin").use { raw ->
            GZIPInputStream(raw).use { gz ->
                BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).use { reader ->
                    var line = reader.readLine()
                    while (line != null) {
                        when {
                            line.startsWith("S:") -> stopIds = line.substring(2).split(",")
                            line.startsWith("R:") -> routeIds = line.substring(2).split(",")
                            line.startsWith("V:") -> serviceIds = line.substring(2).split(",")
                            line.isNotBlank() -> {
                                val parts = line.split("|")
                                if (parts.size >= 7) {
                                    val tno = parts[0]
                                    val rid = routeIds.getOrElse(parts[1].toInt()) { "CR_CENTRAL" }
                                    val svid = serviceIds.getOrElse(parts[2].toInt()) { "DAILY" }
                                    val dir = parts[3].toInt()
                                    val isAc = parts[4] == "1"
                                    val headsign = parts[5]
                                    val stopsTokens = parts[6].split(",")
                                    val n = stopsTokens.size
                                    val sArr = IntArray(n)
                                    val dArr = IntArray(n)
                                    val distArr = IntArray(n)
                                    for (i in 0 until n) {
                                        val tok = stopsTokens[i]
                                        val c1 = tok.indexOf(':')
                                        val c2 = tok.indexOf(':', c1 + 1)
                                        sArr[i] = tok.substring(0, c1).toInt()
                                        dArr[i] = tok.substring(c1 + 1, c2).toInt()
                                        distArr[i] = tok.substring(c2 + 1).toInt()
                                    }
                                    trips.add(
                                        CompactTrip(
                                            trainNumber = tno,
                                            routeId = rid,
                                            lineId = routeToLine(rid),
                                            serviceId = svid,
                                            directionId = dir,
                                            isAc = isAc,
                                            headsign = headsign,
                                            stopIndices = sArr,
                                            depSeconds = dArr,
                                            distMeters10 = distArr
                                        )
                                    )
                                }
                            }
                        }
                        line = reader.readLine()
                    }
                }
            }
        }

        val stopToIndex = HashMap<String, Int>(stopIds.size * 2)
        stopIds.forEachIndexed { idx, sid -> stopToIndex[sid] = idx }

        val buckets = Array(stopIds.size) { ArrayList<Int>() }
        trips.forEachIndexed { tIdx, trip ->
            for (sIdx in trip.stopIndices) {
                if (sIdx in buckets.indices) {
                    buckets[sIdx].add(tIdx)
                }
            }
        }
        val tripsByStop = Array(buckets.size) { i -> buckets[i].toIntArray() }
        val serviceMap = cal.services.mapValues { it.value.days }

        return CompactTimetable(
            feedVersion = cal.feedVersion,
            stopIds = stopIds,
            stopToIndex = stopToIndex,
            services = serviceMap,
            trips = trips,
            tripsByStop = tripsByStop
        )
    }

    private fun routeToLine(routeId: String): String = when {
        routeId.startsWith("WR_WESTERN") -> "WR"
        routeId.startsWith("CR_CENTRAL") -> "CR"
        routeId.startsWith("CR_HARBOUR") -> "HR"
        routeId.startsWith("CR_TRANSHARBOUR") -> "TH"
        routeId.startsWith("CR_PORT") -> "PL"
        else -> "CR"
    }
}
