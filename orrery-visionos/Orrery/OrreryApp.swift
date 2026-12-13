import SwiftUI

@main
struct OrreryApp: App {
    @State private var model = AppModel()
    @State private var immersion: any ImmersionStyle = .full

    var body: some Scene {
        WindowGroup {
            PlanetVolume().environment(model)
        }
        .windowStyle(.volumetric)
        .windowResizability(.contentSize)
        .defaultSize(width: 0.62, height: 0.5, depth: 0.5, in: .meters)

        ImmersiveSpace(id: StarfieldView.id) {
            StarfieldView().environment(model)
        }
        .immersionStyle(selection: $immersion, in: .full)
    }
}
