import XCTest
@testable import NautaAuto

final class MockURLProtocol: URLProtocol {
    static var queue: [(Int, [String: String], String)] = []
    static var requests: [URLRequest] = []

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }
    override func startLoading() {
        Self.requests.append(request)
        let (code, headers, body) = Self.queue.isEmpty ? (500, [:], "") : Self.queue.removeFirst()
        let response = HTTPURLResponse(url: request.url!, statusCode: code, httpVersion: "HTTP/1.1", headerFields: headers)!
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: Data(body.utf8))
        client?.urlProtocolDidFinishLoading(self)
    }
    override func stopLoading() {}
}

final class ClientTests: XCTestCase {
    let form = """
    <form id="formulario" action="/LoginServlet">
    <input type="hidden" name="CSRFHW" value="abc"><input type="hidden" name="wlanuserip" value="10.0.0.2"></form>
    """

    override func setUp() {
        MockURLProtocol.queue = []
        MockURLProtocol.requests = []
    }

    private func client() -> NautaClient {
        NautaClient(portal: URL(string: "http://portal.test/")!,
                    probe: URL(string: "http://portal.test/generate_204")!,
                    policy: PortalPolicy(scheme: "http", host: "portal.test", port: 80),
                    pin: CertPin(get: { nil }, set: { _ in }),
                    configure: { $0.protocolClasses = [MockURLProtocol.self] })
    }

    private func reply(_ body: String = "", _ code: Int = 200, _ headers: [String: String] = [:]) {
        MockURLProtocol.queue.append((code, headers, body))
    }

    func testProbe204EsConectado() async {
        reply("", 204)
        let status = await client().check()
        XCTAssertEqual(status, .online)
    }

    func testRedireccionRequiereLogin() async {
        reply("", 302, ["Location": "/"])
        reply(form)
        let status = await client().check()
        XCTAssertEqual(status, .needsLogin)
    }

    func testLoginCorrecto() async {
        reply(form)
        reply("ATTRIBUTE_UUID=U9&CSRFHW=abc")
        reply("01:30:00")
        let c = client()
        let result = await c.login(user: "a@nauta.com.cu", password: "x")
        XCTAssertTrue(result.ok)
        XCTAssertEqual(result.timeLeft, "01:30:00")
        XCTAssertEqual(c.session?.uuid, "U9")
    }

    func testClaveErroneaNoSeReintenta() async {
        reply(form)
        reply("<script>alert(\"Contraseña incorrecta\");</script>")
        let result = await client().login(user: "a@nauta.com.cu", password: "x")
        XCTAssertFalse(result.ok)
        XCTAssertFalse(result.retryable)
    }

    func testOtroHostSeBloquea() async {
        reply(form.replacingOccurrences(of: "/LoginServlet", with: "http://malo.example/x"))
        let result = await client().login(user: "a@nauta.com.cu", password: "x")
        XCTAssertFalse(result.ok)
        XCTAssertEqual(MockURLProtocol.requests.count, 1)
    }

    func testFormularioCambiado() async {
        reply("<html>Nuevo</html>")
        let result = await client().login(user: "a@nauta.com.cu", password: "x")
        XCTAssertFalse(result.ok)
        XCTAssertEqual(MockURLProtocol.requests.count, 1)
    }
}

final class LogicTests: XCTestCase {
    func testActivacion() {
        XCTAssertTrue(Activation.isValid("A900919D"))
        XCTAssertTrue(Activation.isValid(" a900919d "))
        XCTAssertFalse(Activation.isValid(""))
        XCTAssertFalse(Activation.isValid("A900919E"))
    }

    func testTiempo() {
        XCTAssertEqual(TimeFormat.parse("01:30:00"), 5400)
        XCTAssertEqual(TimeFormat.format(5400), "01:30:00")
        XCTAssertNil(TimeFormat.parse("—"))
        XCTAssertEqual(TimeFormat.format(-3), "00:00:00")
    }

    func testEspera() {
        XCTAssertEqual((0...5).map { Portal.retryDelay($0) }, [30, 5, 10, 20, 40, 60])
    }

    func testAnuncios() {
        let a = AnnounceLogic()
        XCTAssertNil(a.next(.disconnected))
        XCTAssertEqual(a.next(.connecting), "Conectando")
        XCTAssertEqual(a.next(.connected), "Conectado a Internet")
        XCTAssertNil(a.next(.connected))
        XCTAssertEqual(a.next(.error), "Conexión perdida")
        XCTAssertEqual(a.next(.connecting), "Reconectando")
        XCTAssertNil(a.next(.error))
        XCTAssertNil(a.next(.connecting))
        XCTAssertEqual(a.next(.connected), "Conectado a Internet")
    }

    func testFormularioSinCSRFEsNulo() {
        XCTAssertNil(Portal.parseForm(html: "<form id=\"formulario\" action=\"/a\"></form>", base: URL(string: "http://x/")!))
    }
}
