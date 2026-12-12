import Foundation

/// Conversión entre "HH:MM:SS" y segundos para el contador local del tiempo restante.
enum TimeFormat {
    static func parse(_ text: String) -> Int? {
        let p = text.trimmingCharacters(in: .whitespaces).split(separator: ":").map { Int($0) }
        guard p.count == 3, let h = p[0], let m = p[1], let s = p[2] else { return nil }
        return h * 3600 + m * 60 + s
    }

    static func format(_ seconds: Int) -> String {
        let t = max(0, seconds)
        return String(format: "%02d:%02d:%02d", t / 3600, t % 3600 / 60, t % 60)
    }
}
