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

    /**
     * Consistent 12-hour AM/PM time formatter (e.g., 16:47 -> "4:47 PM", 06:30 -> "6:30 AM", 00:15 -> "12:15 AM").
     * Does NOT alter internal second-of-day storage or arithmetic.
     */
    fun formatSecondsToTime(totalSeconds: Int, locale: Locale = Locale.US): String {
        val normalized = ((totalSeconds % 86400) + 86400) % 86400
        val hour24 = normalized / 3600
        val minute = (normalized % 3600) / 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(locale, "%d:%02d %s", hour12, minute, amPm)
    }

    /**
     * Converts a 24-hour "HH:mm" string (such as Metro operating windows "05:30" / "23:25")
     * into 12-hour AM/PM format ("5:30 AM" / "11:25 PM").
     */
    fun formatTime24To12(hhMm: String, locale: Locale = Locale.US): String {
        val parts = hhMm.trim().split(":")
        if (parts.size < 2) return hhMm
        val h = parts[0].toIntOrNull() ?: return hhMm
        val m = parts[1].toIntOrNull() ?: return hhMm
        return formatSecondsToTime(h * 3600 + m * 60, locale)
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

    /** 12-hour timestamp format: "31 Dec, 4:47 PM" */
    fun formatTimestamp(ms: Long, locale: Locale = Locale.US): String {
        if (ms <= 0L) return "Not synced"
        val fmt = SimpleDateFormat("d MMM, h:mm a", locale)
        fmt.timeZone = IST
        return fmt.format(Date(ms))
    }

    /** Compact 12-hour time-only format: "4:47 PM" */
    fun formatTimeOnly(ms: Long, locale: Locale = Locale.US): String {
        if (ms <= 0L) return "—"
        val fmt = SimpleDateFormat("h:mm a", locale)
        fmt.timeZone = IST
        return fmt.format(Date(ms))
    }

    /** Timeline header date label: "Thu, 31 Dec" */
    fun formatDayHeader(ms: Long = System.currentTimeMillis(), locale: Locale = Locale.US): String {
        val fmt = SimpleDateFormat("EEE, d MMM", locale)
        fmt.timeZone = IST
        return fmt.format(Date(ms))
    }

    /** Honest relative age for last-updated indicators */
    fun formatRelativeAge(ms: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (ms <= 0L) return "Never updated"
        val diffSec = ((nowMs - ms) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 45L -> "Just now"
            diffSec < 3600L -> "${diffSec / 60L} min ago"
            diffSec < 86400L -> "${diffSec / 3600L} hr ago"
            else -> formatTimestamp(ms)
        }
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
