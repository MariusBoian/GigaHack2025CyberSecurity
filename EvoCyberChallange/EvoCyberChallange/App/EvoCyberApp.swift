import SwiftUI

@main
struct EvoCyberChallangeApp: App {
    init() {
        Theme.apply()
    }

    var body: some Scene {
        WindowGroup {
            RootTabView()
                .preferredColorScheme(.dark)
        }
    }
}
