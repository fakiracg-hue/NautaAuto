import SwiftUI
import Network

enum Indicator: String {
    case disconnected = "Desconectado", connecting = "Conectando", connected = "Conectado", error = "Error"

    var conn: Conn {
        switch self {
        case .connected: return .connected
        case .connecting: return .connecting
        case .disconnected: return .disconnected
        case .error: return .error
        }
    }
}

@MainActor
final class AppModel: ObservableObject {
    @Published var indicator: Indicator = .disconnected
    @Published var detail = ""
    @Published var timeLeft = "—"
    @Published var log: [String] = []
    @Published var activated: Bool
    @Published var activationError = false
    @Published var autoLogin: Bool
    @Published var voice: Bool
    @Published var savedUser: String
    @Published var hasCredentials: Bool

    private let store: Store
    private let client: NautaClient
    private let speaker = StatusSpeaker()
    private let announcer = AnnounceLogic()
    private let monitor = NWPathMonitor()
    private var autoTask: Task<Void, Never>?
    private var busy = false

    init() {
        let s = Store()
        store = s
        client = NautaClient(pin: CertPin(get: { s.certPin }, set: { s.certPin = $0 }))
        client.session = s.session
        activated = s.activated
        autoLogin = s.autoLogin
        voice = s.voice
        savedUser = s.user
        hasCredentials = !s.user.isEmpty && !s.password.isEmpty
    }

    func start() {
        speaker.requestPermission()
        // Al cambiar la red (mientras la app está abierta) se vuelve a comprobar
        monitor.pathUpdateHandler = { [weak self] _ in Task { @MainActor in self?.refresh() } }
        monitor.start(queue: DispatchQueue(label: "nauta.red"))
        refresh()
    }

    private func addLog(_ text: String) {
        let f = DateFormatter()
        f.dateFormat = "HH:mm:ss"
        log.insert("\(f.string(from: Date()))  \(text)", at: 0)
        if log.count > 100 { log.removeLast() }
    }

    private func set(_ i: Indicator, _ d: String) {
        indicator = i
        detail = d
        addLog("\(i.rawValue): \(d)")
        if let phrase = announcer.next(i.conn), voice { speaker.announce(phrase) }
    }

    // MARK: acciones

    func activate(_ key: String) {
        if Activation.isValid(key) {
            store.activated = true
            activated = true
            activationError = false
            addLog("Aplicación activada")
            refresh()
        } else {
            activationError = true
        }
    }

    func save(user: String, password: String) {
        let u = user.trimmingCharacters(in: .whitespaces).lowercased()
        let secret = password.isEmpty && u == store.user ? store.password : password
        guard u.range(of: "^[^@\\s]+@nauta\\.(com|co)\\.cu$", options: .regularExpression) != nil, !secret.isEmpty else {
            addLog("Revise el usuario (usuario@nauta.com.cu) y la contraseña")
            return
        }
        store.user = u
        store.password = secret
        savedUser = u
        hasCredentials = true
        addLog("Credenciales guardadas en el llavero")
    }

    func forget() {
        setAuto(false)
        store.user = ""
        store.password = ""
        store.certPin = nil
        savedUser = ""
        hasCredentials = false
        addLog("Credenciales y certificado borrados")
    }

    func setVoice(_ on: Bool) {
        voice = on
        store.voice = on
    }

    func setAuto(_ on: Bool) {
        autoLogin = on
        store.autoLogin = on
        autoTask?.cancel()
        autoTask = nil
        if on { startAuto() }
    }

    func connect() {
        guard activated else { return }
        Task { _ = await attempt(allowLogin: true) }
    }

    func disconnect() {
        setAuto(false) // si no, volvería a conectarse
        Task {
            if await client.logout() {
                store.session = nil
                timeLeft = "—"
                set(.disconnected, "Sesión cerrada")
            } else {
                set(.error, "No se pudo cerrar la sesión; use el portal en el navegador")
            }
        }
    }

    func refresh() {
        guard activated else { return }
        if autoLogin { startAuto() } else { Task { _ = await attempt(allowLogin: false) } }
    }

    /// Reintenta sin límite mientras la app esté abierta.
    private func startAuto() {
        autoTask?.cancel()
        autoTask = Task {
            var failures = 0
            while !Task.isCancelled && autoLogin && activated {
                let (ok, retry) = await attempt(allowLogin: true)
                if !retry { setAuto(false); break }
                failures = ok ? 0 : failures + 1
                try? await Task.sleep(nanoseconds: UInt64(Portal.retryDelay(failures) * 1_000_000_000))
            }
        }
    }

    /// Un ciclo de comprobación y, si procede, login. Devuelve (conectado, se puede reintentar).
    private func attempt(allowLogin: Bool) async -> (Bool, Bool) {
        if busy { return (false, true) }
        busy = true
        defer { busy = false }
        switch await client.check() {
        case .online:
            set(.connected, "Hay Internet")
            if let t = await client.timeLeft() { timeLeft = t }
            return (true, true)
        case .unreachable:
            set(.error, "Sin red Wi-Fi o el portal no responde")
            return (false, true)
        case .needsLogin:
            break
        }
        let password = store.password
        guard allowLogin, hasCredentials, !password.isEmpty else {
            set(.disconnected, hasCredentials ? "El portal requiere iniciar sesión" : "Guarde sus credenciales")
            return (false, !allowLogin)
        }
        set(.connecting, "Iniciando sesión…")
        let result = await client.login(user: store.user, password: password)
        store.session = client.session
        if result.ok {
            set(.connected, result.message)
            timeLeft = result.timeLeft ?? "—"
        } else {
            set(.error, result.message)
        }
        return (result.ok, result.retryable)
    }
}
