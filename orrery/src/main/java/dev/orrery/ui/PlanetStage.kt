package dev.orrery.ui

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.xr.compose.subspace.ExperimentalSpatialGltfModelApi
import androidx.xr.compose.subspace.layout.SpatialArrangement
import androidx.xr.compose.subspace.SpatialBox
import androidx.xr.compose.subspace.SpatialGltfModel
import androidx.xr.compose.subspace.SpatialGltfModelSource
import androidx.xr.compose.subspace.SpatialGltfModelStatus
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.SpatialRow
import androidx.xr.compose.subspace.SubspaceComposable
import androidx.xr.compose.subspace.draw.scale
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.size
import androidx.xr.compose.subspace.layout.width
import androidx.xr.compose.subspace.rememberSpatialGltfModelState
import androidx.xr.compose.subspace.semantics.testTag
import androidx.xr.runtime.math.Pose
import androidx.xr.runtime.math.Quaternion
import androidx.xr.runtime.math.Vector3
import dev.orrery.OrreryState
import dev.orrery.R
import dev.orrery.planets.Planet
import dev.orrery.planets.layoutModels

private const val SECONDS_PER_TURN = 30f

/** Leans the planet's north pole towards the viewer, which opens up Saturn's ring. */
private const val VIEW_PITCH_DEGREES = 12f

/** A fixed volume holding the selected planet and, when comparing, Earth at the same scale. */
@Composable
@SubspaceComposable
fun PlanetStage(state: OrreryState, width: Dp, height: Dp) {
    // Size by globe, not by model, so Saturn's ring may spread across the whole stage.
    val modelWidth = if (state.isComparing) {
        width
    } else {
        minOf(width, height * 0.86f * state.planet.modelWidthInGlobes)
    }
    val layout = layoutModels(state.planet, state.compareWithEarth, modelWidth.value, gap = 40f)

    SpatialBox(SubspaceModifier.width(width).height(height)) {
        SpatialRow(
            modifier = SubspaceModifier.scale(state.scale),
            horizontalArrangement = SpatialArrangement.spacedBy(40.dp),
        ) {
            // Keyed so switching planets loads a new model instead of reusing the old node.
            key(state.planet) {
                SpinningPlanet(state.planet, layout.planetWidth.dp, state.isSpinning)
            }
            layout.earthWidth?.let { SpinningPlanet(Planet.Earth, it.dp, state.isSpinning) }
        }
    }
}

@OptIn(ExperimentalSpatialGltfModelApi::class)
@Composable
@SubspaceComposable
private fun SpinningPlanet(planet: Planet, width: Dp, isSpinning: Boolean) {
    val source = remember(planet) { SpatialGltfModelSource.fromUri(planet.modelAsset.toUri()) }
    val model = rememberSpatialGltfModelState(source)
    val angle = remember { mutableFloatStateOf(0f) }

    // Turning the glTF node directly keeps the animation out of composition and layout.
    LaunchedEffect(model.status, isSpinning) {
        val node = model.nodes.find { it.name == "planet" } ?: return@LaunchedEffect
        node.localPose = Pose(Vector3.Zero, orientation(planet, angle.floatValue))
        if (!isSpinning) return@LaunchedEffect
        var previous = withInfiniteAnimationFrameNanos { it }
        while (true) {
            val now = withInfiniteAnimationFrameNanos { it }
            val seconds = (now - previous) / 1e9f
            previous = now
            angle.floatValue = (angle.floatValue + seconds * 360f / SECONDS_PER_TURN) % 360f
            node.localPose = Pose(Vector3.Zero, orientation(planet, angle.floatValue))
        }
    }

    if (model.status is SpatialGltfModelStatus.Failed) {
        SpatialPanel(SubspaceModifier.width(280.dp).height(96.dp)) {
            Surface {
                Text(
                    text = stringResource(R.string.model_failed),
                    modifier = Modifier.padding(24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    } else {
        SpatialGltfModel(
            state = model,
            modifier = SubspaceModifier.size(width).testTag("model-${planet.name}"),
        )
    }
}

/**
 * Spin about the planet's own axis, then tilt that axis. A tilt beyond 90 degrees turns the planet
 * upside down, so Venus and Uranus come out spinning backwards without special handling.
 */
private fun orientation(planet: Planet, spinDegrees: Float): Quaternion =
    Quaternion.fromAxisAngle(Vector3.Right, VIEW_PITCH_DEGREES) *
        Quaternion.fromAxisAngle(Vector3.Backward, -planet.axialTiltDegrees.toFloat()) *
        Quaternion.fromAxisAngle(Vector3.Up, spinDegrees)
