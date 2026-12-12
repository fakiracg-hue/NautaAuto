import Foundation

/// Una versión de la aplicación y lo que cambió en ella.
struct Release {
    let version: String
    let changes: [String]
}

/// Historial de cambios, de la versión más reciente a la más antigua.
enum Changelog {
    static let releases: [Release] = [
        Release(version: "1.5.2", changes: [
            "Las cuentas Nauta Plus muestran el tiempo restante con el formato original del portal (HH:MM:SS)",
            "Error 28521199 «No se pudo autorizar al usuario»: se reintenta con sesión y conexión nuevas y se espera más entre intentos para no bloquear la cuenta",
        ]),
        Release(version: "1.5.1", changes: [
            "Las cuentas Nauta Plus muestran el tiempo restante en días, horas, minutos y segundos",
            "El símbolo de infinito ahora es más pequeño",
        ]),
        Release(version: "1.5.0", changes: [
            "Las cuentas Nauta Plus muestran un símbolo de infinito animado en lugar del contador",
            "Se muestra el número de versión y de compilación",
            "El registro de eventos aparece contraído",
            "Nueva sección con el historial de cambios",
            "Aviso por voz cuando la cuenta en uso se queda sin tiempo",
            "Activación por dispositivo: cada iPhone necesita su propio código",
        ]),
        Release(version: "1.4.0", changes: [
            "Soporte para usuarios usuario@nautaplus",
            "La selección del aviso de poco tiempo es una lista desplegable",
        ]),
        Release(version: "1.3.0", changes: [
            "Varias cuentas con cambio automático cuando una se queda sin tiempo o saldo",
            "Aviso de poco tiempo con notificación y voz",
        ]),
        Release(version: "1.2.0", changes: ["La desconexión es permanente: no se reconecta sola hasta pulsar «Conectar ahora»"]),
        Release(version: "1.1.0", changes: ["Nueva interfaz con el estilo de JCell"]),
        Release(version: "1.0.0", changes: ["Primera versión: conexión y reconexión automática al portal Nauta"]),
    ]
}

/// Versión y número de compilación de esta aplicación.
enum AppInfo {
    static var version: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "?" }
    static var build: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? "1" }
    static var text: String { "Versión \(version) · compilación \(build)" }
}
