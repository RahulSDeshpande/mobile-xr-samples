/// Diameters, in metres, of the globes on the stage, and how far each is from the middle.
struct StageLayout: Equatable {
    struct Globe: Equatable {
        let diameter: Float
        let x: Float
    }

    let planet: Globe
    let earth: Globe?

    /// Fits the planet into a space of `width` by `height` metres. When comparing, Earth joins it
    /// and both share one true scale, `gap` metres apart.
    init(planet: Planet, comparingWithEarth: Bool, width: Float, height: Float, gap: Float = 0.04) {
        let ring = planet.modelWidthInGlobes
        guard comparingWithEarth, planet != .earth else {
            // Size by globe, not by model, so Saturn's ring may spread across the whole stage.
            self.planet = Globe(diameter: min(width / ring, height * 0.8), x: 0)
            earth = nil
            return
        }
        let planetInEarths = planet.diameterInEarths
        let earthDiameter = min(
            (width - gap) / (planetInEarths * ring + 1),
            height * 0.8 / max(planetInEarths, 1)
        )
        let planetWidth = earthDiameter * planetInEarths * ring
        let total = planetWidth + gap + earthDiameter
        self.planet = Globe(diameter: earthDiameter * planetInEarths, x: (planetWidth - total) / 2)
        earth = Globe(diameter: earthDiameter, x: (total - earthDiameter) / 2)
    }
}
