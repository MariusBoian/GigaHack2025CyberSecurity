package md.evo.cyber.core.reputation.providers

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import md.evo.cyber.BuildConfig
import md.evo.cyber.core.network.Http
import md.evo.cyber.core.reputation.SourceKind
import md.evo.cyber.core.reputation.SourceResult
import md.evo.cyber.core.reputation.Verdict
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.OkHttpClient

class GoogleSafeBrowsingClient(
    private val client: OkHttpClient = Http.client,
    private val apiKey: String = BuildConfig.GSB_API_KEY
) {
    private val endpoint =
        "https://safebrowsing.googleapis.com/v4/threatMatches:find?key=$apiKey"

    suspend fun checkUrl(url: String): SourceResult = runCatching {
        require(apiKey.isNotBlank()) { "API key not configured" }

        val body = buildJsonObject {
            putJsonObject("client") {
                put("clientId", "evo-cyber")
                put("clientVersion", "1.0")
            }
            putJsonObject("threatInfo") {
                putJsonArray("threatTypes") {
                    listOf("MALWARE", "SOCIAL_ENGINEERING", "UNWANTED_SOFTWARE", "POTENTIALLY_HARMFUL_APPLICATION").forEach { add(it) }
                }
                putJsonArray("platformTypes") { add("ANY_PLATFORM") }
                putJsonArray("threatEntryTypes") { add("URL") }
                putJsonArray("threatEntries") {
                    add(buildJsonObject { put("url", url) })
                }
            }
        }
        val req = Request.Builder()
            .url(endpoint)
            .post(Json.encodeToString(body).toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return SourceResult(SourceKind.GoogleSafeBrowsing, Verdict.UNKNOWN, 0,
                    error = "HTTP ${resp.code}")
            }
            val text = resp.body?.string().orEmpty().trim()
            if (text == "{}" || text.isEmpty()) {
                return SourceResult(SourceKind.GoogleSafeBrowsing, Verdict.SAFE, 0)
            }
            // Non-empty => at least one match
            SourceResult(
                source = SourceKind.GoogleSafeBrowsing,
                verdict = Verdict.MALICIOUS,
                summary = "Listed on Google Safe Browsing",
            )
        }
    }.getOrElse { e ->
        SourceResult(SourceKind.GoogleSafeBrowsing, Verdict.UNKNOWN, 0, error = e.message)
    }
}
