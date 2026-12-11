import Foundation

/// Formato de los usuarios de Nauta: usuario@nauta.com.cu, usuario@nauta.co.cu y usuario@nautaplus.
enum UsernameFormat {
    /// Las cuentas Nauta Plus (usuario@nautaplus) no tienen contador de tiempo.
    static func isPlus(_ user: String) -> Bool {
        guard let at = user.firstIndex(of: "@") else { return false }
        return user[user.index(after: at)...].lowercased().hasPrefix("nautaplus")
    }

    static func isValid(_ user: String) -> Bool {
        user.range(of: "^[^@\\s]+@(nauta\\.(com|co)\\.cu|nautaplus(\\.(com|co)\\.cu|\\.cu)?)$", options: .regularExpression) != nil
    }
}

/// Elige la siguiente cuenta a probar cuando la actual se queda sin tiempo o saldo.
enum AccountRotation {
    /// Índice de la siguiente cuenta que aún no ha fallado, o nil si ya fallaron todas.
    static func nextIndex(names: [String], active: Int, failed: Set<String>) -> Int? {
        guard names.count > 1 else { return nil }
        for step in 1..<names.count {
            let i = (active + step) % names.count
            if !failed.contains(names[i]) { return i }
        }
        return nil
    }
}

/// Decide cuándo avisar de que queda poco tiempo: una sola vez por sesión.
final class LowTimeLogic {
    private var warned = false

    /// true si hay que avisar ahora. thresholdMinutes = 0 desactiva el aviso.
    func check(leftSeconds: Int?, thresholdMinutes: Int) -> Bool {
        guard let left = leftSeconds, thresholdMinutes > 0 else { return false }
        if left > thresholdMinutes * 60 {
            warned = false // vuelve a armarse si el tiempo sube (recarga o cuenta nueva)
            return false
        }
        if warned { return false }
        warned = true
        return true
    }

    func reset() { warned = false }
}

/// Reconoce el aviso del portal de que la cuenta no tiene tiempo o saldo.
enum Exhausted {
    static func isExhausted(_ portalMessage: String) -> Bool {
        portalMessage.range(of: "saldo|tiempo|agot|insuficiente|sin fondos", options: [.regularExpression, .caseInsensitive]) != nil
    }

    /// Frase para decir en voz alta cuando la cuenta en uso se quedó sin tiempo.
    static func phrase(user: String, next: String?) -> String {
        "La cuenta \(user) se quedó sin tiempo. " + (next.map { "Cambiando a la cuenta \($0)" } ?? "No hay más cuentas disponibles")
    }
}
