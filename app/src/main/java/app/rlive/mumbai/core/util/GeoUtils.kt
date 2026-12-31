package app.rlive.mumbai.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object GeoUtils {
    private val IST = TimeZone.getTimeZone("Asia/Kolkata")

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2).pow(2.0)
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun currentSecondsOfDayIst(): Int {
        val cal = Calendar.getInstance(IST)
        return cal.get(Calendar.HOUR_OF_DAY) * 3600 +
            cal.get(Calendar.MINUTE) * 60 +
            cal.get(Calendar.SECOND)
    }

    /** Returns 0 = Monday .. 6 = Sunday in IST */
    fun currentDayIndexIst(): Int {
        val cal = Calendar.getInstance(IST)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun formatSecondsToTime(totalSeconds: Int): String {
        val normalized = ((totalSeconds % 86400) + 86400) % 86400
        val h = normalized / 3600
        val m = (normalized % 3600) / 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatRelativeMinutes(depSeconds: Int, nowSeconds: Int = currentSecondsOfDayIst()): String {
        var diff = depSeconds - nowSeconds
        if (diff < -3600) diff += 86400
        val mins = diff / 60
        return when {
            mins <= 0 -> "Due now"
            mins == 1 -> "In 1 min"
            mins < 60 -> "In $mins min"
            else -> {
                val h = mins / 60
                val m = mins % 60
                if (m == 0) "In ${h}h" else "In ${h}h ${m}m"
            }
        }
    }

    fun formatTimestamp(ms: Long): String {
        if (ms <= 0L) return "Not synced"
        val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.US)
        fmt.timeZone = IST
        return fmt.format(Date(ms))
    }

    fun formatDistance(km: Double): String =
        if (km < 1.0) "${(km * 1000).toInt()} m"
        else String.format(Locale.US, "%.1f km", km)

    fun formatDuration(min: Int): String =
        if (min < 60) "$min min"
        else {
            val h = min / 60
            val m = min % 60
            if (m == 0) "${h} hr" else "${h} hr ${m} min"
        }

    fun parseColorHex(hex: String): Long {
        val clean = hex.removePrefix("#")
        return when (clean.length) {
            6 -> ("FF$clean").toLong(16)
            8 -> clean.toLong(16)
            else -> 0xFF5865F2L
        }
    }
}
