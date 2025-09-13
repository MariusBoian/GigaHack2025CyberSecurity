package md.evo.cyber.core.ai

import android.util.Base64
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class OpenAiVisionClient(
    apiKey: String,
    private val model: String = "gpt-4o-mini"   // chat + vision
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .connectTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("Authorization", "Bearer $apiKey")
                    .header("Content-Type", "application/json")
                    .build()
            )
        }
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    /**
     * Sends the screenshot to Chat Completions with response_format=json_object
     * and parses a strict JSON answer into PhishingAssessment.
     */
    @Throws(Exception::class)
    fun assessScreenshot(imageBytes: ByteArray): PhishingAssessment {
        val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
        val dataUrl = "data:image/png;base64,$b64"

        // Use /v1/chat/completions (NOT /v1/responses). No response_format/text_format headaches.
        val payload = """
            {
              "model": "$model",
              "response_format": { "type": "json_object" },
              "messages": [
                {
                  "role": "system",
                  "content": "You are a cybersecurity analyst. The user uploads a screenshot (email, website, message, login page, invoice, etc.). Determine phishing risk conservatively. OUTPUT STRICT JSON ONLY with EXACTLY this schema: { \"verdict\": \"Safe\" | \"Suspicious\" | \"Malicious\" | \"Unknown\", \"rating\": 0-100, \"rationale\": \"...\", \"indicators\": [\"...\"], \"recommendedActions\": [\"...\"] }"
                },
                {
                  "role": "user",
                  "content": [
                    { "type": "text", "text": "Is this phishing? Return JSON only." },
                    { "type": "image_url", "image_url": { "url": "$dataUrl" } }
                  ]
                }
              ]
            }
        """.trimIndent()

        val req = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .post(payload.toRequestBody(JSON)) // ✅ modern OkHttp API
            .build()

        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("OpenAI error: ${resp.code} ${resp.message} $body")
            }

            // choices[0].message.content is a JSON string (because response_format=json_object)
            val content = json.parseToJsonElement(body)
                .jsonObject["choices"]!!.jsonArray[0]
                .jsonObject["message"]!!.jsonObject["content"]!!
                .jsonPrimitive.content

            // Parse strict JSON; if model ever wraps text, salvage inner JSON.
            return try {
                json.decodeFromString<PhishingAssessment>(content)
            } catch (_: Exception) {
                val s = content.indexOf('{'); val e = content.lastIndexOf('}')
                if (s >= 0 && e > s) {
                    json.decodeFromString(
                        PhishingAssessment.serializer(),
                        content.substring(s, e + 1)
                    )
                } else error("Could not parse model JSON: $content")
            }
        }
    }
}
