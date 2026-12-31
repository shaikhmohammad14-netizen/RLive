package app.rlive.mumbai

import app.rlive.mumbai.core.model.AppLanguage
import app.rlive.mumbai.core.model.AppTheme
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
import app.rlive.mumbai.data.tracking.HybridTrackingEngine
import app.rlive.mumbai.domain.FareCalculator
import app.rlive.mumbai.domain.JourneyPlannerEngine
import app.rlive.mumbai.domain.TimetableEngine
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    fun fareRoundingFollowsOfficialRules() {
        val calc = FareCalculator(sampleFares)
        assertEquals(5, calc.estimateSuburbanFare(5.0).secondClassRs)
        assertEquals(10, calc.estimateSuburbanFare(15.0).secondClassRs)
        assertEquals(25, calc.estimateSuburbanFare(10.0).firstClassRs)
        assertEquals(35, calc.estimateSuburbanFare(10.0).acClassRs)
        assertEquals(LiveStatus.DATA_UNAVAILABLE, calc.estimateSuburbanFare(180.0).status)
    }

    @Test
    fun realBundledAssetsParseRouteAndTrackActiveTrains() {
        val assetsDir = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        ).firstOrNull { it.exists() } ?: error("Could not locate assets directory")

        val stations: List<Station> = json.decodeFromString(File(assetsDir, "stations.json").readText())
        val lines: List<TransitLine> = json.decodeFromString(File(assetsDir, "lines.json").readText())
        val interchanges: List<Interchange> = json.decodeFromString(File(assetsDir, "interchanges.json").readText())
        val fares: FareTableAsset = json.decodeFromString(File(assetsDir, "fares.json").readText())
        val cal: CalendarAsset = json.decodeFromString(File(assetsDir, "calendar.json").readText())

        assertTrue("Expected >=190 stations, got ${stations.size}", stations.size >= 190)
        assertEquals(9, lines.size)
        assertTrue(interchanges.size >= 15)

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
        assertTrue("Expected >3000 real GTFS trips, got ${trips.size}", trips.size > 3000)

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

        // Hybrid Method C: Active timetable trains at 09:00 IST weekday MUST be labeled ESTIMATED_LOCATION (never Verified GPS!)
        val activeAll = tt.getActiveTimetableTrains(
            stationMap = stationMap,
            lineFilter = "ALL",
            nowSeconds = 9 * 3600,
            dayIndexMon0 = 0,
            limit = 40
        )
        assertTrue("Expected active timetable trains at 09:00 IST", activeAll.size >= 15)
        assertTrue(activeAll.all { it.trackingSource == TrackingSourceType.ESTIMATED_LOCATION })
        assertTrue(activeAll.all { HybridTrackingEngine.isWithinMumbaiRegion(it.lat, it.lon) })
        assertTrue(activeAll.all { it.segmentProgress in 0f..1f })

        // Verify line filter works for WR
        val activeWr = tt.getActiveTimetableTrains(
            stationMap = stationMap,
            lineFilter = "WR",
            nowSeconds = 9 * 3600,
            dayIndexMon0 = 0,
            limit = 20
        )
        assertTrue(activeWr.isNotEmpty())
        assertTrue(activeWr.all { it.lineId == "WR" })

        // Verify real departures at Dadar (WR)
        val deps = tt.getUpcomingDeparturesFromStation("DDR", lineFilter = "WR", nowSeconds = 9 * 3600, dayIndexMon0 = 0, limit = 10)
        assertTrue(deps.isNotEmpty())
        assertEquals(LiveStatus.TIMETABLE_BASED, deps.first().status)

        // Verify multi-line route planning
        val planner = JourneyPlannerEngine(stations, lines, interchanges, tt, FareCalculator(fares))
        assertEquals(0, planner.findRoutes("CCG", "VR").first().transferCount)
        assertTrue(planner.findRoutes("CSMT", "M1_VER").isNotEmpty())
        assertTrue(planner.findRoutes("M3_CFP", "M3_AJV").isNotEmpty())
        assertTrue(planner.findRoutes("CSMT", "PNVL").isNotEmpty())
        assertTrue(planner.findRoutes("CCG", "CCG").isEmpty())
    }

    @Test
    fun gpsValidationRejectsNoisyStaleAndOutOfMumbaiFixes() {
        val now = 1_700_000_000_000L
        // Valid Mumbai fix (Dadar)
        assertTrue(HybridTrackingEngine.isValidForCommunityContribution(19.0178, 72.8432, 18f, now - 5_000L, now))
        // Too noisy (>150m)
        assertFalse(HybridTrackingEngine.isValidForCommunityContribution(19.0178, 72.8432, 240f, now - 5_000L, now))
        // Stale fix (>120s old)
        assertFalse(HybridTrackingEngine.isValidForCommunityContribution(19.0178, 72.8432, 18f, now - 180_000L, now))
        // Outside Mumbai region (New Delhi)
        assertFalse(HybridTrackingEngine.isValidForCommunityContribution(28.6139, 77.2090, 12f, now - 5_000L, now))
    }

    @Test
    fun themesIncludingDiscordLightAndSystemDefaultRoundTrip() {
        assertEquals(AppTheme.SYSTEM_DEFAULT, AppTheme.fromKey("system_default"))
        assertEquals(AppTheme.DISCORD_LIGHT, AppTheme.fromKey("discord_light"))
        assertEquals(AppTheme.DISCORD_DARK, AppTheme.fromKey("discord_dark"))
        assertEquals(AppTheme.LIGHT_GLASS, AppTheme.fromKey("light_glass"))
        assertEquals(AppTheme.DARK_GLASS, AppTheme.fromKey("dark_glass"))
        assertEquals(AppTheme.DARK_GLASS, AppTheme.fromKey("invalid_value"))

        assertEquals(AppTheme.DISCORD_DARK, AppTheme.SYSTEM_DEFAULT.resolveEffective(isSystemDark = true))
        assertEquals(AppTheme.DISCORD_LIGHT, AppTheme.SYSTEM_DEFAULT.resolveEffective(isSystemDark = false))

        assertEquals(GradientIntensity.RICH, GradientIntensity.fromKey("rich"))
        assertEquals(DepthLevel.CINEMATIC, DepthLevel.fromKey("cinematic"))
        assertEquals(AppLanguage.MARATHI, AppLanguage.fromCode("mr"))
        assertNotNull(AppLanguage.fromCode("unknown"))
    }

    @Test
    fun geoAndTimeHelpersAreAccurate() {
        val dist = GeoUtils.haversineKm(18.9398, 72.8355, 19.1864, 72.9757)
        assertTrue("Expected ~31 km CSMT-Thane, got $dist", dist in 28.0..34.0)
        assertEquals("09:05", GeoUtils.formatSecondsToTime(9 * 3600 + 5 * 60))
        assertEquals("1 hr 15 min", GeoUtils.formatDuration(75))
    }
}
