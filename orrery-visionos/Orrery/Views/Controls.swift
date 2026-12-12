import SwiftUI

struct Controls: View {
    @Environment(AppModel.self) private var model
    @Environment(\.openImmersiveSpace) private var openImmersiveSpace
    @Environment(\.dismissImmersiveSpace) private var dismissImmersiveSpace

    var body: some View {
        @Bindable var model = model
        HStack(spacing: 12) {
            Toggle("Spin", systemImage: "arrow.trianglehead.2.clockwise.rotate.90", isOn: $model.isSpinning)
            Toggle("Compare with Earth", systemImage: "globe.europe.africa", isOn: $model.comparesWithEarth)
                .disabled(!model.canCompare)
            Toggle("Stars", systemImage: "sparkles", isOn: stars)
                .disabled(model.stars == .changing)
        }
        .toggleStyle(.button)
        .padding(16)
        .glassBackgroundEffect()
    }

    private var stars: Binding<Bool> {
        Binding { model.stars == .shown } set: { show in
            model.starsWillChange()
            Task {
                if show {
                    // On success the starfield reports itself when it appears.
                    if case .opened = await openImmersiveSpace(id: StarfieldView.id) { return }
                    model.starsAre(shown: false)
                } else {
                    await dismissImmersiveSpace()
                }
            }
        }
    }
}
