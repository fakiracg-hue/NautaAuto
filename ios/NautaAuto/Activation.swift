import Foundation
import CryptoKit

/// Activación por dispositivo. Algoritmo común a todas las apps y generadores de JCell:
///  ID = 8 símbolos de SHA-256("JCELL-ID|" + idBruto), formato XXXX-XXXX.
///  Código = 10 símbolos de HMAC-SHA256(clave, "JCELL|" + app + "|" + ID), formato XXXXX-XXXXX.
///  Símbolo = ALPHABET[byte % 32].
enum Activation {
    static let appId = "NAUTAAUTO"
    private static let alphabet = Array("ABCDEFGHJKLMNPQRSTUVWXYZ23456789")

    private static func symbols(_ bytes: [UInt8], _ count: Int) -> String {
        String(bytes.prefix(count).map { alphabet[Int($0) % 32] })
    }

    private static func group(_ s: String, _ size: Int) -> String {
        stride(from: 0, to: s.count, by: size).map { i in
            String(s.dropFirst(i).prefix(size))
        }.joined(separator: "-")
    }

    private static func clean(_ s: String) -> String {
        String(s.uppercased().filter { $0.isLetter || $0.isNumber })
    }

    static func deviceId(raw: String) -> String {
        group(symbols(Array(SHA256.hash(data: Data(("JCELL-ID|" + raw).utf8))), 8), 4)
    }

    /// ID de este iPhone: un UUID propio guardado en el llavero (sobrevive a reinstalar la app).
    static func deviceId() -> String {
        if let saved = Keychain.get("device_raw") { return deviceId(raw: saved) }
        let raw = UUID().uuidString
        Keychain.set("device_raw", raw)
        return deviceId(raw: raw)
    }

    static func code(for deviceId: String, secret: String = ActivationSecret.key, app: String = appId) -> String {
        let mac = HMAC<SHA256>.authenticationCode(
            for: Data("JCELL|\(app)|\(clean(deviceId))".utf8), using: SymmetricKey(data: Data(secret.utf8)))
        return group(symbols(Array(mac), 10), 5)
    }

    static func isValid(_ input: String, deviceId: String, secret: String = ActivationSecret.key) -> Bool {
        let given = clean(input)
        return !given.isEmpty && given == clean(code(for: deviceId, secret: secret))
    }
}
