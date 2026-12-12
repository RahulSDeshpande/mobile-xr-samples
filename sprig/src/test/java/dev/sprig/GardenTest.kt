package dev.sprig

import dev.sprig.garden.Garden
import dev.sprig.garden.Plant
import dev.sprig.garden.Species
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenTest {
    private val table = UUID.fromString("3f58b6c1-4545-4a68-829b-17c4d5e3733e")
    private val corner = UUID.fromString("2b412b1f-22b6-4da4-9d5f-7c221b383b17")
    private val garden = Garden()
        .add(Plant(table, Species.Cactus))
        .add(Plant(corner, Species.Monstera, size = 3))

    @Test
    fun `a garden survives being saved`() {
        assertEquals(garden, Garden.decode(garden.encode()))
        assertEquals(Garden(), Garden.decode(Garden().encode()))
    }

    @Test
    fun `unreadable lines are skipped, not fatal`() {
        val saved = "$table Cactus 2\n$corner Triffid 4\nnonsense\n$corner Monstera 99"
        assertEquals(
            listOf(Plant(table, Species.Cactus, 2), Plant(corner, Species.Monstera, Plant.MAX_SIZE)),
            Garden.decode(saved).plants,
        )
    }

    @Test
    fun `water grows only the watered plant, up to full size`() {
        var watered = garden
        repeat(10) { watered = watered.water(table) }
        assertEquals(Plant.MAX_SIZE, watered.plants[0].size)
        assertEquals(3, watered.plants[1].size)
    }

    @Test
    fun `foliage reaches full size and never shrinks on the way`() {
        val scales = (1..Plant.MAX_SIZE).map { Plant(table, Species.Cactus, it).foliageScale }
        assertEquals(scales.sorted(), scales)
        assertEquals(1f, scales.last())
        assertTrue(scales.first() > 0)
    }

    @Test
    fun `removing leaves the rest`() {
        assertEquals(listOf(corner), garden.remove(table).plants.map { it.anchor })
    }
}
