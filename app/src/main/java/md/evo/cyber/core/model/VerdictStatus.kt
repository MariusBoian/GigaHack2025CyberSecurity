package md.evo.cyber.core.model

enum class VerdictStatus {
    safe, suspicious, malicious, unknown;

    /** Used by UI to map to traffic-light colors */
    val colorName: String
        get() = when (this) {
            safe -> "Green"
            suspicious -> "Yellow"
            malicious -> "Red"
            unknown -> "Gray"
        }
}
