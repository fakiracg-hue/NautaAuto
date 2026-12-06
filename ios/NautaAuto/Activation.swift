import Foundation
import CryptoKit

/// Clave de activación. Solo se guarda su huella SHA-256, no la clave en claro.
enum Activation {
    private static let hash = "a8d9f59dcdda70c7b1c8eab52020f6ead40fc9b9be6c9a992a4b2e7e42500841"

    static func isValid(_ input: String) -> Bool {
        let clean = input.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        return SHA256.hash(data: Data(clean.utf8)).map { String(format: "%02x", $0) }.joined() == hash
    }
}
