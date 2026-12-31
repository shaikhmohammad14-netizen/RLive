package app.rlive.mumbai.data.remote

import app.rlive.mumbai.core.model.BackendSyncResult
import app.rlive.mumbai.core.model.CommunityGpsPing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable
private data class RemotePingsEnvelope(
    val pings: List<CommunityGpsPing> = emptyList()
)

/**
 * Real HTTPS REST client for cross-device voluntary passenger GPS sharing.
 *
 * Contract:
 *   POST {baseUrl}/v1/pings          -> body: CommunityGpsPing JSON
 *   GET  {baseUrl}/v1/pings?sinceMs= -> response: { "pings": [ ... ] }
 *
 * HONESTY RULE: When baseUrl is blank (default), this client NEVER pretends pings are shared
 * across devices — it returns configured = false with an explicit local-only message.
 */
class CommunityTrackingBackend {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    fun isValidHttpsUrl(url: String): Boolean {
        val clean = url.trim().removeSuffix("/")
        return clean.startsWith("https://") && clean.length > 12 && !clean.contains(" ")
    }

    suspend fun uploadPing(baseUrl: String, ping: CommunityGpsPing): BackendSyncResult =
        withContext(Dispatchers.IO) {
            val clean = baseUrl.trim().removeSuffix("/")
            if (!isValidHttpsUrl(clean)) {
                return@withContext BackendSyncResult(
                    configured = false,
                    reachable = false,
                    statusMessage = "Local-only: configure an HTTPS backend URL in Settings for cross-device GPS sharing."
                )
            }
            try {
                val payload = json.encodeToString(ping.copy(fromRemoteBackend = true))
                val req = Request.Builder()
                    .url("$clean/v1/pings")
                    .post(payload.toRequestBody(jsonMedia))
                    .header("User-Agent", "RLive-Mumbai-Android/1.2.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        BackendSyncResult(
                            configured = true,
                            reachable = true,
                            uploadedCount = 1,
                            statusMessage = "Shared anonymously via configured backend."
                        )
                    } else {
                        BackendSyncResult(
                            configured = true,
                            reachable = false,
                            statusMessage = "Backend returned HTTP ${resp.code}; saved locally only."
                        )
                    }
                }
            } catch (e: Exception) {
                BackendSyncResult(
                    configured = true,
                    reachable = false,
                    statusMessage = "Backend unreachable (${e.javaClass.simpleName}); saved locally only."
                )
            }
        }

    suspend fun fetchRecentPings(
        baseUrl: String,
        sinceMs: Long,
        lineFilter: String? = null
    ): BackendSyncResult = withContext(Dispatchers.IO) {
        val clean = baseUrl.trim().removeSuffix("/")
        if (!isValidHttpsUrl(clean)) {
            return@withContext BackendSyncResult(
                configured = false,
                reachable = false,
                statusMessage = "Local-only: no cross-device backend configured."
            )
        }
        try {
            val query = buildString {
                append("sinceMs=").append(sinceMs)
                if (!lineFilter.isNullOrBlank() && lineFilter != "ALL") {
                    append("&line=").append(lineFilter)
                }
            }
            val req = Request.Builder()
                .url("$clean/v1/pings?$query")
                .get()
                .header("User-Agent", "RLive-Mumbai-Android/1.2.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val parsed = runCatching { json.decodeFromString<RemotePingsEnvelope>(body).pings }
                        .getOrElse { emptyList() }
                        .map { it.copy(fromRemoteBackend = true) }
                    BackendSyncResult(
                        configured = true,
                        reachable = true,
                        fetchedPings = parsed,
                        statusMessage = "Synced ${parsed.size} cross-device ping${if (parsed.size == 1) "" else "s"}."
                    )
                } else {
                    BackendSyncResult(
                        configured = true,
                        reachable = false,
                        statusMessage = "Backend HTTP ${resp.code}."
                    )
                }
            }
        } catch (e: Exception) {
            BackendSyncResult(
                configured = true,
                reachable = false,
                statusMessage = "Backend unreachable (${e.javaClass.simpleName})."
            )
        }
    }
}
