package dev.orrery

import dev.orrery.planets.Planet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrreryViewModelTest {
    private val viewModel = OrreryViewModel()
    private val state get() = viewModel.state.value

    @Test
    fun `switching planet resets size`() {
        viewModel.setScale(1.4f)
        viewModel.selectPlanet(Planet.Jupiter)
        assertEquals(Planet.Jupiter, state.planet)
        assertEquals(1f, state.scale)
    }

    @Test
    fun `reselecting the same planet keeps size`() {
        viewModel.setScale(1.4f)
        viewModel.selectPlanet(state.planet)
        assertEquals(1.4f, state.scale)
    }

    @Test
    fun `size stays within range`() {
        viewModel.setScale(9f)
        assertEquals(1.5f, state.scale)
        viewModel.setScale(0f)
        assertEquals(0.5f, state.scale)
    }

    @Test
    fun `comparison pauses on Earth and resumes on the next planet`() {
        viewModel.selectPlanet(Planet.Mars)
        viewModel.setCompareWithEarth(true)
        assertTrue(state.isComparing)

        viewModel.selectPlanet(Planet.Earth)
        assertFalse(state.isComparing)

        viewModel.selectPlanet(Planet.Neptune)
        assertTrue(state.isComparing)
    }
}
