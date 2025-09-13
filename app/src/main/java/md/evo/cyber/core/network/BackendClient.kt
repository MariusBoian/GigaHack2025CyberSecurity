package md.evo.cyber.core.network

import md.evo.cyber.core.config.BackendConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class BackendClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    class APIError(message: String) : Exception(message)

    data class AnalysisResult(
        val status: String,           // queued|running|done|error
        val verdict: String,          // SAFE|SUSPICIOUS|MALICIOUS|UNKNOWN
        val score: Int?,
        val reasons: List<String>?,
        val reportUrl: String?
    )

    suspend fun analyzeUrl(url: String): AnalysisResult {
        val base = BackendConfig.baseUrl ?: throw APIError("notConfigured")
        val submit = postJson("$base/analysis/url", mapOf("url" to url))
        val jobId = jobIdFrom(submit)
        return poll("$base/analysis/$jobId")
    }

    suspend fun analyzeHash(sha256: String): AnalysisResult {
        val base = BackendConfig.baseUrl ?: throw APIError("notConfigured")
        val submit = postJson("$base/analysis/hash", mapOf("sha256" to sha256))
        val jobId = jobIdFrom(submit)
        return poll("$base/analysis/$jobId")
    }

    suspend fun analyzeFile(file: File, mime: String = "application/octet-stream"): AnalysisResult {
        val base = BackendConfig.baseUrl ?: throw APIError("notConfigured")
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", file.name, file.asRequestBody(mime.toMediaType()))
            .build()
        val submit = post("$base/analysis/file", body)
        val jobId = jobIdFrom(submit)
        return poll("$base/analysis/$jobId")
    }

    // -- internals --

    private fun jobIdFrom(json: JSONObject): String =
        json.optString("job_id").takeIf { it.isNotBlank() }
            ?: throw APIError("decode")

    private fun poll(url: String): AnalysisResult {
        val deadline = System.currentTimeMillis() + BackendConfig.maxPollSeconds * 1000L
        while (System.currentTimeMillis() < deadline) {
            val json = get(url)
            val status = json.optString("status")
            if (status == "done" || status == "error") {
                val verdict = json.optString("verdict", "UNKNOWN")
                val score = if (json.has("score")) json.optInt("score") else null
                val reasons = if (json.has("reasons")) json.optJSONArray("reasons")?.let { arr ->
                    (0 until arr.length()).map { arr.getString(it) }
                } else null
                val reportUrl = json.optString("report_url", null)
                return AnalysisResult(status, verdict, score, reasons, reportUrl)
            }
            Thread.sleep(BackendConfig.pollIntervalSeconds * 1000L)
        }
        throw APIError("timeout")
    }

    private fun postJson(url: String, body: Map<String, Any>): JSONObject {
        val json = JSONObject(body)
        val rb: RequestBody = json.toString().toRequestBody("application/json".toMediaType())
        return post(url, rb)
    }

    private fun post(url: String, body: RequestBody): JSONObject {
        val req = Request.Builder().url(url).post(body).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw APIError("badStatus")
            return JSONObject(resp.body?.string().orEmpty())
        }
    }

    private fun get(url: String): JSONObject {
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw APIError("badStatus")
            return JSONObject(resp.body?.string().orEmpty())
        }
    }
}
