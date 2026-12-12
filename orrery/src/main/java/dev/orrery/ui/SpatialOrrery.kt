package dev.orrery.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.xr.compose.platform.LocalSpatialCapabilities
import androidx.xr.compose.spatial.Orbiter
import androidx.xr.compose.spatial.OrbiterPosition
import androidx.xr.compose.spatial.Subspace
import androidx.xr.compose.subspace.SpatialColumn
import androidx.xr.compose.subspace.SpatialCurvedRow
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.layout.SpatialRoundedCornerShape
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.movable
import androidx.xr.compose.subspace.layout.padding
import androidx.xr.compose.subspace.layout.resizable
import androidx.xr.compose.subspace.layout.width
import androidx.xr.compose.unit.DpVolumeOffset
import androidx.xr.runtime.Session
import dev.orrery.OrreryState
import dev.orrery.OrreryViewModel
import dev.orrery.sky.BackdropController
import kotlinx.coroutines.CancellationException

private val PanelHeight = 680.dp
private val StageWidth = 560.dp
private val StageHeight = 500.dp

/** List on the left, planet in the middle with its controls below, facts on the right. */
@Composable
fun SpatialOrrery(
    session: Session,
    state: OrreryState,
    viewModel: OrreryViewModel,
    onExitFullSpace: () -> Unit,
) {
    val canChangeBackdrop = LocalSpatialCapabilities.current.isAppEnvironmentEnabled
    val backdrops = remember(session) { BackdropController(session) }
    var backdropFailed by remember { mutableStateOf(false) }
    LaunchedEffect(backdrops, state.backdrop, canChangeBackdrop) {
        if (!canChangeBackdrop) return@LaunchedEffect
        backdropFailed = try {
            backdrops.apply(state.backdrop)
            false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            true
        }
    }

    Subspace {
        SpatialCurvedRow(curveRadius = 1100.dp) {
            SpatialPanel(
                SubspaceModifier.width(300.dp).height(PanelHeight).movable().resizable(),
            ) {
                Surface {
                    PlanetList(selected = state.planet, onSelect = viewModel::selectPlanet)
                }
            }

            SpatialColumn(SubspaceModifier.width(StageWidth + 48.dp).padding(horizontal = 24.dp)) {
                PlanetStage(state = state, width = StageWidth, height = StageHeight)
                SpatialPanel(SubspaceModifier.width(480.dp).height(136.dp)) {
                    Surface {
                        ModelControls(
                            state = state,
                            onScaleChange = viewModel::setScale,
                            onSpinningChange = viewModel::setSpinning,
                            onCompareChange = viewModel::setCompareWithEarth,
                        )
                    }
                    Orbiter(
                        position = OrbiterPosition.BottomCenter(
                            offset = DpVolumeOffset(0.dp, (-16).dp, 16.dp),
                        ),
                        shape = SpatialRoundedCornerShape(CornerSize(percent = 50)),
                    ) {
                        SpaceToolbar(
                            backdrop = state.backdrop,
                            canChangeBackdrop = canChangeBackdrop,
                            backdropFailed = backdropFailed,
                            onBackdropChange = viewModel::setBackdrop,
                            onExitFullSpace = onExitFullSpace,
                        )
                    }
                }
            }

            SpatialPanel(
                SubspaceModifier.width(380.dp).height(PanelHeight).movable().resizable(),
            ) {
                Surface {
                    PlanetFacts(
                        planet = state.planet,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(32.dp),
                    )
                }
            }
        }
    }
}
