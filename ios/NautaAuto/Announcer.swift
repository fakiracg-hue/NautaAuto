import AVFoundation
import UserNotifications

enum Conn { case connected, connecting, disconnected, error }

/// Frase a anunciar en cada cambio de estado: una por cambio y "reconectando" una vez por caída.
final class AnnounceLogic {
    private var last: Conn?
    private var wasConnected = false
    private var reconnecting = false

    func next(_ now: Conn) -> String? {
        let prev = last
        last = now
        if now == prev { return nil }
        switch now {
        case .connected:
            wasConnected = true
            reconnecting = false
            return prev == nil ? nil : "Conectado a Internet"
        case .connecting:
            if reconnecting { return nil }
            reconnecting = true
            if prev == .connected { return "Se perdió la conexión. Reconectando" }
            return wasConnected ? "Reconectando" : "Conectando"
        case .disconnected, .error:
            if prev == .connected {
                reconnecting = false
                return "Conexión perdida"
            }
            return nil
        }
    }
}

/// Notificación local y voz femenina en español.
final class StatusSpeaker: NSObject, UNUserNotificationCenterDelegate {
    private let synth = AVSpeechSynthesizer()

    override init() {
        super.init()
        UNUserNotificationCenter.current().delegate = self
    }

    func requestPermission() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound]) { _, _ in }
    }

    func announce(_ text: String) {
        notify(text)
        speak(text)
    }

    /// Solo notificación, sin voz.
    func notify(_ text: String) {
        let content = UNMutableNotificationContent()
        content.title = "NautaAuto"
        content.body = text
        content.sound = .default
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: UUID().uuidString, content: content, trigger: nil))
    }

    private func speak(_ text: String) {
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio, options: [.duckOthers])
        try? AVAudioSession.sharedInstance().setActive(true)
        let utterance = AVSpeechUtterance(string: text)
        utterance.voice = Self.femaleSpanishVoice()
        synth.speak(utterance)
    }

    /// iOS 17 indica el género de la voz; en versiones anteriores se elige por nombre conocido.
    static func femaleSpanishVoice() -> AVSpeechSynthesisVoice? {
        let spanish = AVSpeechSynthesisVoice.speechVoices().filter { $0.language.hasPrefix("es") }
        if #available(iOS 17.0, *), let voice = spanish.first(where: { $0.gender == .female }) { return voice }
        let names = ["paulina", "mónica", "monica", "marisol", "soledad", "angelica", "francisca", "luciana", "isabela", "carolina"]
        return spanish.first(where: { names.contains($0.name.lowercased()) }) ?? AVSpeechSynthesisVoice(language: "es-MX")
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .sound])
    }
}
