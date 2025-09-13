package md.evo.cyber.core.model

import kotlinx.serialization.Serializable

/** Simple traffic-light verdict used across sources. */
@Serializable
enum class Verdict { SAFE, SUSPICIOUS, MALICIOUS, UNKNOWN }

/** Which engine produced the verdict. */
@Serializable
enum class SourceKind { VirusTotal, GoogleSafeBrowsing, URLScan, AnyRun }

/** Per-source result shown in the UI. */
@Serializable
data class SourceResult(
    val source: SourceKind,
    val verdict: Verdict,
    val summary: String,             // short line: "5 engines flagged", "No threats found", etc.
    val score: Int? = null,          // e.g. VT malicious count, URLScan score, ANY.RUN score
    val details: Map<String, String>? = null, // optional extra fields when "Include details" is ON
    val reportUrl: String? = null,   // deep link to provider report if available
    val error: String? = null        // non-null if this source failed/unavailable
)

/** Consolidated pack for the screen (list of sources + overall). */
@Serializable
data class MultiScanResult(
    val items: List<SourceResult>,
    val overall: Verdict
)

/** Combines traffic-light with text color hex (UI convenience). */
fun Verdict.colorHex(): String = when (this) {
    Verdict.SAFE -> "#2E7D32"       // green
    Verdict.SUSPICIOUS -> "#F9A825" // amber
    Verdict.MALICIOUS -> "#C62828"  // red
    Verdict.UNKNOWN -> "#607D8B"    // blue-gray
}
