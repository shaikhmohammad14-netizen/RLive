package app.rlive.mumbai.data.tracking

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import app.rlive.mumbai.core.model.DeviceLocationState
import app.rlive.mumbai.core.model.Station
import app.rlive.mumbai.core.util.GeoUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Battery-efficient hybrid positioning engine with explicit accuracy, age, bounds,
 * corridor proximity, and impossible-speed validation.
 *
 * IMPORTANT: GPS/GNSS identifies the PASSENGER'S device location, never automatically
 * a train's location. Sharing requires explicit opt-in consent and stops on background.
 */
class HybridTrackingEngine(private val context: Context) {

    companion object {
        const val MAX_ACCEPTED_ACCURACY_METERS = 150f
        const val MAX_STALE_AGE_MS = 120_000L
        const val MAX_CORRIDOR_DISTANCE_KM = 2.5
        const val MAX_PLAUSIBLE_SPEED_KMH = 130.0
        private const val MUMBAI_MIN_LAT = 18.70
        private const val MUMBAI_MAX_LAT = 20.12
        private const val MUMBAI_MIN_LON = 72.70
        private const val MUMBAI_MAX_LON = 73.55

        fun isWithinMumbaiRegion(lat: Double, lon: Double): Boolean =
            lat in MUMBAI_MIN_LAT..MUMBAI_MAX_LAT && lon in MUMBAI_MIN_LON..MUMBAI_MAX_LON

        fun isValidForCommunityContribution(
            lat: Double,
            lon: Double,
            accuracyMeters: Float,
            fixTimeMs: Long,
            nowMs: Long = System.currentTimeMillis()
        ): Boolean {
            if (accuracyMeters <= 0f || accuracyMeters > MAX_ACCEPTED_ACCURACY_METERS) return false
            if (!isWithinMumbaiRegion(lat, lon)) return false
            val age = nowMs - fixTimeMs
            return age in -30_000L..MAX_STALE_AGE_MS
        }

        /** Rejects impossible teleportation / fake-GPS jumps (> 130 km/h implied speed). */
        fun isMovementPlausible(
            prevLat: Double,
            prevLon: Double,
            prevTimeMs: Long,
            newLat: Double,
            newLon: Double,
            newTimeMs: Long
        ): Boolean {
            val dtMs = newTimeMs - prevTimeMs
            if (dtMs <= 0L) return false
            val distKm = GeoUtils.haversineKm(prevLat, prevLon, newLat, newLon)
            if (distKm < 0.05) return true // stationary jitter inside station
            val hours = dtMs / 3_600_000.0
            val speedKmh = distKm / hours
            return speedKmh <= MAX_PLAUSIBLE_SPEED_KMH
        }

        /** Rejects fixes more than 2.5 km away from any station on the selected rail/metro line. */
        fun isNearCorridor(lat: Double, lon: Double, lineStations: List<Station>): Boolean {
            if (lineStations.isEmpty()) return false
            val nearestKm = lineStations.minOf { GeoUtils.haversineKm(lat, lon, it.lat, it.lon) }
            return nearestKm <= MAX_CORRIDOR_DISTANCE_KM
        }
    }

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _state = MutableStateFlow(DeviceLocationState())
    val state: StateFlow<DeviceLocationState> = _state.asStateFlow()

    private var listening = false
    private var sharingListener: ((lat: Double, lon: Double, accuracy: Float, timeMs: Long) -> Unit)? = null
    private var lastAcceptedLat: Double? = null
    private var lastAcceptedLon: Double? = null
    private var lastAcceptedTimeMs: Long? = null

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            updateFromLocation(location)
        }

        @Deprecated("Deprecated in API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun setSharingCallback(
        callback: ((lat: Double, lon: Double, accuracy: Float, timeMs: Long) -> Unit)?
    ) {
        sharingListener = callback
        if (callback == null) {
            lastAcceptedLat = null
            lastAcceptedLon = null
            lastAcceptedTimeMs = null
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshSnapshot() {
        val granted = hasLocationPermission()
        if (!granted) {
            _state.value = DeviceLocationState(
                hasPermission = false,
                cellInfoSummary = "Location permission not granted"
            )
            return
        }

        var best: Location? = null
        val providers = locationManager?.getProviders(true).orEmpty()
        for (p in providers) {
            val loc = runCatching { locationManager?.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || loc.accuracy < best.accuracy) {
                best = loc
            }
        }

        val cellSummary = readCellSummarySafely()
        if (best != null) {
            val accurate = best.accuracy in 0.1f..MAX_ACCEPTED_ACCURACY_METERS
            val inMumbai = isWithinMumbaiRegion(best.latitude, best.longitude)
            _state.value = DeviceLocationState(
                hasPermission = true,
                lat = best.latitude,
                lon = best.longitude,
                accuracyMeters = best.accuracy,
                timestampMs = best.time,
                provider = best.provider ?: "gnss",
                isAccurateEnough = accurate,
                isWithinMumbaiRegion = inMumbai,
                cellInfoSummary = cellSummary
            )
        } else {
            _state.value = DeviceLocationState(
                hasPermission = true,
                cellInfoSummary = cellSummary
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startUpdates(batterySaverInterval: Boolean = true) {
        if (!hasLocationPermission() || listening) {
            refreshSnapshot()
            return
        }
        try {
            val lm = locationManager ?: return
            val gpsIntervalMs = if (batterySaverInterval) 15_000L else 8_000L
            val gpsMinDistM = if (batterySaverInterval) 50f else 25f
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    gpsIntervalMs,
                    gpsMinDistM,
                    listener,
                    Looper.getMainLooper()
                )
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    20_000L,
                    60f,
                    listener,
                    Looper.getMainLooper()
                )
            }
            listening = true
            refreshSnapshot()
        } catch (_: Exception) {
            refreshSnapshot()
        }
    }

    fun stopUpdates() {
        if (!listening) return
        try {
            locationManager?.removeUpdates(listener)
        } catch (_: Exception) {
        }
        listening = false
    }

    private fun updateFromLocation(location: Location) {
        val accurate = location.accuracy in 0.1f..MAX_ACCEPTED_ACCURACY_METERS
        val inMumbai = isWithinMumbaiRegion(location.latitude, location.longitude)
        _state.value = _state.value.copy(
            hasPermission = true,
            lat = location.latitude,
            lon = location.longitude,
            accuracyMeters = location.accuracy,
            timestampMs = location.time,
            provider = location.provider ?: "gnss",
            isAccurateEnough = accurate,
            isWithinMumbaiRegion = inMumbai,
            cellInfoSummary = readCellSummarySafely()
        )
        val cb = sharingListener ?: return
        if (!isValidForCommunityContribution(location.latitude, location.longitude, location.accuracy, location.time)) {
            return
        }
        val pLat = lastAcceptedLat
        val pLon = lastAcceptedLon
        val pTime = lastAcceptedTimeMs
        if (pLat != null && pLon != null && pTime != null) {
            if (!isMovementPlausible(pLat, pLon, pTime, location.latitude, location.longitude, location.time)) {
                return
            }
        }
        lastAcceptedLat = location.latitude
        lastAcceptedLon = location.longitude
        lastAcceptedTimeMs = location.time
        cb.invoke(location.latitude, location.longitude, location.accuracy, location.time)
    }

    @SuppressLint("MissingPermission")
    private fun readCellSummarySafely(): String {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine) return "Restricted — requires precise location permission"
        return try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                ?: return "Unavailable on this device"
            val cells = tm.allCellInfo
            if (cells.isNullOrEmpty()) {
                "No cellular info returned by OS/radio (expected on Wi-Fi or restricted devices)"
            } else {
                val active = cells.firstOrNull { it.isRegistered } ?: cells.first()
                when {
                    active is CellInfoLte -> "LTE cell visible (~${active.cellSignalStrength.dbm} dBm; cannot infer train position)"
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && active is CellInfoNr -> "5G NR cell visible (~${active.cellSignalStrength.dbm} dBm; cannot infer train position)"
                    else -> "${cells.size} cell radio entries visible (OS/hardware limited)"
                }
            }
        } catch (_: SecurityException) {
            "Restricted by Android security policy"
        } catch (_: Exception) {
            "Unavailable on current hardware/OS"
        }
    }
}
