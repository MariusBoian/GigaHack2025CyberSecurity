package md.evo.cyber.core.report

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Minimal, structured incident report.
 * PII is optional; when anonymous=true we exclude name/email entirely.
 */
data class IncidentReport(
    val anonymous: Boolean,
    val contact: Contact?,            // null when anonymous
    val description: String,          // sanitized
    val context: ClientContext,       // device/app/locale/time
    val tags: List<String> = emptyList(), // optional categorization
    val attachments: List<AttachmentRef> = emptyList() // placeholder for future upload IDs
) {
    data class Contact(val name: String?, val email: String?)
    data class ClientContext(
        val platform: String,         // "android"
        val sdkInt: Int,              // Build.VERSION.SDK_INT
        val appVersion: String,       // e.g. "1.0.3"
        val locale: String,           // IETF tag, e.g. "ro-MD"
        val timestampIso: String = DateTimeFormatter.ISO_INSTANT.format(Instant.now())
    )
    data class AttachmentRef(val type: String, val id: String)

    fun toJson(): JSONObject = JSONObject().apply {
        put("anonymous", anonymous)
        if (!anonymous && contact != null) {
            put("contact", JSONObject().apply {
                contact.name?.let { put("name", it) }
                contact.email?.let { put("email", it) }
            })
        }
        put("description", description)
        put("context", JSONObject().apply {
            put("platform", context.platform)
            put("sdkInt", context.sdkInt)
            put("appVersion", context.appVersion)
            put("locale", context.locale)
            put("timestamp", context.timestampIso)
        })
        if (tags.isNotEmpty()) put("tags", JSONArray(tags))
        if (attachments.isNotEmpty()) {
            put("attachments", JSONArray(attachments.map {
                JSONObject().apply { put("type", it.type); put("id", it.id) }
            }))
        }
    }

    companion object {
        /** Trim, bound length, and strip control chars (except \n and \t). */
        fun sanitizeText(input: String, maxLen: Int = 4000): String =
            input.replace(Regex("[\\p{Cntrl}&&[^\n\t]]"), " ")
                .trim()
                .take(maxLen)

        fun emailLooksValid(s: String): Boolean =
            Regex("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$",
                RegexOption.IGNORE_CASE).matches(s)
    }
}
