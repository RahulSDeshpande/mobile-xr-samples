package dev.orrery

import dev.orrery.planets.Planet
import dev.orrery.planets.layoutModels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelLayoutTest {
    @Test
    fun `a planet alone fills the width`() {
        val layout = layoutModels(Planet.Mars, compareWithEarth = false, 500f, gap = 40f)
        assertEquals(500f, layout.planetWidth)
        assertNull(layout.earthWidth)
    }

    @Test
    fun `Earth is never compared with itself`() {
        assertNull(layoutModels(Planet.Earth, compareWithEarth = true, 500f, gap = 40f).earthWidth)
    }

    @Test
    fun `comparison is to scale and fills the width for every planet`() {
        for (planet in Planet.entries - Planet.Earth) {
            val (planetWidth, earthWidth) = layoutModels(planet, true, 500f, gap = 40f)
            assertEquals(planet.name, 500f, planetWidth + 40f + earthWidth!!, 0.01f)
            val globeWidth = planetWidth / planet.modelWidthInGlobes
            assertEquals(planet.name, planet.diameterInEarths, globeWidth / earthWidth, 0.001f)
        }
    }
}
