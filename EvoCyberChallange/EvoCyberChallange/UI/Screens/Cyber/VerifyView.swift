import SwiftUI
import UniformTypeIdentifiers

struct VerifyView: View {
    enum Tab: String, CaseIterable { case url = "URL", file = "Fișier" }

    init(initialURL: String? = nil) {
        _urlText = State(initialValue: initialURL ?? "")
    }

    @State private var selected: Tab = .url
    @State private var urlText: String
    @State private var selectedFileName: String = ""
    @State private var selectedFileData: Data? = nil
    @State private var showFileImporter = false
    @State private var isLoading = false

    @State private var verdict: VerdictStatus = .unknown
    @State private var reason: String = "Aici vom afișa verdictul și motivația."

    private var rep = ReputationAggregator(gsbApiKey: nil, urlscanApiKey: nil, otxApiKey: nil, malwareBazaarEnabled: true)

    var body: some View {
        ZStack {
            AppTheme.bg.ignoresSafeArea()
            VStack(spacing: 16) {
                Picker("Mod", selection: $selected) {
                    ForEach(Tab.allCases, id: \.self) { Text($0.rawValue).tag($0) }
                }
                .pickerStyle(.segmented)

                if selected == .url { urlSection } else { fileSection }

                Spacer(minLength: 8)

                if isLoading {
                    ProgressView("Analiză în curs…")
                        .tint(.white)
                        .padding(.bottom, 6)
                        .transition(.opacity)
                }

                VerdictCard(title: "Rezultat", status: verdict, reason: reason)

                if DemoMode.enabled { demoHelper }
            }
            .padding()
        }
        .navigationTitle("Verificare")
        .fileImporter(isPresented: $showFileImporter, allowedContentTypes: [.item], allowsMultipleSelection: false) { result in
            if case .success(let urls) = result, let url = urls.first {
                selectedFileName = url.lastPathComponent
                do {
                    let raw = try Data(contentsOf: url, options: [.mappedIfSafe])
                    selectedFileData = EXIFStripper.strip(from: raw) // privacy: strip EXIF for images
                } catch {
                    selectedFileData = nil
                    verdict = .unknown
                    reason = "Nu am putut citi fișierul."
                }
            }
        }
    }

    // MARK: UI sections

    private var urlSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Introdu un link pentru verificare").foregroundStyle(.secondary)
                if DemoMode.enabled {
                    Menu("Exemple") {
                        ForEach(DemoData.sampleURLs, id: \.self) { s in
                            Button(s) { urlText = s }
                        }
                    }
                }
            }

            TextField("https://exemplu.md/…", text: $urlText)
                .textInputAutocapitalization(.never)
                .keyboardType(.URL)
                .autocorrectionDisabled()
                .padding()
                .background(RoundedRectangle(cornerRadius: 14).fill(AppTheme.tileA))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(AppTheme.stroke, lineWidth: 1))

            Button {
                Task { await checkURLTapped() }
            } label: {
                Label(DemoMode.enabled ? "Verifică (Demo)" : "Verifică URL", systemImage: "checkmark.shield")
            }
            .buttonStyle(PrimaryButtonStyle())
            .disabled(urlText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }
    }

    private var fileSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Alege un fișier pentru verificare (hash local; în demo simulăm verdictul)")
                .foregroundStyle(.secondary)
            HStack {
                Image(systemName: "doc")
                Text(selectedFileName.isEmpty ? "Niciun fișier selectat" : selectedFileName)
                Spacer()
                Button("Selectează") { showFileImporter = true }
            }
            .padding()
            .background(RoundedRectangle(cornerRadius: 14).fill(AppTheme.tileA))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(AppTheme.stroke, lineWidth: 1))

            Button {
                Task { await checkFileHashTapped() }
            } label: {
                Label(DemoMode.enabled ? "Verifică (Demo)" : "Verifică prin Hash", systemImage: "number.square")
            }
            .buttonStyle(PrimaryButtonStyle())
            .disabled(selectedFileData == nil)
        }
    }

    private var demoHelper: some View {
        VStack(spacing: 8) {
            Text("Demo Mode activ").font(.footnote).foregroundStyle(.secondary)
            HStack {
                Text("Force Verdict:").font(.footnote)
                Menu(DemoMode.forceVerdict.map { label(for: $0) } ?? "Automat") {
                    Button("Automat") { DemoMode.forceVerdict = nil }
                    Button("Sigur") { DemoMode.forceVerdict = .safe }
                    Button("Suspicios") { DemoMode.forceVerdict = .suspicious }
                    Button("Malițios") { DemoMode.forceVerdict = .malicious }
                    Button("Necunoscut") { DemoMode.forceVerdict = .unknown }
                }
                Spacer()
                Text("Delay: \(DemoMode.networkDelayMs)ms").font(.footnote)
            }
        }
        .padding(.top, 6)
    }

    private func label(for v: VerdictStatus) -> String {
        switch v {
        case .safe: return "Sigur"
        case .suspicious: return "Suspicios"
        case .malicious: return "Malițios"
        case .unknown: return "Necunoscut"
        }
    }

    // MARK: Actions

    private func checkURLTapped() async {
        let url = urlText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !url.isEmpty else { return }
        isLoading = true; verdict = .unknown; reason = "Se verifică…"
        defer { isLoading = false }

        if DemoMode.enabled {
            try? await Task.sleep(nanoseconds: UInt64(DemoMode.networkDelayMs) * 1_000_000)
            let (s, r) = await DemoReputation.simulateUrl(url)
            verdict = s; reason = r
        } else {
            let (s, r) = await rep.checkUrl(url)
            verdict = s; reason = r
        }
    }

    private func checkFileHashTapped() async {
        guard let data = selectedFileData else { return }
        isLoading = true; verdict = .unknown; reason = "Se calculează hash-ul…"
        defer { isLoading = false }

        let sha256 = FileHash.sha256(data: data)
        try? await Task.sleep(nanoseconds: UInt64(DemoMode.networkDelayMs) * 1_000_000)

        if DemoMode.enabled {
            let (s, r) = await DemoReputation.simulateFile(hash: sha256)
            verdict = s; reason = "SHA-256: \(sha256)\n\(r)"
        } else {
            let (s, r) = await rep.checkFile(hash: sha256)
            verdict = s; reason = "SHA-256: \(sha256)\n\(r)"
        }
    }
}
