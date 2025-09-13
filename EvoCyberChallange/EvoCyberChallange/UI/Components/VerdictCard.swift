import SwiftUI

struct VerdictCard: View {
    let title: String
    let status: VerdictStatus
    let reason: String

    private var badge: (Color, String, String) {
        switch status {
        case .safe:       return (AppTheme.safe, "checkmark.circle.fill", "Sigur")
        case .suspicious: return (AppTheme.warn, "exclamationmark.triangle.fill", "Suspicios")
        case .malicious:  return (AppTheme.danger, "xmark.octagon.fill", "Malițios")
        case .unknown:    return (.gray.opacity(0.7), "questionmark.diamond.fill", "Necunoscut")
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                Image(systemName: badge.1)
                    .foregroundStyle(badge.0)
                    .font(.title3)
                Text("\(title): \(badge.2)")
                    .font(.headline)
                Spacer()
            }
            Text(reason)
                .foregroundStyle(.secondary)
                .font(.subheadline)
                .textSelection(.enabled)
        }
        .padding()
        .background(RoundedRectangle(cornerRadius: 16).fill(AppTheme.tileA))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppTheme.stroke, lineWidth: 1))
        .accessibilityElement(children: .combine)
    }
}

