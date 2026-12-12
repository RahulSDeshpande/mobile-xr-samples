import Foundation
import RealityKit
import SwiftUI

/// Replaces the room with the same starfield that the Android app uses.
struct StarfieldView: View {
    static let id = "stars"

    @Environment(AppModel.self) private var model

    var body: some View {
        RealityView { content in
            guard let sky = try? await GLBModel(data: Data(contentsOf: .model("starfield"))).makeEntity()
            else { return }
            content.add(sky)
        }
        .onAppear { model.starsAre(shown: true) }
        .onDisappear { model.starsAre(shown: false) }
    }
}
