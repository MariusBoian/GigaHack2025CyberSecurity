package md.evo.cyber.core.report

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.CertificatePinner
import java.util.concurrent.TimeUnit

object ReportSender {
    // Change path if your gateway expects something else
    private const val BASE_URL = "https://192.168.10.10:443"
    private const val ENDPOINT = "$BASE_URL/api/report"

    // TODO: Replace with your server cert SHA-256 pin
    // Example: "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
    private const val PIN_SHA256 = "sha256/REPLACE_ME"

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)

        // --- Certificate pinning (RECOMMENDED) ---
        // Ensure the certificate includes SAN for 192.168.10.10 or use a hostname that matches the cert.
        if (PIN_SHA256 != "sha256/REPLACE_ME") {
            val pinner = CertificatePinner.Builder()
                .add("192.168.10.10", PIN_SHA256)
                .build()
            builder.certificatePinner(pinner)
        }

        builder.build()
    }

    data class SubmissionResult(val ok: Boolean, val id: String? = null, val message: String? = null)

    /**
     * Sends JSON payload over HTTPS. No local persistence, no logs with PII.
     */
    @Throws(Exception::class)
    fun submit(report: IncidentReport): SubmissionResult {
        val body = report.toJson().toString().toRequestBody(jsonType)

        val req = Request.Builder()
            .url(ENDPOINT)
            .post(body)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("X-App-Id", "evo-cyber") // optional app tag
            .build()

        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                // Do NOT log payload; return minimal error up the stack
                return SubmissionResult(false, message = "HTTP ${resp.code}")
            }
            // If your endpoint returns an ID, parse it here.
            // For now, return body or null (kept minimal on purpose).
            val id = text.ifBlank { null }
            return SubmissionResult(true, id = id)
        }
    }
}
