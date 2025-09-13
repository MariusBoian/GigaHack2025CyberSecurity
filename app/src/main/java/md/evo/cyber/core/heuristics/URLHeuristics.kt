package md.evo.cyber.core.heuristics

import md.evo.cyber.core.model.VerdictStatus
import java.net.URI

object URLHeuristics {

    private val riskyTLDs = setOf(
        "zip","mov","country","gq","tk","ml","cf","xyz","top","kim","men","work","click","help"
    )

    /** Returns (score, reasons) like the Swift version. */
    fun assess(raw: String): Pair<Int, MutableList<String>> {
        val trimmed = raw.trim()
        val url = runCatching { URI(trimmed) }.getOrNull()
            ?: return 80 to mutableListOf("URL invalid")

        var score = 0
        val reasons = mutableListOf<String>()

        val scheme = url.scheme?.lowercase()
        if (scheme != "https") { score += 20; reasons += "Lipsește HTTPS" }

        val host = url.host ?: ""
        val tld = host.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        if (tld in riskyTLDs) { score += 20; reasons += "TLD cu risc ($tld)" }

        // Approx: IDN/homograph (very rough)
        if (host.any { it.code > 127 }) { score += 20; reasons += "Domeniu IDN (posibil homograf)" }

        val path = url.rawPath ?: ""
        if (runCatching { java.net.URLDecoder.decode(path, "UTF-8") }.getOrDefault(path).length > 60) {
            score += 10; reasons += "Cale foarte lungă"
        }
        val query = url.rawQuery ?: ""
        if (query.contains("=") && query.length > 50) { score += 10; reasons += "Mulți parametri query" }

        val phishTerms = listOf("login","update","secure","verify","account","invoice","payment","bank")
        if (phishTerms.any { host.contains(it, ignoreCase = true) }) {
            score += 10; reasons += "Termen suspect în domeniu"
        }

        score = score.coerceAtMost(100)
        return score to reasons
    }

    fun statusFrom(score: Int): VerdictStatus = when (score) {
        in 0..30 -> VerdictStatus.safe
        in 31..60 -> VerdictStatus.suspicious
        else -> VerdictStatus.malicious
    }
}
