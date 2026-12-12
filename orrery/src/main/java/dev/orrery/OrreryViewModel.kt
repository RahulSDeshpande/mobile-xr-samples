package dev.orrery

import androidx.lifecycle.ViewModel
import dev.orrery.planets.Planet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What surrounds the user in Full Space. */
enum class Backdrop {
    /** Passthrough: the real room. */
    Room,

    /** The app's own starfield. */
    Stars,

    /** Whatever environment the user picked for the system. */
    System,
}

data class OrreryState(
    val planet: Planet = Planet.Earth,
    val scale: Float = 1f,
    val isSpinning: Boolean = true,
    val compareWithEarth: Boolean = false,
    val backdrop: Backdrop = Backdrop.Room,
) {
    val canCompare: Boolean
        get() = planet != Planet.Earth

    val isComparing: Boolean
        get() = compareWithEarth && canCompare
}

class OrreryViewModel : ViewModel() {
    private val _state = MutableStateFlow(OrreryState())
    val state: StateFlow<OrreryState> = _state.asStateFlow()

    /** Size resets so a planet never arrives at a scale chosen for another one. */
    fun selectPlanet(planet: Planet) = _state.update {
        if (it.planet == planet) it else it.copy(planet = planet, scale = 1f)
    }

    fun setScale(scale: Float) = _state.update {
        it.copy(scale = scale.coerceIn(SCALE_RANGE))
    }

    fun setSpinning(isSpinning: Boolean) = _state.update { it.copy(isSpinning = isSpinning) }

    fun setCompareWithEarth(compare: Boolean) = _state.update {
        it.copy(compareWithEarth = compare, scale = 1f)
    }

    fun setBackdrop(backdrop: Backdrop) = _state.update { it.copy(backdrop = backdrop) }

    companion object {
        val SCALE_RANGE = 0.5f..1.5f
    }
}
