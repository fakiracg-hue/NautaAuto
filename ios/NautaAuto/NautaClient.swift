import Foundation
import Security
import CryptoKit

struct Session: Codable, Equatable {
    let username: String
    let uuid: String
    let csrf: String
    let userIp: String
}

enum Status { case online, needsLogin, unreachable }

struct LoginResult {
    let ok: Bool
    let message: String
    var retryable = true
    var timeLeft: String?
    /// Error genérico de autorización del portal (p. ej. 28521199): transitorio.
    var generic = false
}

/// Único destino autorizado para enviar credenciales.
struct PortalPolicy {
    var scheme = "https"
    var host = "secure.etecsa.net"
    var port = 8443
    func allows(_ url: URL) -> Bool {
        url.scheme == scheme && url.host == host && (url.port ?? (scheme == "https" ? 443 : 80)) == port
    }
}

/// Huella del certificado del portal: se fija la primera vez y nunca se reemplaza sola.
struct CertPin {
    var get: () -> String?
    var set: (String) -> Void
}

func sha256Hex(_ data: Data) -> String {
    SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined()
}

private struct PortalError: Error { let message: String }
private struct SessionExpired: Error {}
private struct Page { let url: URL; let body: String; let code: Int }

/// Protocolo del portal. La contraseña nunca se registra.
final class NautaClient: NSObject, URLSessionDelegate, URLSessionTaskDelegate {
    var session: Session?
    /// Pausa antes del reintento con sesión nueva tras un error genérico del portal.
    var genericRetryPause: TimeInterval = 2.5
    /// Se llama cuando el certificado del portal se fija o se renueva (true = había uno distinto).
    var onPinChanged: ((Bool) -> Void)?
    private let portal: URL
    private let probe: URL
    private let policy: PortalPolicy
    private let pin: CertPin
    private let configure: (URLSessionConfiguration) -> Void
    private var http: URLSession!

    init(portal: URL = URL(string: "https://secure.etecsa.net:8443/")!,
         probe: URL = URL(string: "http://connectivitycheck.gstatic.com/generate_204")!,
         policy: PortalPolicy = PortalPolicy(),
         pin: CertPin,
         configure: @escaping (URLSessionConfiguration) -> Void = { _ in }) {
        self.portal = portal
        self.probe = probe
        self.policy = policy
        self.pin = pin
        self.configure = configure
        super.init()
        http = makeSession()
    }

    /// Sesión efímera: las cookies viven solo en memoria. Solo Wi-Fi, nunca datos móviles.
    private func makeSession() -> URLSession {
        let c = URLSessionConfiguration.ephemeral
        c.allowsCellularAccess = false
        c.timeoutIntervalForRequest = 20
        c.requestCachePolicy = .reloadIgnoringLocalCacheData
        configure(c)
        return URLSession(configuration: c, delegate: self, delegateQueue: nil)
    }

    private func resetCookies() {
        http.invalidateAndCancel()
        http = makeSession()
    }

    // MARK: delegados

    /// Las redirecciones se siguen a mano para validar cada salto.
    func urlSession(_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest, completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }

    /// Certificado del sistema, o el del portal (obtenido y renovado automáticamente).
    func urlSession(_ session: URLSession, didReceive challenge: URLAuthenticationChallenge,
                    completionHandler: @escaping (URLSession.AuthChallengeDisposition, URLCredential?) -> Void) {
        let space = challenge.protectionSpace
        guard space.authenticationMethod == NSURLAuthenticationMethodServerTrust, let trust = space.serverTrust else {
            completionHandler(.performDefaultHandling, nil)
            return
        }
        if SecTrustEvaluateWithError(trust, nil) {
            completionHandler(.useCredential, URLCredential(trust: trust))
            return
        }
        guard space.host == policy.host,
              let cert = (SecTrustCopyCertificateChain(trust) as? [SecCertificate])?.first else {
            completionHandler(.cancelAuthenticationChallenge, nil)
            return
        }
        // Obtención y renovación automáticas: solo para secure.etecsa.net y antes de enviar ningún dato
        let print = sha256Hex(SecCertificateCopyData(cert) as Data)
        if pin.get() != print {
            let renewed = pin.get() != nil
            pin.set(print)
            onPinChanged?(renewed)
        }
        completionHandler(.useCredential, URLCredential(trust: trust))
    }

    // MARK: operaciones

    func check() async -> Status {
        let request = URLRequest(url: probe, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 10)
        if let (_, response) = try? await http.data(for: request),
           (response as? HTTPURLResponse)?.statusCode == 204 { return .online }
        do {
            let page = try await fetch(portal)
            return (200..<300).contains(page.code) ? .needsLogin : .unreachable
        } catch is SessionExpired {
            session = nil
            return .needsLogin
        } catch {
            return .unreachable
        }
    }

    func login(user: String, password: String) async -> LoginResult {
        var result = await loginWithRenewal(user: user, password: password)
        if !result.ok && result.generic {
            // Error 28521199: datos de sesión en conflicto o portal saturado. Un único reintento
            // con todo nuevo (cookies y sesión guardada) tras una breve pausa
            session = nil
            try? await Task.sleep(nanoseconds: UInt64(genericRetryPause * 1_000_000_000))
            result = await loginWithRenewal(user: user, password: password)
        }
        return result
    }

    private func loginWithRenewal(user: String, password: String) async -> LoginResult {
        do {
            do {
                return try await doLogin(user: user, password: password)
            } catch is SessionExpired {
                session = nil // un único reintento con formulario nuevo
                return try await doLogin(user: user, password: password)
            }
        } catch let e as PortalError {
            return LoginResult(ok: false, message: e.message, retryable: false)
        } catch is SessionExpired {
            return LoginResult(ok: false, message: "El portal cerró la sesión")
        } catch let e as URLError {
            let certErrors: [URLError.Code] = [.secureConnectionFailed, .serverCertificateUntrusted, .serverCertificateHasBadDate,
                                               .serverCertificateNotYetValid, .serverCertificateHasUnknownRoot, .clientCertificateRejected]
            if certErrors.contains(e.code) || (e.code == .cancelled && !Task.isCancelled) {
                return LoginResult(ok: false, message: "El certificado del portal cambió o no es válido", retryable: false)
            }
            return LoginResult(ok: false, message: "El portal no responde")
        } catch {
            return LoginResult(ok: false, message: "El portal no responde")
        }
    }

    private func doLogin(user: String, password: String) async throws -> LoginResult {
        resetCookies()
        let first = try await fetch(portal)
        guard let form = Portal.parseForm(html: first.body, base: first.url) else {
            return LoginResult(ok: false, message: "No se reconoce el formulario del portal (¿cambió su HTML?)")
        }
        var data = form.hidden
        data["username"] = user
        data["password"] = password
        let page = try await fetch(form.action, form: data)
        guard (200..<300).contains(page.code) else { throw URLError(.badServerResponse) }
        guard let uuid = Portal.attributeUuid(page.body + " " + page.url.absoluteString) else {
            if let alert = Portal.alert(page.body) {
                // Solo es definitivo lo que no se arregla solo (clave, saldo, bloqueo)
                let generic = Portal.isGeneric(alert)
                return LoginResult(
                    ok: false,
                    message: "Portal: \(alert)" + (generic ? " (error temporal del portal; se reintenta con sesión nueva)" : ""),
                    retryable: !Portal.isPermanent(alert), generic: generic)
            }
            if page.body.range(of: "Logged in", options: .caseInsensitive) != nil {
                return LoginResult(ok: true, message: "Sesión iniciada", timeLeft: Portal.time(page.body))
            }
            return LoginResult(ok: false, message: "Respuesta de login no reconocida")
        }
        session = Session(username: user, uuid: uuid, csrf: form.hidden["CSRFHW"] ?? "", userIp: form.hidden["wlanuserip"] ?? "")
        return LoginResult(ok: true, message: "Sesión iniciada", timeLeft: await timeLeft())
    }

    private func sessionData(_ s: Session) -> [String: String] {
        ["username": s.username, "ATTRIBUTE_UUID": s.uuid, "CSRFHW": s.csrf, "wlanuserip": s.userIp]
    }

    func timeLeft() async -> String? {
        guard let s = session else { return nil }
        var data = sessionData(s)
        data["op"] = "getLeftTime"
        guard let url = URL(string: "EtecsaQueryServlet", relativeTo: portal)?.absoluteURL,
              let page = try? await fetch(url, form: data) else { return nil }
        if page.body.range(of: "errorop", options: .caseInsensitive) != nil {
            session = nil
            return nil
        }
        return Portal.time(page.body)
    }

    /// Cierra la sesión para dejar de consumir tiempo.
    func logout() async -> Bool {
        guard let s = session,
              var comps = URLComponents(url: URL(string: "LogoutServlet", relativeTo: portal)!.absoluteURL, resolvingAgainstBaseURL: true)
        else { return false }
        comps.queryItems = sessionData(s).map { URLQueryItem(name: $0.key, value: $0.value) }
        guard let url = comps.url, let page = try? await fetch(url),
              page.body.range(of: "SUCCESS", options: .caseInsensitive) != nil else { return false }
        session = nil
        return true
    }

    private func encode(_ form: [String: String]) -> String {
        var allowed = CharacterSet.alphanumerics
        allowed.insert(charactersIn: "-._~")
        return form.map {
            "\($0.key.addingPercentEncoding(withAllowedCharacters: allowed) ?? "")=\($0.value.addingPercentEncoding(withAllowedCharacters: allowed) ?? "")"
        }.joined(separator: "&")
    }

    /// Petición con redirecciones validadas: nada sale fuera del portal.
    private func fetch(_ start: URL, form: [String: String]? = nil) async throws -> Page {
        var url = start
        var form = form
        for _ in 0..<6 {
            guard policy.allows(url) else { throw PortalError(message: "Destino no autorizado: \(url.host ?? "?")") }
            if url.path.hasSuffix("logout.html") { throw SessionExpired() }
            var request = URLRequest(url: url)
            if let f = form {
                request.httpMethod = "POST"
                request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
                request.httpBody = Data(encode(f).utf8)
            }
            let (data, response) = try await http.data(for: request)
            guard let r = response as? HTTPURLResponse else { throw URLError(.badServerResponse) }
            if (300..<400).contains(r.statusCode), let location = r.value(forHTTPHeaderField: "Location"),
               let next = URL(string: location, relativeTo: url)?.absoluteURL {
                if r.statusCode == 307 || r.statusCode == 308 { throw PortalError(message: "Redirección no admitida") }
                url = next
                form = nil // la contraseña nunca se reenvía
                continue
            }
            return Page(url: url, body: String(decoding: data, as: UTF8.self), code: r.statusCode)
        }
        throw URLError(.httpTooManyRedirects)
    }
}
