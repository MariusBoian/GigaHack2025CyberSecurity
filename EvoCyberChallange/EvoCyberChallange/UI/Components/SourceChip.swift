import SwiftUI
struct SourceChip: View {
    let text: String
    var body: some View {
        Text(text)
            .font(.caption2).bold()
            .padding(.horizontal, 8).padding(.vertical, 4)
            .background(RoundedRectangle(cornerRadius: 8).fill(AppTheme.tileA))
            .overlay(RoundedRectangle(cornerRadius: 8).stroke(AppTheme.stroke, lineWidth: 1))
    }
}
