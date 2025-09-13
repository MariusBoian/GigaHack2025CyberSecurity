import Foundation

@MainActor
final class AlertsService: ObservableObject {
    static let shared = AlertsService()
    private init() {}

    // Where we fetch from when DemoMode is OFF
    var sources: [URL] = [
        URL(string: "https://cyberevent.gov.md")!,
        URL(string: "https://stisc.gov.md/ro/alerte")!
    ]

    func fetchAll() async -> [AlertItem] {
        // Demo mode: return canned items after a small delay
        if DemoMode.enabled {
            try? await Task.sleep(nanoseconds: UInt64(DemoMode.networkDelayMs) * 1_000_000)
            return DemoData.alerts
        }

        var all: [AlertItem] = []
        for src in sources {
            do {
                let items = try await fetch(from: src)
                all.append(contentsOf: items)
            } catch {
                print("[AlertsService] \(src) error: \(error)")
            }
        }

        // De-dup and return
        var seen = Set<String>()
        let dedup = all.filter { item in
            let key = "\(item.title)|\(item.date)"
            if seen.contains(key) { return false }
            seen.insert(key); return true
        }
        return dedup
    }

    private func fetch(from url: URL) async throws -> [AlertItem] {
        let (data, resp) = try await URLSession.shared.data(from: url)
        guard let http = resp as? HTTPURLResponse, (200..<300).contains(http.statusCode) else {
            throw URLError(.badServerResponse)
        }
        let text = String(data: data, encoding: .utf8) ?? ""

        // Heuristic: try RSS/Atom first, else HTML fallback
        if (text.trimmingCharacters(in: .whitespacesAndNewlines).hasPrefix("<") &&
            (text.contains("<rss") || text.contains("<feed"))) {
            return parseFeedXML(text, sourceHost: url.host ?? url.absoluteString)
        } else {
            return parseHTMLFallback(text, base: url)
        }
    }

    // MARK: - Minimal RSS/Atom parsing

    private func parseFeedXML(_ xml: String, sourceHost: String) -> [AlertItem] {
        var items: [AlertItem] = []

        // RSS: <item>…</item>
        let itemRegex = try! NSRegularExpression(pattern: "<item[\\s\\S]*?</item>", options: [.caseInsensitive])
        let feedItems = itemRegex.matches(in: xml, range: NSRange(xml.startIndex..., in: xml))
        if !feedItems.isEmpty {
            for m in feedItems {
                let chunk = (xml as NSString).substring(with: m.range)
                let title = first(in: chunk, tag: "title") ?? ""
                let linkStr = first(in: chunk, tag: "link")
                let date = first(in: chunk, tag: "pubDate") ?? ""
                let desc = first(in: chunk, tag: "description")

                items.append(.init(
                    id: UUID().uuidString,
                    title: title.decodedHTMLEntities,
                    date: date,
                    source: sourceHost,
                    link: linkStr.flatMap { URL(string: $0.trimmingCharacters(in: .whitespacesAndNewlines)) },
                    summary: desc?.strippedHTML.decodedHTMLEntities
                ))
            }
            return items
        }

        // Atom: <entry>…</entry>
        let entryRegex = try! NSRegularExpression(pattern: "<entry[\\s\\S]*?</entry>", options: [.caseInsensitive])
        let entries = entryRegex.matches(in: xml, range: NSRange(xml.startIndex..., in: xml))
        for m in entries {
            let chunk = (xml as NSString).substring(with: m.range)
            let title = first(in: chunk, tag: "title") ?? ""
            let linkStr = firstAttribute(in: chunk, tag: "link", attr: "href")
            let date = first(in: chunk, tag: "updated") ?? ""
            let sum = first(in: chunk, tag: "summary") ?? first(in: chunk, tag: "content")

            items.append(.init(
                id: UUID().uuidString,
                title: title.decodedHTMLEntities,
                date: date,
                source: sourceHost,
                link: linkStr.flatMap { URL(string: $0) },
                summary: sum?.strippedHTML.decodedHTMLEntities
            ))
        }
        return items
    }

    /// Returns inner text for `<tag>inner</tag>` or nil if not found.
    private func first(in xml: String, tag: String) -> String? {
        if let r = xml.range(of: "<\(tag)[^>]*>([\\s\\S]*?)</\(tag)>", options: .regularExpression) {
            let outer = String(xml[r])
            if let r2 = outer.range(of: ">([\\s\\S]*?)<", options: .regularExpression) {
                let captured = String(outer[r2])           // e.g. ">inner<"
                let trimmed = String(captured.dropFirst().dropLast()) // "inner"
                return trimmed
            }
        }
        return nil
    }

    /// Returns attribute value for `<tag attr="value">` or nil.
    private func firstAttribute(in xml: String, tag: String, attr: String) -> String? {
        if let r = xml.range(of: "<\(tag)[^>]*\\s\(attr)\\s*=\\s*\"([^\"]+)\"", options: .regularExpression) {
            let s = String(xml[r])
            if let r2 = s.range(of: "\"([^\"]+)\"", options: .regularExpression) {
                return String(s[r2]).replacingOccurrences(of: "\"", with: "")
            }
        }
        return nil
    }

    // MARK: - HTML fallback (very tolerant)

    private func parseHTMLFallback(_ html: String, base: URL) -> [AlertItem] {
        var items: [AlertItem] = []
        let anchorRx = try! NSRegularExpression(
            pattern: "<a\\s+[^>]*href\\s*=\\s*\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>",
            options: [.caseInsensitive]
        )
        let matches = anchorRx.matches(in: html, range: NSRange(html.startIndex..., in: html))
        for m in matches.prefix(30) { // limit
            let href = (html as NSString).substring(with: m.range(at: 1))
            var title = (html as NSString).substring(with: m.range(at: 2)).strippedHTML.decodedHTMLEntities
            title = title.replacingOccurrences(of: "\n", with: " ").trimmingCharacters(in: .whitespacesAndNewlines)
            guard title.count > 5 else { continue }
            let link = URL(string: href, relativeTo: base)
            items.append(.init(
                id: UUID().uuidString,
                title: title,
                date: "", // unknown from HTML
                source: base.host ?? base.absoluteString,
                link: link,
                summary: nil
            ))
        }
        return items
    }
}

// MARK: - Helpers

private extension String {
    var strippedHTML: String {
        replacingOccurrences(of: "<[^>]+>", with: "", options: .regularExpression, range: nil)
    }
    var decodedHTMLEntities: String {
        let attr = try? NSAttributedString(
            data: Data(utf8),
            options: [
                .documentType: NSAttributedString.DocumentType.html,
                .characterEncoding: String.Encoding.utf8.rawValue
            ],
            documentAttributes: nil
        )
        return attr?.string ?? self
    }
}
