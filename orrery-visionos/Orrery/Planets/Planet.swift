/// Figures are from NASA's Planetary Fact Sheet, the same ones the Android app shows.
enum Planet: String, CaseIterable, Identifiable {
    case mercury, venus, earth, mars, jupiter, saturn, uranus, neptune

    var id: Self { self }

    struct Details {
        let summary: String
        let diameterKm: Double
        let distanceMillionKm: Double
        /// Sidereal rotation period.
        let rotationHours: Double
        let yearDays: Double
        /// Above 90 means the planet turns backwards relative to its orbit.
        let axialTiltDegrees: Double
        let gravity: Double
    }

    var name: String { rawValue.capitalized }

    /// Width of the model divided by the width of its globe. Only Saturn has a ring that counts.
    var modelWidthInGlobes: Float { self == .saturn ? 2.26 : 1 }

    /// How many Earths would fit side by side across this planet.
    var diameterInEarths: Float {
        Float(details.diameterKm / Planet.earth.details.diameterKm)
    }

    var details: Details {
        switch self {
        case .mercury: Details(
            summary: "The smallest planet and the fastest, circling the Sun in 88 days. With almost no air to hold heat, its surface swings between 430 °C and −180 °C.",
            diameterKm: 4_879, distanceMillionKm: 57.9, rotationHours: 1407.6,
            yearDays: 88, axialTiltDegrees: 0.03, gravity: 3.7)
        case .venus: Details(
            summary: "A thick carbon dioxide atmosphere traps so much heat that Venus is hotter than Mercury. It turns backwards, and one turn takes longer than its year.",
            diameterKm: 12_104, distanceMillionKm: 108.2, rotationHours: 5832.5,
            yearDays: 224.7, axialTiltDegrees: 177.4, gravity: 8.9)
        case .earth: Details(
            summary: "The only world known to have liquid water standing on its surface, and the only one known to host life.",
            diameterKm: 12_756, distanceMillionKm: 149.6, rotationHours: 23.9,
            yearDays: 365.2, axialTiltDegrees: 23.4, gravity: 9.8)
        case .mars: Details(
            summary: "Iron oxide dust gives Mars its colour. It has the tallest volcano in the solar system, Olympus Mons, and ice caps at both poles.",
            diameterKm: 6_792, distanceMillionKm: 228.0, rotationHours: 24.6,
            yearDays: 687, axialTiltDegrees: 25.2, gravity: 3.7)
        case .jupiter: Details(
            summary: "More than twice as massive as all the other planets combined. The Great Red Spot is a storm wider than Earth.",
            diameterKm: 142_984, distanceMillionKm: 778.5, rotationHours: 9.9,
            yearDays: 4_331, axialTiltDegrees: 3.1, gravity: 23.1)
        case .saturn: Details(
            summary: "Its rings are mostly water ice, hundreds of thousands of kilometres across and typically only about ten metres thick. Saturn is less dense than water.",
            diameterKm: 120_536, distanceMillionKm: 1_432, rotationHours: 10.7,
            yearDays: 10_747, axialTiltDegrees: 26.7, gravity: 9.0)
        case .uranus: Details(
            summary: "Uranus lies on its side, so each pole gets decades of sunlight followed by decades of dark. Methane gives it its pale blue-green colour.",
            diameterKm: 51_118, distanceMillionKm: 2_867, rotationHours: 17.2,
            yearDays: 30_589, axialTiltDegrees: 97.8, gravity: 8.7)
        case .neptune: Details(
            summary: "The most distant planet and the windiest, with gusts above 2,000 km/\u{2060}h. It was found in 1846 by calculation before anyone identified it in a telescope.",
            diameterKm: 49_528, distanceMillionKm: 4_515, rotationHours: 16.1,
            yearDays: 59_800, axialTiltDegrees: 28.3, gravity: 11.0)
        }
    }
}
