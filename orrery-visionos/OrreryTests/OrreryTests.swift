import Foundation
import RealityKit
import Testing
@testable import Orrery

@MainActor
struct OrreryTests {
    @Test(arguments: Planet.allCases)
    func everyModelFromTheAndroidAppLoads(planet: Planet) async throws {
        let model = try await GLBModel(data: Data(contentsOf: .model(planet.rawValue))).makeEntity()

        let globe = try #require(model.findEntity(named: "planet"))
        #expect(globe.components.has(ModelComponent.self))
        #expect((model.findEntity(named: "ring") != nil) == (planet == .saturn))
        // Globes are 1 m across; Saturn's ring reaches further.
        let width = model.visualBounds(relativeTo: nil).extents.x
        #expect(abs(width - planet.modelWidthInGlobes) < 0.01)
    }

    @Test func theStarfieldSurroundsTheUser() async throws {
        let sky = try await GLBModel(data: Data(contentsOf: .model("starfield"))).makeEntity()
        #expect(abs(sky.visualBounds(relativeTo: nil).extents.y - 120) < 0.1)
    }

    @Test func otherFilesAreRefused() {
        #expect(throws: GLBModel.Problem.self) { try GLBModel(data: Data("not a model at all".utf8)) }
    }

    @Test(arguments: Planet.allCases.filter { $0 != .earth })
    func comparingKeepsTrueScaleAndFits(planet: Planet) throws {
        let layout = StageLayout(planet: planet, comparingWithEarth: true, width: 0.6, height: 0.5)
        let earth = try #require(layout.earth)

        #expect(abs(layout.planet.diameter / earth.diameter - planet.diameterInEarths) < 0.001)
        let planetWidth = layout.planet.diameter * planet.modelWidthInGlobes
        #expect(layout.planet.x - planetWidth / 2 >= -0.3001)
        #expect(earth.x + earth.diameter / 2 <= 0.3001)
        #expect(earth.x - earth.diameter / 2 - (layout.planet.x + planetWidth / 2) > 0.0399)
        #expect(max(layout.planet.diameter, earth.diameter) <= 0.4001)
    }

    @Test func earthIsNeverComparedWithItself() {
        #expect(StageLayout(planet: .earth, comparingWithEarth: true, width: 0.6, height: 0.5).earth == nil)
    }

    @Test func slowAndBackwardTurnsReadWell() {
        let rotation = Planet.venus.facts.first { $0.label == "Rotation" }
        #expect(rotation?.value == "243 Earth days, backwards")
    }
}
