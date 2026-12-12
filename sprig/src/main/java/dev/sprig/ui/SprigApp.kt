package dev.sprig.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.xr.compose.platform.LocalSession
import androidx.xr.compose.platform.LocalSpatialCapabilities
import androidx.xr.compose.spatial.Subspace
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.movable
import androidx.xr.compose.subspace.layout.offset
import androidx.xr.compose.subspace.layout.rotate
import androidx.xr.compose.subspace.layout.width
import androidx.xr.runtime.Session
import androidx.xr.runtime.math.Vector3
import androidx.xr.scenecore.scene
import dev.sprig.R
import dev.sprig.garden.GardenViewModel
import dev.sprig.room.Room
import dev.sprig.room.StandingPlant
import dev.sprig.room.SurfacePicker
import java.util.UUID
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun SprigApp(viewModel: GardenViewModel = viewModel()) {
    SprigTheme {
        val session = LocalSession.current
        if (session == null) {
            Surface { Notice(R.string.not_supported) }
        } else {
            SprigApp(session, viewModel)
        }
    }
}

private sealed interface Sensing {
    data object Starting : Sensing
    data object Unsupported : Sensing
    class Ready(val room: Room) : Sensing
}

@Composable
private fun SprigApp(session: Session, viewModel: GardenViewModel) {
    val access = rememberRoomAccess()
    val sensing by produceState<Sensing>(Sensing.Starting, session, access.isGranted) {
        if (access.isGranted) {
            value = Room.open(session)?.let { Sensing.Ready(it) } ?: Sensing.Unsupported
        }
    }

    if (!LocalSpatialCapabilities.current.isSpatialUiEnabled) {
        Surface {
            Notice(R.string.needs_room, R.string.open_in_3d) { session.scene.requestFullSpace() }
        }
        return
    }

    // The plants stand in the user's room, not in a virtual one.
    LaunchedEffect(session) { session.scene.spatialEnvironment.preferredPassthroughOpacity = 1f }

    when (val state = sensing) {
        is Sensing.Ready -> PlantRoom(session, state.room, viewModel)
        Sensing.Unsupported -> SidePanel { Notice(R.string.not_supported) }
        Sensing.Starting -> if (!access.isGranted) {
            val button = if (access.needsSettings) R.string.open_settings else R.string.allow
            SidePanel { Notice(R.string.why_permission, button, access.ask) }
        }
    }
}

/** The plants in the room, the surfaces to put a new one on, and the shelf to pick it from. */
@Composable
private fun PlantRoom(session: Session, room: Room, viewModel: GardenViewModel) {
    val garden by viewModel.garden.collectAsStateWithLifecycle()
    val holding by viewModel.holding.collectAsStateWithLifecycle()
    val isHere = remember { mutableStateMapOf<UUID, Boolean>() }

    garden.plants.forEach { plant ->
        key(plant.anchor) {
            StandingPlant(
                session = session,
                room = room,
                plant = plant,
                description = stringResource(plant.species.title),
                onPinch = { viewModel.water(plant.anchor) },
                onPresence = { isHere[plant.anchor] = it },
            )
        }
    }

    val carried = holding
    // Null until the room has answered, which is not the same as finding nothing.
    val surfaces by remember(room, carried) { carried?.let { room.surfaces(it.surface) } ?: flowOf(null) }
        .collectAsStateWithLifecycle(null)
    var isPlacing by remember { mutableStateOf(false) }
    var lastTryFailed by remember(carried) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Light up every surface that suits the plant, until the user pinches one of them.
    if (carried != null) {
        surfaces.orEmpty().forEach { plane ->
            key(plane) {
                SurfacePicker(session, plane, stringResource(carried.title)) { offset ->
                    if (isPlacing) return@SurfacePicker
                    isPlacing = true
                    scope.launch {
                        val spot = room.remember(plane, offset)
                        isPlacing = false
                        lastTryFailed = spot == null
                        if (spot != null) viewModel.putDown(carried, spot)
                    }
                }
            }
        }
    }

    SidePanel {
        if (carried != null) {
            Carrying(
                species = carried,
                isSurfaceFound = surfaces?.isEmpty() != true,
                lastTryFailed = lastTryFailed,
                onCancel = { viewModel.hold(null) },
            )
        } else {
            Shelf(
                garden = garden,
                isHere = { isHere[it.anchor] != false },
                onPick = viewModel::hold,
                onWater = { viewModel.water(it.anchor) },
                onRemove = {
                    viewModel.remove(it.anchor)
                    room.forget(it.anchor)
                },
            )
        }
    }
}

/** Off to the left and turned to the user, so it doesn't stand in front of the furniture. */
@Composable
private fun SidePanel(content: @Composable () -> Unit) {
    Subspace {
        SpatialPanel(
            SubspaceModifier
                .offset(x = (-480).dp, z = (-80).dp)
                .rotate(Vector3.Up, 24f)
                .width(460.dp)
                .height(780.dp)
                .movable(),
        ) {
            Surface { content() }
        }
    }
}
