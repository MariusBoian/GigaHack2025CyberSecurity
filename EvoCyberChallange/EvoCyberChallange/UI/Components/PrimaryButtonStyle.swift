import SwiftUI
struct PrimaryButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .padding()
            .frame(maxWidth: .infinity)
            .background(RoundedRectangle(cornerRadius: 14).fill(AppTheme.tileA))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(AppTheme.stroke, lineWidth: 1.1))
            .opacity(configuration.isPressed ? 0.85 : 1)
    }
}
