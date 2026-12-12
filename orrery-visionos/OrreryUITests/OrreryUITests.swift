import XCTest

@MainActor
final class OrreryUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() async throws {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.staticTexts["Diameter, 12,756 km"].waitForExistence(timeout: 30))
    }

    func testChoosingAPlanetShowsItsFacts() {
        app.buttons["Saturn"].tap()
        XCTAssertTrue(app.staticTexts["Diameter, 120,536 km"].waitForExistence(timeout: 10))
        XCTAssertTrue(model(of: "Saturn").waitForExistence(timeout: 10))
        XCTAssertFalse(model(of: "Earth").exists)
    }

    func testComparingNeedsAnotherPlanet() {
        let compare = app.switches["Compare with Earth"].firstMatch
        XCTAssertFalse(compare.isEnabled)
        app.buttons["Neptune"].tap()
        XCTAssertTrue(compare.isEnabled)
        XCTAssertFalse(model(of: "Earth").exists)
        compare.tap()
        XCTAssertTrue(model(of: "Earth").waitForExistence(timeout: 10))
        XCTAssertTrue(model(of: "Neptune").exists)
    }

    func testStepIntoTheStarsAndBack() {
        let stars = app.switches["Stars"].firstMatch
        stars.tap()
        expect(stars, toBe: "1")
        stars.tap()
        expect(stars, toBe: "0")
    }

    private func model(of planet: String) -> XCUIElement {
        app.descendants(matching: .any)["Model of \(planet)"].firstMatch
    }

    private func expect(_ element: XCUIElement, toBe value: String) {
        let matches = NSPredicate(format: "value == %@", value)
        wait(for: [expectation(for: matches, evaluatedWith: element)], timeout: 10)
    }
}
