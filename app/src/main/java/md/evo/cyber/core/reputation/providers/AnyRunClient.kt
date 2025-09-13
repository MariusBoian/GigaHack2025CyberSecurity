package md.evo.cyber.core.reputation.providers

import kotlinx.serialization.json.*
import md.evo.cyber.BuildConfig
import md.evo.cyber.core.network.Http
import md.evo.cyber.core.reputation.SourceKind
import md.evo.cyber.core.reputation.SourceResult
import md.evo.cyber.core.reputation.Verdict
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class AnyRunClient(
    private val client: OkHttpClient = Http.client,
    private val apiKey: String = BuildConfig.ANYRUN_API_KEY
) {
    // Adjust if your tenant uses a different hostname
    private val base = "https://api.any.run/v1"

    private fun auth(): Headers = Headers.Builder().add("Authorization", "API-Key $apiKey").build()

    suspend fun analyzeUrl(url: String): SourceResult {
        if (apiKey.isBlank()) return notConfigured()
        return runCatching {
            val body = """{"type":"url","url":"$url","wait":true,"timeout":60}"""
            val req = Request.Builder()
                .url("$base/analysis")
                .headers(auth())
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()

            val taskId = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return error("HTTP ${resp.code}")
                val root = Http.json.parseToJsonElement(resp.body!!.string()).jsonObject
                root["taskid"]?.jsonPrimitive?.content
                    ?: root["analysis"]?.jsonObject?.get("uuid")?.jsonPrimitive?.content
                    ?: return error("No task id")
            }

            fetchSummary(taskId)
        }.getOrElse { e ->
            SourceResult(SourceKind.AnyRun, Verdict.UNKNOWN, 0, error = e.message+"Unavailable")
        }
    }

    suspend fun analyzeFile(file: File): SourceResult {
        if (apiKey.isBlank()) return notConfigured()
        return runCatching {
            val m = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file", file.name, file.asRequestBody("application/octet-stream".toMediaType()))
                .addFormDataPart("wait", "true")
                .addFormDataPart("timeout", "90")
                .build()
            val req = Request.Builder()
                .url("$base/analysis")
                .headers(auth())
                .post(m)
                .build()

            val taskId = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return error("HTTP ${resp.code}")
                val root = Http.json.parseToJsonElement(resp.body!!.string()).jsonObject
                root["taskid"]?.jsonPrimitive?.content
                    ?: root["analysis"]?.jsonObject?.get("uuid")?.jsonPrimitive?.content
                    ?: return error("No task id")
            }

            fetchSummary(taskId)
        }.getOrElse { e ->
            SourceResult(SourceKind.AnyRun, Verdict.UNKNOWN, 0, error = e.message + "Unavailable")
        }
    }

    private fun fetchSummary(taskId: String): SourceResult {
        val req = Request.Builder()
            .url("$base/report/$taskId/summary/json")
            .headers(auth())
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return error("Report HTTP ${resp.code}")
            val root = Http.json.parseToJsonElement(resp.body!!.string()).jsonObject
            val score = root["score"]?.jsonPrimitive?.intOrNull
                ?: root["risk_score"]?.jsonPrimitive?.intOrNull
            val verdictText = root["verdict"]?.jsonPrimitive?.content
                ?: root["threatLevel"]?.jsonPrimitive?.content
            val verdict = when {
                score != null && score >= 70 -> Verdict.MALICIOUS
                score != null && score >= 30 -> Verdict.SUSPICIOUS
                verdictText?.contains("malic", true) == true -> Verdict.MALICIOUS
                verdictText?.contains("susp", true) == true -> Verdict.SUSPICIOUS
                score == null && verdictText == null -> Verdict.UNKNOWN
                else -> Verdict.SAFE
            }
            return SourceResult(
                source = SourceKind.AnyRun,
                verdict = verdict,
                summary = "Score: ${score ?: "N/A"} ${verdictText?.let { "($it)" } ?: ""}".trim(),
                score = score,
                detailsUrl = "https://any.run/report/$taskId" // public UI if accessible
            )
        }
    }

    private fun error(msg: String) = SourceResult(SourceKind.AnyRun, Verdict.UNKNOWN, 0, error = msg)
    private fun notConfigured() = SourceResult(SourceKind.AnyRun, Verdict.UNKNOWN, 0, error = "Not configured")
}
