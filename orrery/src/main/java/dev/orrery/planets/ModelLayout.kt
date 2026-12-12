package dev.orrery.planets

/** Widths, in the unit of the space passed in, of the models shown side by side. */
data class ModelLayout(val planetWidth: Float, val earthWidth: Float?)

/**
 * Fits the planet into [availableWidth]. When [compareWithEarth] is set, Earth joins it and both
 * globes share one true scale, separated by [gap].
 */
fun layoutModels(
    planet: Planet,
    compareWithEarth: Boolean,
    availableWidth: Float,
    gap: Float,
): ModelLayout {
    if (!compareWithEarth || planet == Planet.Earth) return ModelLayout(availableWidth, null)

    val planetInEarths = planet.diameterInEarths * planet.modelWidthInGlobes
    val earthWidth = (availableWidth - gap) / (planetInEarths + 1f)
    return ModelLayout(planetWidth = earthWidth * planetInEarths, earthWidth = earthWidth)
}
