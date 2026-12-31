package app.rlive.mumbai

import app.rlive.mumbai.core.model.AppLanguage
import app.rlive.mumbai.core.model.AppTheme
import app.rlive.mumbai.core.model.CommunityGpsPing
import app.rlive.mumbai.core.model.DepthLevel
import app.rlive.mumbai.core.model.FareSlab
import app.rlive.mumbai.core.model.FareTableAsset
import app.rlive.mumbai.core.model.GradientIntensity
import app.rlive.mumbai.core.model.Interchange
import app.rlive.mumbai.core.model.LiveStatus
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.model.TrackingSourceType
import app.rlive.mumbai.core.model.TransitLine
import app.rlive.mumbai.core.util.GeoUtils
import app.rlive.mumbai.data.local.CalendarAsset
import app.rlive.mumbai.data.local.CompactTimetable
import app.rlive.mumbai.data.local.CompactTrip
import app.rlive.mumbai.data.remote.CommunityTrackingBackend
import app.rlive.mumbai.data.tracking.HybridTrackingEngine
import app.rlive.mumbai.domain.FareCalculator
import app.rlive.mumbai.domain.JourneyPlannerEngine
import app.rlive.mumbai.domain.TimetableEngine
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

class RLiveDomainTests {

    private val json = Json { ignoreUnknownKeys = true }

    private val sampleFares = FareTableAsset(
        source = "CC 24/2025",
        slabs = listOf(
            FareSlab(1, 10, 4, 23, 29),
            FareSlab(11, 15, 5, 32, 37),
            FareSlab(16, 20, 6, 50, 56),
            FareSlab(21, 35, 9, 72, 80)
        ),
        metroNote = "Metro note"
    )

    @Test
    fun twelveHourTimeFormattingEverywhere() {
        assertEquals("4:47 PM", GeoUtils.formatSecondsToTime(16 * 3600 + 47 * 60))
        assertEquals("6:30 AM", GeoUtils.formatSecondsToTime(6 * 3600 + 30 * 60))
        assertEquals("12:15 AM", GeoUtils.formatSecondsToTime(15 * 60))
        assertEquals("12:00 PM", GeoUtils.formatSecondsToTime(12 * 3600))
        assertEquals("11:59 PM", GeoUtils.formatSecondsToTime(23 * 3600 + 59 * 60))

        assertEquals("5:30 AM", GeoUtils.formatTime24To12("05:30"))
        assertEquals("11:25 PM", GeoUtils.formatTime24To12("23:25"))
        assertEquals("12:15 AM", GeoUtils.formatTime24To12("00:15"))

        val ts = GeoUtils.formatTimestamp(1_798_715_820_000L) // 2026-12-31T11:17:00Z = 4:47 PM IST
        assertTrue("Expected AM/PM timestamp, got: $ts", ts.contains("AM") || ts.contains("PM"))
        assertFalse("Should not contain 24h 16:47, got: $ts", ts.contains("16:47"))
    }

    @Test
    fun fareRoundingFollowsOfficialRules() {
        val calc = FareCalculator(sampleFares)
        assertEquals(5, calc.estimateSuburbanFare(5.0).secondClassRs)
        assertEquals(10, calc.estimateSuburbanFare(15.0).secondClassRs)
        assertEquals(25, calc.estimateSuburbanFare(10.0).firstClassRs)
        assertEquals(35, calc.estimateSuburbanFare(10.0).acClassRs)
        assertEquals(LiveStatus.DATA_UNAVAILABLE, calc.estimateSuburbanFare(180.0).status)
    }

    @Test
    fun realBundledAssetsBalanceAllLinesAndBuildTimeline() {
        val assetsDir = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        ).firstOrNull { it.exists() } ?: error("Could not locate assets directory")

        val stations: List<Station> = json.decodeFromString(File(assetsDir, "stations.json").readText())
        val lines: List<TransitLine> = json.decodeFromString(File(assetsDir, "lines.json").readText())
        val interchanges: List<Interchange> = json.decodeFromString(File(assetsDir, "interchanges.json").readText())
        val fares: FareTableAsset = json.decodeFromString(File(assetsDir, "fares.json").readText())
        val cal: CalendarAsset = json.decodeFromString(File(assetsDir, "calendar.json").readText())

        assertTrue(stations.size >= 190)
        assertEquals(9, lines.size)

        var stopIds: List<String> = emptyList()
        var routeIds: List<String> = emptyList()
        var serviceIds: List<String> = emptyList()
        val trips = ArrayList<CompactTrip>()
        GZIPInputStream(FileInputStream(File(assetsDir, "gtfs_compact.bin"))).use { gz ->
            BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).use { reader ->
                var ln = reader.readLine()
                while (ln != null) {
                    when {
                        ln.startsWith("S:") -> stopIds = ln.substring(2).split(",")
                        ln.startsWith("R:") -> routeIds = ln.substring(2).split(",")
                        ln.startsWith("V:") -> serviceIds = ln.substring(2).split(",")
                        ln.isNotBlank() -> {
                            val p = ln.split("|")
                            val rid = routeIds[p[1].toInt()]
                            val lineId = when {
                                rid.startsWith("WR_WESTERN") -> "WR"
                                rid.startsWith("CR_CENTRAL") -> "CR"
                                rid.startsWith("CR_HARBOUR") -> "HR"
                                rid.startsWith("CR_TRANSHARBOUR") -> "TH"
                                else -> "PL"
                            }
                            val tokens = p[6].split(",")
                            trips.add(
                                CompactTrip(
                                    trainNumber = p[0],
                                    routeId = rid,
                                    lineId = lineId,
                                    serviceId = serviceIds[p[2].toInt()],
                                    directionId = p[3].toInt(),
                                    isAc = p[4] == "1",
                                    headsign = p[5],
                                    stopIndices = IntArray(tokens.size) { tokens[it].substringBefore(':').toInt() },
                                    depSeconds = IntArray(tokens.size) { tokens[it].split(':')[1].toInt() },
                                    distMeters10 = IntArray(tokens.size) { tokens[it].split(':')[2].toInt() }
                                )
                            )
                        }
                    }
                    ln = reader.readLine()
                }
            }
        }

        val buckets = Array(stopIds.size) { ArrayList<Int>() }
        trips.forEachIndexed { idx, t -> t.stopIndices.forEach { buckets[it].add(idx) } }
        val tt = TimetableEngine(
            CompactTimetable(
                feedVersion = cal.feedVersion,
                stopIds = stopIds,
                stopToIndex = stopIds.withIndex().associate { it.value to it.index },
                services = cal.services.mapValues { it.value.days },
                trips = trips,
                tripsByStop = Array(buckets.size) { buckets[it].toIntArray() }
            )
        )
        val stationMap = stations.associateBy { it.id }

        // VERIFY FIX: Round-robin across ALL active suburban lines (no longer CR-only!)
        val activeAll = tt.getActiveTimetableTrains(
            stationMap = stationMap,
            lineFilter = "ALL",
            nowSeconds = 9 * 3600,
            dayIndexMon0 = 0,
            limit = 50
        )
        val representedLines = activeAll.map { it.lineId }.toSet()
        assertTrue("Expected WR, CR, HR, TH in top 50, got: $representedLines", representedLines.size >= 4)
        assertTrue(activeAll.all { it.trackingSource == TrackingSourceType.ESTIMATED_LOCATION })

        // Verify 4th reference image running-status timeline builder
        val sampleTrain = activeAll.first { it.lineId == "WR" }
        val status = tt.getTrainRunningStatus(
            trainNumber = sampleTrain.trainNumber,
            lineId = "WR",
            stationMap = stationMap,
            nowSeconds = 9 * 3600,
            dayIndexMon0 = 0
        )
        assertNotNull(status)
        status!!
        assertTrue(status.stops.size >= 2)
        assertNull(status.stops.first().scheduledArrSec)
        assertNull(status.stops.last().scheduledDepSec)
        assertEquals(TrackingSourceType.ESTIMATED_LOCATION, status.trackingSource)

        // Verify Community GPS updates progression & label cleanly
        val midStop = status.stops[status.stops.size / 2].station
        val ping = CommunityGpsPing(
            sessionHash = "abc123",
            lineId = "WR",
            trainNumber = sampleTrain.trainNumber,
            nearestStationId = midStop.id,
            nearestStationName = midStop.name,
            lat = midStop.lat,
            lon = midStop.lon,
            accuracyMeters = 18f,
            reportedAtMs = System.currentTimeMillis(),
            fromRemoteBackend = true
        )
        val gpsStatus = tt.getTrainRunningStatus(
            trainNumber = sampleTrain.trainNumber,
            lineId = "WR",
            stationMap = stationMap,
            communityPings = listOf(ping),
            nowSeconds = 9 * 3600,
            dayIndexMon0 = 0
        )
        assertNotNull(gpsStatus)
        assertEquals(TrackingSourceType.COMMUNITY_GPS, gpsStatus!!.trackingSource)
        assertTrue(gpsStatus.isCrossDeviceShared)

        // Verify planner & routes preserved
        val planner = JourneyPlannerEngine(stations, lines, interchanges, tt, FareCalculator(fares))
        assertEquals(0, planner.findRoutes("CCG", "VR").first().transferCount)
        assertTrue(planner.findRoutes("CSMT", "M1_VER").isNotEmpty())
        assertTrue(planner.findRoutes("M3_CFP", "M3_AJV").isNotEmpty())
        assertTrue(planner.findRoutes("CCG", "PNVL").isNotEmpty())
    }

    @Test
    fun gpsValidationAndMovementPlausibility() {
        val now = 1_700_000_000_000L
        assertTrue(HybridTrackingEngine.isValidForCommunityContribution(19.0178, 72.8432, 18f, now - 5_000L, now))
        assertFalse(HybridTrackingEngine.isValidForCommunityContribution(19.0178, 72.8432, 240f, now - 5_000L, now))
        assertFalse(HybridTrackingEngine.isValidForCommunityContribution(19.0178, 72.8432, 18f, now - 180_000L, now))
        assertFalse(HybridTrackingEngine.isValidForCommunityContribution(28.6139, 77.2090, 12f, now - 5_000L, now))

        // Realistic Mumbai fast train (~65 km/h): Dadar -> Bandra (~4.2 km in 4 min)
        assertTrue(HybridTrackingEngine.isMovementPlausible(19.0178, 72.8432, now, 19.0550, 72.8402, now + 240_000L))
        // Impossible teleport (~3,000 km/h): Churchgate -> Borivali in 40 sec
        assertFalse(HybridTrackingEngine.isMovementPlausible(18.9322, 72.8264, now, 19.2291, 72.8574, now + 40_000L))

        val backend = CommunityTrackingBackend()
        assertFalse(backend.isValidHttpsUrl(""))
        assertFalse(backend.isValidHttpsUrl("http://insecure.example.com"))
        assertTrue(backend.isValidHttpsUrl("https://rlive-sync.example.workers.dev"))
    }

    @Test
    fun themesIncludingDiscordLightAndSystemDefaultRoundTrip() {
        assertEquals(AppTheme.SYSTEM_DEFAULT, AppTheme.fromKey("system_default"))
        assertEquals(AppTheme.DISCORD_LIGHT, AppTheme.fromKey("discord_light"))
        assertEquals(AppTheme.DISCORD_DARK, AppTheme.fromKey("discord_dark"))
        assertEquals(AppTheme.LIGHT_GLASS, AppTheme.fromKey("light_glass"))
        assertEquals(AppTheme.DARK_GLASS, AppTheme.fromKey("dark_glass"))
        assertEquals(AppTheme.DISCORD_DARK, AppTheme.SYSTEM_DEFAULT.resolveEffective(true))
        assertEquals(AppTheme.DISCORD_LIGHT, AppTheme.SYSTEM_DEFAULT.resolveEffective(false))
        assertEquals(GradientIntensity.RICH, GradientIntensity.fromKey("rich"))
        assertEquals(DepthLevel.CINEMATIC, DepthLevel.fromKey("cinematic"))
        assertEquals(AppLanguage.MARATHI, AppLanguage.fromCode("mr"))
    }
}
