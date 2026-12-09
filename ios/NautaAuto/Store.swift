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

struct Account: Codable, Equatable {
    let user: String
    let password: String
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
    /// Todas las cuentas guardadas (en el llavero). Lee también el formato antiguo de una sola cuenta.
    var accounts: [Account] {
        get {
            if let json = Keychain.get("accounts"),
               let list = try? JSONDecoder().decode([Account].self, from: Data(json.utf8)) { return list }
            let u = Keychain.get("user") ?? ""
            let p = Keychain.get("pass") ?? ""
            return (u.isEmpty || p.isEmpty) ? [] : [Account(user: u, password: p)]
        }
        set {
            let text = newValue.isEmpty ? nil : (try? JSONEncoder().encode(newValue)).flatMap { String(data: $0, encoding: .utf8) }
            Keychain.set("accounts", text)
        }
    }

    /// Deja como activa la cuenta de esa posición (user y password reflejan la activa).
    func setActive(_ index: Int?) {
        let list = accounts
        if let i = index, list.indices.contains(i) {
            user = list[i].user
            password = list[i].password
        } else {
            user = ""
            password = ""
        }
    }

    /// Agrega o actualiza una cuenta y la deja como la activa.
    func upsert(user u: String, password p: String) {
        var list = accounts
        if let i = list.firstIndex(where: { $0.user == u }) { list[i] = Account(user: u, password: p) }
        else { list.append(Account(user: u, password: p)) }
        accounts = list
        user = u
        password = p
    }

    func remove(user u: String) {
        let activeUser = user
        let list = accounts.filter { $0.user != u }
        accounts = list
        setActive(max(0, list.firstIndex(where: { $0.user == activeUser }) ?? 0))
    }

    func clearAccounts() {
        accounts = []
        user = ""
        password = ""
    }

    /// Minutos restantes a partir de los cuales se avisa (0 = sin aviso).
    var warnMinutes: Int {
        get { defaults.object(forKey: "warnMin") as? Int ?? 10 }
        set { defaults.set(newValue, forKey: "warnMin") }
    }

    var certPin: String? {
        get { Keychain.get("pin") }
        set { Keychain.set("pin", newValue) }
    }
    /// Código de activación guardado; se verifica contra este iPhone en cada inicio.
    var activationCode: String {
        get { Keychain.get("activation_code") ?? "" }
        set { Keychain.set("activation_code", newValue.isEmpty ? nil : newValue) }
    }
    var activated: Bool { Activation.isValid(activationCode, deviceId: Activation.deviceId()) }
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
