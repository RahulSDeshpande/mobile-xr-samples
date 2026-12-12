package dev.orrery.planets

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.orrery.R

/**
 * Figures are from NASA's Planetary Fact Sheet.
 *
 * @param rotationHours sidereal rotation period. [axialTiltDegrees] above 90 means the planet turns
 *   backwards relative to its orbit.
 * @param accent ARGB colour used to tint the UI while this planet is selected.
 * @param modelWidthInGlobes width of the glTF model divided by the width of its globe. Only Saturn,
 *   because of its ring, differs from 1.
 */
enum class Planet(
    @param:StringRes val title: Int,
    @param:StringRes val summary: Int,
    @param:DrawableRes val portrait: Int,
    val modelAsset: String,
    val accent: Long,
    val diameterKm: Int,
    val distanceMillionKm: Double,
    val rotationHours: Double,
    val yearDays: Double,
    val axialTiltDegrees: Double,
    val gravity: Double,
    val modelWidthInGlobes: Float = 1f,
) {
    Mercury(
        R.string.mercury, R.string.mercury_summary, R.drawable.planet_mercury,
        "models/mercury.glb", 0xFFD0C4B6,
        diameterKm = 4_879, distanceMillionKm = 57.9, rotationHours = 1407.6,
        yearDays = 88.0, axialTiltDegrees = 0.03, gravity = 3.7,
    ),
    Venus(
        R.string.venus, R.string.venus_summary, R.drawable.planet_venus,
        "models/venus.glb", 0xFFF0CB86,
        diameterKm = 12_104, distanceMillionKm = 108.2, rotationHours = 5832.5,
        yearDays = 224.7, axialTiltDegrees = 177.4, gravity = 8.9,
    ),
    Earth(
        R.string.earth, R.string.earth_summary, R.drawable.planet_earth,
        "models/earth.glb", 0xFF8CC4F0,
        diameterKm = 12_756, distanceMillionKm = 149.6, rotationHours = 23.9,
        yearDays = 365.2, axialTiltDegrees = 23.4, gravity = 9.8,
    ),
    Mars(
        R.string.mars, R.string.mars_summary, R.drawable.planet_mars,
        "models/mars.glb", 0xFFF0A07A,
        diameterKm = 6_792, distanceMillionKm = 228.0, rotationHours = 24.6,
        yearDays = 687.0, axialTiltDegrees = 25.2, gravity = 3.7,
    ),
    Jupiter(
        R.string.jupiter, R.string.jupiter_summary, R.drawable.planet_jupiter,
        "models/jupiter.glb", 0xFFE8B894,
        diameterKm = 142_984, distanceMillionKm = 778.5, rotationHours = 9.9,
        yearDays = 4_331.0, axialTiltDegrees = 3.1, gravity = 23.1,
    ),
    Saturn(
        R.string.saturn, R.string.saturn_summary, R.drawable.planet_saturn,
        "models/saturn.glb", 0xFFEBD5A3,
        diameterKm = 120_536, distanceMillionKm = 1_432.0, rotationHours = 10.7,
        yearDays = 10_747.0, axialTiltDegrees = 26.7, gravity = 9.0,
        modelWidthInGlobes = 2.26f,
    ),
    Uranus(
        R.string.uranus, R.string.uranus_summary, R.drawable.planet_uranus,
        "models/uranus.glb", 0xFFA6E3E6,
        diameterKm = 51_118, distanceMillionKm = 2_867.0, rotationHours = 17.2,
        yearDays = 30_589.0, axialTiltDegrees = 97.8, gravity = 8.7,
    ),
    Neptune(
        R.string.neptune, R.string.neptune_summary, R.drawable.planet_neptune,
        "models/neptune.glb", 0xFF9DBBFF,
        diameterKm = 49_528, distanceMillionKm = 4_515.0, rotationHours = 16.1,
        yearDays = 59_800.0, axialTiltDegrees = 28.3, gravity = 11.0,
    );

    val rotatesBackwards: Boolean
        get() = axialTiltDegrees > 90

    /** How many Earths would fit side by side across this planet. */
    val diameterInEarths: Float
        get() = diameterKm.toFloat() / Earth.diameterKm
}
