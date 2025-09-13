import SwiftUI

/// Hub screen for the Cyber module.
struct HomeView: View {
    private let cols = [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())]

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.bg.ignoresSafeArea()

                ScrollView {
                    VStack(alignment: .leading, spacing: 20) {
                        Text("Securitate Cibernetică")
                            .font(.largeTitle.bold())
                            .frame(maxWidth: .infinity, alignment: .leading)

                        LazyVGrid(columns: cols, spacing: 16) {
                            NavigationLink {
                                AlertsView()
                            } label: {
                                FeatureTile(icon: "exclamationmark.triangle.fill", // safe since iOS 13
                                            title: "Alerte\nCibernetice")
                            }

                            // Verificare URL/Fișier
                            NavigationLink {
                                VerifyView()
                            } label: {
                                FeatureTile(icon: "checkmark.shield.fill", // also safe
                                            title: "Verificare\nURL/Fișier")
                            }

                            // Raport Incident
                            NavigationLink {
                                IncidentReportView()
                            } label: {
                                FeatureTile(icon: "tray.and.arrow.up.fill",
                                            title: "Raport\nIncident")
                            }

                            // Învățare
                            NavigationLink {
                                LearningView()
                            } label: {
                                FeatureTile(icon: "graduationcap.fill",
                                            title: "Învățare")
                            }
                        }

                        // QR banner
                        NavigationLink {
                            QRRouterView()
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: "qrcode.viewfinder")
                                    .font(.title2)
                                Text("Scanează QR și verifică destinația")
                                    .font(.headline)
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.headline)
                                    .opacity(0.6)
                            }
                            .padding()
                            .background(RoundedRectangle(cornerRadius: 16).fill(AppTheme.tileA))
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppTheme.stroke, lineWidth: 1))
                        }
                        .buttonStyle(.plain)

                        Spacer(minLength: 20)
                    }
                    .padding()
                }
            }
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

/// Reusable tile button for the 3x grid.
private struct FeatureTile: View {
    let icon: String
    let title: String

    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: icon)
                .font(.title2)
            Text(title)
                .font(.headline)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity, minHeight: 92)
        .padding(.vertical, 12)
        .background(RoundedRectangle(cornerRadius: 16).fill(AppTheme.tileA))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppTheme.stroke, lineWidth: 1))
        .foregroundStyle(.primary)
        .contentShape(Rectangle())
    }
}
