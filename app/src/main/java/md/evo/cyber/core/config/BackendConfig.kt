package md.evo.cyber.core.config

/** Runtime configuration for backend endpoints and polling. */
object BackendConfig {
    /**
     * Base URL of your backend (e.g. "https://evo-backend.example.com/api").
     * Set this at app startup or read from BuildConfig.
     */
    var baseUrl: String? = null

    /** Max total seconds to poll analysis job before timing out. */
    const val maxPollSeconds: Int = 25

    /** Seconds to wait between polling attempts. */
    const val pollIntervalSeconds: Int = 2
}
