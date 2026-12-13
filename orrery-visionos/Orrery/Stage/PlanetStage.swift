import Foundation
import Observation
import RealityKit

/// The globes in the volume: the chosen planet and, when comparing, Earth.
@MainActor
@Observable
final class PlanetStage {
    /// The globe spins and tilts; the holder around it is what moves and grows.
    private struct Model {
        let holder: Entity
        let globe: Entity
        var place: StageLayout.Globe?
    }

    private(set) var loaded: Set<Planet> = []
    private(set) var failed: Set<Planet> = []

    @ObservationIgnored let root = Entity()
    @ObservationIgnored private let sun = Entity()
    @ObservationIgnored private var models: [Planet: Model] = [:]

    init() {
        SpinComponent.registerComponent()
        SpinSystem.registerSystem()
        sun.components.set(DirectionalLightComponent(intensity: 4_000))
        sun.look(at: .zero, from: [-1, 0.6, 1.4], relativeTo: nil)
        sun.isEnabled = false
        root.addChild(sun)
    }

    /// In the room, the room itself lights the planets. Among the stars it is gone, and it's dark.
    func shineSun(_ isShining: Bool) { sun.isEnabled = isShining }

    func load(_ planet: Planet) async {
        guard models[planet] == nil else { return }
        do {
            let globe = try await GLBModel(data: Data(contentsOf: .model(planet.rawValue))).makeEntity()
            guard models[planet] == nil else { return }
            globe.components.set([
                SpinComponent(axialTiltDegrees: Float(planet.details.axialTiltDegrees)),
                CollisionComponent(shapes: [.generateSphere(radius: 0.5)]),
                InputTargetComponent(),
                HoverEffectComponent(),
            ])
            globe.isAccessibilityElement = true
            globe.accessibilityLabelKey = "Model of \(planet.name)"
            let holder = Entity()
            holder.name = planet.name
            holder.addChild(globe)
            models[planet] = Model(holder: holder, globe: globe)
            loaded.insert(planet)
        } catch {
            failed.insert(planet)
        }
    }

    func show(_ planet: Planet, layout: StageLayout, isSpinning: Bool) {
        var wanted = [planet: layout.planet]
        if let earth = layout.earth { wanted[.earth] = earth }

        for (planet, model) in models {
            model.globe.components[SpinComponent.self]?.isSpinning = isSpinning
            let place = wanted[planet]
            guard place != model.place else { continue }
            models[planet]?.place = place
            guard let place else {
                model.holder.removeFromParent()
                continue
            }
            let target = Transform(scale: .init(repeating: place.diameter), translation: [place.x, 0, 0])
            if model.place == nil {
                model.holder.transform = Transform(scale: target.scale * 0.6, translation: target.translation)
                root.addChild(model.holder)
            }
            model.holder.move(to: target, relativeTo: root, duration: 0.5, timingFunction: .easeOut)
        }
    }

    /// Turns a globe by hand. Its surface follows the fingers, however large the globe is.
    func drag(_ globe: Entity, by metres: Float) {
        let radius = globe.scale(relativeTo: nil).x / 2
        globe.components[SpinComponent.self]?.angle += metres / radius
    }
}

extension URL {
    /// A model from the Android app, which this app bundles as it is.
    static func model(_ name: String) throws -> URL {
        guard let url = Bundle.main.url(forResource: name, withExtension: "glb") else {
            throw CocoaError(.fileNoSuchFile)
        }
        return url
    }
}
