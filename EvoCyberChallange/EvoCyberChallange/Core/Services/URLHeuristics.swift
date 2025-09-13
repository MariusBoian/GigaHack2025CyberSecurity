import Foundation
enum URLHeuristics {
    static let riskyTLDs: Set<String> = [
        "zip","mov","country","gq","tk","ml","cf","xyz","top","kim","men","work","click","help"
    ]

    static func assess(_ raw: String) -> (score: Int, reasons: [String]) {
        guard let url = URL(string: raw.trimmingCharacters(in: .whitespacesAndNewlines)) else {
            return (80, ["URL invalid"])
        }
        var score = 0
        var reasons: [String] = []

        if (url.scheme?.lowercased() ?? "") != "https" {
            score += 20
            reasons.append("Lipsește HTTPS")
        }

        if let host = url.host, let tld = host.split(separator: ".").last.map(String.init),
           riskyTLDs.contains(tld.lowercased()) {
            score += 20
            reasons.append("TLD cu risc (\(tld))")
        }

        if let host = url.host, !host.canBeConverted(to: .ascii) {
            score += 20
            reasons.append("Domeniu IDN (posibil homograf)")
        }

        if let path = url.path.removingPercentEncoding, path.count > 60 { score += 10; reasons.append("Cale foarte lungă") }
        if url.query?.contains("=") == true && (url.query?.count ?? 0) > 50 { score += 10; reasons.append("Mulți parametri query") }

        let phishTerms = ["login","update","secure","verify","account","invoice","payment","bank"]
        if let host = url.host {
            for term in phishTerms where host.localizedCaseInsensitiveContains(term) {
                score += 10; reasons.append("Termen suspect în domeniu: \(term)"); break
            }
        }

        score = min(score, 100)
        return (score, reasons)
    }

    static func status(from combinedScore: Int) -> VerdictStatus {
        switch combinedScore {
        case 0...30:   return .safe
        case 31...60:  return .suspicious
        default:       return .malicious
        }
    }
}
