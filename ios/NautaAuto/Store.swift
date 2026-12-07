import Foundation
import Security

/// Llavero de iOS: todo lo sensible (credenciales, sesión, huella) queda cifrado por el sistema.
enum Keychain {
    private static func base(_ key: String) -> [CFString: Any] {
        [kSecClass: kSecClassGenericPassword, kSecAttrService: "cu.nauta.auto", kSecAttrAccount: key]
    }

    static func get(_ key: String) -> String? {
        var query = base(key)
        query[kSecReturnData] = true
        query[kSecMatchLimit] = kSecMatchLimitOne
        var out: AnyObject?
        guard SecItemCopyMatching(query as CFDictionary, &out) == errSecSuccess, let data = out as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    static func set(_ key: String, _ value: String?) {
        SecItemDelete(base(key) as CFDictionary)
        guard let value = value else { return }
        var query = base(key)
        query[kSecValueData] = Data(value.utf8)
        query[kSecAttrAccessible] = kSecAttrAccessibleAfterFirstUnlock
        SecItemAdd(query as CFDictionary, nil)
    }
}

final class Store {
    private let defaults = UserDefaults.standard

    var user: String {
        get { Keychain.get("user") ?? "" }
        set { Keychain.set("user", newValue.isEmpty ? nil : newValue) }
    }
    var password: String {
        get { Keychain.get("pass") ?? "" }
        set { Keychain.set("pass", newValue.isEmpty ? nil : newValue) }
    }
    var certPin: String? {
        get { Keychain.get("pin") }
        set { Keychain.set("pin", newValue) }
    }
    var activated: Bool {
        get { Keychain.get("activated") == "1" }
        set { Keychain.set("activated", newValue ? "1" : nil) }
    }
    var session: Session? {
        get { Keychain.get("session").flatMap { try? JSONDecoder().decode(Session.self, from: Data($0.utf8)) } }
        set {
            let text = newValue.flatMap { try? JSONEncoder().encode($0) }.flatMap { String(data: $0, encoding: .utf8) }
            Keychain.set("session", text)
        }
    }
    var autoLogin: Bool {
        get { defaults.bool(forKey: "auto") }
        set { defaults.set(newValue, forKey: "auto") }
    }
    /// El usuario pulsó Desconectar: no se reconecta hasta pulsar Conectar ahora.
    var manualOff: Bool {
        get { defaults.bool(forKey: "manualOff") }
        set { defaults.set(newValue, forKey: "manualOff") }
    }

    var voice: Bool {
        get { defaults.object(forKey: "voice") as? Bool ?? true }
        set { defaults.set(newValue, forKey: "voice") }
    }
}
