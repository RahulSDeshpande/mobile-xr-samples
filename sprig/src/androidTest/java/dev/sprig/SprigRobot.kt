package dev.sprig

import android.content.Context
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.xr.arcore.Anchor
import androidx.xr.arcore.Plane
import androidx.xr.arcore.PlaneLabel
import androidx.xr.arcore.TrackingState
import androidx.xr.compose.platform.LocalSession
import androidx.xr.compose.platform.SpatialConfiguration
import androidx.xr.runtime.Session
import androidx.xr.runtime.math.Vector3
import androidx.xr.scenecore.AnchorSpace
import androidx.xr.scenecore.GltfModelEntity
import androidx.xr.scenecore.Space
import androidx.xr.scenecore.scene
import dev.sprig.garden.Garden
import dev.sprig.ui.SprigApp
import java.util.UUID
import kotlin.math.abs
import org.junit.Assume.assumeTrue

typealias ComposeRule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

/**
 * Uses the app like a person in a room with a table, such as the emulator's. Skips the test on
 * devices without XR.
 *
 * The UI is hosted in a plain activity because the system will not let a test runner launch
 * [MainActivity]: a Full Space managed activity must be started from another activity.
 */
class SprigRobot(private val compose: ComposeRule) {
    private lateinit var session: Session

    fun open() {
        assumeTrue(SpatialConfiguration.hasXrSpatialFeature(compose.activity))
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
            compose.activity.packageName,
            "android.permission.SCENE_UNDERSTANDING_COARSE",
        )
        compose.setContent {
            LocalSession.current?.let { session = it }
            SprigApp()
        }
        waitFor("Open in 3D")
        // The system ignores the request while the window is still opening, so ask until it listens.
        var pressed = 0L
        compose.waitUntil(TIMEOUT_MS) {
            if (isShown("Open in 3D") && SystemClock.uptimeMillis() - pressed > 2_000) {
                compose.onNodeWithText("Open in 3D").performClick()
                pressed = SystemClock.uptimeMillis()
            }
            isShown("Pick a plant")
        }
    }

    fun pick(species: String) {
        compose.onNode(hasText(species) and hasClickAction()).performClick()
        waitFor("pinch to put it down", substring = true)
    }

    /** Pinches the coffee table, [x] metres right of its middle and [z] metres towards the user. */
    fun pinchTable(species: String, x: Float, z: Float) {
        val size = onMain { table().state.value.extents }
        val lit = compose.onAllNodes(hasContentDescription(species) and hasClickAction())
        // Every table in the room lights up. This one is recognised by its shape.
        fun index() = lit.fetchSemanticsNodes().indexOfFirst {
            abs(it.size.width.toFloat() / it.size.height - size.width / size.height) < 0.01f
        }
        compose.waitUntil(TIMEOUT_MS) { index() >= 0 }
        lit[index()].performTouchInput {
            click(Offset((x / size.width + 0.5f) * width, (z / size.height + 0.5f) * height))
        }
    }

    fun tap(text: String) = compose.onNodeWithText(text).performClick()

    fun waitFor(text: String, substring: Boolean = false) =
        compose.waitUntil(TIMEOUT_MS) { isShown(text, substring) }

    private fun isShown(text: String, substring: Boolean = false) =
        compose.onAllNodesWithText(text, substring).fetchSemanticsNodes().isNotEmpty()

    /**
     * Waits until the only plant stands [x] metres right of the coffee table's middle and [z] metres
     * towards the user. A plant is reported elsewhere until the system has found its spot.
     */
    fun waitForPlantAt(x: Float, z: Float) {
        val spot = Vector3(x, 0f, z)
        try {
            compose.waitUntil(TIMEOUT_MS) {
                plants().singleOrNull()?.let { (it - spot).length < 0.02f } ?: false
            }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("expected a plant at $spot, found ${plants()}", e)
        }
    }

    fun waitForNoPlants() = compose.waitUntil(TIMEOUT_MS) { plants().isEmpty() }

    /** In metres from the middle of the coffee table. */
    private fun plants(): List<Vector3> = onMain {
        val middle = session.scene.perceptionSpace
            .transformPoseTo(table().state.value.centerPose, session.scene.activitySpace)
        session.scene.getEntitiesOfType(GltfModelEntity::class.java)
            .filter { it.parent is AnchorSpace }
            .map { middle.inverse.transformPoint(it.getPose(Space.ACTIVITY).translation) }
    }

    fun savedGarden(): Garden = Garden.decode(preferences().getString("plants", "").orEmpty())

    /** Leaves no plants behind, in the app or in the system's memory of the room. */
    fun clearGarden() {
        if (::session.isInitialized) {
            onMain {
                savedGarden().plants.forEach { plant ->
                    runCatching { Anchor.unpersist(session, plant.anchor) }
                }
            }
        }
        preferences().edit().clear().commit()
    }

    fun isRemembered(spot: UUID): Boolean = onMain { spot in Anchor.getPersistedAnchorUuids(session) }

    /** The one closest to the middle of the room, where the user stands. */
    private fun table(): Plane = Plane.subscribe(session).value
        .filter {
            val state = it.state.value
            state.label == PlaneLabel.TABLE && state.trackingState == TrackingState.TRACKING
        }
        .minBy { it.state.value.centerPose.translation.length }

    private fun preferences() = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("garden", Context.MODE_PRIVATE)

    private fun <T> onMain(block: () -> T): T = compose.runOnUiThread(block)

    private companion object {
        const val TIMEOUT_MS = 30_000L
    }
}
