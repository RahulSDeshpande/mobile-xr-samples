package dev.sprig.garden

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class GardenViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences("garden", Context.MODE_PRIVATE)

    private val _garden = MutableStateFlow(Garden.decode(preferences.getString(KEY, "").orEmpty()))
    val garden: StateFlow<Garden> = _garden.asStateFlow()

    /** The plant in the user's hand, waiting to be put down. */
    private val _holding = MutableStateFlow<Species?>(null)
    val holding: StateFlow<Species?> = _holding.asStateFlow()

    fun hold(species: Species?) = _holding.update { species }

    fun putDown(species: Species, anchor: UUID) {
        _holding.value = null
        change { it.add(Plant(anchor, species)) }
    }

    fun water(anchor: UUID) = change { it.water(anchor) }

    fun remove(anchor: UUID) = change { it.remove(anchor) }

    private fun change(block: (Garden) -> Garden) {
        _garden.update(block)
        preferences.edit { putString(KEY, _garden.value.encode()) }
    }

    private companion object {
        const val KEY = "plants"
    }
}
