package dev.orrery

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.xr.compose.platform.SpatialConfiguration
import androidx.xr.compose.testing.assertWidthIsAtLeast
import androidx.xr.compose.testing.assertWidthIsEqualTo
import androidx.xr.compose.testing.onAllSubspaceNodesWithTag
import androidx.xr.compose.testing.onSubspaceNodeWithTag
import androidx.test.filters.SdkSuppress
import dev.orrery.ui.OrreryApp
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Drives the app through Home Space and Full Space. Skipped on devices without XR.
 *
 * The UI is hosted in a plain activity because the system will not let a test runner launch
 * [MainActivity]: a Full Space managed activity must be started from another activity.
 */
@SdkSuppress(minSdkVersion = 34)
class SpatialOrreryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun startInFullSpace() {
        assumeTrue(SpatialConfiguration.hasXrSpatialFeature(compose.activity))
        compose.setContent { OrreryApp() }
        compose.waitUntil(TIMEOUT_MS) { count("View in 3D") == 1 }
        enterFullSpace()
    }

    @Test
    fun selectingAPlanetSwapsModelAndFacts() {
        waitForModel("Earth")

        select("Saturn")

        compose.onNode(hasText("Saturn") and isHeading()).assertExists()
        compose.onNodeWithText("120,536 km").assertExists()
        waitForModel("Saturn")
        compose.onAllSubspaceNodesWithTag("model-Earth").fetchSemanticsNodes().let { check(it.isEmpty()) }
    }

    @Test
    fun comparingAddsEarthAtTrueScale() {
        compose.onNodeWithText("Compare with Earth").assertIsNotEnabled()

        select("Neptune")
        compose.onNodeWithText("Compare with Earth").performClick().assertIsOn()

        waitForModel("Neptune")
        waitForModel("Earth")
        // 560 dp stage less a 40 dp gap, split 3.883 : 1.
        compose.onSubspaceNodeWithTag("model-Neptune").assertWidthIsEqualTo(413.5.dp, 2.dp)
        compose.onSubspaceNodeWithTag("model-Earth").assertWidthIsEqualTo(106.5.dp, 2.dp)
    }

    @Test
    fun backdropAndSpinCanBeChanged() {
        for (backdrop in listOf("Stars", "System", "Room")) {
            compose.onNodeWithText(backdrop).performClick().assertIsSelected()
            compose.waitForIdle()
            compose.onNodeWithText("The starfield could not be loaded.").assertDoesNotExist()
        }
        compose.onNodeWithText("Spin").performClick().assertIsOff()
    }

    @Test
    fun leavingAndReenteringFullSpaceKeepsThePlanet() {
        select("Jupiter")
        exitFullSpace()
        enterFullSpace()
        compose.onNode(hasText("Jupiter") and isSelectable()).assertIsSelected()
        waitForModel("Jupiter")
    }

    /** Guards the reason OrreryApp keeps its Subspace composed; see the comment there. */
    @Test
    fun switchingSpacesDoesNotLeakPanels() {
        repeat(3) {
            exitFullSpace()
            enterFullSpace()
        }
        assertEquals("control panels alive", 1, count("Spin"))
    }

    private fun enterFullSpace() {
        compose.onNodeWithText("View in 3D").performClick()
        compose.waitUntil(TIMEOUT_MS) { count("View in 3D") == 0 && count("Exit 3D") > 0 }
    }

    private fun exitFullSpace() {
        // An Orbiter is rebuilt on each return to Full Space and the old one lingers until GC.
        compose.onAllNodesWithText("Exit 3D").onLast().performClick()
        compose.waitUntil(TIMEOUT_MS) { count("View in 3D") == 1 }
    }

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun select(planet: String) {
        compose.onNode(hasText(planet) and isSelectable()).performClick().assertIsSelected()
    }

    /** A model has no size until SceneCore has loaded and measured it. */
    private fun waitForModel(planet: String) = compose.waitUntil(TIMEOUT_MS) {
        runCatching {
            compose.onSubspaceNodeWithTag("model-$planet").assertWidthIsAtLeast(10.dp)
        }.isSuccess
    }

    private companion object {
        const val TIMEOUT_MS = 20_000L
    }
}
