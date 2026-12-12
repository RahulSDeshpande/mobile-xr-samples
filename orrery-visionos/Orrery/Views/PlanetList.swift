import SwiftUI

struct PlanetList: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        ScrollView {
            VStack(spacing: 4) {
                ForEach(Planet.allCases) { planet in
                    Button { model.planet = planet } label: {
                        HStack(spacing: 16) {
                            Portrait(planet: planet).frame(width: 40, height: 40)
                            Text(planet.name).font(.headline)
                            Spacer()
                        }
                        .padding(.vertical, 8)
                    }
                    .buttonStyle(.borderless)
                    .buttonBorderShape(.roundedRectangle(radius: 20))
                    .background(.thickMaterial.opacity(model.planet == planet ? 1 : 0), in: .rect(cornerRadius: 20))
                    .accessibilityAddTraits(model.planet == planet ? .isSelected : [])
                }
            }
            .padding(20)
        }
    }
}

private struct Portrait: View {
    let planet: Planet

    var body: some View {
        if let image = UIImage(named: "planet_\(planet.rawValue).webp") {
            Image(uiImage: image).resizable().accessibilityHidden(true)
        }
    }
}

#Preview {
    PlanetList().environment(AppModel()).frame(width: 260, height: 540).glassBackgroundEffect()
}
