package app.rlive.mumbai.data.remote

import app.rlive.mumbai.core.model.LiveStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class FeedCheckResult(
    val remoteGtfsVersion: String?,
    val liveStatus: LiveStatus,
    val message: String,
    val checkedAtMs: Long
)

class TransitNetworkClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun checkFeedMetadata(): FeedCheckResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var remoteVersion: String? = null
        try {
            val req = Request.Builder()
                .url(FeedConfig.GTFS_FEED_INFO_URL)
                .header("User-Agent", "RLive-Mumbai-Android/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val lines = body.lines().filter { it.isNotBlank() }
                    if (lines.size >= 2) {
                        val cols = parseCsvLine(lines[1])
                        if (cols.size >= 4) {
                            remoteVersion = cols[3].trim()
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Offline or unreachable — handled honestly below
        }

        val liveMessage = if (FeedConfig.AUTHORIZED_LIVE_GTFS_RT_URL.isBlank()) {
            "No public live train-tracking API is currently provided by Central/Western Railway or Mumbai Metro. Showing official public timetables."
        } else {
            "Live GTFS-RT feed unreachable."
        }

        FeedCheckResult(
            remoteGtfsVersion = remoteVersion,
            liveStatus = LiveStatus.DATA_UNAVAILABLE,
            message = liveMessage,
            checkedAtMs = now
        )
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        out.add(sb.toString())
        return out
    }
}
