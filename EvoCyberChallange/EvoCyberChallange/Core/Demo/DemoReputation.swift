import Foundation

/// Local, deterministic simulator for URL/file verdicts.
/// Uses simple rules + randomness (when not forced) to mimic real outcomes.
enum DemoReputation {

    static func simulateUrl(_ urlString: String) async -> (VerdictStatus, String) {
        if let forced = DemoMode.forceVerdict { return (forced, "Forțat din DemoMode") }

        // Basic rule set
        let lower = urlString.lowercased()
        var score = 0
        var reasons: [String] = []

        if !lower.hasPrefix("https://") { score += 20; reasons.append("Lipsește HTTPS") }
        if lower.contains(".zip") || lower.contains(".mov") { score += 20; reasons.append("TLD cu risc (zip/mov)") }
        if lower.contains("login") || lower.contains("secure") || lower.contains("verify") {
            score += 15; reasons.append("Termeni de phishing în URL")
        }
        if lower.contains("gov.md") { score -= 10; reasons.append("Domeniu guvernamental") }
        if lower.count > 70 { score += 10; reasons.append("URL foarte lung") }

        // A touch of randomness to keep it lively (bounded)
        score += Int.random(in: -5...10)
        score = max(0, min(100, score))

        let status = URLHeuristics.status(from: score)
        let why = reasons.isEmpty ? "Fără semnale negative" : reasons.joined(separator: " • ")
        return (status, "Scor: \(score)/100 • \(why)")
    }

    static func simulateFile(hash sha256: String) async -> (VerdictStatus, String) {
        if let forced = DemoMode.forceVerdict { return (forced, "Forțat din DemoMode") }

        if let mapped = DemoData.sampleFileVerdicts[sha256] {
            let tag: String
            switch mapped {
            case .safe: tag = "hash cunoscut ca benign"
            case .suspicious: tag = "hash cu reputație mixtă"
            case .malicious: tag = "hash cunoscut malițios"
            case .unknown: tag = "hash necunoscut"
            }
            return (mapped, "DemoData: \(tag)")
        }
        // Unknown hashes → light suspicion
        return (.suspicious, "Hash necunoscut în mapa demo → Suspicios")
    }
}
