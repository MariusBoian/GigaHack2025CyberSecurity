import Foundation

public enum Verdict: String, Codable {
    case safe, suspicious, malicious, unknown

    // Used by the UI to map to traffic-light colors
    var colorName: String {
        switch self {
        case .safe: return "Green"
        case .suspicious: return "Yellow"
        case .malicious: return "Red"
        case .unknown: return "Gray"
        }
    }
}
