import RealityKit
import SwiftUI

/// The chosen planet in a volume, with the list on its left, facts on its right and controls below.
struct PlanetVolume: View {
    @Environment(AppModel.self) private var model
    @State private var stage = PlanetStage()
    /// How far the fingers had moved when the globe last turned, in metres.
    @State private var lastDrag: Float = 0

    var body: some View {
        GeometryReader3D { geometry in
            RealityView { content in
                content.add(stage.root)
            } update: { content in
                // Ask for `loaded` here, so that a model that has just arrived gets its place.
                guard stage.loaded.contains(model.planet) else { return }
                let room = content.convert(geometry.frame(in: .local), from: .local, to: .scene)
                let layout = StageLayout(
                    planet: model.planet,
                    comparingWithEarth: model.isComparing && stage.loaded.contains(.earth),
                    width: room.extents.x,
                    height: room.extents.y
                )
                stage.show(model.planet, layout: layout, isSpinning: model.isSpinning)
            }
            .gesture(turning)
        }
        // A volume can only be resized within the range that its content asks for.
        .frame(minWidth: 560, maxWidth: 1600, minHeight: 450, maxHeight: 1300)
        .frame(minDepth: 450, maxDepth: 1300)
        .overlay {
            if stage.failed.contains(model.planet) {
                Text("The 3D model could not be loaded.").padding().glassBackgroundEffect()
            }
        }
        .onChange(of: model.stars) { _, stars in stage.shineSun(stars == .shown) }
        .task(id: model.planet) { await stage.load(model.planet) }
        .task(id: model.isComparing) { if model.isComparing { await stage.load(.earth) } }
        .ornament(attachmentAnchor: .scene(.leadingFront), contentAlignment: .trailing) {
            PlanetList().frame(width: 260, height: 540).glassBackgroundEffect()
        }
        .ornament(attachmentAnchor: .scene(.trailingFront), contentAlignment: .leading) {
            PlanetFacts(planet: model.planet).frame(width: 360, height: 540).glassBackgroundEffect()
        }
        .ornament(attachmentAnchor: .scene(.bottomFront), contentAlignment: .top) {
            Controls()
        }
    }

    private var turning: some Gesture {
        DragGesture(minimumDistance: 8)
            .targetedToAnyEntity()
            .onChanged { drag in
                let moved = drag.convert(drag.translation3D, from: .local, to: .scene).x
                stage.drag(drag.entity, by: moved - lastDrag)
                lastDrag = moved
            }
            .onEnded { _ in lastDrag = 0 }
    }
}
