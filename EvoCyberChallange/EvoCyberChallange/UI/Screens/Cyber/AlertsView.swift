import SwiftUI

struct AlertsView: View {
    @State private var alerts: [AlertItem] = []
    @State private var loading = true

    var body: some View {
        ZStack {
            AppTheme.bg.ignoresSafeArea()
            if loading && alerts.isEmpty {
                ProgressView("Se încarcă alertele…")
                    .tint(.white)
            } else {
                List {
                    Section("Alerte recente") {
                        ForEach(alerts) { item in
                            AlertRow(item: item)
                                .listRowInsets(EdgeInsets(top: 10, leading: 16, bottom: 10, trailing: 16))
                                .listRowBackground(Color.clear)
                        }
                    }
                }
                .listStyle(.insetGrouped)
                .scrollContentBackground(.hidden)
                .refreshable { await load() }
            }
        }
        .navigationTitle("Alerte Cibernetice")
        .task { await load() }
    }

    private func load() async {
        loading = true
        alerts = await AlertsService.shared.fetchAll()
        loading = false
    }
}

private struct AlertRow: View {
    let item: AlertItem
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline) {
                Text(item.title).font(.headline).foregroundStyle(AppTheme.text).lineLimit(2)
                Spacer(minLength: 8)
                SourceChip(text: item.source)
            }
            HStack(spacing: 8) {
                Text(item.date.isEmpty ? "—" : item.date).font(.caption).foregroundStyle(.secondary)
                if item.link != nil {
                    Text("Deschide").font(.caption).foregroundStyle(.secondary)
                    Image(systemName: "arrow.up.right.square").font(.caption2).foregroundStyle(.secondary)
                }
            }
            if let sum = item.summary, !sum.isEmpty {
                Text(sum).font(.subheadline).foregroundStyle(AppTheme.text.opacity(0.85)).lineLimit(3)
            }
            if let url = item.link {
                Button { UIApplication.shared.open(url) } label: { Label("Vezi detalii", systemImage: "link") }
                    .buttonStyle(PrimaryButtonStyle())
            }
        }
        .padding()
        .background(RoundedRectangle(cornerRadius: 16).fill(AppTheme.tileA))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppTheme.stroke, lineWidth: 1))
    }
}
