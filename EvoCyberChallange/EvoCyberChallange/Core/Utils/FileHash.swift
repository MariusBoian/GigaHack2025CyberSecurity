import Foundation
import CryptoKit
import UIKit

enum FileHash {
    static func sha256(url: URL) throws -> String {
        let data = try Data(contentsOf: url, options: [.mappedIfSafe])
        return sha256(data: data)
    }

    static func sha256(data: Data) -> String {
        let digest = SHA256.hash(data: data)
        return digest.map { String(format: "%02x", $0) }.joined()
    }
}

/// Re-encodes images to drop EXIF/metadata (privacy). Falls back to original data.
enum EXIFStripper {
    static func strip(from data: Data) -> Data {
        guard let img = UIImage(data: data) else { return data }
        if let png = img.pngData() { return png }
        if let jpg = img.jpegData(compressionQuality: 0.9) { return jpg }
        return data
    }
}
