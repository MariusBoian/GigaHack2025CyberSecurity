package md.evo.cyber.core.demo

import md.evo.cyber.core.model.AlertItem
import java.time.Instant

object DemoData {
    val alerts: List<AlertItem> = listOf(
        AlertItem(
            id = "demo-1",
            title = "Avertizare: Campanie de phishing bancar",
            source = "stisc.gov.md",
            date = Instant.now().minusSeconds(3600).toString(),
            link = "https://stisc.gov.md/ro/alerte",
            tags = listOf("phishing", "banking")
        ),
        AlertItem(
            id = "demo-2",
            title = "Vulnerabilitate zero-day în software popular",
            source = "cyberevent.gov.md",
            date = Instant.now().minusSeconds(6*3600).toString(),
            link = "https://cyberevent.gov.md",
            tags = listOf("zero-day", "CVE")
        )
    )
}
