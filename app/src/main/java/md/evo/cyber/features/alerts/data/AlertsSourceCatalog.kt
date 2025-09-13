package md.evo.cyber.features.alerts.data

data class AlertSource(
    val id: String,         // stable id
    val name: String,       // user-facing label
    val url: String         // RSS/Atom or HTML landing
)

/** Official + well-known providers. Add more if needed. */
object AlertSourceCatalog {
    val All: List<AlertSource> = listOf(
        AlertSource("cyberevent", "cyberevent.gov.md", "https://cyberevent.gov.md"),
        AlertSource("stisc", "STISC – Alerte", "https://stisc.gov.md/ro/alerte"),
        AlertSource("securelist", "Kaspersky Securelist", "https://securelist.com/feed/"),
        AlertSource("cisa", "CISA Alerts (US)", "https://www.cisa.gov/uscert/ncas/alerts.xml"),
        AlertSource("talos", "Cisco Talos Blog", "https://blog.talosintelligence.com/feed/")
    )

    fun byId(id: String): AlertSource? = All.firstOrNull { it.id == id }
}
