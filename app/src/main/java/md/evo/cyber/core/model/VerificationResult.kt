package md.evo.cyber.core.model

data class SourceReason(
    val source: String,
    val detail: String,
    val link: String? = null
)

data class VerificationResult(
    val verdict: VerdictStatus,
    val reasons: List<SourceReason>,
    val inspectedAtMillis: Long = System.currentTimeMillis()
)
