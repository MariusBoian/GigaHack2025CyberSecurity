package md.evo.cyber.core.demo

object DemoMode {
    /** Master flag: when ON, data is served from DemoData instead of network */
    var enabled: Boolean = true

    /** Simulated network delay (ms) for more realistic UI testing */
    var networkDelayMs: Int = 350
}
