import SwiftUI

struct PlanetFacts: View {
    let planet: Planet

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text(planet.name)
                    .font(.extraLargeTitle2)
                    .accessibilityAddTraits(.isHeader)
                Text(planet.details.summary)
                ForEach(planet.facts) { fact in
                    Divider()
                    LabeledContent(fact.label, value: fact.value)
                }
            }
            .padding(28)
        }
    }
}

struct Fact: Identifiable, Equatable {
    let label: String
    let value: String
    var id: String { label }
}

extension Planet {
    var facts: [Fact] {
        func number(_ value: Double) -> String {
            value.formatted(.number.precision(.fractionLength(0...1)))
        }
        let turn = details.rotationHours < 100
            ? "\(number(details.rotationHours)) hours"
            : "\(number(details.rotationHours / 24)) Earth days"
        return [
            Fact(label: "Diameter", value: "\(number(details.diameterKm)) km"),
            Fact(label: "Distance from Sun", value: "\(number(details.distanceMillionKm)) million km"),
            Fact(label: "Rotation", value: details.axialTiltDegrees > 90 ? "\(turn), backwards" : turn),
            Fact(label: "Year", value: details.yearDays < 1_000
                ? "\(number(details.yearDays)) Earth days"
                : "\(number(details.yearDays / 365.25)) Earth years"),
            Fact(label: "Axial tilt", value: "\(number(details.axialTiltDegrees))°"),
            Fact(label: "Gravity", value: "\(number(details.gravity)) m/s²"),
        ]
    }
}

#Preview {
    PlanetFacts(planet: .venus).frame(width: 360, height: 540).glassBackgroundEffect()
}
