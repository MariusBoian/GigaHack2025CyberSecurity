import SwiftUI
struct PaymentsView: View {
    var body: some View {
        ZStack {
            AppTheme.bg.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text("Plăți").font(.title2).bold().foregroundStyle(AppTheme.text)

                    // Search bar (visual only)
                    HStack {
                        Image(systemName: "magnifyingglass").opacity(0.7)
                        Text("Căutarea rapidă a unui serviciu")
                            .foregroundStyle(.secondary)
                        Spacer()
                    }
                    .padding()
                    .background(RoundedRectangle(cornerRadius: 14).fill(AppTheme.tileA))
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(AppTheme.stroke, lineWidth: 1))

                    // Quick actions row (3 cards)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 12) {
                            QuickAction(icon: "doc.text.magnifyingglass", title: "Verifică nota\nde plată")
                            QuickAction(icon: "clock.arrow.circlepath", title: "Istoricul\nplăților")
                            QuickAction(icon: "ticket.fill", title: "Voucher\nCultural")
                        }
                        .padding(.horizontal, 2)
                    }

                    Text("Selectează serviciul").font(.subheadline).foregroundStyle(.secondary)

                    VStack(spacing: 10) {
                        PaymentRow(title: "Taxa de stat pentru cererile de chemare în judecată")
                        PaymentRow(title: "Amenzi aplicate de instanțele judecătorești în cauze administra…")
                        PaymentRow(title: "Taxa de stat pentru cererile de apel")
                    }
                }
                .padding()
            }
        }
    }

    private func QuickAction(icon: String, title: String) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Image(systemName: icon).font(.title3)
            Text(title).font(.caption).lineLimit(2)
        }
        .foregroundStyle(AppTheme.text)
        .padding()
        .frame(width: 160, height: 90)
        .background(RoundedRectangle(cornerRadius: 16).fill(AppTheme.tileA))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppTheme.stroke, lineWidth: 1))
    }

    private func PaymentRow(title: String) -> some View {
        HStack {
            Circle().fill(AppTheme.tileA).frame(width: 36, height: 36)
            Text(title).lineLimit(2)
            Spacer()
            Image(systemName: "chevron.right").opacity(0.5)
        }
        .foregroundStyle(AppTheme.text)
        .padding()
        .background(RoundedRectangle(cornerRadius: 14).fill(AppTheme.tileA))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(AppTheme.stroke, lineWidth: 1))
    }
}
