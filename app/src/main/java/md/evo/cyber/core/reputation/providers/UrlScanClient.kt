package md.evo.cyber.core.reputation.providers

import kotlinx.serialization.json.*
import md.evo.cyber.BuildConfig
import md.evo.cyber.core.network.Http
import md.evo.cyber.core.reputation.SourceKind
import md.evo.cyber.core.reputation.SourceResult
import md.evo.cyber.core.reputation.Verdict
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class UrlScanClient(
    private val client: OkHttpClient = Http.client,
    private val apiKey: String = BuildConfig.URLSCAN_API_KEY
) {
    private val submitUrl = "https://urlscan.io/api/v1/scan/"

    suspend fun scan(url: String): SourceResult = runCatching {
        require(apiKey.isNotBlank()) { "API key not configured" }

        val payload = """{"url":"$url","visibility":"public"}"""
        val req = Request.Builder()
            .url(submitUrl)
            .addHeader("API-Key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        val (apiResultUrl, humanUrl) = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return error("Submit HTTP ${resp.code}")
            val root = Http.json.parseToJsonElement(resp.body!!.string()).jsonObject
            val api = root["api"]?.jsonPrimitive?.content ?: return error("No result api url")
            val result = root["result"]?.jsonPrimitive?.content
            api to result
        }

        // Poll the api result endpoint (404 while processing)
        var final: JsonObject? = null
        repeat(8) { // ~40s max
            val poll = Request.Builder()
                .url(apiResultUrl)
                .addHeader("API-Key", apiKey)
                .get()
                .build()
            client.newCall(poll).execute().use { resp ->
                when (resp.code) {
                    200 -> final = Http.json.parseToJsonElement(resp.body!!.string()).jsonObject
                    404 -> {} // not ready
                    else -> return error("Result HTTP ${resp.code}")
                }
            }
            if (final != null) return@repeat
            Thread.sleep(5_000)
        }
        final ?: return error("Timed out")

        val verdicts = final!!["verdicts"]?.jsonObject
        val us = verdicts?.get("urlscan")?.jsonObject
        val score = us?.get("score")?.jsonPrimitive?.intOrNull
        val cats = us?.get("categories")?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()

        val verdict = when {
            score == null -> Verdict.UNKNOWN
            score >= 70 -> Verdict.MALICIOUS
            score >= 1 -> Verdict.SUSPICIOUS
            else -> Verdict.SAFE
        }

        SourceResult(
            source = SourceKind.UrlScan,
            verdict = verdict,
            summary = "Score: ${score ?: "N/A"} ${if (cats.isNotEmpty()) cats.joinToString(prefix = "• ", separator = ", ") else ""}".trim(),
            score = score,
            detailsUrl = humanUrl
        )
    }.getOrElse { e ->
        SourceResult(SourceKind.UrlScan, Verdict.UNKNOWN, 0, error = e.message)
    }

    private fun error(msg: String) = SourceResult(SourceKind.UrlScan, Verdict.UNKNOWN, 0, error = msg)
}
