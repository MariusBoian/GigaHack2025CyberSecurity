import SwiftUI
import UniformTypeIdentifiers
import PhotosUI

struct IncidentReportView: View {
    // Form fields
    @State private var name: String = ""
    @State private var email: String = ""
    @State private var details: String = ""

    // Attachments
    @State private var attachments: [AttachmentItem] = []
    @State private var showFileImporter = false
    @State private var showPhotoPicker = false
    @State private var photoSelection: [PhotosPickerItem] = []

    // Submit/export
    @State private var showShare = false
    @State private var exportURL: URL?

    var body: some View {
        ZStack {
            AppTheme.bg.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {

                    Text("Completează formularul pentru a raporta un incident. Datele sunt structurate local în JSON – gata de trimis.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)

                    SectionBox(title: "Date de contact", content: {
                        TextField("Nume", text: $name)
                            .textContentType(.name)
                            .padding()
                            .background(RoundedRectangle(cornerRadius: 12).fill(AppTheme.tileA))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(AppTheme.stroke, lineWidth: 1))

                        TextField("Email", text: $email)
                            .keyboardType(.emailAddress)
                            .textInputAutocapitalization(.never)
                            .textContentType(.emailAddress)
                            .padding()
                            .background(RoundedRectangle(cornerRadius: 12).fill(AppTheme.tileA))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(AppTheme.stroke, lineWidth: 1))
                    })

                    SectionBox(title: "Descriere incident", content: {
                        // ✅ editor without white background
                        ThemedTextEditor(text: $details)
                            .frame(minHeight: 140)
                            .padding(6)
                            .background(RoundedRectangle(cornerRadius: 12).fill(AppTheme.tileA))
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(AppTheme.stroke, lineWidth: 1))
                    })

                    SectionBox(title: "Atașamente (imagini/capturi/fișiere)", content: {
                        VStack(spacing: 8) {
                            HStack {
                                Button { showPhotoPicker = true } label: {
                                    Label("Adaugă imagini", systemImage: "photo.on.rectangle")
                                }
                                .buttonStyle(PrimaryButtonStyle())

                                Button { showFileImporter = true } label: {
                                    Label("Adaugă fișier", systemImage: "tray.and.arrow.down")
                                }
                                .buttonStyle(PrimaryButtonStyle())
                            }

                            if attachments.isEmpty {
                                Text("Niciun fișier atașat").foregroundStyle(.secondary).font(.footnote)
                            } else {
                                ForEach(attachments) { item in
                                    AttachmentRow(item: item) {
                                        attachments.removeAll { $0.id == item.id }
                                    }
                                }
                            }
                        }
                    })

                    SectionBox(title: "Previzualizare JSON", content: {
                        ScrollView {
                            Text(previewJSON())
                                .font(.system(.footnote, design: .monospaced))
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .textSelection(.enabled)
                        }
                        .frame(minHeight: 140)
                        .background(RoundedRectangle(cornerRadius: 12).fill(AppTheme.tileA))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(AppTheme.stroke, lineWidth: 1))
                    })

                    Button { exportAndShare() } label: {
                        Label("Generează & partajează raportul (JSON)", systemImage: "square.and.arrow.up")
                    }
                    .buttonStyle(PrimaryButtonStyle())
                    .disabled(!canSubmit)

                    Spacer(minLength: 20)
                }
                .padding()
            }
        }
        .navigationTitle("Raport de Incident")
        .photosPicker(isPresented: $showPhotoPicker, selection: $photoSelection, maxSelectionCount: 6, matching: .images)
        .onChange(of: photoSelection) { _, newItems in Task { await loadPhotos(newItems) } }
        .fileImporter(isPresented: $showFileImporter, allowedContentTypes: [.item], allowsMultipleSelection: false) { result in
            if case .success(let urls) = result, let url = urls.first { addFileFromURL(url) }
        }
        .sheet(isPresented: $showShare) {
            if let url = exportURL { ShareSheet(activityItems: [url]) }
        }
    }

    // MARK: - Helpers

    var canSubmit: Bool {
        !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
        email.contains("@") &&
        !details.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    private func loadPhotos(_ items: [PhotosPickerItem]) async {
        for item in items {
            if let data = try? await item.loadTransferable(type: Data.self) {
                let stripped = EXIFStripper.strip(from: data)
                let sha = FileHash.sha256(data: stripped)
                let filename = (item.itemIdentifier ?? UUID().uuidString) + ".png"
                let mime = "image/png"
                attachments.append(.init(filename: filename, mimeType: mime, sha256: sha, dataSize: stripped.count))
            }
        }
        photoSelection.removeAll()
    }

    private func addFileFromURL(_ url: URL) {
        do {
            let data = try Data(contentsOf: url, options: [.mappedIfSafe])
            let stripped = EXIFStripper.strip(from: data)
            let sha = FileHash.sha256(data: stripped)
            let mime = mimeType(for: url) ?? "application/octet-stream"
            attachments.append(.init(filename: url.lastPathComponent, mimeType: mime, sha256: sha, dataSize: stripped.count))
        } catch {
            print("Failed to read file: \(error)")
        }
    }

    private func mimeType(for url: URL) -> String? {
        let ext = url.pathExtension.lowercased()
        switch ext {
        case "png": return "image/png"
        case "jpg", "jpeg": return "image/jpeg"
        case "pdf": return "application/pdf"
        default: return nil
        }
    }

    private func previewJSON() -> String {
        let report = IncidentReportPayload(
            name: name,
            email: email,
            description: details,
            attachments: attachments.map { .init(filename: $0.filename, mimeType: $0.mimeType, sha256: $0.sha256, size: $0.dataSize) },
            meta: .init(app: "EvoCyber", version: "1.0", platform: "iOS", demo: DemoMode.enabled)
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        let data = (try? encoder.encode(report)) ?? Data()
        return String(data: data, encoding: .utf8) ?? "{}"
    }

    private func exportAndShare() {
        let json = previewJSON().data(using: .utf8) ?? Data()
        let tmp = FileManager.default.temporaryDirectory
        let url = tmp.appendingPathComponent("incident_report_\(UUID().uuidString.prefix(6)).json")
        do { try json.write(to: url, options: .atomic); exportURL = url; showShare = true }
        catch { print("Failed to write JSON: \(error)") }
    }
}

// MARK: - UI Pieces

private struct SectionBox<Content: View>: View {
    let title: String
    @ViewBuilder var content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title).font(.headline)
            content
        }
        .padding()
        .background(RoundedRectangle(cornerRadius: 16).fill(AppTheme.tileA))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppTheme.stroke, lineWidth: 1))
    }
}

private struct AttachmentRow: View {
    let item: AttachmentItem
    var onDelete: () -> Void
    var body: some View {
        HStack {
            Image(systemName: "paperclip")
            VStack(alignment: .leading, spacing: 2) {
                Text(item.filename).font(.subheadline)
                Text("\(item.mimeType) • \(item.dataSize) B • SHA-256: \(item.sha256.prefix(8))…")
                    .font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            Button(role: .destructive, action: onDelete) { Image(systemName: "trash") }
        }
        .padding(8)
        .background(RoundedRectangle(cornerRadius: 12).fill(AppTheme.bg.opacity(0.2)))
    }
}

// MARK: - Models

struct AttachmentItem: Identifiable, Hashable {
    let id = UUID()
    let filename: String
    let mimeType: String
    let sha256: String
    let dataSize: Int
}

struct IncidentReportPayload: Codable {
    struct Attachment: Codable { let filename: String; let mimeType: String; let sha256: String; let size: Int }
    struct Meta: Codable { let app: String; let version: String; let platform: String; let demo: Bool }
    let name: String; let email: String; let description: String
    let attachments: [Attachment]; let meta: Meta
}

// MARK: - Share sheet

private struct ShareSheet: UIViewControllerRepresentable {
    let activityItems: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: activityItems, applicationActivities: nil)
    }
    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
