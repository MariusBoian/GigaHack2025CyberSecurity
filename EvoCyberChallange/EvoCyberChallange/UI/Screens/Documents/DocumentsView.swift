import SwiftUI
struct DocumentsView: View {
    var body: some View {
        ZStack {
            AppTheme.bg.ignoresSafeArea()
            VStack {
                Spacer()
                VStack(spacing: 10) {
                    Text("Autentificare")
                        .font(.headline)
                    Text("Pentru acces la această funcționalitate, te rugăm să te autentifici")
                        .font(.subheadline).foregroundStyle(.secondary)
                    Button("Autentificare  →") {}
                        .buttonStyle(PrimaryButtonStyle())
                }
                .padding()
                .background(RoundedRectangle(cornerRadius: 16).fill(AppTheme.tileA))
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppTheme.stroke, lineWidth: 1))
                .padding()
                Spacer()
            }
        }
    }
}
