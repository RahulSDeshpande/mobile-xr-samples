package dev.sprig

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import dev.sprig.garden.Plant
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class PlacementTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val robot by lazy { SprigRobot(compose) }

    @Before
    fun openAnEmptyGarden() {
        robot.clearGarden()
        robot.open()
    }

    @After
    fun tidyUp() = robot.clearGarden()

    @Test
    fun aPlantStandsWhereTheTableWasPinched() {
        robot.pick("Cactus")
        robot.pinchTable("Cactus", x = 0.3f, z = -0.2f)

        robot.waitForPlantAt(x = 0.3f, z = -0.2f)
    }

    @Test
    fun aPinchBesideARoundTableDoesNothing() {
        robot.pick("Cactus")
        robot.pinchTable("Cactus", x = 0.59f, z = 0.59f)

        compose.waitForIdle()
        robot.waitFor("Point at a table and pinch to put it down.")
        assertTrue(robot.savedGarden().plants.isEmpty())
    }

    @Test
    fun aPlantGrowsWithWaterAndCanBeRemoved() {
        robot.pick("Echeveria")
        robot.pinchTable("Echeveria", x = 0f, z = 0f)
        robot.waitFor("Size 1 of 5")

        repeat(Plant.MAX_SIZE - 1) { robot.tap("Water") }
        robot.waitFor("Fully grown")

        val spot = robot.savedGarden().plants.single().anchor
        assertTrue(robot.isRemembered(spot))
        robot.tap("Remove")
        robot.waitForNoPlants()
        assertTrue(robot.savedGarden().plants.isEmpty())
        assertFalse(robot.isRemembered(spot))
    }
}
