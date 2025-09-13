package md.evo.cyber.core.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PhishingAssessment(
    val verdict: Verdict,              // Safe | Suspicious | Malicious | Unknown
    val rating: Int,                   // 0..100
    val rationale: String,
    val indicators: List<String> = emptyList(),
    val recommendedActions: List<String> = emptyList()
)

@Serializable
enum class Verdict {
    @SerialName("Safe") SAFE,
    @SerialName("Suspicious") SUSPICIOUS,
    @SerialName("Malicious") MALICIOUS,
    @SerialName("Unknown") UNKNOWN
}
