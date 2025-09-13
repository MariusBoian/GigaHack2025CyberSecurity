import SwiftUI

/// Main tab bar (simple and robust; no deprecated APIs).
struct RootTabView: View {
    @State private var selection: Int = 2   // center tab selected by default

    var body: some View {
        TabView(selection: $selection) {

            // 1) Profil
            PlaceholderScreen(title: "Profil")
                .tabItem { Label("Profil", systemImage: "person.crop.circle") }
                .tag(0)

            // 2) Documente
            PlaceholderScreen(title: "Documente")
                .tabItem { Label("Documente", systemImage: "doc.text") }
                .tag(1)

            // 3) EVO / Cyber hub (center)
            HomeView()
                .tabItem {
                    // use a bold center icon; swap with your asset if you have one
                    VStack {
                        Image(systemName: "circle.hexagongrid.fill")
                        Text("EVO")
                    }
                }
                .tag(2)

            // 4) Plăți
            PlaceholderScreen(title: "Plăți")
                .tabItem { Label("Plăți", systemImage: "creditcard") }
                .tag(3)

            // 5) QR Scanner
            QRRouterView()
                .tabItem { Label("QR Scanner", systemImage: "qrcode.viewfinder") }
                .tag(4)
        }
        .tint(.white)
        .background(AppTheme.bg) // applies to the container (a View), not to any CGFloat
    }
}

/// Minimal placeholder used until you wire real screens.
private struct PlaceholderScreen: View {
    let title: String
    var body: some View {
        ZStack {
            AppTheme.bg.ignoresSafeArea()
            Text(title)
                .font(.title2)
                .foregroundStyle(.secondary)
        }
        .navigationTitle(title)
    }
}
