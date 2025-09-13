import SwiftUI
import PhotosUI

struct QRRouterView: View {
    @State private var showCamera = false
    @State private var showPicker = false
    @State private var decoded: String? = nil
    @State private var pushToVerify = false

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.bg.ignoresSafeArea()
                VStack(spacing: 16) {
                    Image(systemName: "qrcode.viewfinder")
                        .font(.system(size: 56))
                        .padding(.bottom, 8)
                    Text("Scanează un cod QR sau importă o imagine cu QR.\nDacă este link, îl verificăm automat.")
                        .multilineTextAlignment(.center)
                        .foregroundStyle(.secondary)

                    Button {
                        showCamera = true
                    } label: {
                        Label("Scanează cu Camera", systemImage: "camera.viewfinder")
                    }
                    .buttonStyle(PrimaryButtonStyle())

                    Button {
                        showPicker = true
                    } label: {
                        Label("Importă Imagine", systemImage: "photo.on.rectangle")
                    }
                    .buttonStyle(PrimaryButtonStyle())

                    if let payload = decoded {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Rezultat QR:").font(.caption).foregroundStyle(.secondary)
                            Text(payload).font(.footnote).textSelection(.enabled)
                            if URL(string: payload) != nil {
                                NavigationLink(isActive: $pushToVerify) {
                                    VerifyView(initialURL: payload)
                                } label: {
                                    Label("Verifică URL-ul decodat", systemImage: "checkmark.shield")
                                }
                                .buttonStyle(PrimaryButtonStyle())
                                .onAppear { pushToVerify = false } // reset after push
                            }
                        }
                        .padding()
                        .background(RoundedRectangle(cornerRadius: 14).fill(AppTheme.tileA))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(AppTheme.stroke, lineWidth: 1))
                        .padding(.top, 8)
                    }

                    Spacer()
                }
                .padding()
            }
            .navigationTitle("QR Scaner")
            .fullScreenCover(isPresented: $showCamera) {
                QRScannerView { value in
                    decoded = value
                    showCamera = false
                    // Auto-route if it's a URL
                    if URL(string: value) != nil { pushToVerify = true }
                }
                .ignoresSafeArea()
            }
            .photosPicker(isPresented: $showPicker, selection: .constant(nil))
            .onChange(of: showPicker) { _, isShown in
                // Handled by PhotosUI modifiers; we need a custom picker to grab UIImage:
            }
            .sheet(isPresented: $showPicker) {
                PhotoImportView { image in
                    Task { decoded = await ImageQRDecoder.decode(image)
                        if let s = decoded, URL(string: s) != nil { pushToVerify = true } }
                }
            }
        }
    }
}

/// Simple wrapper to import a single photo as UIImage.
private struct PhotoImportView: UIViewControllerRepresentable {
    var onImage: (UIImage) -> Void

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let p = UIImagePickerController()
        p.sourceType = .photoLibrary
        p.allowsEditing = false
        p.delegate = context.coordinator
        return p
    }
    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}
    func makeCoordinator() -> Coord { Coord(onImage: onImage) }

    final class Coord: NSObject, UINavigationControllerDelegate, UIImagePickerControllerDelegate {
        let onImage: (UIImage) -> Void
        init(onImage: @escaping (UIImage) -> Void) { self.onImage = onImage }
        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey : Any]) {
            if let img = info[.originalImage] as? UIImage { onImage(img) }
            picker.dismiss(animated: true)
        }
        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            picker.dismiss(animated: true)
        }
    }
}
