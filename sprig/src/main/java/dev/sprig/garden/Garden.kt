package dev.sprig.garden

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.sprig.R
import java.util.UUID

enum class Surface { Table, Floor }

enum class Species(
    @param:StringRes val title: Int,
    @param:DrawableRes val portrait: Int,
    val model: String,
    val surface: Surface,
) {
    Echeveria(R.string.echeveria, R.drawable.plant_echeveria, "plants/echeveria.glb", Surface.Table),
    Cactus(R.string.cactus, R.drawable.plant_cactus, "plants/cactus.glb", Surface.Table),
    SnakePlant(R.string.snake_plant, R.drawable.plant_snake_plant, "plants/snake_plant.glb", Surface.Floor),
    Monstera(R.string.monstera, R.drawable.plant_monstera, "plants/monstera.glb", Surface.Floor),
}

/** @param anchor the system's name for the spot in the room. It outlives the app's process. */
data class Plant(val anchor: UUID, val species: Species, val size: Int = 1) {
    val isFullyGrown: Boolean get() = size >= MAX_SIZE

    /** Foliage size as a fraction of the full model. Only the foliage grows; the pot does not. */
    val foliageScale: Float get() = SMALLEST + (1 - SMALLEST) * (size - 1) / (MAX_SIZE - 1)

    /** A turn of its own for each plant, so two of a kind don't look stamped out. */
    val headingDegrees: Float get() = anchor.hashCode().mod(360).toFloat()

    companion object {
        const val MAX_SIZE = 5
        private const val SMALLEST = 0.4f
    }
}

/** What grows in this home. Immutable; each change returns a new garden. */
data class Garden(val plants: List<Plant> = emptyList()) {
    fun add(plant: Plant) = Garden(plants + plant)

    fun remove(anchor: UUID) = Garden(plants.filter { it.anchor != anchor })

    fun water(anchor: UUID) = Garden(
        plants.map { if (it.anchor == anchor && !it.isFullyGrown) it.copy(size = it.size + 1) else it },
    )

    /** One line per plant. */
    fun encode(): String = plants.joinToString("\n") { "${it.anchor} ${it.species.name} ${it.size}" }

    companion object {
        /** Skips lines it can't read, such as a species that a later version dropped. */
        fun decode(text: String): Garden = Garden(
            text.lines().mapNotNull { line ->
                val parts = line.split(' ')
                if (parts.size != 3) return@mapNotNull null
                val anchor = runCatching { UUID.fromString(parts[0]) }.getOrNull()
                val species = Species.entries.find { it.name == parts[1] }
                val size = parts[2].toIntOrNull()
                if (anchor == null || species == null || size == null) return@mapNotNull null
                Plant(anchor, species, size.coerceIn(1, Plant.MAX_SIZE))
            },
        )
    }
}
