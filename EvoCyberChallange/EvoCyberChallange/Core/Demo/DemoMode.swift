import Foundation

/// Global flags for simulator/demo runs.
/// Toggle `enabled` to true to force the app to use local mock data & fake latencies.
enum DemoMode {
    /// If true, Alerts use `DemoData.alerts`, and Verify uses `DemoReputation` instead of live services.
    static var enabled: Bool = true

    /// Artificial network delay (milliseconds) to mimic remote calls.
    static var networkDelayMs: Int = 700

    /// Optional override to force a specific verdict in the Verify screen (nil = auto).
    static var forceVerdict: VerdictStatus? = nil
}
