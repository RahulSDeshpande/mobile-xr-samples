package dev.sprig.room

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.core.net.toUri
import androidx.xr.arcore.Anchor
import androidx.xr.arcore.TrackingState
import androidx.xr.runtime.Session
import androidx.xr.runtime.math.Pose
import androidx.xr.runtime.math.Quaternion
import androidx.xr.runtime.math.Vector3
import androidx.xr.scenecore.AnchorSpace
import androidx.xr.scenecore.GltfModel
import androidx.xr.scenecore.GltfModelEntity
import androidx.xr.scenecore.InputEvent
import androidx.xr.scenecore.InteractableComponent
import dev.sprig.garden.Plant
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * A plant at its remembered spot. It shows up once the headset recognises the place.
 *
 * @param onPresence false when the spot isn't in this room, true when it is.
 */
@Composable
fun StandingPlant(
    session: Session,
    room: Room,
    plant: Plant,
    description: String,
    onPinch: () -> Unit,
    onPresence: (Boolean) -> Unit,
) {
    val currentOnPinch by rememberUpdatedState(onPinch)
    val currentOnPresence by rememberUpdatedState(onPresence)

    val placed by produceState<PlacedModel?>(null, room, plant.anchor) {
        val anchor = room.find(plant.anchor)
        if (anchor == null) {
            currentOnPresence(false)
            return@produceState
        }
        try {
            val model = GltfModel.create(session, plant.species.model.toUri())
            val placed = PlacedModel(session, anchor, model, plant.headingDegrees) { currentOnPinch() }
            value = placed
            anchor.state.collectLatest {
                // Finding the place again can take a moment, so don't give up on it at once.
                if (it.trackingState != TrackingState.TRACKING) delay(3.seconds)
                currentOnPresence(it.trackingState == TrackingState.TRACKING)
            }
        } finally {
            value?.takeDown()
        }
    }

    // Starts from nothing, so a plant sprouts when it is put down or found again.
    val size = remember(plant.anchor) { Animatable(0.05f) }
    LaunchedEffect(placed, plant.foliageScale) {
        val model = placed ?: return@LaunchedEffect
        model.setFoliageScale(size.value)
        size.animateTo(plant.foliageScale, GROWTH) { model.setFoliageScale(value) }
    }
    LaunchedEffect(placed, description) { placed?.describe(description) }
}

private val GROWTH = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)

/** Holds the entities: SceneCore frees an entity once nothing refers to it. */
private class PlacedModel(
    session: Session,
    anchor: Anchor,
    model: GltfModel,
    headingDegrees: Float,
    onPinch: () -> Unit,
) {
    private val space = AnchorSpace.create(session, anchor)
    private val entity = GltfModelEntity.create(
        session,
        model,
        Pose(Vector3.Zero, Quaternion.fromAxisAngle(Vector3.Up, headingDegrees)),
        space,
    )
    private val foliage = entity.nodes.first { it.name == "foliage" }

    init {
        entity.addComponent(
            InteractableComponent.create(session) { event ->
                if (event.action == InputEvent.Action.UP) onPinch()
            },
        )
    }

    fun setFoliageScale(scale: Float) {
        foliage.localScale = Vector3(scale, scale, scale)
    }

    fun describe(text: String) {
        entity.contentDescription = text
    }

    fun takeDown() {
        entity.parent = null
    }
}
