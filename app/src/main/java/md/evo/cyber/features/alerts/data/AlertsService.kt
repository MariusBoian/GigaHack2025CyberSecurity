package md.evo.cyber.features.alerts.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import md.evo.cyber.core.demo.DemoData
import md.evo.cyber.core.demo.DemoMode
import md.evo.cyber.core.model.AlertItem
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.URI
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.UUID
import java.util.concurrent.TimeUnit

class AlertsService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    /** Where we fetch from when DemoMode is OFF */
    var sources: List<String> = listOf(
        "https://cyberevent.gov.md",           // Gov platform for cyber events
        "https://stisc.gov.md/ro/alerte"       // STISC alerts page
    )

    /** Optional domain allowlist (e.g. setOf("cyberevent.gov.md", "stisc.gov.md")) */
    var allowHosts: Set<String>? = null

    /** Max items parsed per source to keep UI snappy */
    var maxPerSource: Int = 40

    suspend fun fetchAll(): List<AlertItem> = withContext(Dispatchers.IO) {
        if (DemoMode.enabled) {
            delay(DemoMode.networkDelayMs.toLong())
            return@withContext DemoData.alerts
        }

        val results = mutableListOf<AlertItem>()
        for (src in sources) {
            runCatching { fetchFrom(src) }
                .onSuccess { results += it }
                .onFailure { /* ignore individual source failures in prototype */ }
        }

        // De-dup by (title|link) or (title|date) and sort (newest first where date parseable)
        val seen = HashSet<String>()
        results.filter { item ->
            val key = "${item.title}|${item.link ?: item.date}"
            if (key in seen) false else { seen += key; true }
        }.sortedByDescending { parseDate(it.date) ?: Instant.EPOCH }
    }

    // -- per-source fetch --

    private fun fetchFrom(url: String): List<AlertItem> {
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string().orEmpty()
            val ctype = resp.header("Content-Type").orEmpty().lowercase()

            val host = sourceHost(url)
            if (!isAllowed(host)) return emptyList()

            return when {
                looksLikeFeed(ctype, body) -> parseRssAtom(body, host)
                else -> parseHtmlPage(body, url, host)
            }.take(maxPerSource)
        }
    }

    // -- detection --

    private fun looksLikeFeed(contentType: String, text: String): Boolean {
        if (contentType.contains("xml") || contentType.contains("rss") || contentType.contains("atom")) return true
        val t = text.trimStart()
        return t.startsWith("<") && (t.contains("<rss", ignoreCase = true) || t.contains("<feed", ignoreCase = true))
    }

    private fun isAllowed(host: String): Boolean =
        allowHosts?.let { host in it } ?: true

    // -- feed parsing (RSS/Atom) --

    private fun parseRssAtom(xml: String, source: String): List<AlertItem> {
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())

        // RSS: <item>*
        val rssItems = doc.select("rss channel item")
        if (rssItems.isNotEmpty()) {
            return rssItems.map { it ->
                val title = it.selectFirst("title")?.text().orEmpty().clean()
                val link = it.selectFirst("link")?.text()?.ifBlank { null }
                val pub = it.selectFirst("pubDate")?.text()?.clean().orEmpty()
                val desc = it.selectFirst("description")?.text()?.clean()
                AlertItem(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    date = pub,
                    source = source,
                    link = link,
                    summary = desc
                )
            }
        }

        // Atom: <entry>*
        val atomEntries = doc.select("feed > entry")
        if (atomEntries.isNotEmpty()) {
            return atomEntries.map { e ->
                val title = e.selectFirst("title")?.text().orEmpty().clean()
                val linkHref = e.select("link[rel=alternate][href]").firstOrNull()?.attr("href")
                    ?: e.select("link[href]").firstOrNull()?.attr("href")
                val updated = (e.selectFirst("updated")?.text()
                    ?: e.selectFirst("published")?.text()).orEmpty().clean()
                val sum = (e.selectFirst("summary")?.text()
                    ?: e.selectFirst("content")?.text())?.clean()
                AlertItem(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    date = updated,
                    source = source,
                    link = linkHref,
                    summary = sum
                )
            }
        }

        return emptyList()
    }

    // -- HTML parsing fallback (very tolerant) --

    private fun parseHtmlPage(html: String, baseUrl: String, source: String): List<AlertItem> {
        val doc = Jsoup.parse(html, baseUrl)

        // Prefer article/alert sections, fall back to all anchors
        val anchors = doc.select(
            "article a[href], section a[href], .news a[href], .alert a[href], a[href]"
        )

        val items = mutableListOf<AlertItem>()
        for (a in anchors) {
            val title = a.text().clean()
            if (title.length < 6) continue

            val href = a.absUrl("href").ifBlank { null } ?: continue

            // Try to find a nearby <time> or meta date
            val timeText = a.closest("article, li, div")?.selectFirst("time")?.text()?.clean()
                ?: doc.selectFirst("meta[property=article:published_time]")?.attr("content")?.clean()
                ?: ""

            val summary = a.closest("article, li, div")
                ?.selectFirst("p")?.text()?.clean()

            items += AlertItem(
                id = UUID.randomUUID().toString(),
                title = title,
                date = timeText,
                source = source,
                link = href,
                summary = summary
            )
        }
        return items
    }

    // -- helpers --

    private fun sourceHost(url: String): String = runCatching { URI(url).host ?: url }.getOrDefault(url)

    private fun String.clean(): String =
        org.jsoup.parser.Parser.unescapeEntities(this, true)
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun parseDate(raw: String?): Instant? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim()
        val fmt = DateTimeFormatter.RFC_1123_DATE_TIME
        return try {
            fmt.parse(s, OffsetDateTime::from).toInstant()
        } catch (_: DateTimeParseException) {
            try { Instant.parse(s) } catch (_: Exception) {
                try { OffsetDateTime.parse(s).toInstant() } catch (_: Exception) {
                    null
                }
            }
        }
    }
}
