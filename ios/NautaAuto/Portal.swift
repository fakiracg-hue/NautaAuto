import Foundation
import SwiftSoup

struct LoginForm {
    let action: URL
    let hidden: [String: String]
}

/// Análisis del HTML del portal y reglas de reintento. Sin red ni interfaz.
enum Portal {
    static func parseForm(html: String, base: URL) -> LoginForm? {
        guard let doc = try? SwiftSoup.parse(html, base.absoluteString) else { return nil }
        let form = (try? doc.select("form#formulario").first())
            ?? (try? doc.select("form:has(input[name=CSRFHW])").first())
        guard let form = form, let action = try? form.attr("action"), !action.isEmpty,
              let url = URL(string: action, relativeTo: base)?.absoluteURL else { return nil }
        var hidden: [String: String] = [:]
        for input in (try? form.select("input[type=hidden][name]")) ?? Elements() {
            if let name = try? input.attr("name") { hidden[name] = (try? input.attr("value")) ?? "" }
        }
        guard let csrf = hidden["CSRFHW"], !csrf.isEmpty, hidden["wlanuserip"] != nil else { return nil }
        return LoginForm(action: url, hidden: hidden)
    }

    private static func group(_ text: String, _ pattern: String) -> String? {
        guard let re = try? NSRegularExpression(pattern: pattern),
              let m = re.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)),
              m.numberOfRanges > 1, let r = Range(m.range(at: 1), in: text) else { return nil }
        return String(text[r])
    }

    static func attributeUuid(_ text: String) -> String? { group(text, "ATTRIBUTE_UUID=([A-Za-z0-9]+)") }
    static func time(_ text: String) -> String? { group(text, "\\b(\\d{1,4}:[0-5]\\d:[0-5]\\d)\\b") }
    static func alert(_ html: String) -> String? { group(html, "alert\\(\\s*[\"'](.+?)[\"']\\s*\\)") }

    /// Errores que no se arreglan reintentando (clave, saldo, bloqueo).
    static func isPermanent(_ message: String) -> Bool {
        message.range(of: "incorrect|saldo|no existe|bloquead", options: [.regularExpression, .caseInsensitive]) != nil
    }

    /// Error genérico de autorización (p. ej. 28521199): transitorio.
    static func isGeneric(_ message: String) -> Bool {
        message.range(of: "28521199|no se pudo autorizar", options: [.regularExpression, .caseInsensitive]) != nil
    }

    /// Espera entre intentos: 5, 10, 20, 40 y 60 s. Conectado: 30 s.
    static func retryDelay(_ failures: Int) -> TimeInterval {
        failures <= 0 ? 30 : min(5 * pow(2, Double(min(failures - 1, 4))), 60)
    }
}
