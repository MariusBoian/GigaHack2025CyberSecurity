package md.evo.cyber.core.model

data class AlertItem(
    val id: String,
    val title: String,
    val date: String,          // keep as raw string for UI; we parse only for sorting
    val source: String,
    val link: String? = null,
    val summary: String? = null,
    val tags: List<String> = emptyList()
)
