package md.evo.cyber.core.reputation

import android.net.Uri
import md.evo.cyber.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.math.max

enum class Verdict { SAFE, SUSPICIOUS, MALICIOUS, UNKNOWN }
enum class SourceKind { VirusTotal, UrlScan, GoogleSafeBrowsing, AnyRun }

data class SourceResult(
    val source: SourceKind,
    val verdict: Verdict,
    val score: Int? = null,
    val summary: String? = null,
    val detailsUrl: String? = null,
    val error: String? = null
)

data class ScanBundle(
    val inputLabel: String,
    val results: List<SourceResult>
) {
    val overall: Verdict
        get() {
            var hasSafe = false
            var hasSuspicious = false
            var hasMalicious = false
            var sawAny = false
            for (r in results) {
                sawAny = true
                when (r.verdict) {
                    Verdict.MALICIOUS  -> hasMalicious = true
                    Verdict.SUSPICIOUS -> hasSuspicious = true
                    Verdict.SAFE       -> hasSafe = true
                    Verdict.UNKNOWN    -> {} // neutral
                }
            }
            return when {
                hasMalicious   -> Verdict.MALICIOUS
                hasSuspicious  -> Verdict.SUSPICIOUS
                hasSafe        -> Verdict.SAFE
                sawAny         -> Verdict.UNKNOWN
                else           -> Verdict.UNKNOWN
            }
        }
}


object MultiSourceScanner {

    // ---------- OkHttp helpers ----------

    private val client: OkHttpClient = OkHttpClient.Builder()
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun getWithCode(url: String, headers: Map<String, String> = emptyMap()): Pair<Int, String> {
        val req = Request.Builder().url(url).apply { headers.forEach { (k, v) -> addHeader(k, v) } }.build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            return resp.code to body
        }
    }

    private fun postJsonWithCode(url: String, json: JSONObject, headers: Map<String, String> = emptyMap()): Pair<Int, String> {
        val rb = json.toString().toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url(url).post(rb).apply { headers.forEach { (k, v) -> addHeader(k, v) } }.build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            return resp.code to body
        }
    }

    private fun postFormWithCode(url: String, form: Map<String, String>, headers: Map<String, String>): Pair<Int, String> {
        val encoded = form.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val rb = encoded.toRequestBody("application/x-www-form-urlencoded".toMediaType())
        val req = Request.Builder().url(url).post(rb).apply { headers.forEach { (k, v) -> addHeader(k, v) } }.build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            return resp.code to body
        }
    }

    private fun multipart(
        url: String,
        partName: String,
        file: File,
        contentType: String,
        headers: Map<String, String> = emptyMap()
    ): JSONObject {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart(partName, file.name, file.asRequestBody(contentType.toMediaType()))
            .build()
        val req = Request.Builder().url(url).post(body).apply { headers.forEach { (k, v) -> addHeader(k, v) } }.build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw RuntimeException("HTTP ${resp.code}: $text")
            return JSONObject(text.ifEmpty { "{}" })
        }
    }

    // ---------- generic helpers ----------

    private val URL_WITH_SCHEME = Regex("^(https?://).+", RegexOption.IGNORE_CASE)
    private fun normalizeUrl(raw: String): String {
        var s = raw.trim()
        if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) {
            s = "http://$s"
        }
        return s
    }


    fun sha256Of(input: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(8 * 1024)
        input.use { ins ->
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun fileNameFromUri(resolver: android.content.ContentResolver, uri: Uri): String {
        val c = resolver.query(uri, null, null, null, null)
        c?.use {
            val idx = it.getColumnIndex("_display_name")
            if (idx >= 0 && it.moveToFirst()) {
                val name = it.getString(idx)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment ?: "fișier"
    }

    private fun fileSha256(file: File): String = file.inputStream().use { sha256Of(it) }

    // ---------- public entry points ----------

    fun scanHashAll(sha256: String, wantDetails: Boolean): ScanBundle {
        val results = mutableListOf<SourceResult>()

        results += try { vtByHash(sha256, wantDetails) }
        catch (e: Exception) { SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, error = e.message) }

        results += anyrunStub("Fișier (hash)")
        return ScanBundle(inputLabel = sha256, results = results)
    }

    fun uploadAndScanAll(file: File, mime: String, wantDetails: Boolean): ScanBundle {
        val results = mutableListOf<SourceResult>()

        results += try { vtUploadAndPollThenStats(file, mime, wantDetails) }
        catch (e: Exception) {
            try { vtByHash(fileSha256(file), wantDetails) }
            catch (_: Exception) { SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, error = e.message) }
        }

        results += anyrunStub(file.name)
        return ScanBundle(inputLabel = file.name, results = results)
    }

    fun scanUrlAll(url: String, wantDetails: Boolean): ScanBundle {
        val u = normalizeUrl(url)
        val results = mutableListOf<SourceResult>()

        results += try { gsbUrl(u) }
        catch (e: Exception) { SourceResult(SourceKind.GoogleSafeBrowsing, Verdict.UNKNOWN, summary = "GSB a eșuat.", error = e.message ?: "Eroare") }

        results += try { urlscan(u, wantDetails) }
        catch (e: Exception) { SourceResult(SourceKind.UrlScan, Verdict.UNKNOWN, summary = "urlscan.io a eșuat.", error = e.message ?: "Eroare") }

        results += try { vtUrl(u, wantDetails) }
        catch (e: Exception) {
            val msg = e.message.orEmpty()
            val sum = when {
                msg.contains("401") || msg.contains("403") ->
                    "Cheie API VirusTotal lipsă sau invalidă."
                msg.contains("429") ->
                    "Limită de rată VirusTotal depășită."
                msg.contains("404") ->
                    "Nu există raport VirusTotal pentru acest URL."
                else ->
                    "VirusTotal a eșuat."
            }
            SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, summary = sum, error = msg)
        }

        results += anyrunStub(u)
        return ScanBundle(inputLabel = u, results = results)
    }


    // ---------- VirusTotal ----------

    private fun vtByHash(sha256: String, wantDetails: Boolean): SourceResult {
        val key = BuildConfig.VT_API_KEY.orEmpty()
        if (key.isBlank()) return SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, summary = "Cheie API VirusTotal lipsește.")

        val (code, body) = getWithCode("https://www.virustotal.com/api/v3/files/$sha256", mapOf("x-apikey" to key))
        if (code == 404) {
            return SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, summary = "Nu există (încă) raport pentru acest hash.")
        }
        if (code !in 200..299) throw RuntimeException("HTTP $code: $body")

        val json = JSONObject(body)
        val attrs = json.optJSONObject("data")?.optJSONObject("attributes") ?: return SourceResult(
            SourceKind.VirusTotal, Verdict.UNKNOWN, summary = "Raport indisponibil."
        )

        val stats = attrs.optJSONObject("last_analysis_stats") ?: JSONObject()
        val harmless = stats.optInt("harmless")
        val undetected = stats.optInt("undetected")
        val suspicious = stats.optInt("suspicious")
        val malicious = stats.optInt("malicious")

        val verdict = when {
            malicious > 0 -> Verdict.MALICIOUS
            suspicious > 0 -> Verdict.SUSPICIOUS
            (harmless + undetected > 0) -> Verdict.SAFE
            else -> Verdict.UNKNOWN
        }
        val score = max(malicious * 20, suspicious * 10).coerceAtMost(100)
        val summary = when (verdict) {
            Verdict.MALICIOUS -> "Detecții multiple de tip MALICIOUS."
            Verdict.SUSPICIOUS -> "Unele motoare indică SUSPICIOUS."
            Verdict.SAFE -> "Nu s-au găsit detecții relevante."
            Verdict.UNKNOWN -> "Raport insuficient."
        }
        val detailsUrl = "https://www.virustotal.com/gui/file/$sha256"
        return SourceResult(SourceKind.VirusTotal, verdict, score, summary, if (wantDetails) detailsUrl else null)
    }

    private fun vtUploadAndPollThenStats(file: File, mime: String, wantDetails: Boolean): SourceResult {
        val key = BuildConfig.VT_API_KEY.orEmpty()
        if (key.isBlank()) return SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN, summary = "Cheie API VirusTotal lipsește.")

        val up = multipart(
            url = "https://www.virustotal.com/api/v3/files",
            partName = "file",
            file = file,
            contentType = mime,
            headers = mapOf("x-apikey" to key)
        )
        val analysisId = up.optJSONObject("data")?.optString("id").orEmpty()
        if (analysisId.isBlank()) return vtByHash(fileSha256(file), wantDetails)

        val deadline = System.currentTimeMillis() + 60_000
        while (System.currentTimeMillis() < deadline) {
            val (code, body) = getWithCode("https://www.virustotal.com/api/v3/analyses/$analysisId", mapOf("x-apikey" to key))
            if (code in 200..299) {
                val status = JSONObject(body).optJSONObject("data")?.optJSONObject("attributes")?.optString("status").orEmpty()
                if (status == "completed") break
            }
            Thread.sleep(1500)
        }
        return vtByHash(fileSha256(file), wantDetails)
    }

    private fun vtUrl(urlToCheck: String, wantDetails: Boolean): SourceResult {
        val key = BuildConfig.VT_API_KEY.orEmpty()
        if (key.isBlank()) return SourceResult(SourceKind.VirusTotal, Verdict.UNKNOWN,
            summary = "Cheie API VirusTotal lipsește.")

        val normalized = normalizeUrl(urlToCheck)
        val id = android.util.Base64.encodeToString(
            normalized.toByteArray(Charsets.UTF_8),
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP
        )
        var (code, body) = getWithCode("https://www.virustotal.com/api/v3/urls/$id", mapOf("x-apikey" to key))
        if (code == 404) {
            val (postCode, postBody) = postFormWithCode(
                "https://www.virustotal.com/api/v3/urls",
                mapOf("url" to normalized),
                headers = mapOf("x-apikey" to key)
            )
            if (postCode !in 200..299) throw RuntimeException("VT submit $postCode: $postBody")
            val analysisId = JSONObject(postBody).optJSONObject("data")?.optString("id").orEmpty()
            val deadline = System.currentTimeMillis() + 60_000
            while (System.currentTimeMillis() < deadline) {
                val (pc, pb) = getWithCode("https://www.virustotal.com/api/v3/analyses/$analysisId", mapOf("x-apikey" to key))
                if (pc in 200..299) {
                    val status = JSONObject(pb).optJSONObject("data")?.optJSONObject("attributes")?.optString("status").orEmpty()
                    if (status == "completed") break
                }
                Thread.sleep(1500)
            }
            val res = getWithCode("https://www.virustotal.com/api/v3/urls/$id", mapOf("x-apikey" to key))
            code = res.first; body = res.second
        }
        if (code !in 200..299) throw RuntimeException("HTTP $code: $body")

        val json = JSONObject(body)
        val attrs = json.optJSONObject("data")?.optJSONObject("attributes")
        val stats = attrs?.optJSONObject("last_analysis_stats") ?: JSONObject()
        val harmless = stats.optInt("harmless")
        val suspicious = stats.optInt("suspicious")
        val malicious = stats.optInt("malicious")

        val verdict = when {
            malicious > 0 -> Verdict.MALICIOUS
            suspicious > 0 -> Verdict.SUSPICIOUS
            harmless > 0 -> Verdict.SAFE
            else -> Verdict.UNKNOWN
        }
        val score = kotlin.math.max(malicious * 20, suspicious * 10).coerceAtMost(100)
        val summary = when (verdict) {
            Verdict.MALICIOUS -> "URL marcat ca MALICIOUS de mai multe motoare."
            Verdict.SUSPICIOUS -> "Unele motoare marchează URL-ul ca SUSPICIOUS."
            Verdict.SAFE -> "Nu s-au găsit detecții relevante."
            Verdict.UNKNOWN -> "Raport insuficient."
        }
        val detailsUrl = attrs?.optString("permalink") ?: "https://www.virustotal.com/gui/url/$id"
        return SourceResult(SourceKind.VirusTotal, verdict, score, summary, if (wantDetails) detailsUrl else null)
    }


    // ---------- Google Safe Browsing ----------

    private fun gsbUrl(urlToCheckRaw: String): SourceResult {
        val key = BuildConfig.GSB_API_KEY.orEmpty()
        if (key.isBlank()) return SourceResult(SourceKind.GoogleSafeBrowsing, Verdict.UNKNOWN, summary = "Cheie API Google Safe Browsing lipsește.")

        val urlToCheck = normalizeUrl(urlToCheckRaw)
        val api = "https://safebrowsing.googleapis.com/v4/threatMatches:find?key=$key"
        val reqJson = JSONObject(
            mapOf(
                "client" to mapOf("clientId" to "evo-cyber", "clientVersion" to "1.0"),
                "threatInfo" to mapOf(
                    "threatTypes" to listOf("MALWARE","SOCIAL_ENGINEERING","UNWANTED_SOFTWARE","POTENTIALLY_HARMFUL_APPLICATION"),
                    "platformTypes" to listOf("ANY_PLATFORM"),
                    "threatEntryTypes" to listOf("URL"),
                    "threatEntries" to listOf(mapOf("url" to urlToCheck))
                )
            )
        )

        val (code, body) = postJsonWithCode(api, reqJson)
        if (code !in 200..299) throw RuntimeException("HTTP $code: $body")
        val matches: JSONArray? = JSONObject(body).optJSONArray("matches")
        val v = if (matches != null && matches.length() > 0) Verdict.MALICIOUS else Verdict.SAFE
        val sum = if (v == Verdict.MALICIOUS) "Potrivit GSB, URL periculos." else "Fără potriviri în GSB."
        return SourceResult(SourceKind.GoogleSafeBrowsing, v, score = if (v==Verdict.MALICIOUS) 80 else 0, summary = sum)
    }

    // ---------- urlscan.io with “Scan prevented” handling + search fallback ----------

    private fun urlscan(urlToCheck: String, wantDetails: Boolean): SourceResult {
        val key = BuildConfig.URLSCAN_API_KEY.orEmpty()
        if (key.isBlank()) return SourceResult(
            SourceKind.UrlScan, Verdict.UNKNOWN,
            summary = "Cheie API urlscan.io lipsește."
        )

        val target = normalizeUrl(urlToCheck)

        // 1) Submit (defaults to "public" – safer for most keys)
        val (submitCode, submitBody) = postJsonWithCode(
            "https://urlscan.io/api/v1/scan/",
            JSONObject(mapOf("url" to target, "visibility" to "public")),
            headers = mapOf("API-Key" to key, "Content-Type" to "application/json")
        )

        if (submitCode !in 200..299) {
            val bodyJson = runCatching { JSONObject(submitBody) }.getOrNull()
            val desc = listOf(
                bodyJson?.optString("description"),
                bodyJson?.optString("message"),
                submitBody
            ).firstOrNull { !it.isNullOrBlank() } ?: "Motiv nespecificat."
            val short = when {
                submitBody.contains("Scan prevented", true) ->
                    "urlscan.io a blocat scanarea acestui URL (politici/legale)."
                submitBody.contains("Invalid URL", true) ->
                    "URL invalid pentru urlscan.io. Încearcă cu schemă completă (http/https)."
                submitBody.contains("visibility", true) && submitBody.contains("public", true) ->
                    "Cheia permite doar vizibilitate PUBLIC."
                submitCode == 401 || submitCode == 403 ->
                    "Cheie API urlscan.io invalidă sau lipsă."
                submitCode == 429 ->
                    "Limită de rată urlscan.io atinsă. Reîncearcă mai târziu."
                else -> "urlscan.io a refuzat cererea ($submitCode)."
            }
            return SourceResult(SourceKind.UrlScan, Verdict.UNKNOWN, summary = short, error = desc)
        }

        val uuid = runCatching { JSONObject(submitBody).optString("uuid") }.getOrNull().orEmpty()
        if (uuid.isBlank()) {
            return SourceResult(SourceKind.UrlScan, Verdict.UNKNOWN,
                summary = "Trimiterea la urlscan.io a reușit, dar nu am primit UUID.",
                error = submitBody.take(400))
        }

        // 2) Poll
        val resultUrl = "https://urlscan.io/api/v1/result/$uuid/"
        val deadline = System.currentTimeMillis() + 60_000
        var result: JSONObject? = null
        while (System.currentTimeMillis() < deadline) {
            val (rc, rb) = getWithCode(resultUrl)
            if (rc == 200) {
                val r = runCatching { JSONObject(rb) }.getOrNull()
                if (r != null && r.has("verdicts")) { result = r; break }
            }
            Thread.sleep(1500)
        }

        if (result == null) {
            return SourceResult(
                SourceKind.UrlScan, Verdict.UNKNOWN,
                summary = "Analiza urlscan.io durează prea mult (timeout).",
                detailsUrl = "https://urlscan.io/result/$uuid"
            )
        }

        val overall = result.optJSONObject("verdicts")?.optJSONObject("overall")
        val malicious = overall?.optBoolean("malicious") ?: false
        val score = (overall?.optInt("score") ?: 0).coerceIn(0, 100)
        val verdict = when {
            malicious -> Verdict.MALICIOUS
            score >= 20 -> Verdict.SUSPICIOUS
            else -> Verdict.SAFE
        }
        val sum = when (verdict) {
            Verdict.MALICIOUS -> "urlscan.io a găsit indicii clare de pericol."
            Verdict.SUSPICIOUS -> "urlscan.io indică semnale de risc."
            Verdict.SAFE -> "urlscan.io nu a găsit probleme evidente."
            Verdict.UNKNOWN -> "Raport insuficient."
        }
        val details = result.optString("result", "https://urlscan.io/result/$uuid")
        return SourceResult(SourceKind.UrlScan, verdict, score, sum, if (wantDetails) details else null)
    }


    private fun urlscanSearchFallback(
        url: String,
        wantDetails: Boolean,
        summaryPrefix: String = ""
    ): SourceResult = try {
        val enc = URLEncoder.encode(url, "UTF-8")
        val (code, body) = getWithCode("https://urlscan.io/api/v1/search/?q=page.url:\"$enc\"")
        if (code != 200) throw RuntimeException(body)
        val arr = JSONObject(body).optJSONArray("results")
        if (arr != null && arr.length() > 0) {
            val first = arr.getJSONObject(0)
            val vAll = first.optJSONObject("verdicts")?.optJSONObject("overall")
            val malicious = vAll?.optBoolean("malicious") ?: false
            val score = (vAll?.optInt("score") ?: 0).coerceIn(0, 100)
            val v = when {
                malicious -> Verdict.MALICIOUS
                score >= 20 -> Verdict.SUSPICIOUS
                else -> Verdict.SAFE
            }
            val details = first.optString("result")
            val sum = when (v) {
                Verdict.MALICIOUS -> "Rezultat din indexul urlscan.io: periculos."
                Verdict.SUSPICIOUS -> "Rezultat din index: suspicios."
                Verdict.SAFE -> "Rezultat din index: nu sunt probleme evidente."
                Verdict.UNKNOWN -> "Insuficient."
            }
            SourceResult(SourceKind.UrlScan, v, score, summaryPrefix + sum, if (wantDetails) details else null)
        } else {
            SourceResult(SourceKind.UrlScan, Verdict.UNKNOWN, summary = summaryPrefix + "Nu există rezultate urlscan.io pentru acest URL.")
        }
    } catch (e: Exception) {
        SourceResult(SourceKind.UrlScan, Verdict.UNKNOWN, summary = summaryPrefix + "Index indisponibil.", error = e.message)
    }

    // ---------- Any.run (stub) ----------

    private fun anyrunStub(label: String): SourceResult {
        val key = BuildConfig.ANYRUN_API_KEY.orEmpty()
        val note = if (key.isBlank())
            "Integrarea Any.run necesită cheie API. Momentan rezultat indisponibil."
        else
            "Integrarea Any.run nu este completată în această versiune."
        return SourceResult(SourceKind.AnyRun, Verdict.UNKNOWN, summary = note)
    }
}
