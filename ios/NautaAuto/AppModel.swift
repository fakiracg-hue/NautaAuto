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

/// La reconexión automática es permanente: un único bucle hace todo el trabajo mientras la app está abierta.
@MainActor
final class AppModel: ObservableObject {
    @Published var indicator: Indicator = .disconnected
    @Published var detail = ""
    @Published var timeLeft = "—"
    @Published var log: [String] = []
    @Published var activated: Bool
    @Published var activationError = false
    @Published var voice: Bool
    @Published var savedUser: String
    @Published var hasCredentials: Bool
    @Published var certInfo = ""

    private let store: Store
    private let client: NautaClient
    private let speaker = StatusSpeaker()
    private let announcer = AnnounceLogic()
    private let monitor = NWPathMonitor()
    private var loopTask: Task<Void, Never>?
    private var clock: Timer?
    private var pausedUntil = Date.distantPast
    private var blocked = false
    private var wakeFlag = false
    private var started = false

    // Contador local del tiempo restante: se resincroniza con el portal, pero avanza cada segundo
    private var baseSeconds: Int?
    private var baseAt: TimeInterval = 0

    init() {
        let s = Store()
        store = s
        client = NautaClient(pin: CertPin(get: { s.certPin }, set: { s.certPin = $0 }))
        client.session = s.session
        activated = s.activated
        voice = s.voice
        savedUser = s.user
        hasCredentials = !s.user.isEmpty && !s.password.isEmpty
        certInfo = Self.certText(s.certPin)
        client.onPinChanged = { [weak self] renewed in
            Task { @MainActor in
                guard let self = self else { return }
                self.certInfo = Self.certText(self.store.certPin)
                if renewed {
                    self.addLog("Certificado del portal actualizado automáticamente")
                    if self.voice { self.speaker.notify("Certificado del portal actualizado automáticamente") }
                }
            }
        }
    }

    private static func certText(_ pin: String?) -> String {
        pin.map { "Certificado del portal: obtenido automáticamente (\($0.prefix(16))…)" }
            ?? "Certificado del portal: se obtiene solo al ver el portal"
    }

    func start() {
        guard !started else { return }
        started = true
        speaker.requestPermission()
        // Mientras la app esté abierta, la pantalla no se apaga: así iOS no la suspende
        UIApplication.shared.isIdleTimerDisabled = true
        // Al cambiar la red se reintenta de inmediato
        monitor.pathUpdateHandler = { [weak self] _ in Task { @MainActor in self?.kick(clearBlock: false) } }
        monitor.start(queue: DispatchQueue(label: "nauta.red"))
        clock = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.renderTime() }
        }
        startLoop()
    }

    private func addLog(_ text: String) {
        let f = DateFormatter()
        f.dateFormat = "HH:mm:ss"
        log.insert("\(f.string(from: Date()))  \(text)", at: 0)
        if log.count > 100 { log.removeLast() }
    }

    private func set(_ i: Indicator, _ d: String) {
        let changed = indicator != i || detail != d
        indicator = i
        detail = d
        renderTime()
        guard changed else { return } // sin repetir en el registro
        addLog("\(i.rawValue): \(d)")
        if let phrase = announcer.next(i.conn), voice { speaker.announce(phrase) }
    }

    // MARK: tiempo restante

    private func currentSeconds() -> Int? {
        guard let base = baseSeconds else { return nil }
        return max(0, base - Int(ProcessInfo.processInfo.systemUptime - baseAt))
    }

    private func syncTime(_ text: String, force: Bool) {
        guard let fromPortal = TimeFormat.parse(text) else { return }
        // Solo se corrige si hay una diferencia apreciable, para que no salte de un lado a otro
        if force || currentSeconds() == nil || abs((currentSeconds() ?? 0) - fromPortal) > 90 {
            baseSeconds = fromPortal
            baseAt = ProcessInfo.processInfo.systemUptime
        }
        renderTime()
    }

    private func renderTime() {
        let text = indicator == .connected ? currentSeconds().map(TimeFormat.format) ?? "—" : "—"
        if timeLeft != text { timeLeft = text }
    }

    // MARK: acciones

    func activate(_ key: String) {
        if Activation.isValid(key) {
            store.activated = true
            activated = true
            activationError = false
            addLog("Aplicación activada")
            kick(clearBlock: true)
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
        kick(clearBlock: true) // reintenta ya, también si estaba detenido por datos erróneos
    }

    func forget() {
        store.user = ""
        store.password = ""
        savedUser = ""
        hasCredentials = false
        baseSeconds = nil
        addLog("Credenciales borradas")
    }

    func setVoice(_ on: Bool) {
        voice = on
        store.voice = on
    }

    /// Reintento inmediato; vuelve a activar la reconexión automática.
    func connect() {
        store.manualOff = false
        kick(clearBlock: true)
    }

    func refresh() { kick(clearBlock: false) }

    /// Cierra la sesión y deja la reconexión automática apagada hasta pulsar "Conectar ahora".
    func disconnect() {
        store.manualOff = true
        Task {
            if await client.logout() {
                store.session = nil
                baseSeconds = nil
                set(.disconnected, "Sesión cerrada. Pulse «Conectar ahora» para volver a conectar")
            } else {
                set(.error, "No se pudo cerrar la sesión; use el portal en el navegador")
            }
        }
    }

    // MARK: bucle permanente

    private func kick(clearBlock: Bool) {
        if clearBlock {
            blocked = false
            pausedUntil = .distantPast
        }
        wakeFlag = true
    }

    /// Espera, pero se despierta antes si cambia la red o el usuario pide reintentar.
    private func sleep(_ seconds: TimeInterval) async {
        let end = Date().addingTimeInterval(seconds)
        while !Task.isCancelled && !wakeFlag && Date() < end {
            try? await Task.sleep(nanoseconds: 250_000_000)
        }
        wakeFlag = false
    }

    private func startLoop() {
        guard loopTask == nil else { return }
        loopTask = Task {
            var failures = 0
            while !Task.isCancelled {
                if !activated { await sleep(2); continue }
                if !hasCredentials {
                    set(.disconnected, "Guarde sus credenciales")
                    await sleep(30)
                    continue
                }
                if store.manualOff {
                    set(.disconnected, "Desconectado. Pulse «Conectar ahora» para volver a conectar")
                    await sleep(30)
                    continue
                }
                if blocked {
                    set(.disconnected, "Detenido: revise usuario y contraseña y pulse Conectar ahora")
                    await sleep(30)
                    continue
                }
                let paused = pausedUntil.timeIntervalSinceNow
                if paused > 0 {
                    set(.disconnected, "Reconexión en pausa")
                    await sleep(min(paused, 30))
                    continue
                }
                let (connected, retry) = await attempt()
                // Insistir con datos erróneos (clave, saldo, bloqueo) puede bloquear la cuenta
                if !retry { blocked = true }
                failures = connected ? 0 : failures + 1
                await sleep(Portal.retryDelay(failures))
            }
        }
    }

    /// Un ciclo de comprobación y login. Devuelve (conectado, se puede reintentar).
    private func attempt() async -> (Bool, Bool) {
        switch await client.check() {
        case .online:
            set(.connected, "Hay Internet")
            if let t = await client.timeLeft() { syncTime(t, force: false) }
            return (true, true)
        case .unreachable:
            set(.error, "Sin red Wi-Fi o el portal no responde")
            return (false, true)
        case .needsLogin:
            break
        }
        set(.connecting, "Iniciando sesión…")
        let result = await client.login(user: store.user, password: store.password)
        store.session = client.session
        if result.ok {
            set(.connected, result.message)
            if let t = result.timeLeft { syncTime(t, force: true) }
        } else {
            set(.error, result.message)
        }
        return (result.ok, result.retryable)
    }
}
