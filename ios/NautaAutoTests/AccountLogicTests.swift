import XCTest
@testable import NautaAuto

final class AccountLogicTests: XCTestCase {
    private let names = ["a@nauta.com.cu", "b@nauta.com.cu", "c@nauta.com.cu"]

    func testSaltaLasCuentasQueYaFallaron() {
        XCTAssertEqual(AccountRotation.nextIndex(names: names, active: 0, failed: ["a@nauta.com.cu"]), 1)
        XCTAssertEqual(AccountRotation.nextIndex(names: names, active: 0, failed: ["a@nauta.com.cu", "b@nauta.com.cu"]), 2)
        XCTAssertEqual(AccountRotation.nextIndex(names: names, active: 2, failed: ["c@nauta.com.cu"]), 0)
    }

    func testNilSiFallaronTodasOHaySoloUna() {
        XCTAssertNil(AccountRotation.nextIndex(names: names, active: 1, failed: Set(names)))
        XCTAssertNil(AccountRotation.nextIndex(names: ["a@nauta.com.cu"], active: 0, failed: ["a@nauta.com.cu"]))
        XCTAssertNil(AccountRotation.nextIndex(names: [], active: 0, failed: []))
    }

    func testAvisaUnaSolaVezYSeRearma() {
        let logic = LowTimeLogic()
        XCTAssertFalse(logic.check(leftSeconds: 1200, thresholdMinutes: 10))
        XCTAssertTrue(logic.check(leftSeconds: 599, thresholdMinutes: 10))
        XCTAssertFalse(logic.check(leftSeconds: 300, thresholdMinutes: 10))
        XCTAssertFalse(logic.check(leftSeconds: 7200, thresholdMinutes: 10))
        XCTAssertTrue(logic.check(leftSeconds: 500, thresholdMinutes: 10))
    }

    func testSinAvisoSiEstaApagadoODesconocido() {
        let logic = LowTimeLogic()
        XCTAssertFalse(logic.check(leftSeconds: 10, thresholdMinutes: 0))
        XCTAssertFalse(logic.check(leftSeconds: nil, thresholdMinutes: 10))
    }

    func testFormatoDeUsuario() {
        XCTAssertTrue(UsernameFormat.isValid("prueba@nauta.com.cu"))
        XCTAssertTrue(UsernameFormat.isValid("prueba@nauta.co.cu"))
        XCTAssertTrue(UsernameFormat.isValid("prueba@nautaplus"))
        XCTAssertFalse(UsernameFormat.isValid("prueba@nauta"))
        XCTAssertFalse(UsernameFormat.isValid("prueba@gmail.com"))
        XCTAssertFalse(UsernameFormat.isValid("@nautaplus"))
        XCTAssertFalse(UsernameFormat.isValid("pru eba@nautaplus"))
    }

    func testReconoceCuentasPlus() {
        XCTAssertTrue(UsernameFormat.isPlus("usuario@nautaplus"))
        XCTAssertTrue(UsernameFormat.isPlus("Usuario@NautaPlus.cu"))
        XCTAssertFalse(UsernameFormat.isPlus("usuario@nauta.com.cu"))
        XCTAssertFalse(UsernameFormat.isPlus("usuario@nauta.co.cu"))
        XCTAssertFalse(UsernameFormat.isPlus(""))
    }

    func testReconoceTiempoOSaldoAgotado() {
        XCTAssertTrue(Exhausted.isExhausted("Portal: Su tarjeta no tiene saldo disponible"))
        XCTAssertTrue(Exhausted.isExhausted("Se agotó el tiempo"))
        XCTAssertFalse(Exhausted.isExhausted("Portal: Usuario o contraseña incorrecta"))
    }

    func testFraseDeVozIndicaCuentaYCambio() {
        XCTAssertEqual(Exhausted.phrase(user: "a@nauta.com.cu", next: "b@nauta.com.cu"),
                       "La cuenta a@nauta.com.cu se quedó sin tiempo. Cambiando a la cuenta b@nauta.com.cu")
        XCTAssertTrue(Exhausted.phrase(user: "a@nautaplus", next: nil).hasSuffix("No hay más cuentas disponibles"))
    }

    func testHistorialDeCambios() {
        let versions = Changelog.releases.map { $0.version }
        XCTAssertEqual(Set(versions).count, versions.count)
        XCTAssertEqual(versions.first, "1.5.1")
        XCTAssertTrue(Changelog.releases.allSatisfy { !$0.changes.isEmpty })
    }

    func testTiempoPlusEnDiasHorasMinutosSegundos() {
        XCTAssertEqual(TimeFormat.formatDhms(9), "0d 00h 00m 09s")
        XCTAssertEqual(TimeFormat.formatDhms(86400 + 3600 + 60 + 1), "1d 01h 01m 01s")
        XCTAssertEqual(TimeFormat.formatDhms(30 * 86400), "30d 00h 00m 00s")
        XCTAssertEqual(TimeFormat.formatDhms(-5), "0d 00h 00m 00s")
    }
}
