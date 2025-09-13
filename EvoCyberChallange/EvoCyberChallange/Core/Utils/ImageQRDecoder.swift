import Foundation
import Vision
import UIKit

enum ImageQRDecoder {
    /// Detects QR codes in a static UIImage. Returns the first string payload if any.
    static func decode(_ image: UIImage) async -> String? {
        await withCheckedContinuation { cont in
            guard let cg = image.cgImage else {
                cont.resume(returning: nil); return
            }

            let request = VNDetectBarcodesRequest { req, _ in
                let results = (req.results as? [VNBarcodeObservation]) ?? []
                let payload = results.first(where: { $0.symbology == .qr })?.payloadStringValue
                cont.resume(returning: payload)
            }

            let handler = VNImageRequestHandler(cgImage: cg, options: [:])
            do { try handler.perform([request]) }
            catch { cont.resume(returning: nil) }
        }
    }
}
