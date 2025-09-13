import Foundation

enum BackendConfig {
    static let baseURL: URL? = URL(string: "https://sandbox.example.md/api")
    static let maxPollSeconds: Int = 90
    static let pollIntervalSeconds: Int = 3
}
