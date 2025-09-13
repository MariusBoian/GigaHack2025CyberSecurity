import Foundation

struct ReputationAggregator {
    var gsbApiKey: String? = nil
    var urlscanApiKey: String? = nil
    var otxApiKey: String? = nil
    var malwareBazaarEnabled: Bool = true

    // MARK: Public

    func checkUrl(_ urlString: String) async -> (VerdictStatus, String) {
        var (score, reasons) = URLHeuristics.assess(urlString)
        if let k = gsbApiKey, !k.isEmpty {
            if await gsbHit(urlString, apiKey: k) {
                score += 50
                reasons.append("Google Safe Browsing match")
            }
        }
        if await urlhausUrlHit(urlString) == true {
            score += 40
            reasons.append("URLhaus listat ca malițios")
        }
        if let k = otxApiKey, await otxUrlPulseCount(urlString, apiKey: k) > 0 {
            score += 25
            reasons.append("OTX: raportări pulse pentru URL")
        }

        if await urlscanSeen(urlString, apiKey: urlscanApiKey) {
            reasons.append("urlscan.io: URL observat public")
            score += 5
        }

        score = min(score, 100)
        let status = URLHeuristics.status(from: score)
        return (status, reasons.isEmpty ? "Fără semnale negative" : reasons.joined(separator: " • "))
    }

    func checkFile(hash sha256: String) async -> (VerdictStatus, String) {
        var score = 0
        var reasons: [String] = []

        if malwareBazaarEnabled, await malwareBazaarHit(sha256) {
            score += 70
            reasons.append("MalwareBazaar: hash cunoscut malițios")
        }

        if let k = otxApiKey, await otxFilePulseCount(sha256, apiKey: k) > 0 {
            score += 25
            reasons.append("OTX: raportări pulse pentru hash")
        }

        let status = URLHeuristics.status(from: score)
        return (status, reasons.isEmpty ? "Hash necunoscut în sursele consultate" : reasons.joined(separator: " • "))
    }

    private func gsbHit(_ url: String, apiKey: String) async -> Bool {
        struct Req: Encodable {
            struct Client: Encodable { let clientId = "EvoCyber", clientVersion = "1.0" }
            struct ThreatInfo: Encodable {
                let threatTypes = ["MALWARE","SOCIAL_ENGINEERING","UNWANTED_SOFTWARE","POTENTIALLY_HARMFUL_APPLICATION"]
                let platformTypes = ["ANY_PLATFORM"]
                let threatEntryTypes = ["URL"]
                let threatEntries: [[String: String]]
            }
            let client = Client()
            let threatInfo: ThreatInfo
        }

        let body = Req(threatInfo: .init(threatEntries: [["url": url]]))
        let endpoint = URL(string: "https://safebrowsing.googleapis.com/v4/threatMatches:find?key=\(apiKey)")!
        var req = URLRequest(url: endpoint); req.httpMethod = "POST"
        req.addValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = try? JSONEncoder().encode(body)

        do {
            let (data, resp) = try await URLSession.shared.data(for: req)
            guard (resp as? HTTPURLResponse)?.statusCode == 200 else { return false }
            if let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let matches = obj["matches"] as? [[String: Any]], !matches.isEmpty {
                return true
            }
        } catch { return false }
        return false
    }

    private func urlhausUrlHit(_ url: String) async -> Bool {
        guard let endpoint = URL(string: "https://urlhaus-api.abuse.ch/v1/url/") else { return false }
        var req = URLRequest(url: endpoint); req.httpMethod = "POST"
        req.addValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        let body = "url=\(url)".addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? "url=\(url)"
        req.httpBody = body.data(using: .utf8)
        do {
            let (data, _) = try await URLSession.shared.data(for: req)
            if let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let status = obj["query_status"] as? String, status == "ok" {
                if let threat = obj["threat"] as? String, !threat.isEmpty { return true }
            }
        } catch { return false }
        return false
    }

    private func urlscanSeen(_ url: String, apiKey: String?) async -> Bool {
        let q = "page.url:\"\(url)\"".addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        guard let endpoint = URL(string: "https://urlscan.io/api/v1/search/?q=\(q)") else { return false }
        var req = URLRequest(url: endpoint)
        if let key = apiKey, !key.isEmpty { req.addValue(key, forHTTPHeaderField: "API-Key") }
        do {
            let (data, _) = try await URLSession.shared.data(for: req)
            if let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let total = obj["total"] as? Int { return total > 0 }
        } catch { return false }
        return false
    }

    private func otxUrlPulseCount(_ url: String, apiKey: String) async -> Int {
        guard let u = URL(string: "https://otx.alienvault.com/api/v1/indicators/url/\(url.addingPercentEncoding(withAllowedCharacters: .urlHostAllowed) ?? "")/general") else { return 0 }
        var req = URLRequest(url: u); req.addValue(apiKey, forHTTPHeaderField: "X-OTX-API-KEY")
        do {
            let (data, _) = try await URLSession.shared.data(for: req)
            if let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let pulse = (obj["pulse_info"] as? [String: Any])?["count"] as? Int { return pulse }
        } catch { return 0 }
        return 0
    }

    private func malwareBazaarHit(_ sha256: String) async -> Bool {
        guard let endpoint = URL(string: "https://mb-api.abuse.ch/api/v1/") else { return false }
        var req = URLRequest(url: endpoint); req.httpMethod = "POST"
        req.addValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        req.httpBody = "query=hash&hash=\(sha256)".data(using: .utf8)
        do {
            let (data, _) = try await URLSession.shared.data(for: req)
            if let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let status = obj["query_status"] as? String, status == "ok" {
                return true
            }
        } catch { return false }
        return false
    }

    private func otxFilePulseCount(_ sha256: String, apiKey: String) async -> Int {
        guard let u = URL(string: "https://otx.alienvault.com/api/v1/indicators/file/\(sha256)/general") else { return 0 }
        var req = URLRequest(url: u); req.addValue(apiKey, forHTTPHeaderField: "X-OTX-API-KEY")
        do {
            let (data, _) = try await URLSession.shared.data(for: req)
            if let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let pulse = (obj["pulse_info"] as? [String: Any])?["count"] as? Int { return pulse }
        } catch { return 0 }
        return 0
    }
}
