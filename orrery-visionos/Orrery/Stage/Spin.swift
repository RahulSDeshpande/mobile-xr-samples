import RealityKit

/// Turns a globe around its own, tilted axis.
struct SpinComponent: Component {
    /// Leans the north pole towards the viewer, which opens up Saturn's ring.
    private static let lean = simd_quatf(angle: .pi / 15, axis: [1, 0, 0])
    static let secondsPerTurn: Float = 30

    /// Beyond 90 degrees the planet is upside down, so Venus and Uranus come out turning backwards
    /// without special handling.
    let axialTiltDegrees: Float
    var angle: Float = 0
    var isSpinning = true

    var orientation: simd_quatf {
        Self.lean
            * simd_quatf(angle: -axialTiltDegrees * .pi / 180, axis: [0, 0, 1])
            * simd_quatf(angle: angle, axis: [0, 1, 0])
    }
}

struct SpinSystem: System {
    private static let spinning = EntityQuery(where: .has(SpinComponent.self))

    init(scene: Scene) {}

    func update(context: SceneUpdateContext) {
        for entity in context.entities(matching: Self.spinning, updatingSystemWhen: .rendering) {
            guard var spin = entity.components[SpinComponent.self] else { continue }
            if spin.isSpinning {
                spin.angle += Float(context.deltaTime) * 2 * .pi / SpinComponent.secondsPerTurn
                entity.components.set(spin)
            }
            entity.orientation = spin.orientation
        }
    }
}
