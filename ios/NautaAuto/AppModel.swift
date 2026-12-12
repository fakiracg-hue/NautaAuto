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
    var isPlus: Bool { UsernameFormat.isPlus(savedUser) }
    @Published var log: [String] = []
    @Published var activated: Bool
    let deviceId = Activation.deviceId()
    @Published var activationError = false
    @Published var voice: Bool
    @Published var savedUser: String
    @Published var hasCredentials: Bool
    @Published var certInfo = ""
    @Published var accounts: [String]
    @Published var warnMinutes: Int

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

    // Varias cuentas y aviso de poco tiempo
    private var failedAccounts = Set<String>()
    private let lowTime = LowTimeLogic()
    private var exhaustedSpoken = false
    private var lastLeft: Int?
    private var skipSleep = false
    private var connectedAt: Date?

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
        accounts = s.accounts.map { $0.user }
        warnMinutes = s.warnMinutes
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
        // Anota cuánto duró cada conexión
        if i == .connected {
            if connectedAt == nil { connectedAt = Date() }
        } else if let since = connectedAt {
            connectedAt = nil
            addLog("Conexión activa durante \(TimeFormat.format(Int(Date().timeIntervalSince(since))))")
        }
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
        if Activation.isValid(key, deviceId: deviceId) {
            store.activationCode = key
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
        let secret = password.isEmpty ? (store.accounts.first(where: { $0.user == u })?.password ?? "") : password
        guard UsernameFormat.isValid(u), !secret.isEmpty else {
            addLog("Revise el usuario (usuario@nauta.com.cu, @nauta.co.cu o @nautaplus) y la contraseña")
            return
        }
        store.upsert(user: u, password: secret)
        savedUser = u
        hasCredentials = true
        accounts = store.accounts.map { $0.user }
        addLog("Cuenta guardada en el llavero")
        kick(clearBlock: true) // reintenta ya, también si estaba detenido por datos erróneos
    }

    func forget() {
        store.clearAccounts()
        savedUser = ""
        hasCredentials = false
        accounts = []
        baseSeconds = nil
        addLog("Todas las cuentas borradas")
    }

    /// Cambia a otra cuenta guardada: cierra la sesión actual y conecta con la elegida.
    func selectAccount(_ user: String) {
        guard let index = store.accounts.firstIndex(where: { $0.user == user }), user != store.user else { return }
        store.setActive(index)
        store.manualOff = false
        savedUser = user
        baseSeconds = nil
        addLog("Cuenta en uso: \(user)")
        Task {
            _ = await client.logout()
            store.session = client.session
            kick(clearBlock: true)
        }
    }

    func removeAccount(_ user: String) {
        let wasActive = user == store.user
        store.remove(user: user)
        accounts = store.accounts.map { $0.user }
        savedUser = store.user
        hasCredentials = !store.user.isEmpty && !store.password.isEmpty
        addLog("Cuenta quitada: \(user)")
        if wasActive { baseSeconds = nil; kick(clearBlock: true) }
    }

    func setWarnMinutes(_ minutes: Int) {
        warnMinutes = minutes
        store.warnMinutes = minutes
        lowTime.reset()
    }

    // MARK: acceso rápido (atajos del icono y esquema nautaauto://)

    func handleQuick(_ type: String) {
        switch type {
        case "cu.nauta.auto.connect": quickConnect()
        case "cu.nauta.auto.disconnect": quickDisconnect()
        default: break
        }
    }

    func handleURL(_ url: URL) {
        guard url.scheme == "nautaauto" else { return }
        switch url.host {
        case "connect": quickConnect()
        case "disconnect": quickDisconnect()
        default: break
        }
    }

    private func quickConnect() {
        guard activated, hasCredentials else { return }
        connect()
    }

    private func quickDisconnect() {
        guard activated else { return }
        disconnect()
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
                if skipSleep { skipSleep = false; failures = 0; continue } // se cambió de cuenta: probar ya
                // Insistir con datos erróneos (clave, saldo, bloqueo) puede bloquear la cuenta
                if !retry { blocked = true }
                failures = connected ? 0 : failures + 1
                var wait = Portal.retryDelay(failures)
                // Error genérico del portal: insistir cada pocos segundos acerca la cuenta al bloqueo
                // (código de verificación tras 5 fallos, bloqueo de 5 min tras 30). Se espacia hasta 5 min.
                if genericFailure { wait = max(wait, min(60 * TimeInterval(failures), 300)) }
                // Para no pasarse del umbral del aviso de poco tiempo
                if connected, let left = lastLeft, warnMinutes > 0, left > warnMinutes * 60 {
                    wait = min(wait, TimeInterval(left - warnMinutes * 60 + 1))
                }
                await sleep(max(wait, 1))
            }
        }
    }

    /// Un ciclo de comprobación y login. Devuelve (conectado, se puede reintentar).
    private var genericFailure = false

    private func attempt() async -> (Bool, Bool) {
        genericFailure = false
        switch await client.check() {
        case .online:
            set(.connected, "Hay Internet")
            let t = await client.timeLeft()
            if let t = t { syncTime(t, force: false) }
            afterConnected(t)
            return (true, true)
        case .unreachable:
            set(.error, "Sin red Wi-Fi o el portal no responde")
            return (false, true)
        case .needsLogin:
            break
        }
        set(.connecting, "Iniciando sesión…")
        let result = await client.login(user: store.user, password: store.password)
        genericFailure = !result.ok && result.generic
        store.session = client.session
        if result.ok {
            set(.connected, result.message)
            if let t = result.timeLeft { syncTime(t, force: true) }
            afterConnected(result.timeLeft)
        } else {
            lastLeft = nil
            lowTime.reset()
            set(.error, result.message)
            if !result.retryable {
                let exhausted = Exhausted.isExhausted(result.message)
                if trySwitchAccount(exhausted: exhausted) { return (false, true) }
                if exhausted, voice { speaker.announce(Exhausted.phrase(user: store.user, next: nil)) }
            }
        }
        return (result.ok, result.retryable)
    }

    /// Con la conexión lograda: vuelve a armar el cambio de cuenta y avisa si queda poco tiempo.
    private func afterConnected(_ time: String?) {
        failedAccounts.removeAll()
        lastLeft = time.flatMap { TimeFormat.parse($0) }
        if let left = lastLeft, left <= 0 {
            // El contador llegó a cero con la cuenta en uso
            if !exhaustedSpoken {
                exhaustedSpoken = true
                if voice { speaker.announce("La cuenta \(store.user) se quedó sin tiempo.") }
            }
        } else {
            exhaustedSpoken = false
        }
        if lowTime.check(leftSeconds: lastLeft, thresholdMinutes: warnMinutes), let left = lastLeft {
            let m = (left + 59) / 60
            let text = "Quedan \(m) \(m == 1 ? "minuto" : "minutos") de conexión"
            addLog(text)
            if voice { speaker.announce(text) }
        }
    }

    /// La cuenta en uso no sirve (sin tiempo, saldo o clave): pasa a la siguiente si hay otra.
    private func trySwitchAccount(exhausted: Bool) -> Bool {
        failedAccounts.insert(store.user)
        let names = store.accounts.map { $0.user }
        let active = names.firstIndex(of: store.user) ?? 0
        guard let next = AccountRotation.nextIndex(names: names, active: active, failed: failedAccounts) else { return false }
        let old = store.user
        store.setActive(next)
        savedUser = store.user
        set(.connecting, "Cambiando a la cuenta \(store.user)")
        if voice {
            speaker.announce(exhausted ? Exhausted.phrase(user: old, next: store.user)
                                       : "Cuenta \(old) sin servicio; cambiando a \(store.user)")
        }
        skipSleep = true
        return true
    }
}
