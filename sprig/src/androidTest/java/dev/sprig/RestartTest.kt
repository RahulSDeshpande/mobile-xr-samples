package dev.sprig

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runners.MethodSorters

/**
 * One scenario in two parts, in this order. Android Test Orchestrator runs each part in a new
 * process, so the second one sees what a user sees after closing and reopening the app.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class RestartTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val robot by lazy { SprigRobot(compose) }

    @Test
    fun part1_putAPlantDown() {
        robot.clearGarden()
        robot.open()
        robot.pick("Cactus")
        robot.pinchTable("Cactus", x = -0.25f, z = 0.15f)
        robot.waitFor("Size 1 of 5")
    }

    @Test
    fun part2_findItInTheSamePlace() {
        robot.open()
        try {
            robot.waitForPlantAt(x = -0.25f, z = 0.15f)
        } finally {
            robot.clearGarden()
        }
    }
}
