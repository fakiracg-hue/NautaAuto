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
}
