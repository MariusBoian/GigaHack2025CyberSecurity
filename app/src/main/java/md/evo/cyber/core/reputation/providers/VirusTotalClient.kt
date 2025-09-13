package md.evo.cyber.core.reputation.providers

import android.util.Base64
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import md.evo.cyber.BuildConfig
import md.evo.cyber.core.network.Http
import md.evo.cyber.core.reputation.SourceKind
import md.evo.cyber.core.reputation.SourceResult
import md.evo.cyber.core.reputation.Verdict
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File


class VirusTotalClient(
    private val client: OkHttpClient = Http.client,
    private val apiKey: String = BuildConfig.VT_API_KEY
) {
    private val base = "https://www.virustotal.com/api/v3"

    private fun headers(): Headers = Headers.Builder()
        .add("x-apikey", apiKey)
        .build()

    private fun b64UrlNoPad(s: String): String =
        Base64.encodeToString(s.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP).trimEnd('=')

    suspend fun forUrl(url: String): SourceResult = runCatching {
        require(apiKey.isNotBlank()) { "API key not configured" }
        val id = b64UrlNoPad(url)
        val req = Request.Builder()
            .url("$base/urls/$id")
            .headers(headers())
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return error("HTTP ${resp.code}")
            parseStats(resp.body!!.string(), reportUrl = "https://www.virustotal.com/gui/url/$id")
        }
    }.getOrElse { throwable ->
        SourceResult(
            SourceKind.VirusTotal, Verdict.UNKNOWN, summary = "Unavailable",
            error = throwable.message ?: "VT error"
        )
    }

    suspend fun forHash(sha256: String): SourceResult = runCatching {
        require(apiKey.isNotBlank()) { "API key not configured" }
        val req = Request.Builder()
            .url("$base/files/$sha256")
            .headers(headers())
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return error("HTTP ${resp.code}")
            parseStats(resp.body!!.string(), reportUrl = "https://www.virustotal.com/gui/file/$sha256")
        }
    }.getOrElse { e ->
        SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, 0, error = e.message)
    }

    suspend fun forDomain(domain: String): SourceResult = runCatching {
        require(apiKey.isNotBlank()) { "API key not configured" }
        val req = Request.Builder()
            .url("$base/domains/$domain")
            .headers(headers())
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return error("HTTP ${resp.code}")
            parseStats(resp.body!!.string(), reportUrl = "https://www.virustotal.com/gui/domain/$domain")
        }
    }.getOrElse { e ->
        SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, 0, error = e.message)
    }

    suspend fun forIp(ip: String): SourceResult = runCatching {
        require(apiKey.isNotBlank()) { "API key not configured" }
        val req = Request.Builder()
            .url("$base/ip_addresses/$ip")
            .headers(headers())
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return error("HTTP ${resp.code}")
            parseStats(resp.body!!.string(), reportUrl = "https://www.virustotal.com/gui/ip-address/$ip")
        }
    }.getOrElse { e ->
        SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, 0, error = e.message)
    }

    /** Upload and wait for final stats. Public VT has size/rate limits; we poll analyses then open the file report. */
    suspend fun forFile(file: File): SourceResult = runCatching {
        require(apiKey.isNotBlank()) { "API key not configured" }

        val req = Request.Builder()
            .url("$base/files")
            .headers(headers())
            .post(
                MultipartBody.Builder().setType(MultipartBody.Companion.FORM)
                .addFormDataPart("file", file.name,
                    file.asRequestBody("application/octet-stream".toMediaType()))
                .build())
            .build()

        val analysisId = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return error("Upload HTTP ${resp.code}")
            val root = Http.json.parseToJsonElement(resp.body!!.string()).jsonObject
            root["data"]?.jsonObject?.get("id")?.jsonPrimitive?.content
                ?: return error("No analysis id")
        }

        // poll /analyses/{id}
        var sha256: String? = null
        repeat(12) { // ~60s
            val r = Request.Builder()
                .url("$base/analyses/$analysisId")
                .headers(headers())
                .get()
                .build()
            client.newCall(r).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val root = Http.json.parseToJsonElement(resp.body!!.string()).jsonObject
                val status = root["data"]?.jsonObject
                    ?.get("attributes")?.jsonObject
                    ?.get("status")?.jsonPrimitive?.content
                if (status == "completed") {
                    sha256 = root["meta"]?.jsonObject
                        ?.get("file_info")?.jsonObject
                        ?.get("sha256")?.jsonPrimitive?.content
                }
            }
            if (sha256 != null) return@repeat
            Thread.sleep(5_000)
        }
        sha256 ?: return error("Timed out")

        // open final file report for stats
        forHash(sha256!!)
    }.getOrElse { e ->
        SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, 0, error = e.message)
    }

    private fun parseStats(json: String, reportUrl: String?): SourceResult {
        val root = Http.json.parseToJsonElement(json).jsonObject
        val attrs = root["data"]?.jsonObject?.get("attributes")?.jsonObject
        val stats = attrs?.get("last_analysis_stats")?.jsonObject
        if (stats == null) {
            return SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, 0, detailsUrl = reportUrl)
        }
        val harmless = stats["harmless"]?.intOrZero()
        val undetected = stats["undetected"]?.intOrZero()
        val suspicious = stats["suspicious"]?.intOrZero()
        val malicious = stats["malicious"]?.intOrZero()

        val verdict = when {
            (malicious ?: 0) >= 1 -> Verdict.MALICIOUS
            (suspicious ?: 0) >= 1 -> Verdict.SUSPICIOUS
            else -> Verdict.SAFE
        }

        val total = listOf(harmless, undetected, suspicious, malicious).filterNotNull().sum()
        val summary = when (verdict) {
            Verdict.MALICIOUS -> "${malicious ?: 0} engines flagged (of $total)"
            Verdict.SUSPICIOUS -> "${suspicious ?: 0} engines suspicious (of $total)"
            Verdict.SAFE -> "No engines flagged ($total checked)"
            else -> "No data"
        }

        return SourceResult(
            source = SourceKind.VirusTotal,
            verdict = verdict,
            summary = summary,
            score = malicious ?: 0,
//            details = mapOf(
//                "harmless" to "${harmless ?: 0}",
//                "undetected" to "${undetected ?: 0}",
//                "suspicious" to "${suspicious ?: 0}",
//                "malicious" to "${malicious ?: 0}",
//                "total_engines" to "$total"
//            ),
            detailsUrl = reportUrl
        )
    }

    private fun JsonElement.intOrZero(): Int = this.jsonPrimitive.intOrNull ?: 0

    private fun error(msg: String): SourceResult =
        SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, 0, error = msg)
}